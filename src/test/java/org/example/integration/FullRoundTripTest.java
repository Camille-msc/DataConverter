package org.example.integration;

import org.example.csv.CSVExport;
import org.example.csv.CSVImport;
import org.example.filecomparator.Difference;
import org.example.filecomparator.FileComparator;
import org.example.filecomparator.MapComparator;
import org.example.json.JSONExport;
import org.example.json.JSONImport;
import org.example.xlsx.XLSXExport;
import org.example.xlsx.XLSXImport;
import org.example.xml.XMLExport;
import org.example.xml.XMLImport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests d'intégration complets : round-trips entre tous les formats pour les 6 fichiers d'entrée.
 *
 * FICHIERS JSON (example1, 2, 3) — pour chacun :
 *   json_toJSON   : JSON → export JSON → import JSON        → MapComparator(original, restauré)
 *   json_toCSV    : JSON → CSV₁ → JSON₁ → CSV₂             → MapComparator + FileComparator(csv₁, csv₂)
 *   json_toXML    : JSON → XML  → JSON                      → MapComparator(original, restauré)
 *   json_toXLSX   : JSON → XLSX₁ → JSON₁ → XLSX₂           → MapComparator(original, fromXlsx)
 *                   + MapComparator(Maps(xlsx₁), Maps(xlsx₂))
 *                   + MapComparator(Maps(xlsx₁), Maps(xlsx₃)) avec xlsx₃=XLSX→XLSX direct
 *
 * FICHIERS XML (example4, 5, 6) — pour chacun :
 *   xml_toXML     : XML → XML                               → FileComparator(src, out, ignoreWs)
 *   xml_toJSON    : XML → JSON → XML                        → FileComparator(src, out, ignoreWs)
 *   xml_toCSV     : XML → CSV → (Map reconstruit)           → MapComparator(original, fromCsv)
 *   xml_toXLSX    : XML → XLSX → (Map reconstruit)          → MapComparator(original, fromXlsx)
 */
class FullRoundTripTest {

    private final MapComparator  mapComp  = new MapComparator();
    private final FileComparator fileComp = new FileComparator();

    // =========================================================
    // Utilitaires
    // =========================================================

    private Path resource(String name) throws URISyntaxException {
        return Paths.get(getClass().getClassLoader().getResource("Imported/" + name).toURI());
    }

    private void assertMapsEqual(Map<String, Object> m1, Map<String, Object> m2, String msg) {
        assertTrue(mapComp.compareMaps(m1, m2), msg);
    }

    private void assertFilesEqual(Path p1, Path p2, boolean ignoreWs) throws Exception {
        List<Difference> diffs = fileComp.compareFiles(p1.toString(), p2.toString(), ignoreWs);
        assertTrue(diffs.isEmpty(),
                diffs.size() + " différence(s) entre " + p1.getFileName() + " et " + p2.getFileName());
    }

    // =========================================================
    // Helpers JSON
    // =========================================================

    /**
     * JSON → JSON : export puis re-import, compare les Maps.
     */
    private void runJsonToJson(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> original = new JSONImport(src).import_();

        Path out = new JSONExport().export_(original, dir.resolve("out.json"));
        Map<String, Object> restored = new JSONImport(out).import_();

        assertMapsEqual(original, restored,
                "[" + file + "] JSON→JSON : données perdues");
    }

    /**
     * JSON → CSV₁ → JSON₁ → CSV₂.
     * Vérifie :
     *   1. données préservées (MapComparator)
     *   2. CSV stable : re-export produit le même fichier (FileComparator, exact)
     */
    private void runJsonToCsvToJson(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> original = new JSONImport(src).import_();

        Path csv1 = new CSVExport().export_(original, dir.resolve("csv1.csv"));
        Map<String, Object> fromCsv = new CSVImport(csv1).import_();
        Path csv2 = new CSVExport().export_(fromCsv, dir.resolve("csv2.csv"));

        assertMapsEqual(original, fromCsv,
                "[" + file + "] JSON→CSV→JSON : données perdues");
        assertFilesEqual(csv1, csv2, false);
    }

