package org.example.integration;

import org.example.csv.CSVExport;
import org.example.csv.CSVImport;
import org.example.filecomparator.MapComparator;
import org.example.json.JSONExport;
import org.example.json.JSONImport;
import org.example.xml.XMLExport;
import org.example.xml.XMLImport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests d'intégration vérifiant que les conversions aller-retour
 * préservent les données correctement.
 */
class RoundTripTest {

    private MapComparator mapComparator;

    @BeforeEach
    void setUp() {
        mapComparator = new MapComparator();
    }

    // =========================================================
    // Round-trip CSV
    // =========================================================

    @Test
    void csv_roundTrip_mapSimple(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("name", "Alice");
        original.put("age", 25);
        original.put("active", true);

        // Export → CSV
        Path csvPath = new CSVExport().export_(original, tempDir.resolve("test.csv"));

        // Import ← CSV
        Map<String, Object> restored = new CSVImport(csvPath).import_();

        assertNotNull(restored);
        assertEquals(original.get("name"), restored.get("name"));
        assertEquals(original.get("age"), restored.get("age"));
        assertEquals(original.get("active"), restored.get("active"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void csv_roundTrip_avecListe(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        List<Map<String, Object>> users = new ArrayList<>();

        Map<String, Object> user1 = new LinkedHashMap<>();
        user1.put("name", "Alice");
        user1.put("score", 100);

        Map<String, Object> user2 = new LinkedHashMap<>();
        user2.put("name", "Bob");
        user2.put("score", 200);

        users.add(user1);
        users.add(user2);
        original.put("users", users);

        // Export → CSV
        Path csvPath = new CSVExport().export_(original, tempDir.resolve("users.csv"));

        // Import ← CSV
        Map<String, Object> restored = new CSVImport(csvPath).import_();

        assertNotNull(restored);
        List<Map<String, Object>> restoredUsers = (List<Map<String, Object>>) restored.get("users");
        assertNotNull(restoredUsers);
        assertEquals(2, restoredUsers.size());
        assertEquals("Alice", restoredUsers.get(0).get("name"));
        assertEquals("Bob", restoredUsers.get(1).get("name"));
        assertEquals(100, restoredUsers.get(0).get("score"));
        assertEquals(200, restoredUsers.get(1).get("score"));
    }

    @Test
    void csv_roundTrip_avecDouble(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("label", "mesure");
        original.put("value", 3.14);

        Path csvPath = new CSVExport().export_(original, tempDir.resolve("test.csv"));
        Map<String, Object> restored = new CSVImport(csvPath).import_();

        assertEquals(original.get("label"), restored.get("label"));
        assertEquals(3.14, ((Number) restored.get("value")).doubleValue(), 0.001);
    }

    // =========================================================
    // Round-trip XML
    // =========================================================

    @Test
    void xml_roundTrip_mapSimple(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("name", "Bob");
        original.put("age", 30);

        // Export → XML
        Path xmlPath = new XMLExport().export_(original, tempDir.resolve("test.xml"));

        // Import ← XML
        Map<String, Object> restored = new XMLImport(xmlPath).import_();

        assertNotNull(restored);
        assertTrue(mapComparator.compareMaps(original, restored));
    }

    @Test
    void xml_roundTrip_avecBoolean(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("active", true);
        original.put("name", "Test");

        Path xmlPath = new XMLExport().export_(original, tempDir.resolve("test.xml"));
        Map<String, Object> restored = new XMLImport(xmlPath).import_();

        assertEquals(original.get("active"), restored.get("active"));
        assertEquals(original.get("name"), restored.get("name"));
    }

    @Test
    void xml_roundTrip_mapImbriquee(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("city", "Paris");
        address.put("country", "France");
        original.put("name", "Alice");
        original.put("address", address);

        Path xmlPath = new XMLExport().export_(original, tempDir.resolve("test.xml"));
        Map<String, Object> restored = new XMLImport(xmlPath).import_();

        assertNotNull(restored);
        assertEquals("Alice", restored.get("name"));
        @SuppressWarnings("unchecked")
        Map<String, Object> restoredAddress = (Map<String, Object>) restored.get("address");
        assertNotNull(restoredAddress);
        assertEquals("Paris", restoredAddress.get("city"));
    }

    // =========================================================
    // Round-trip CSV → XML → CSV (conversion entre formats)
    // =========================================================

    @Test
    void csvVersXml_mapSimple(@TempDir Path tempDir) throws IOException {
        // Départ : Map simple
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("name", "Alice");
        original.put("age", 25);

        // CSV export → import → XML export
        Path csvPath = new CSVExport().export_(original, tempDir.resolve("step1.csv"));
        Map<String, Object> fromCsv = new CSVImport(csvPath).import_();
        Path xmlPath = new XMLExport().export_(fromCsv, tempDir.resolve("step2.xml"));
        Map<String, Object> fromXml = new XMLImport(xmlPath).import_();

        assertNotNull(fromXml);
        assertEquals("Alice", fromXml.get("name"));
        assertEquals(25, ((Number) fromXml.get("age")).intValue());
    }

    // =========================================================
    // Round-trip JSON
    // =========================================================

    @Test
    void json_roundTrip_mapSimple(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("name", "Alice");
        original.put("age", 25);
        original.put("active", true);

        Path jsonPath = new JSONExport().export_(original, tempDir.resolve("test.json"));
        Map<String, Object> restored = new JSONImport(jsonPath).import_();

        assertNotNull(restored);
        assertTrue(mapComparator.compareMaps(original, restored));
    }

    @Test
    @SuppressWarnings("unchecked")
    void json_roundTrip_avecListe(@TempDir Path tempDir) throws IOException {
        Map<String, Object> original = new LinkedHashMap<>();
        List<Map<String, Object>> users = new ArrayList<>();

        Map<String, Object> u1 = new LinkedHashMap<>();
        u1.put("name", "Alice");
        u1.put("age", 25);
        Map<String, Object> u2 = new LinkedHashMap<>();
        u2.put("name", "Bob");
        u2.put("age", 30);

        users.add(u1);
        users.add(u2);
        original.put("users", users);

        Path jsonPath = new JSONExport().export_(original, tempDir.resolve("test.json"));
        Map<String, Object> restored = new JSONImport(jsonPath).import_();

        List<Map<String, Object>> restoredUsers = (List<Map<String, Object>>) restored.get("users");
        assertNotNull(restoredUsers);
        assertEquals(2, restoredUsers.size());
        assertEquals("Alice", restoredUsers.get(0).get("name"));
        assertEquals(30, restoredUsers.get(1).get("age"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void json_roundTrip_tableauRacine(@TempDir Path tempDir) throws IOException {
        // {items: [...]} → export JSON → tableau [] → re-import → {items: [...]}
        Map<String, Object> original = new LinkedHashMap<>();
        List<Object> items = new ArrayList<>();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", 1);
        item.put("label", "test");
        items.add(item);
        original.put("items", items);

        Path jsonPath = new JSONExport().export_(original, tempDir.resolve("test.json"));

        // Le fichier doit commencer par '[' (tableau JSON)
        String content = java.nio.file.Files.readString(jsonPath);
        assertTrue(content.trim().startsWith("["));

        // Re-import → doit retrouver {items: [...]}
        Map<String, Object> restored = new JSONImport(jsonPath).import_();
        List<Map<String, Object>> restoredItems = (List<Map<String, Object>>) restored.get("items");
        assertNotNull(restoredItems);
        assertEquals(1, restoredItems.size());
        assertEquals(1, restoredItems.get(0).get("id"));
    }

    @Test
    void json_versCSV_roundTrip(@TempDir Path tempDir) throws IOException {
        // JSON → import → CSV export → CSV import → compare
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("name", "Charlie");
        original.put("score", 42);

        Path jsonPath = new JSONExport().export_(original, tempDir.resolve("data.json"));
        Map<String, Object> fromJson = new JSONImport(jsonPath).import_();
        Path csvPath = new CSVExport().export_(fromJson, tempDir.resolve("data.csv"));
        Map<String, Object> fromCsv = new CSVImport(csvPath).import_();

        assertEquals("Charlie", fromCsv.get("name"));
        assertEquals(42, fromCsv.get("score"));
    }
}