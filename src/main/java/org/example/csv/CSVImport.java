package org.example.csv;

import org.example.Importer;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Importe un fichier CSV (produit par CSVExport) et reconstruit la Map<String, Object> imbriquée.
 *
 * FORMAT ATTENDU :
 *   - Première ligne : en-tête avec des chemins pointés et indices numériques pour les listes.
 *                      ex: "employees.0.id;employees.0.name;employees.0.projects.0.name"
 *   - Lignes suivantes : une ligne par élément de la liste principale.
 *   - Les valeurs sont typées automatiquement (Integer, Double, Boolean ou String).
 *
 * PRINCIPE DE RECONSTRUCTION :
 *   - Chaque ligne reconstruit un objet sous "employees.0.*" → {"employees": [element_i]}
 *   - La fusion de toutes les lignes accumule les éléments : {"employees": [e0, e1, e2, ...]}
 */
public class CSVImport implements Importer {

    private final Path csvPath;

    public CSVImport(Path csvPath) {
        this.csvPath = csvPath;
    }

    // =========================================================================
    // MÉTHODE PRINCIPALE
    // =========================================================================

    /**
     * Lit le fichier CSV et reconstruit la Map<String, Object> imbriquée d'origine.
     *
     * Entrée  : (implicite) this.csvPath – chemin vers le fichier CSV à importer
     * Sortie  : Map imbriquée, ex: {"employees": [{"id": "E00001", "projects": [{...}]}, ...]}
     */
    @Override
    public Map<String, Object> import_() throws IOException {
        String[] header = readHeader(csvPath);
        // ex: header = ["employees.0.id", "employees.0.name", "employees.0.projects.0.name", ...]

        Map<String, Object> result = new LinkedHashMap<>();

        try (BufferedReader br = Files.newBufferedReader(csvPath)) {
            br.readLine(); // sauter la ligne d'en-tête (déjà lue via readHeader)

            String line;
            while ((line = br.readLine()) != null) {
                List<String> values = cutLine(line);
                // ex: values = ["\"E00001\"", "\"Theresa\"", "\"Project Alpha\"", ...]

                // Reconstruire la map imbriquée pour cette ligne.
                // ex: {"employees": [{"id": "E00001", "name": "Theresa", "projects": [{"name": "Project Alpha"}]}]}
                Map<String, Object> rowMap = buildNestedMap(header, values);

                // Fusionner dans le résultat global.
                // Deux lignes avec "employees.0.*" donnent employees[0] puis employees[1] après fusion des listes.
                mergeInto(result, rowMap);
            }
        } catch (IOException e) {
            // Comportement silencieux (identique à l'original)
        }

        return result;
    }

    // =========================================================================
    // RECONSTRUCTION DE LA MAP IMBRIQUÉE (une ligne CSV → map hiérarchique)
    // =========================================================================