    /**
     * JSON → XML → JSON.
     * Vérifie les données préservées (MapComparator).
     */
    private void runJsonToXmlToJson(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> original = new JSONImport(src).import_();

        Path xml = new XMLExport().export_(original, dir.resolve("out.xml"));
        Map<String, Object> fromXml = new XMLImport(xml).import_();

        assertMapsEqual(original, fromXml,
                "[" + file + "] JSON→XML→JSON : données perdues");
    }

    /**
     * JSON → XLSX₁ → JSON₁ → XLSX₂, et XLSX₁ → XLSX₃ (copie directe).
     * Vérifie :
     *   1. json de sortie == json d'entrée      (MapComparator)
     *   2. xlsx_from_json == xlsx_from_json₁    (MapComparator sur Maps importées)
     *   3. xlsx de base  == xlsx copie directe  (MapComparator sur Maps importées)
     */
    private void runJsonToXlsxToJson(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> original = new JSONImport(src).import_();

        // JSON → XLSX₁
        Path xlsx1 = new XLSXExport().export_(original, dir.resolve("xlsx1.xlsx"));
        // XLSX₁ → JSON₁
        Map<String, Object> fromXlsx = new XLSXImport(xlsx1).import_();
        // JSON₁ → XLSX₂ (stabilité)
        Path xlsx2 = new XLSXExport().export_(fromXlsx, dir.resolve("xlsx2.xlsx"));
        // XLSX₁ → XLSX₃ (copie directe)
        Map<String, Object> copyMap = new XLSXImport(xlsx1).import_();
        Path xlsx3 = new XLSXExport().export_(copyMap, dir.resolve("xlsx3.xlsx"));

        assertMapsEqual(original, fromXlsx,
                "[" + file + "] JSON→XLSX→JSON : données perdues");
        assertMapsEqual(new XLSXImport(xlsx1).import_(), new XLSXImport(xlsx2).import_(),
                "[" + file + "] xlsx_from_json ≠ xlsx_from_json_from_xlsx");
        assertMapsEqual(new XLSXImport(xlsx1).import_(), new XLSXImport(xlsx3).import_(),
                "[" + file + "] xlsx_de_base ≠ xlsx_copie_directe");
    }

    // =========================================================
    // Helpers XML
    // =========================================================

    /**
     * XML → XML : export puis compare le fichier produit avec la source (FileComparator, ignoreWs).
     */
    private void runXmlToXml(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> map = new XMLImport(src).import_();
        Path out = new XMLExport().export_(map, dir.resolve("out.xml"));
        assertFilesEqual(src, out, true);
    }

    /**
     * XML → JSON → XML : compare le XML final avec la source (FileComparator, ignoreWs).
     */
    private void runXmlToJsonToXml(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> map = new XMLImport(src).import_();
        Path json = new JSONExport().export_(map, dir.resolve("json1.json"));
        Map<String, Object> fromJson = new JSONImport(json).import_();
        Path out = new XMLExport().export_(fromJson, dir.resolve("out.xml"));
        assertFilesEqual(src, out, true);
    }

    /**
     * XML → CSV → Map reconstruit : compare les Maps (MapComparator).
     * Note : la conversion CSV est avec pertes potentielles (types, métadonnées XML).
     */
    private void runXmlToCsvToXml(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> original = new XMLImport(src).import_();
        Path csv = new CSVExport().export_(original, dir.resolve("out.csv"));
        Map<String, Object> fromCsv = new CSVImport(csv).import_();
        assertMapsEqual(original, fromCsv,
                "[" + file + "] XML→CSV→XML : données perdues");
    }

