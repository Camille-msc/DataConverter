package org.example.xlsx;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.example.Importer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Importe un fichier XLSX (produit par XLSXExport) et reconstruit la Map<String, Object> imbriquée.
 *
 * FORMAT ATTENDU :
 *   - Ligne 0 : en-tête avec des chemins pointés et indices numériques pour les listes.
 *               ex: "employees.0.id" | "employees.0.name" | "employees.0.projects.0.name"
 *   - Lignes suivantes : une ligne par élément de la liste principale.
 *   - Les types Java sont déduits directement du type de cellule POI (STRING, NUMERIC, BOOLEAN),
 *     ce qui garantit un round-trip fidèle sans ambiguïté.
 *
 * PRINCIPE DE RECONSTRUCTION (identique à CSVImport) :
 *   - Chaque ligne reconstruit un objet sous "employees.0.*" → {"employees": [element_i]}
 *   - La fusion de toutes les lignes accumule les éléments : {"employees": [e0, e1, e2, ...]}
 */
public class XLSXImport implements Importer {

    private final Path xlsxPath;

    public XLSXImport(Path xlsxPath) {
        this.xlsxPath = xlsxPath;
    }

    // =========================================================================
    // MÉTHODE PRINCIPALE
    // =========================================================================

    /**
     * Lit le fichier XLSX et reconstruit la Map<String, Object> imbriquée d'origine.
     *
     * Entrée  : (implicite) this.xlsxPath – chemin vers le fichier XLSX à importer
     * Sortie  : Map imbriquée, ex: {"employees": [{"id": "E00001", "projects": [{...}]}, ...]}
     */
    @Override
    public Map<String, Object> import_() throws IOException {
        try (InputStream is = Files.newInputStream(xlsxPath);
             Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheetAt(0);

            String[] header = readHeader(sheet);
            // ex: header = ["employees.0.d", "employees.0.name", "employees.0.projects.0.name", ...]

            Map<String, Object> result = new LinkedHashMap<>();

            // Parcourir chaque ligne de données (à partir de la ligne 1)
            for (int rowIdx = 1; rowIdx <= sheet.getLastRowNum(); rowIdx++) {
                Row row = sheet.getRow(rowIdx);
                if (row == null) continue;

                // Reconstruire la map imbriquée pour cette ligne.
                Map<String, Object> rowMap = buildNestedMap(header, row);

                // Fusionner dans le résultat global.
                mergeInto(result, rowMap);
            }

            return result;
        }
    }

    // =========================================================================
    // RECONSTRUCTION DE LA MAP IMBRIQUÉE (une ligne XLSX → map hiérarchique)
    // =========================================================================

    /**
     * Construit la map imbriquée pour une ligne XLSX en plaçant chaque valeur
     * à l'emplacement défini par son chemin dans l'en-tête.
     *
     * Le type Java est déduit directement du type de cellule POI :
     *   NUMERIC  → Integer (si entier) ou Double
     *   BOOLEAN  → Boolean
     *   STRING   → String (garanti par XLSXExport, pas d'inférence de type nécessaire)
     *
     * PRINCIPE EN DEUX PASSES :
     *   Passe 1 (pré-init) : parcourt le header dans l'ordre et crée tous les conteneurs
     *     (List, Map) ainsi que des placeholders null pour les feuilles scalaires.
     *     Cela garantit que l'ordre d'insertion dans chaque LinkedHashMap reflète exactement
     *     l'ordre des colonnes, même quand une cellule est vide pour une ligne donnée.
     *   Passe 2 (valeurs)  : remplace les placeholders par les vraies valeurs des cellules.
     *   Passe 3 (nettoyage): supprime les placeholders null non remplis.
     *
     * Entrée  : header – noms des colonnes (chemins pointés)
     *           row    – ligne POI à lire
     * Sortie  : Map imbriquée, ex: {"employees": [{"id": "E00001", "projects": [{"name": "P1"}]}]}
     */
    private static Map<String, Object> buildNestedMap(String[] header, Row row) {
        Map<String, Object> root = new LinkedHashMap<>();

        // Passe 1 : pré-initialiser tous les conteneurs et placeholders null dans l'ordre du header.
        for (String columnPath : header) {
            if (columnPath == null || columnPath.trim().isEmpty()) continue;
            preInitPath(root, columnPath.trim().split("\\."));
        }

        // Passe 2 : remplir les vraies valeurs des cellules.
        for (int i = 0; i < header.length; i++) {
            String columnPath = header[i].trim();
            if (columnPath.isEmpty()) continue;

            Cell cell = row.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            if (cell == null) continue;

            Object value = readCellValue(cell);
            if (value == null) continue;

            String[] parts = columnPath.split("\\.");
            setNestedValue(root, parts, value);
        }

        // Passe 3 : supprimer les placeholders null non remplis par la passe 2.
        removeNullLeaves(root);

        return root;
    }