    /**
     * Construit la map imbriquée pour une ligne CSV en plaçant chaque valeur
     * à l'emplacement défini par son chemin dans l'en-tête.
     *
     * PRINCIPE EN TROIS PASSES (identique à XLSXImport) :
     *   Passe 1 (pré-init) : parcourt le header dans l'ordre et crée tous les conteneurs
     *     (List, Map) ainsi que des placeholders null pour les feuilles scalaires.
     *     Garantit que l'ordre d'insertion dans chaque LinkedHashMap reflète exactement
     *     l'ordre des colonnes, même quand une cellule est vide pour une ligne donnée.
     *   Passe 2 (valeurs)  : remplace les placeholders par les vraies valeurs typées.
     *   Passe 3 (nettoyage): supprime les placeholders null non remplis et convertit
     *     les PreinitList vides en ArrayList<>() quand le parent a du contenu réel.
     *
     * Entrée  : header – noms des colonnes,  ex: ["employees.0.id", "employees.0.projects.0.name"]
     *           values – valeurs de la ligne, ex: ["\"E00001\"",     "\"Project Alpha\""]
     * Sortie  : Map imbriquée, ex: {"employees": [{"id": "E00001", "projects": [{"name": "Project Alpha"}]}]}
     */
    private static Map<String, Object> buildNestedMap(String[] header, List<String> values) {
        Map<String, Object> root = new LinkedHashMap<>();

        // Passe 1 : pré-initialiser tous les conteneurs et placeholders null dans l'ordre du header.
        for (String columnPath : header) {
            if (columnPath == null || columnPath.trim().isEmpty()) continue;
            preInitPath(root, columnPath.trim().split("\\."));
        }

        // Passe 2 : remplir les vraies valeurs des cellules.
        for (int i = 0; i < header.length && i < values.size(); i++) {
            String columnPath = header[i].trim();
            String rawCell    = values.get(i);

            if (columnPath.isEmpty() || rawCell.isBlank()) continue;

            boolean isQuoted = rawCell.length() >= 2
                    && rawCell.charAt(0) == '"'
                    && rawCell.charAt(rawCell.length() - 1) == '"';

            String rawValue = isQuoted
                    ? rawCell.substring(1, rawCell.length() - 1).replace("\"\"", "\"").trim()
                    : rawCell.trim();

            if (rawValue.isEmpty()) continue;

            String[] parts = columnPath.split("\\.");
            Object typedValue = isQuoted ? rawValue : inferType(rawValue);
            setNestedValue(root, parts, typedValue);
        }

        // Passe 3 : supprimer les placeholders null non remplis par la passe 2.
        removeNullLeaves(root);

        return root;
    }

