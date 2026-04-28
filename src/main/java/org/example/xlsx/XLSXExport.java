package org.example.xlsx;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.example.Exporter;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Exporte un fichier XLSX depuis une Map<String, Object> imbriquée.
 *
 * PRINCIPE (identique à CSVExport) :
 *   - La première liste d'objets trouvée à la racine est la "liste principale".
 *   - Chaque élément de cette liste génère une ligne XLSX.
 *   - Les listes imbriquées à l'intérieur de chaque élément sont aplaties en colonnes indexées.
 *
 * Exemple :
 *   Entrée  : {"employees": [{"id": "E1", "projects": [{"name": "P1"}, {"name": "P2"}]}, {"id": "E2"}]}
 *   En-tête : employees.0.id | employees.0.projects.0.name | employees.0.projects.1.name
 *   Ligne 1 : E1             | P1                          | P2
 *   Ligne 2 : E2             |                             |
 *
 * TYPAGE : les cellules POI sont typées selon le type Java d'origine (STRING, NUMERIC, BOOLEAN),
 * ce qui permet à XLSXImport de reconstruire les types sans ambiguïté.
 */
public class XLSXExport implements Exporter {

    @Override
    public Path export_(Map<String, Object> javaMap, Path newFilePath) {
        try {
            Files.createDirectories(newFilePath.getParent());
            Path finalPath = getAvailableFilePath(newFilePath);

            try (XSSFWorkbook wb = new XSSFWorkbook();
                 FileOutputStream fos = new FileOutputStream(finalPath.toFile())) {

                Sheet sheet = wb.createSheet("Data");

                // Chercher la clé de la liste principale à la racine de la map.
                String splitKey = findRootListKey(javaMap);

                if (splitKey == null) { // splitKey : "employees" (example)
                    // ── CAS 1 : Pas de liste à la racine → une seule ligne ──────────────────
                    Map<String, Object> flat = new LinkedHashMap<>();
                    flattenToValues(javaMap, "", flat);

                    List<String> keys = new ArrayList<>(flat.keySet());
                    writeHeader(sheet, keys);
                    writeRow(sheet, flat, keys);

                } else {
                    // ── CAS 2 : Liste principale trouvée → une ligne par élément ────────────

                    List<Object> rootList = (List<Object>) javaMap.get(splitKey);

                    // Construire l'union de toutes les colonnes sur tous les éléments.
                    LinkedHashSet<String> allKeysSet = new LinkedHashSet<>();
                    for (Object element : rootList) { // rootList : Liste de map  [ {"id" : "E001", "name" : "Theresa.."}, { "id" : "E0002", "name" : "David"},...]
                        Map<String, Object> rowFlat = buildRowFlat(javaMap, splitKey, element);
                        allKeysSet.addAll(rowFlat.keySet());
                    }
                    List<String> allKeys = new ArrayList<>(allKeysSet); // List of all keys : ["employees.0.id", "employees.0.name"...]

                    writeHeader(sheet, allKeys);

                    for (Object element : rootList) {
                        Map<String, Object> rowFlat = buildRowFlat(javaMap, splitKey, element);
                        writeRow(sheet, rowFlat, allKeys);
                    }
                }

                wb.write(fos);
            }

            System.out.println("Export XLSX terminé : " + finalPath);
            return finalPath;

        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de l'écriture du XLSX : " + newFilePath, e);
        }
    }

    // =========================================================================
    // DÉTECTION DE LA LISTE PRINCIPALE
    // =========================================================================