    /**
     * Pré-initialise récursivement les conteneurs (List, Map) et les feuilles null
     * en suivant le chemin fourni, dans l'ordre d'appel (= ordre du header).
     *
     * Si un conteneur ou une clé existe déjà, son contenu est préservé et sa position
     * dans la LinkedHashMap parente reste inchangée (LinkedHashMap.put sur clé existante
     * ne modifie pas l'ordre d'itération).
     *
     * Entrée  : root  – la map racine
     *           parts – segments du chemin, ex: ["employees", "0", "expired", "0"]
     * Sortie  : void (modifie root en place)
     */
    @SuppressWarnings("unchecked")
    private static void preInitPath(Map<String, Object> root, String[] parts) {
        Object current = root;

        for (int i = 0; i < parts.length; i++) {
            String  part   = parts[i];
            boolean isLast = (i == parts.length - 1);

            if (current instanceof Map<?, ?>) {
                Map<String, Object> map = (Map<String, Object>) current;

                if (isLast) {
                    // Feuille scalaire : insérer un placeholder null si la clé est absente.
                    if (!map.containsKey(part)) map.put(part, null);
                    return;
                }

                // Nœud intermédiaire : créer le conteneur marqué si absent ou null.
                String  nextPart    = parts[i + 1];
                boolean nextIsIndex = isNumeric(nextPart);
                if (!map.containsKey(part) || map.get(part) == null) {
                    map.put(part, nextIsIndex ? new PreinitList<>() : new PreinitMap());
                }
                current = map.get(part);

            } else if (current instanceof List<?>) {
                List<Object> list  = (List<Object>) current;
                int          index = Integer.parseInt(part);
                while (list.size() <= index) list.add(null);

                if (isLast) return;

                String  nextPart    = parts[i + 1];
                boolean nextIsIndex = isNumeric(nextPart);
                if (list.get(index) == null) {
                    list.set(index, nextIsIndex ? new PreinitList<>() : new PreinitMap());
                }
                current = list.get(index);
            }
        }
    }

    /**
     * Nettoie récursivement la map :
     *   - Supprime les nulls (placeholders scalaires non remplis).
     *   - Supprime les PreinitMap vides (conteneurs fantômes).
     *   - Convertit les PreinitList vides en ArrayList<>() quand la map parente contient
     *     au moins une valeur réelle (non-fantôme) — c'est le cas de « expired: [] ».
     *   - Supprime les PreinitList vides quand la map parente est entièrement fantôme.
     *
     * Retourne true si la map contient au moins une valeur réelle après nettoyage.
     *
     * Entrée  : map – la map à nettoyer (modifiée en place)
     * Sortie  : true si la map a du contenu réel, false si elle est vide/fantôme
     */
    @SuppressWarnings("unchecked")
    private static boolean removeNullLeaves(Map<String, Object> map) {
        // Passe 1 : récursion dans les sous-structures avant de juger.
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            Object val = entry.getValue();
            if (val instanceof PreinitMap pm) {
                boolean hasReal = removeNullLeaves(pm);
                if (!hasReal) entry.setValue(null); // marquer pour suppression
            } else if (val instanceof Map<?, ?> m) {
                removeNullLeaves((Map<String, Object>) m);
            } else if (val instanceof List<?> l) {
                removeNullLeavesInList((List<Object>) l);
            }
        }

