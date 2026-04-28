package org.example.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class JSONExportTest {

    // =========================================================
    // Types primitifs
    // =========================================================

    @Test
    void export_objetSimple(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "Alice");
        data.put("age", 25);
        data.put("active", true);

        Path result = new JSONExport().export_(data, tempDir.resolve("out.json"));

        assertTrue(Files.exists(result));
        String content = Files.readString(result);
        assertTrue(content.contains("\"name\": \"Alice\""));
        assertTrue(content.contains("\"age\": 25"));
        assertTrue(content.contains("\"active\": true"));
    }

    @Test
    void export_valeurNull(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "Test");
        data.put("middle", null);

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("\"middle\": null"));
    }

    @Test
    void export_nombreFloat(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("score", 3.14f);

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("3.14"));
    }

    @Test
    void export_nombreDouble(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("value", 1.23456789012345);

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("1.23456789012345"));
    }

    @Test
    void export_nombreLong(@TempDir Path tempDir) throws IOException {
        long big = (long) Integer.MAX_VALUE + 1;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("big", big);

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains(String.valueOf(big)));
    }

    // =========================================================
    // Structures imbriquées
    // =========================================================

    @Test
    void export_objetImbrique(@TempDir Path tempDir) throws IOException {
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("city", "Paris");
        address.put("zip", "75001");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", "Alice");
        data.put("address", address);

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("\"address\""));
        assertTrue(content.contains("\"city\": \"Paris\""));
        assertTrue(content.contains("\"zip\": \"75001\""));
    }

    @Test
    void export_listeStrings(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", List.of("java", "python", "go"));

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("\"java\""));
        assertTrue(content.contains("\"python\""));
        assertTrue(content.contains("\"go\""));
    }

    @Test
    void export_listeVide(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", new ArrayList<>());

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("\"tags\": []"));
    }

    @Test
    void export_mapVide(@TempDir Path tempDir) throws IOException {
        String content = Files.readString(
                new JSONExport().export_(new LinkedHashMap<>(), tempDir.resolve("out.json")));

        assertTrue(content.contains("{}"));
    }

    // =========================================================
    // Cas spécial : {items: [...]} → tableau JSON à la racine
    // =========================================================

    @Test
    void export_itemsRacine_ecritTableau(@TempDir Path tempDir) throws IOException {
        // Une map avec uniquement la clé "items" doit produire un tableau JSON à la racine
        Map<String, Object> data = new LinkedHashMap<>();
        List<Object> items = new ArrayList<>();
        Map<String, Object> item1 = new LinkedHashMap<>();
        item1.put("id", 1);
        items.add(item1);
        data.put("items", items);

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        // Le contenu doit commencer par '[', pas par '{'
        assertTrue(content.trim().startsWith("["));
    }

    // =========================================================
    // Échappement des caractères spéciaux
    // =========================================================

    @Test
    void export_chaineAvecGuillemets(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("msg", "il dit \"bonjour\"");

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("\\\"bonjour\\\""));
    }

    @Test
    void export_chaineAvecBackslash(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("path", "C:\\Users\\test");

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("C:\\\\Users\\\\test"));
    }

    @Test
    void export_chaineAvecSautDeLigne(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("text", "ligne1\nligne2");

        String content = Files.readString(
                new JSONExport().export_(data, tempDir.resolve("out.json")));

        assertTrue(content.contains("\\n"));
    }
}