    /**
     * Pré-initialise récursivement les conteneurs (List, Map) et les feuilles null
     * en suivant le chemin fourni, dans l'ordre d'appel (= ordre du header).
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
                    if (!map.containsKey(part)) map.put(part, null);
                    return;
                }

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
     *     au moins une valeur réelle — c'est le cas de « expired: [] ».
     *   - Supprime les PreinitList vides quand la map parente est entièrement fantôme.
     *
     * Retourne true si la map contient au moins une valeur réelle après nettoyage.
     */
    @SuppressWarnings("unchecked")
    private static boolean removeNullLeaves(Map<String, Object> map) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            Object val = entry.getValue();
            if (val instanceof PreinitMap pm) {
                boolean hasReal = removeNullLeaves(pm);
                if (!hasReal) entry.setValue(null);
            } else if (val instanceof Map<?, ?> m) {
                removeNullLeaves((Map<String, Object>) m);
            } else if (val instanceof List<?> l) {
                removeNullLeavesInList((List<Object>) l);
            }
        }

        map.entrySet().removeIf(e -> e.getValue() == null);

        boolean hasReal = map.entrySet().stream()
            .anyMatch(e -> !(e.getValue() instanceof PreinitList && ((PreinitList<?>) e.getValue()).isEmpty()));

        if (hasReal) {
            map.replaceAll((k, v) -> (v instanceof PreinitList && ((PreinitList<?>) v).isEmpty())
                    ? new ArrayList<>() : v);
        } else {
            map.entrySet().removeIf(e -> e.getValue() instanceof PreinitList && ((PreinitList<?>) e.getValue()).isEmpty());
        }

        return !map.isEmpty();
    }

    /**
     * Nettoie récursivement une liste : supprime les nulls et les PreinitMap sans contenu réel.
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
     * Place une valeur dans la structure imbriquée en suivant le chemin fourni.
     * Crée automatiquement les Maps et Lists intermédiaires absentes.
     *
     * Règle de création des conteneurs :
     *   - Le prochain segment est un nombre → créer une List  (ex: "0" après "employees")
     *   - Le prochain segment est un texte  → créer une Map   (ex: "name" après "0")
     *
     * Entrée  : root  – la map racine dans laquelle placer la valeur
     *           parts – segments du chemin, ex: ["employees", "0", "projects", "1", "name"]
     *           value – la valeur typée à placer, ex: Integer(7) ou "Project Alpha"
     * Sortie  : void (modifie root en place)
     */
    @SuppressWarnings("unchecked")
    private static void setNestedValue(Map<String, Object> root, String[] parts, Object value) {
        Object current = root;

        // Naviguer jusqu'à l'avant-dernier segment, en créant les conteneurs manquants
        for (int i = 0; i < parts.length - 1; i++) {
            String part     = parts[i];     // segment courant,  ex: "employees", "0", "projects"
            String nextPart = parts[i + 1]; // segment suivant,  ex: "0", "profile", "1"
            boolean nextIsIndex = isNumeric(nextPart); // true → le niveau suivant est une liste

            if (current instanceof Map<?, ?>) {
                Map<String, Object> map = (Map<String, Object>) current;
                if (!map.containsKey(part) || map.get(part) == null) {
                    // Créer le bon type de conteneur selon ce que le segment suivant attend
                    map.put(part, nextIsIndex ? new ArrayList<>() : new LinkedHashMap<String, Object>());
                }
                current = map.get(part);

            } else if (current instanceof List<?>) {
                List<Object> list = (List<Object>) current;
                int index = Integer.parseInt(part); // ex: 0, 1, 2
                // Étendre la liste si l'index dépasse sa taille actuelle
                while (list.size() <= index) list.add(null);
                if (list.get(index) == null) {
                    list.set(index, nextIsIndex ? new ArrayList<>() : new LinkedHashMap<String, Object>());
                }
                current = list.get(index);
            }
        }

        // Placer la valeur au dernier segment du chemin
        String last = parts[parts.length - 1]; // ex: "name", "id", ou un index numérique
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
                // Concaténer : employees[0] (ligne 1) + employees[0] (ligne 2) → liste à 2 éléments
                ((List<Object>) targetVal).addAll((List<Object>) sourceVal);

            } else if (targetVal instanceof Map && sourceVal instanceof Map) {
                mergeInto((Map<String, Object>) targetVal, (Map<String, Object>) sourceVal);

            } else {
                target.put(key, sourceVal);
            }
        }
    }

    // =========================================================================
    // MÉTHODES UTILITAIRES
    // =========================================================================

    /**
     * Tente de convertir une String en type Java natif.
     * Essaie Integer, puis Double, puis Boolean. Retourne la String si rien ne correspond.
     *
     * Entrée  : value – la valeur brute, ex: "42", "3.14", "true", "hello"
     * Sortie  : Integer(42), Double(3.14), Boolean(true) ou "hello" (String)
     */
    private static Object inferType(String value) {
        try { return Integer.parseInt(value); }      catch (NumberFormatException ignored) {}
        try { return Long.parseLong(value); }         catch (NumberFormatException ignored) {}
        try { return new BigDecimal(value); }         catch (NumberFormatException ignored) {}
        if (value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false")) {
            return Boolean.parseBoolean(value);
        }
        return value; // String par défaut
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

    /**
     * Découpe une ligne CSV (délimiteur ";") en une liste de valeurs.
     * Chaque valeur non vide est encadrée de guillemets pour faciliter le nettoyage ensuite.
     * Les cellules vides restent des chaînes vides.
     *
     * Entrée  : line – ligne brute du CSV, ex: "E00001;Theresa;;Project Alpha"
     * Sortie  : liste de valeurs,          ex: ["\"E00001\"", "\"Theresa\"", "", "\"Project Alpha\""]
     */
    public static List<String> cutLine(String line) {
        String[] parts = line.split(";", -1);
        List<String> result = new ArrayList<>();
        for (String part : parts) {
            result.add(part == null ? "" : part.trim());
        }
        return result;
    }

    /**
     * Lit et retourne la première ligne du fichier CSV (l'en-tête), découpée par ";".
     *
     * Entrée  : path – chemin vers le fichier CSV
     * Sortie  : tableau des noms de colonnes, ex: ["employees.0.id", "employees.0.name", ...]
     */
    private String[] readHeader(Path path) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(path.toString()))) {
            String firstLine = br.readLine();
            if (firstLine != null) return firstLine.split(";", -1);
            return new String[0];
        }
    }
}