        // Supprimer les nulls et PreinitMap vides (marqués null ci-dessus ou déjà null).
        map.entrySet().removeIf(e -> e.getValue() == null);

        // Déterminer si la map a des valeurs réelles (hors PreinitList vide).
        boolean hasReal = map.entrySet().stream()
            .anyMatch(e -> !(e.getValue() instanceof PreinitList && ((PreinitList<?>) e.getValue()).isEmpty()));

        // Passe 2 : convertir ou supprimer les PreinitList vides selon le contexte.
        if (hasReal) {
            // La map a du vrai contenu : convertir les PreinitList vides en ArrayList<>() vides.
            map.replaceAll((k, v) -> (v instanceof PreinitList && ((PreinitList<?>) v).isEmpty())
                    ? new ArrayList<>() : v);
        } else {
            // La map est entièrement fantôme : supprimer aussi les PreinitList vides.
            map.entrySet().removeIf(e -> e.getValue() instanceof PreinitList && ((PreinitList<?>) e.getValue()).isEmpty());
        }

        return !map.isEmpty();
    }

    /**
     * Nettoie récursivement une liste : supprime les nulls et les PreinitMap sans contenu réel.
     *
     * Entrée  : list – la liste à nettoyer (modifiée en place)
     */
    @SuppressWarnings("unchecked")
    private static void removeNullLeavesInList(List<Object> list) {
        for (int i = 0; i < list.size(); i++) {
            Object item = list.get(i);
            if (item instanceof PreinitMap pm) {
                boolean hasReal = removeNullLeaves(pm);
                if (!hasReal) list.set(i, null);
            } else if (item instanceof Map<?, ?> m) {
                removeNullLeaves((Map<String, Object>) m);
            } else if (item instanceof List<?> l) {
                removeNullLeavesInList((List<Object>) l);
            }
        }
        list.removeIf(Objects::isNull);
    }

    // =========================================================================
    // MARQUEURS DE PRÉ-INITIALISATION
    // =========================================================================

    /** Liste créée par la pré-initialisation. Supprimée lors du nettoyage si elle reste vide. */
    private static final class PreinitList<E> extends ArrayList<E> {}

    /** Map créée par la pré-initialisation. Supprimée lors du nettoyage si elle reste vide. */
    private static final class PreinitMap extends LinkedHashMap<String, Object> {}

    /**
     * Lit la valeur d'une cellule POI et retourne le type Java approprié.
     *
     * Entrée  : cell – la cellule POI à lire
     * Sortie  : Integer, Long, Double, Boolean ou String selon le type de cellule ; null si vide
     */
    private static Object readCellValue(Cell cell) {
        return switch (cell.getCellType()) {
            case NUMERIC -> {
                double d = cell.getNumericCellValue();
                // Entier dans la plage Integer
                if (d == Math.floor(d) && !Double.isInfinite(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
                    yield (int) d;
                }
                // Entier hors plage Integer → Long
                if (d == Math.floor(d) && !Double.isInfinite(d)) {
                    yield (long) d;
                }
                yield d;
            }
            case BOOLEAN -> cell.getBooleanCellValue();
            case STRING -> {
                String s = cell.getStringCellValue();
                yield s.isEmpty() ? null : s;
            }
            default -> null;
        };
    }

    /**
     * Place une valeur dans la structure imbriquée en suivant le chemin fourni.
     * Crée automatiquement les Maps et Lists intermédiaires absentes.
     *
     * Règle de création des conteneurs :
     *   - Le prochain segment est un nombre → créer une List  (ex: "0" après "employees")
     *   - Le prochain segment est un texte  → créer une Map   (ex: "name" après "0")
     *
     * Entrée  : root  – la map racine dans laquelle placer la valeur
     *           parts – segments du chemin, ex: ["employees", "0", "projects", "1", "name"]
     *           value – la valeur typée à placer
     * Sortie  : void (modifie root en place)
     */
    @SuppressWarnings("unchecked")
    private static void setNestedValue(Map<String, Object> root, String[] parts, Object value) {
        Object current = root;

        for (int i = 0; i < parts.length - 1; i++) {
            String part     = parts[i];
            String nextPart = parts[i + 1];
            boolean nextIsIndex = isNumeric(nextPart);

            if (current instanceof Map<?, ?>) {
                Map<String, Object> map = (Map<String, Object>) current;
                if (!map.containsKey(part) || map.get(part) == null) {
                    map.put(part, nextIsIndex ? new ArrayList<>() : new LinkedHashMap<String, Object>());
                }
                current = map.get(part);

            } else if (current instanceof List<?>) {
                List<Object> list = (List<Object>) current;
                int index = Integer.parseInt(part);
                while (list.size() <= index) list.add(null);
                if (list.get(index) == null) {
                    list.set(index, nextIsIndex ? new ArrayList<>() : new LinkedHashMap<String, Object>());
                }
                current = list.get(index);
            }
        }

        String last = parts[parts.length - 1];
        if (current instanceof Map<?, ?>) {
            ((Map<String, Object>) current).put(last, value);
        } else if (current instanceof List<?>) {
            List<Object> list = (List<Object>) current;
            int index = Integer.parseInt(last);
            while (list.size() <= index) list.add(null);
            list.set(index, value);
        }
    }

    // =========================================================================
    // FUSION DE PLUSIEURS LIGNES EN UNE SEULE MAP
    // =========================================================================

    /**
     * Fusionne récursivement la map source dans la map target.
     *
     * Règles :
     *   - Deux listes → concaténation  (accumule les éléments ligne par ligne)
     *   - Deux maps   → fusion récursive
     *   - Scalaires   → la valeur source écrase la valeur cible
     *
     * Entrée  : target – map à modifier
     *           source – map à intégrer dans target
     * Sortie  : void (modifie target en place)
     */
    @SuppressWarnings("unchecked")
    private static void mergeInto(Map<String, Object> target, Map<String, Object> source) {
        for (String key : source.keySet()) {
            Object sourceVal = source.get(key);
            Object targetVal = target.get(key);

            if (targetVal instanceof List && sourceVal instanceof List) {
                ((List<Object>) targetVal).addAll((List<Object>) sourceVal);
            } else if (targetVal instanceof Map && sourceVal instanceof Map) {
                mergeInto((Map<String, Object>) targetVal, (Map<String, Object>) sourceVal);
            } else {
                target.put(key, sourceVal);
            }
        }
    }

    // =========================================================================
    // UTILITAIRES
    // =========================================================================

    /**
     * Lit la ligne d'en-tête (Row 0) et retourne les noms de colonnes.
     *
     * Entrée  : sheet – la feuille POI
     * Sortie  : tableau des noms de colonnes, ex: ["employees.0.id", "employees.0.name", ...]
     */
    private static String[] readHeader(Sheet sheet) {
        Row headerRow = sheet.getRow(0);
        if (headerRow == null) return new String[0];

        int lastCol = headerRow.getLastCellNum();
        String[] header = new String[lastCol];
        for (int i = 0; i < lastCol; i++) {
            Cell cell = headerRow.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            header[i] = (cell != null) ? cell.getStringCellValue().trim() : "";
        }
        return header;
    }

    /**
     * Indique si une chaîne représente un entier (utilisé pour distinguer index de liste et clé de map).
     *
     * Entrée  : s – ex: "0", "1", "name", "projects"
     * Sortie  : true pour "0", "1" ; false pour "name", "projects"
     */
    private static boolean isNumeric(String s) {
        try { Integer.parseInt(s); return true; }
        catch (NumberFormatException e) { return false; }
    }
}