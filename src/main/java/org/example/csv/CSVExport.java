package org.example.csv;

import org.example.Exporter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Exporte une Map<String, Object> imbriquée vers un fichier CSV.
 *
 * PRINCIPE :
 *   - La première liste d'objets trouvée à la racine est la "liste principale".
 *   - Chaque élément de cette liste génère une ligne CSV.
 *   - Les listes imbriquées à l'intérieur de chaque élément sont aplaties en colonnes indexées.
 *
 * Exemple :
 *   Entrée  : {"employees": [{"id": "E1", "projects": [{"name": "P1"}, {"name": "P2"}]}, {"id": "E2"}]}
 *   En-tête : employees.0.id ; employees.0.projects.0.name ; employees.0.projects.1.name
 *   Ligne 1 : E1             ; P1                          ; P2
 *   Ligne 2 : E2             ;                             ;
 *
 * NOTE : Si aucune liste n'est trouvée à la racine, tout est exporté en une seule ligne.
 */
public class CSVExport implements Exporter {

    @Override
    public Path export_(Map<String, Object> javaMap, Path newFilePath) {
        try {
            Files.createDirectories(newFilePath.getParent());
            Path finalPath = getAvailableFilePath(newFilePath);

            try (BufferedWriter writer = Files.newBufferedWriter(finalPath)) {

                // Chercher la clé de la liste principale à la racine de la map.
                // ex : "employees" si javaMap = {"employees": [{...}, {...}]}
                String splitKey = findRootListKey(javaMap);

                if (splitKey == null) {
                    // ── CAS 1 : Pas de liste à la racine → une seule ligne ──────────────────
                    Map<String, String> flat = new LinkedHashMap<>(); // ex: {"company": "Acme", "year": "2024"}
                    flattenToValues(javaMap, "", flat);

                    List<String> keys = new ArrayList<>(flat.keySet());
                    writeHeader(writer, keys);
                    writer.newLine();
                    writeRow(writer, flat, keys);

                } else {
                    // ── CAS 2 : Liste principale trouvée → une ligne par élément ────────────
                    @SuppressWarnings("unchecked")
                    List<Object> rootList = (List<Object>) javaMap.get(splitKey);
                    // ex : rootList = [{"id": "E00001", ...}, {"id": "E00002", ...}, ...]

                    // Construire l'union de toutes les colonnes sur tous les éléments.
                    // Nécessaire car deux éléments peuvent avoir des structures différentes :
                    // ex : employee[0] a 2 projets, employee[1] en a 3 → 3 colonnes de projets au total.
                    LinkedHashSet<String> allKeysSet = new LinkedHashSet<>();
                    for (Object element : rootList) {
                        Map<String, String> rowFlat = buildRowFlat(javaMap, splitKey, element);
                        allKeysSet.addAll(rowFlat.keySet());
                    }
                    List<String> allKeys = new ArrayList<>(allKeysSet);
                    // ex : ["employees.0.id", "employees.0.name", "employees.0.projects.0.name", "employees.0.projects.1.name"]

                    writeHeader(writer, allKeys);

                    // Écrire une ligne par élément de la liste principale
                    for (Object element : rootList) {
                        Map<String, String> rowFlat = buildRowFlat(javaMap, splitKey, element);
                        writer.newLine();
                        writeRow(writer, rowFlat, allKeys);
                    }
                }
            }

            System.out.println("Export CSV terminé : " + finalPath);
            return finalPath;

        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de l'écriture du CSV : " + newFilePath, e);
        }
    }

    // =========================================================================
    // DÉTECTION DE LA LISTE PRINCIPALE
    // =========================================================================

    /**
     * Trouve la première clé de la map racine dont la valeur est une liste d'objets (List<Map>).
     * C'est elle qui détermine le nombre de lignes dans le CSV.
     *
     * Entrée  : rootMap – la map Java racine, ex: {"company": "Acme", "employees": [{...}, ...]}
     * Sortie  : la clé de la liste principale (ex: "employees"), ou null si aucune liste trouvée
     */
    private String findRootListKey(Map<String, Object> rootMap) {
        for (Map.Entry<String, Object> entry : rootMap.entrySet()) {
            Object value = entry.getValue();
            // On cherche une liste non vide dont le premier élément est un objet (Map)
            if (value instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map) {
                return entry.getKey(); // ex: "employees"
            }
        }
        return null; // Pas de liste d'objets à la racine → une seule ligne sera générée
    }

    // =========================================================================
    // CONSTRUCTION DE LA LIGNE PLATE POUR UN ÉLÉMENT
    // =========================================================================

    /**
     * Construit la map plate (chemin → valeur String) représentant une ligne CSV
     * pour un seul élément de la liste principale.
     *
     * L'index dans l'en-tête est toujours "0" pour la liste principale : chaque ligne
     * est un élément distinct, mais les colonnes gardent la même structure de référence.
     * Les champs scalaires de la racine (hors liste principale) sont inclus dans chaque ligne.
     *
     * Entrée  : rootMap  – la map racine complète,        ex: {"company": "Acme", "employees": [...]}
     *           splitKey – la clé de la liste principale, ex: "employees"
     *           element  – un élément de la liste,        ex: {"id": "E00001", "name": "Theresa"}
     * Sortie  : map plate, ex: {"company": "Acme", "employees.0.id": "E00001", "employees.0.name": "Theresa"}
     */
    @SuppressWarnings("unchecked")
    private Map<String, String> buildRowFlat(Map<String, Object> rootMap, String splitKey, Object element) {
        Map<String, String> flat = new LinkedHashMap<>();

        // 1. Aplatir les champs de la racine qui ne font pas partie de la liste principale
        //    ex : "company" → "Acme" sera dans chaque ligne
        for (Map.Entry<String, Object> entry : rootMap.entrySet()) {
            if (!entry.getKey().equals(splitKey)) {
                flattenToValues(entry.getValue(), entry.getKey(), flat);
            }
        }

        // 2. Aplatir l'élément sous le préfixe "splitKey.0"
        //    ex : préfixe = "employees.0" → clés produites : "employees.0.id", "employees.0.name", ...
        flattenToValues(element, splitKey + ".0", flat);

        return flat;
    }

