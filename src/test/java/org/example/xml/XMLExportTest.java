package org.example.xml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class XMLExportTest {

    @Test
    void export_mapSimple(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "Alice");
        data.put("age", 25);

        Path result = new XMLExport().export_(data, tempDir.resolve("output.xml"));

        assertTrue(Files.exists(result));
        String content = Files.readString(result);

        assertTrue(content.contains("<?xml version=\"1.0\" encoding=\"UTF-8\""));
        assertTrue(content.contains("<root>"));
        assertTrue(content.contains("</root>"));
        assertTrue(content.contains("<name>Alice</name>"));
        assertTrue(content.contains("<age>25</age>"));
    }

    @Test
    void export_mapAvecBoolean(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("active", true);
        data.put("name", "Bob");

        String content = Files.readString(
                new XMLExport().export_(data, tempDir.resolve("output.xml")));

        assertTrue(content.contains("<active>true</active>"));
        assertTrue(content.contains("<name>Bob</name>"));
    }

    @Test
    void export_mapImbriquee(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("city", "Paris");
        address.put("zip", "75001");
        data.put("name", "Alice");
        data.put("address", address);

        String content = Files.readString(
                new XMLExport().export_(data, tempDir.resolve("output.xml")));

        assertTrue(content.contains("<name>Alice</name>"));
        assertTrue(content.contains("<address>"));
        assertTrue(content.contains("</address>"));
        assertTrue(content.contains("<city>Paris</city>"));
        assertTrue(content.contains("<zip>75001</zip>"));
    }

    @Test
    void export_mapAvecListe(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", List.of("java", "python", "go"));

        String content = Files.readString(
                new XMLExport().export_(data, tempDir.resolve("output.xml")));

        // Chaque élément est wrappé avec _jsonArrayElement et son index
        assertTrue(content.contains("_jsonArrayIndex=\"0\""));
        assertTrue(content.contains("_jsonArrayIndex=\"1\""));
        assertTrue(content.contains("_jsonArrayIndex=\"2\""));
        // Les valeurs sont du contenu texte dans les balises
        assertTrue(content.contains(">java<"));
        assertTrue(content.contains(">python<"));
        assertTrue(content.contains(">go<"));
    }

    @Test
    void export_mapAvecListeVide(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", new ArrayList<>());
        data.put("name", "Test");

        String content = Files.readString(
                new XMLExport().export_(data, tempDir.resolve("output.xml")));

        // Une liste vide génère un attribut _isJsonArray="true" sur la balise
        assertTrue(content.contains("_isJsonArray=\"true\""));
        // La valeur "Test" est dans sa propre balise
        assertTrue(content.contains("<name>Test</name>"));
    }

    @Test
    void export_mapVide(@TempDir Path tempDir) throws IOException {
        Path result = new XMLExport().export_(new LinkedHashMap<>(), tempDir.resolve("output.xml"));

        assertTrue(Files.exists(result));
        String content = Files.readString(result);
        assertTrue(content.contains("<?xml version=\"1.0\" encoding=\"UTF-8\""));
        assertTrue(content.contains("<root"));
    }

    @Test
    void export_tableauRacineAvecItems(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        List<Object> items = new ArrayList<>();
        Map<String, Object> item1 = new LinkedHashMap<>();
        item1.put("id", 1);
        item1.put("name", "A");
        items.add(item1);
        data.put("items", items);

        String content = Files.readString(
                new XMLExport().export_(data, tempDir.resolve("output.xml")));

        // L'item est wrappé dans _jsonArrayElement avec index 0
        assertTrue(content.contains("_jsonArrayIndex=\"0\""));
        // Les champs de l'item sont des sous-éléments XML
        assertTrue(content.contains("<id>1</id>"));
        assertTrue(content.contains("<name>A</name>"));
    }
}