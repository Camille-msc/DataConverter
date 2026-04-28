package org.example;

import org.example.csv.CSVExport;
import org.example.csv.CSVImport;
import org.example.json.JSONExport;
import org.example.json.JSONImport;
import org.example.xlsx.XLSXExport;
import org.example.xlsx.XLSXImport;
import org.example.xml.XMLExport;
import org.example.xml.XMLImport;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.example.filecomparator.FileComparator;
import org.example.filecomparator.Difference;
import org.example.filecomparator.MapComparator;

/** Point d'entrée du programme. Utilisé pour les tests manuels de conversion. */
public class Main {

    /**
     * Lance une conversion manuelle. Modifier les chemins et la méthode appelée selon le besoin.
     */
    public static void main(String[] args) throws IOException {
        Path input  = Path.of("YOUR_PATH/YOUR_FILE.EXTENSION");
        Path output = Path.of("YOUR_PATH/YOUR_FILE.EXTENSION"); 
        CSVtoJSON(input, output);
    }

    /**
     * Convertit un fichier JSON en XLSX.
     *
     * Entrée  : importPath – chemin vers le fichier JSON source
     *           exportPath – chemin de destination pour le XLSX
     */
    private static void JSONtoXLSX(Path importPath, Path exportPath) throws IOException {
        Importer importer = new JSONImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new XLSXExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier XLSX en XLSX (import puis re-export).
     *
     * Entrée  : importPath – chemin vers le fichier XLSX source
     *           exportPath – chemin de destination
     */
    private static void XLSXtoXLSX(Path importPath, Path exportPath) throws IOException {
        Importer importer = new XLSXImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new XLSXExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier XLSX en JSON.
     *
     * Entrée  : importPath – chemin vers le fichier XLSX source
     *           exportPath – chemin de destination pour le JSON
     */
    private static void XLSXtoJSON(Path importPath, Path exportPath) throws IOException {
        Importer importer = new XLSXImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new JSONExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier CSV en CSV (import puis re-export).
     *
     * Entrée  : importPath – chemin vers le fichier CSV source
     *           exportPath – chemin de destination
     */
    public static void CSVtoCSV(Path importPath, Path exportPath) throws IOException {
        Importer importer = new CSVImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new CSVExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier JSON en JSON (import puis re-export).
     *
     * Entrée  : importPath – chemin vers le fichier JSON source
     *           exportPath – chemin de destination
     */
    public static void JSONtoJSON(Path importPath, Path exportPath) throws IOException {
        Importer importer = new JSONImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new JSONExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier JSON en XML.
     *
     * Entrée  : importPath – chemin vers le fichier JSON source
     *           exportPath – chemin de destination pour le XML
     */
    public static void JSONtoXML(Path importPath, Path exportPath) throws IOException {
        Importer importer = new JSONImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new XMLExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier JSON en CSV.
     *
     * Entrée  : importPath – chemin vers le fichier JSON source
     *           exportPath – chemin de destination pour le CSV
     */
    public static void JSONtoCSV(Path importPath, Path exportPath) throws IOException {
        Importer importer = new JSONImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new CSVExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier XML en XML (import puis re-export).
     *
     * Entrée  : importPath – chemin vers le fichier XML source
     *           exportPath – chemin de destination
     */
    public static void XMLtoXML(Path importPath, Path exportPath) throws IOException {
        Importer importer = new XMLImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new XMLExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier XML en JSON.
     *
     * Entrée  : importPath – chemin vers le fichier XML source
     *           exportPath – chemin de destination pour le JSON
     */
    public static void XMLtoJSON(Path importPath, Path exportPath) throws IOException {
        Importer importer = new XMLImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new JSONExport().export_(javaMap, exportPath);
    }

    /**
     * Convertit un fichier CSV en JSON.
     *
     * Entrée  : importPath – chemin vers le fichier CSV source
     *           exportPath – chemin de destination pour le JSON
     */
    public static void CSVtoJSON(Path importPath, Path exportPath) throws IOException {
        Importer importer = new CSVImport(importPath);
        Map<String, Object> javaMap = importer.import_();
        new JSONExport().export_(javaMap, exportPath);
    }

    /**
     * Compare deux fichiers texte caractère par caractère (espaces ignorés) et affiche les différences.
     * Utilise FileComparator pour un diff précis avec contexte.
     *
     * Entrée  : imported – chemin du fichier de référence
     *           exported – chemin du fichier à comparer
     */
    public static void printComp(String imported, String exported) {
        FileComparator comparator = new FileComparator();
        try {
            List<Difference> diffs = comparator.compareFiles(imported, exported, true);

            if (diffs.isEmpty()) {
                System.out.println("IDENTIQUES - Aucune différence");
            } else {
                System.out.println("DIFFÉRENCES DÉTECTÉES: " + diffs.size() + " différence(s)");
                int maxDisplay = Math.min(50, diffs.size()); // afficher 50 différences max
                for (int i = 0; i < maxDisplay; i++) {
                    System.out.println("  - " + diffs.get(i));
                }
                if (diffs.size() > 50) {
                    System.out.println("  ... et " + (diffs.size() - 50) + " différence(s) supplémentaire(s)");
                }
            }
        } catch (Exception e) {
            System.err.println("ERREUR lors de la comparaison: " + e.getMessage());
        }
    }

    /**
     * Importe deux fichiers JSON et compare leurs structures Map en profondeur.
     * Affiche les différences de clés, valeurs ou types.
     *
     * Entrée  : path1 – chemin vers le premier fichier JSON
     *           path2 – chemin vers le second fichier JSON
     */
    public static void printMapComp(Path path1, Path path2) {
        try {
            Map<String, Object> map1 = new JSONImport(path1).import_();
            Map<String, Object> map2 = new JSONImport(path2).import_();
            boolean identical = new MapComparator().compareMaps(map1, map2);
            if (identical) {
                System.out.println("STRUCTURES IDENTIQUES (avec types équivalents acceptés)");
            } else {
                System.out.println("STRUCTURES DIFFÉRENTES");
            }
        } catch (Exception e) {
            System.err.println("ERREUR lors de la comparaison des structures: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Effectue un round-trip JSON → CSV → JSON et compare le résultat avec l'original.
     * Écrit les fichiers intermédiaires dans Exported/.
     *
     * Entrée  : filename – nom du fichier JSON dans Imported/ (ex: "example1.json")
     */
    public static void testRoundTrip(String filename) throws IOException {
        Path jsonOriginal    = Path.of("C:/cma_StructurallX/DataConverter/src/main/resources/Imported/" + filename);
        Path csvTemp         = Path.of("C:/cma_StructurallX/DataConverter/src/main/resources/Exported/temp_" + filename.replace(".json", ".csv"));
        Path jsonReconstructed = Path.of("C:/cma_StructurallX/DataConverter/src/main/resources/Exported/reconstructed_" + filename);

        System.out.println("=== TEST ROUND-TRIP : " + filename + " ===");

        JSONtoCSV(jsonOriginal, csvTemp);
        CSVtoJSON(csvTemp, jsonReconstructed);
        printMapComp(jsonOriginal, jsonReconstructed);
    }

    /**
     * Teste le pipeline JSON → JSON et JSON → XML → JSON sur un fichier donné.
     * Affiche les résultats de comparaison à chaque étape.
     *
     * Entrée  : filename – nom du fichier JSON dans Imported/ (ex: "example1.json")
     */
    public static void testJSONFile(String filename) throws IOException {
        Path jsonImport    = Path.of("C:/cma_StructurallX/DataConverter/src/main/resources/Imported/" + filename);
        Path jsonExport    = Path.of("C:/cma_StructurallX/DataConverter/src/main/resources/Exported/export_" + filename);
        Path xmlTemp       = Path.of("C:/cma_StructurallX/DataConverter/src/main/resources/Exported/temp.xml");
        Path jsonRoundTrip = Path.of("C:/cma_StructurallX/DataConverter/src/main/resources/Exported/roundtrip_" + filename);

        System.out.println("Test 1: JSON -> JSON");
        JSONtoJSON(jsonImport, jsonExport);
        printComp(jsonImport.toString(), jsonExport.toString());

        System.out.println("Test 2: JSON -> XML -> JSON");
        JSONtoXML(jsonImport, xmlTemp);
        XMLtoJSON(xmlTemp, jsonRoundTrip);
        printComp(jsonImport.toString(), jsonRoundTrip.toString());
    }
}