    // =========================================================================
    // APLATISSEMENT RÉCURSIF (structure imbriquée → map plate chemin/valeur)
    // =========================================================================

    /**
     * Parcourt récursivement la structure et remplit la map plate avec les valeurs scalaires.
     * Les listes sont dépliées avec leur index numérique dans le chemin.
     * Les listes vides ne produisent aucune entrée (le round-trip est géré par la pré-init
     * dans CSVImport, comme pour XLSXImport).
     *
     * Entrée  : current – l'objet courant (Map, List ou scalaire)
     *           prefix  – le chemin parcouru jusqu'ici, ex: "employees.0.profile"
     *           result  – map de sortie à remplir (modifiée en place)
     * Sortie  : void
     *
     * Exemple :
     *   current = {"id": "E1", "projects": [{"name": "P1"}, {"name": "P2"}]}, prefix = "employees.0"
     *   → result contient : {"employees.0.id": "E1", "employees.0.projects.0.name": "P1", "employees.0.projects.1.name": "P2"}
     */
    @SuppressWarnings("unchecked")
    private void flattenToValues(Object current, String prefix, Map<String, String> result) {
        if (current instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = entry.getKey().toString(); // ex: "id", "name", "projects"
                String newPrefix = prefix.isEmpty() ? key : prefix + "." + key;
                flattenToValues(entry.getValue(), newPrefix, result);
            }

        } else if (current instanceof List<?> list) {
            for (int i = 0; i < list.size(); i++) {
                String newPrefix = prefix + "." + i; // ex: "employees.0.projects.0", ".1", ".2"...
                flattenToValues(list.get(i), newPrefix, result);
            }

        } else {
            // Valeur scalaire atteinte : on l'enregistre dans la map résultat
            if (!prefix.isEmpty()) {
                if (current instanceof String s) {
                    // Les String sont toujours quotées → l'import peut distinguer String vs nombre
                    result.put(prefix, "\"" + s.replace("\"", "\"\"") + "\"");
                } else {
                    result.put(prefix, current == null ? "" : current.toString());
                }
            }
        }
    }

    // =========================================================================
    // ÉCRITURE CSV
    // =========================================================================

    /**
     * Écrit une ligne CSV en récupérant chaque valeur par son nom de colonne dans la map plate.
     * Si une colonne est absente de la map (l'élément n'a pas ce champ), la cellule est vide.
     *
     * Entrée  : writer  – le flux d'écriture vers le fichier
     *           flat    – map chemin → valeur String pour cette ligne, ex: {"employees.0.id": "E00001"}
     *           columns – liste ordonnée des colonnes (même ordre que l'en-tête écrit)
     */
    private void writeRow(BufferedWriter writer, Map<String, String> flat,
                          List<String> columns) throws IOException {
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) writer.write(";");
            String value = flat.getOrDefault(columns.get(i), ""); // cellule vide si la colonne est absente
            writer.write(escapeCSVValue(value));
        }
    }

    /**
     * Écrit la ligne d'en-tête : noms des colonnes séparés par ";".
     *
     * Entrée  : writer – le flux d'écriture
     *           keys   – liste ordonnée des noms de colonnes, ex: ["employees.0.id", "employees.0.name"]
     */
    private void writeHeader(BufferedWriter writer, List<String> keys) throws IOException {
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) writer.write(";");
            writer.write(keys.get(i));
        }
    }

    /**
     * Encadre une valeur de guillemets si elle contient des caractères spéciaux CSV.
     * Les guillemets internes sont doublés selon la norme CSV (RFC 4180).
     *
     * Entrée  : value – la valeur brute, ex: "New York" ou "yes;no" ou "line1\nline2"
     * Sortie  : valeur sécurisée, ex: "New York" (inchangée) ou "\"yes;no\"" (encadrée)
     */
    private String escapeCSVValue(String value) {
        if (value == null || value.isEmpty()) return "";
        if (value.length() >= 2 && value.charAt(0) == '"' && value.charAt(value.length() - 1) == '"') {
            return value;
        }
        // Valeur brute (nombre, booléen) → quoter seulement si elle contient des caractères CSV spéciaux
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    // =========================================================================
    // GESTION DU CHEMIN DE FICHIER
    // =========================================================================

    /**
     * Retourne le chemin donné s'il est libre, sinon ajoute un suffixe numérique croissant.
     *
     * Entrée  : originalPath – le chemin souhaité, ex: "Exported/data.csv"
     * Sortie  : un chemin disponible, ex: "Exported/data.csv" ou "Exported/data_1.csv", "data_2.csv"...
     */
    private Path getAvailableFilePath(Path originalPath) {
        if (!Files.exists(originalPath)) return originalPath;

        String fileName = originalPath.getFileName().toString(); // ex: "data.csv"
        String nameWithoutExt = fileName.substring(0, fileName.lastIndexOf('.')); // ex: "data"
        String extension = fileName.substring(fileName.lastIndexOf('.')); // ex: ".csv"

        int counter = 1;
        Path newPath;
        do {
            newPath = originalPath.getParent().resolve(nameWithoutExt + "_" + counter + extension);
            counter++;
        } while (Files.exists(newPath));

        return newPath;
    }
}