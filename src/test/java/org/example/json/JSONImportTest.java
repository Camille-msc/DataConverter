package org.example.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class JSONImportTest {

    // =========================================================
    // Types primitifs
    // =========================================================

    @Test
    void import_objetSimple(@TempDir Path tempDir) throws IOException {
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"name\": \"Alice\", \"age\": 25, \"active\": true}");

        Map<String, Object> result = new JSONImport(f).import_();

        assertEquals("Alice", result.get("name"));
        assertEquals(25,      result.get("age"));
        assertEquals(true,    result.get("active"));
    }

    @Test
    void import_nombreDecimal_retourneDouble(@TempDir Path tempDir) throws IOException {
        // 3.14 n'est pas exactement représentable en float → Double
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"score\": 3.14}");

        Map<String, Object> result = new JSONImport(f).import_();

        Object score = result.get("score");
        assertInstanceOf(Double.class, score);
        assertEquals(3.14, (Double) score, 0.0);
    }

    @Test
    void import_double_typeReel(@TempDir Path tempDir) throws IOException {
        // Vérifie le type Java exact retourné selon la valeur
        // Condition : value == (float) value → Float si représentation exacte, sinon Double
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"a\": 3.14, \"b\": 0.0, \"c\": 1.23456789012345e300}");

        Map<String, Object> result = new JSONImport(f).import_();

        // 3.14 : (float)3.14 ≠ 3.14 → Double (précision préservée)
        assertInstanceOf(Double.class, result.get("a"));
        // 0.0 : (float)0.0 == 0.0 → Float (représentation exacte)
        assertInstanceOf(Float.class,  result.get("b"));
        // 1.23e300 : (float)1.23e300 = Infinity ≠ valeur → Double
        assertInstanceOf(Double.class, result.get("c"));
    }

    @Test
    void import_double_depassementFloat(@TempDir Path tempDir) throws IOException {
        // Valeurs dépassant Float.MAX_VALUE (≈ 3.4e38) → doivent revenir en Double exact
        Path f = tempDir.resolve("test.json");
        Files.writeString(f,
                "{" +
                "\"depasse_pos\": 1.5e40," +
                "\"depasse_neg\": -1.5e40," +
                "\"tres_grand\": 1.7976931348623157e308" +
                "}");

        Map<String, Object> result = new JSONImport(f).import_();

        assertInstanceOf(Double.class, result.get("depasse_pos"));
        assertEquals(1.5e40,  ((Number) result.get("depasse_pos")).doubleValue(), 0.0);

        assertInstanceOf(Double.class, result.get("depasse_neg"));
        assertEquals(-1.5e40, ((Number) result.get("depasse_neg")).doubleValue(), 0.0);

        assertInstanceOf(Double.class, result.get("tres_grand"));
        assertEquals(Double.MAX_VALUE, ((Number) result.get("tres_grand")).doubleValue(), 0.0);
    }

    @Test
    void import_double_hautePrecision(@TempDir Path tempDir) throws IOException {
        // Un double avec 15 chiffres significatifs doit revenir intact (pleine précision)
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"precise\": 1.23456789012345}");

        Map<String, Object> result = new JSONImport(f).import_();

        double expected = 1.23456789012345;
        double actual   = ((Number) result.get("precise")).doubleValue();

        // La valeur doit être identique à la précision double (tolérance 1e-12)
        assertEquals(expected, actual, 1e-12);
    }

    @Test
    void import_double_roundTrip(@TempDir Path tempDir) throws IOException {
        // Un Double exporté doit revenir avec la même valeur à la précision double
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("val", 3.14);

        Path json = new JSONExport().export_(original, tempDir.resolve("out.json"));
        Map<String, Object> restored = new JSONImport(json).import_();

        assertEquals(3.14, ((Number) restored.get("val")).doubleValue(), 1e-12);
    }

    @Test
    void import_nombreEntierLong(@TempDir Path tempDir) throws IOException {
        long big = (long) Integer.MAX_VALUE + 1;
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"big\": " + big + "}");

        Map<String, Object> result = new JSONImport(f).import_();

        assertInstanceOf(Long.class, result.get("big"));
        assertEquals(big, result.get("big"));
    }

    @Test
    void import_valeurNull(@TempDir Path tempDir) throws IOException {
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"name\": \"Test\", \"middle\": null}");

        Map<String, Object> result = new JSONImport(f).import_();

        assertEquals("Test", result.get("name"));
        assertNull(result.get("middle"));
    }

    // =========================================================
    // Objets imbriqués
    // =========================================================

    @Test
    @SuppressWarnings("unchecked")
    void import_objetImbrique(@TempDir Path tempDir) throws IOException {
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"name\": \"Alice\", \"address\": {\"city\": \"Paris\", \"zip\": \"75001\"}}");

        Map<String, Object> result = new JSONImport(f).import_();

        assertEquals("Alice", result.get("name"));
        Map<String, Object> address = (Map<String, Object>) result.get("address");
        assertNotNull(address);
        assertEquals("Paris",  address.get("city"));
        assertEquals("75001",  address.get("zip"));
    }

    // =========================================================
    // Tableaux
    // =========================================================

    @Test
    @SuppressWarnings("unchecked")
    void import_tableauDansObjet(@TempDir Path tempDir) throws IOException {
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"tags\": [\"java\", \"python\", \"go\"]}");

        Map<String, Object> result = new JSONImport(f).import_();

        List<Object> tags = (List<Object>) result.get("tags");
        assertNotNull(tags);
        assertEquals(3,        tags.size());
        assertEquals("java",   tags.get(0));
        assertEquals("python", tags.get(1));
        assertEquals("go",     tags.get(2));
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_tableauRacine_enveloppeItems(@TempDir Path tempDir) throws IOException {
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "[{\"id\": 1, \"name\": \"A\"}, {\"id\": 2, \"name\": \"B\"}]");

        Map<String, Object> result = new JSONImport(f).import_();

        // La clé "items" doit être la seule clé racine
        assertEquals(1, result.size());
        List<Object> items = (List<Object>) result.get("items");
        assertEquals(2, items.size());
        assertEquals(1,   ((Map<String, Object>) items.get(0)).get("id"));
        assertEquals("A", ((Map<String, Object>) items.get(0)).get("name"));
        assertEquals(2,   ((Map<String, Object>) items.get(1)).get("id"));
        assertEquals("B", ((Map<String, Object>) items.get(1)).get("name"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_tableauDObjets(@TempDir Path tempDir) throws IOException {
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"users\": [{\"name\": \"Alice\", \"age\": 25}, {\"name\": \"Bob\", \"age\": 30}]}");

        Map<String, Object> result = new JSONImport(f).import_();

        List<Map<String, Object>> users = (List<Map<String, Object>>) result.get("users");
        assertNotNull(users);
        assertEquals(2,       users.size());
        assertEquals("Alice", users.get(0).get("name"));
        assertEquals(25,      users.get(0).get("age"));
        assertEquals("Bob",   users.get(1).get("name"));
        assertEquals(30,      users.get(1).get("age"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_tableauVide(@TempDir Path tempDir) throws IOException {
        Path f = tempDir.resolve("test.json");
        Files.writeString(f, "{\"tags\": []}");

        Map<String, Object> result = new JSONImport(f).import_();

        List<Object> tags = (List<Object>) result.get("tags");
        assertNotNull(tags);
        assertEquals(0, tags.size());
    }

    // =========================================================
    // Cas d'erreur
    // =========================================================

    @Test
    void import_fichierInexistant() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> new JSONImport(Path.of("inexistant.json")).import_());
        assertTrue(ex.getMessage().contains("inexistant.json"));
    }
}