    /**
     * Trouve la première clé de la map racine dont la valeur est une liste d'objets (List<Map>).
     *
     * Entrée  : rootMap – la map Java racine
     * Sortie  : la clé de la liste principale, ou null si aucune liste trouvée
     */
    private String findRootListKey(Map<String, Object> rootMap) {
        for (Map.Entry<String, Object> entry : rootMap.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map) {
                return entry.getKey();
            }
        }
        return null;
    }

    // =========================================================================
    // CONSTRUCTION DE LA LIGNE PLATE POUR UN ÉLÉMENT
    // =========================================================================

    /**
     * Construit la map plate (chemin → valeur Object) représentant une ligne XLSX
     * pour un seul élément de la liste principale.
     *
     * Entrée  : rootMap  – la map racine complète
     *           splitKey – la clé de la liste principale, ex: "employees"
     *           element  – un élément de la liste
     * Sortie  : map plate, ex: {"company": "Acme", "employees.0.id": "E00001", ...}
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> buildRowFlat(Map<String, Object> rootMap, String splitKey, Object element) {
        Map<String, Object> flat = new LinkedHashMap<>();

        // Aplatir les champs de la racine hors liste principale
        for (Map.Entry<String, Object> entry : rootMap.entrySet()) {
            if (!entry.getKey().equals(splitKey)) {
                flattenToValues(entry.getValue(), entry.getKey(), flat);
            }
        }

        // Aplatir l'élément sous le préfixe "splitKey.0"
        flattenToValues(element, splitKey + ".0", flat);

        return flat;
    }

    // =========================================================================
    // APLATISSEMENT RÉCURSIF (structure imbriquée → map plate chemin/valeur)
    // =========================================================================

    /**
     * Parcourt récursivement la structure et remplit la map plate avec les valeurs en conservant
     * leur type Java natif (String, Integer, Boolean, Double…).
     * Les listes sont dépliées avec leur index numérique dans le chemin.
     * Les listes vides ne produisent aucune entrée.
     *
     * Entrée  : current – l'objet courant (Map, List ou scalaire)
     *           prefix  – le chemin parcouru jusqu'ici
     *           result  – map de sortie à remplir (modifiée en place)
     */
    @SuppressWarnings("unchecked")
    private void flattenToValues(Object current, String prefix, Map<String, Object> result) {
        if (current instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = entry.getKey().toString();
                String newPrefix = prefix.isEmpty() ? key : prefix + "." + key;
                flattenToValues(entry.getValue(), newPrefix, result);
            }

        } else if (current instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                flattenToValues(list.get(i), prefix + "." + i, result);
            }

        } else {
            // Valeur scalaire : on conserve le type Java natif
            if (!prefix.isEmpty()) {
                result.put(prefix, current);
            }
        }
    }

    // =========================================================================
    // ÉCRITURE XLSX
    // =========================================================================

    /**
     * Écrit la ligne d'en-tête (Row 0) : noms des colonnes en cellules STRING.
     *
     * Entrée  : sheet – la feuille POI
     *           keys  – liste ordonnée des noms de colonnes
     */
    private void writeHeader(Sheet sheet, List<String> keys) {
        Row headerRow = sheet.createRow(0);
        for (int i = 0; i < keys.size(); i++) {
            headerRow.createCell(i, CellType.STRING).setCellValue(keys.get(i));
        }
    }

    /**
     * Écrit une ligne de données en récupérant chaque valeur par son nom de colonne.
     * Si une colonne est absente de la map, la cellule est laissée vide.
     *
     * Entrée  : sheet   – la feuille POI
     *           flat    – map chemin → valeur Object pour cette ligne
     *           columns – liste ordonnée des colonnes
     */
    private void writeRow(Sheet sheet, Map<String, Object> flat, List<String> columns) {
        int rowIndex = sheet.getLastRowNum() + 1;
        Row row = sheet.createRow(rowIndex);

        for (int i = 0; i < columns.size(); i++) {
            Object value = flat.get(columns.get(i));
            if (value == null) continue;

            Cell cell = row.createCell(i);
            setCellValue(cell, value);
        }
    }

    /**
     * Écrit une valeur dans une cellule avec le type POI approprié.
     * Le type de la cellule encode le type Java d'origine pour un round-trip fidèle.
     *
     * Entrée  : cell  – la cellule POI à remplir
     *           value – la valeur Java native (String, Integer, Long, Double, Boolean, …)
     */
    private void setCellValue(Cell cell, Object value) {
        if (value instanceof Boolean b) {
            cell.setCellValue(b);
        } else if (value instanceof Integer i) {
            cell.setCellValue(i);
        } else if (value instanceof Long l) {
            cell.setCellValue(l);
        } else if (value instanceof Number n) {
            cell.setCellValue(n.doubleValue());
        } else {
            // String ou tout autre scalaire → cellule STRING
            cell.setCellValue(value.toString());
        }
    }

    // =========================================================================
    // GESTION DU CHEMIN DE FICHIER
    // =========================================================================

    /**
     * Retourne le chemin donné s'il est libre, sinon ajoute un suffixe numérique croissant.
     *
     * Entrée  : originalPath – le chemin souhaité, ex: "Exported/data.xlsx"
     * Sortie  : un chemin disponible, ex: "Exported/data.xlsx" ou "Exported/data_1.xlsx"…
     */
    private Path getAvailableFilePath(Path originalPath) {
        if (!Files.exists(originalPath)) return originalPath;

        String fileName = originalPath.getFileName().toString();
        String nameWithoutExt = fileName.substring(0, fileName.lastIndexOf('.'));
        String extension = fileName.substring(fileName.lastIndexOf('.'));

        int counter = 1;
        Path newPath;
        do {
            newPath = originalPath.getParent().resolve(nameWithoutExt + "_" + counter + extension);
            counter++;
        } while (Files.exists(newPath));

        return newPath;
    }
}