    /**
     * XML → XLSX → Map reconstruit : compare les Maps (MapComparator).
     * Note : la conversion XLSX est avec pertes potentielles (types, métadonnées XML).
     */
    private void runXmlToXlsxToXml(String file, Path dir) throws Exception {
        Path src = resource(file);
        Map<String, Object> original = new XMLImport(src).import_();
        Path xlsx = new XLSXExport().export_(original, dir.resolve("out.xlsx"));
        Map<String, Object> fromXlsx = new XLSXImport(xlsx).import_();
        assertMapsEqual(original, fromXlsx,
                "[" + file + "] XML→XLSX→XML : données perdues");
    }

    // =========================================================
    // Tests — example1.json
    // =========================================================

    @Test void json1_toJSON (@TempDir Path d) throws Exception { runJsonToJson       ("example1.json", d); }
    @Test void json1_toCSV  (@TempDir Path d) throws Exception { runJsonToCsvToJson  ("example1.json", d); }
    @Test void json1_toXML  (@TempDir Path d) throws Exception { runJsonToXmlToJson  ("example1.json", d); }
    @Test void json1_toXLSX (@TempDir Path d) throws Exception { runJsonToXlsxToJson ("example1.json", d); }

    // =========================================================
    // Tests — example2.json
    // =========================================================

    @Test void json2_toJSON (@TempDir Path d) throws Exception { runJsonToJson       ("example2.json", d); }
    @Test void json2_toCSV  (@TempDir Path d) throws Exception { runJsonToCsvToJson  ("example2.json", d); }
    @Test void json2_toXML  (@TempDir Path d) throws Exception { runJsonToXmlToJson  ("example2.json", d); }
    @Test void json2_toXLSX (@TempDir Path d) throws Exception { runJsonToXlsxToJson ("example2.json", d); }

    // =========================================================
    // Tests — example3.json
    // =========================================================

    @Test void json3_toJSON (@TempDir Path d) throws Exception { runJsonToJson       ("example3.json", d); }
    @Test void json3_toCSV  (@TempDir Path d) throws Exception { runJsonToCsvToJson  ("example3.json", d); }
    @Test void json3_toXML  (@TempDir Path d) throws Exception { runJsonToXmlToJson  ("example3.json", d); }
    @Test void json3_toXLSX (@TempDir Path d) throws Exception { runJsonToXlsxToJson ("example3.json", d); }

    // =========================================================
    // Tests — example4.xml
    // =========================================================

    @Test void xml4_toXML  (@TempDir Path d) throws Exception { runXmlToXml        ("example4.xml", d); }
    @Test void xml4_toJSON (@TempDir Path d) throws Exception { runXmlToJsonToXml  ("example4.xml", d); }
    @Test void xml4_toCSV  (@TempDir Path d) throws Exception { runXmlToCsvToXml   ("example4.xml", d); }
    @Test void xml4_toXLSX (@TempDir Path d) throws Exception { runXmlToXlsxToXml  ("example4.xml", d); }

    // =========================================================
    // Tests — example5.xml
    // =========================================================

    @Test void xml5_toXML  (@TempDir Path d) throws Exception { runXmlToXml        ("example5.xml", d); }
    @Test void xml5_toJSON (@TempDir Path d) throws Exception { runXmlToJsonToXml  ("example5.xml", d); }
    @Test void xml5_toCSV  (@TempDir Path d) throws Exception { runXmlToCsvToXml   ("example5.xml", d); }
    @Test void xml5_toXLSX (@TempDir Path d) throws Exception { runXmlToXlsxToXml  ("example5.xml", d); }

    // =========================================================
    // Tests — example6.xml
    // =========================================================

    @Test void xml6_toXML  (@TempDir Path d) throws Exception { runXmlToXml        ("example6.xml", d); }
    @Test void xml6_toJSON (@TempDir Path d) throws Exception { runXmlToJsonToXml  ("example6.xml", d); }
    @Test void xml6_toCSV  (@TempDir Path d) throws Exception { runXmlToCsvToXml   ("example6.xml", d); }
    @Test void xml6_toXLSX (@TempDir Path d) throws Exception { runXmlToXlsxToXml  ("example6.xml", d); }
}