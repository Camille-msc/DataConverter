package org.example.xml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class XMLImportTest {

    @Test
    void import_xmlSimple(@TempDir Path tempDir) throws IOException {
        Path xmlFile = tempDir.resolve("test.xml");
        Files.writeString(xmlFile,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<root>\n" +
                "  <name>Alice</name>\n" +
                "  <age>25</age>\n" +
                "</root>\n");

        Map<String, Object> result = new XMLImport(xmlFile).import_();

        assertEquals("Alice", result.get("name"));
        assertEquals(25,      result.get("age"));
        assertEquals(2,       result.size());
    }

    @Test
    void import_xmlBoolean(@TempDir Path tempDir) throws IOException {
        Path xmlFile = tempDir.resolve("test.xml");
        Files.writeString(xmlFile,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<root>\n" +
                "  <active>true</active>\n" +
                "  <disabled>false</disabled>\n" +
                "</root>\n");

        Map<String, Object> result = new XMLImport(xmlFile).import_();

        assertEquals(true,  result.get("active"));
        assertEquals(false, result.get("disabled"));
    }

    @Test
    void import_xmlDouble(@TempDir Path tempDir) throws IOException {
        // XMLImport.convertStringToType retourne Float pour les décimaux dans la plage float
        Path xmlFile = tempDir.resolve("test.xml");
        Files.writeString(xmlFile,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<root>\n" +
                "  <score>3.14</score>\n" +
                "</root>\n");

        Map<String, Object> result = new XMLImport(xmlFile).import_();

        Object score = result.get("score");
        assertInstanceOf(Float.class, score);
        // Vérification exacte de la valeur Float
        assertEquals(3.14f, (Float) score, 0.0f);
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_xmlAvecTableau(@TempDir Path tempDir) throws IOException {
        Path xmlFile = tempDir.resolve("test.xml");
        Files.writeString(xmlFile,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<root>\n" +
                "  <items>\n" +
                "    <_jsonArrayElement _jsonArrayIndex=\"0\">val1</_jsonArrayElement>\n" +
                "    <_jsonArrayElement _jsonArrayIndex=\"1\">val2</_jsonArrayElement>\n" +
                "  </items>\n" +
                "</root>\n");

        Map<String, Object> result = new XMLImport(xmlFile).import_();

        List<Object> list = (List<Object>) result.get("items");
        assertNotNull(list);
        assertEquals(2,      list.size());
        assertEquals("val1", list.get(0));
        assertEquals("val2", list.get(1));
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_xmlImbriquee(@TempDir Path tempDir) throws IOException {
        Path xmlFile = tempDir.resolve("test.xml");
        Files.writeString(xmlFile,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<root>\n" +
                "  <name>Alice</name>\n" +
                "  <address>\n" +
                "    <city>Paris</city>\n" +
                "    <zip>75001</zip>\n" +
                "  </address>\n" +
                "</root>\n");

        Map<String, Object> result = new XMLImport(xmlFile).import_();

        assertEquals("Alice", result.get("name"));
        Map<String, Object> address = (Map<String, Object>) result.get("address");
        assertNotNull(address);
        assertEquals("Paris",  address.get("city"));
        assertEquals("75001",  address.get("zip"));
        assertEquals(2,        address.size());
    }

    @Test
    void import_xmlTableauVide(@TempDir Path tempDir) throws IOException {
        Path xmlFile = tempDir.resolve("test.xml");
        Files.writeString(xmlFile,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<root>\n" +
                "  <tags _isJsonArray=\"true\"/>\n" +
                "</root>\n");

        Map<String, Object> result = new XMLImport(xmlFile).import_();

        Object tags = result.get("tags");
        assertInstanceOf(List.class, tags);
        assertEquals(0, ((List<?>) tags).size());
    }

    @Test
    void import_xmlFichierInexistant() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> new XMLImport(Path.of("fichier_inexistant.xml")).import_());
        assertNotNull(ex.getMessage());
    }
}