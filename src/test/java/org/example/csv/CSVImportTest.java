package org.example.csv;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour CSVImport.
 *
 * FORMAT ATTENDU EN ENTRÉE :
 *   - En-tête : chemins pointés avec indices numériques pour les listes, sans suffixe de type.
 *               ex: "employees.0.id;employees.0.name;employees.0.projects.0.name"
 *   - Chaque ligne = un élément de la liste principale.
 *   - Les valeurs sont inférées automatiquement (Integer, Double, Boolean ou String).
 *
 * PRINCIPE DE RECONSTRUCTION :
 *   - Chaque ligne reconstruit {"employees": [element_i]} via le chemin "employees.0.*"
 *   - La fusion de toutes les lignes accumule les éléments : {"employees": [e0, e1, ...]}
 */
class CSVImportTest {

    // =========================================================
    // cutLine() — découpage d'une ligne CSV
    // =========================================================

    @Test
    void cutLine_ligneSimple() {
        // "John;30;Paris" → 3 valeurs brutes (sans wrapping)
        List<String> result = CSVImport.cutLine("John;30;Paris");
        assertEquals(3,       result.size());
        assertEquals("John",  result.get(0));
        assertEquals("30",    result.get(1));
        assertEquals("Paris", result.get(2));
    }

    @Test
    void cutLine_avecValeurVide() {
        // La cellule du milieu est vide → chaîne vide
        List<String> result = CSVImport.cutLine("John;;Paris");
        assertEquals(3,       result.size());
        assertEquals("John",  result.get(0));
        assertEquals("",      result.get(1)); // cellule vide
        assertEquals("Paris", result.get(2));
    }

    @Test
    void cutLine_deuxValeurs() {
        List<String> result = CSVImport.cutLine("Alice;true");
        assertEquals(2,        result.size());
        assertEquals("Alice",  result.get(0));
        assertEquals("true",   result.get(1));
    }

    // =========================================================
    // import_() — cas plats (pas de listes dans l'en-tête)
    // =========================================================

    @Test
    void import_csvSimple(@TempDir Path tempDir) throws IOException {
        // En-tête sans suffixe de type, valeurs typées automatiquement
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "name;age;active\nAlice;25;true\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();

        assertEquals("Alice",   result.get("name"));
        assertEquals(25,        result.get("age"));    // inféré comme Integer
        assertEquals(true,      result.get("active")); // inféré comme Boolean
    }

    @Test
    void import_csvDouble(@TempDir Path tempDir) throws IOException {
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "label;score\nTest;3.14\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();

        assertEquals("Test", result.get("label"));
        assertEquals(3.14, ((Number) result.get("score")).doubleValue(), 0.001);
    }

    @Test
    void import_csvAvecMapImbriquee(@TempDir Path tempDir) throws IOException {
        // "address.city" → reconstruit {"address": {"city": "Paris"}}
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "name;address.city;address.zip\nAlice;Paris;75001\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();

        assertEquals("Alice", result.get("name"));

        @SuppressWarnings("unchecked")
        Map<String, Object> address = (Map<String, Object>) result.get("address");
        assertNotNull(address);
        assertEquals("Paris", address.get("city"));
        assertEquals(75001,   address.get("zip")); // inferType("75001") → Integer(75001)
    }

    // =========================================================
    // import_() — listes dans l'en-tête (indices numériques)
    // =========================================================

    @Test
    @SuppressWarnings("unchecked")
    void import_csvPlusieursLignesAvecListePrincipale(@TempDir Path tempDir) throws IOException {
        // Deux lignes avec "users.0.*" → reconstruction de users[0] et users[1] via fusion
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile,
                "users.0.name;users.0.age\n" +
                "Alice;25\n" +
                "Bob;30\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();

        List<Map<String, Object>> users = (List<Map<String, Object>>) result.get("users");
        assertNotNull(users);
        assertEquals(2, users.size());

        assertEquals("Alice", users.get(0).get("name"));
        assertEquals(25,      users.get(0).get("age"));
        assertEquals("Bob",   users.get(1).get("name"));
        assertEquals(30,      users.get(1).get("age"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_csvAvecListesImbriquees(@TempDir Path tempDir) throws IOException {
        // Un employé avec 2 projets aplatis en colonnes
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile,
                "employees.0.id;employees.0.projects.0.name;employees.0.projects.1.name\n" +
                "E01;Project Alpha;Project Beta\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();

        List<Map<String, Object>> employees = (List<Map<String, Object>>) result.get("employees");
        assertNotNull(employees);
        assertEquals(1, employees.size());

        Map<String, Object> emp = employees.get(0);
        assertEquals("E01", emp.get("id"));

        List<Map<String, Object>> projects = (List<Map<String, Object>>) emp.get("projects");
        assertNotNull(projects);
        assertEquals(2, projects.size());
        assertEquals("Project Alpha", projects.get(0).get("name"));
        assertEquals("Project Beta",  projects.get(1).get("name"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_csvAvecTableauSimple(@TempDir Path tempDir) throws IOException {
        // skills.0, skills.1, skills.2 → reconstruit une List<String>
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "name;skills.0;skills.1;skills.2\nDev;Java;Python;Go\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();

        assertEquals("Dev", result.get("name"));

        List<Object> skills = (List<Object>) result.get("skills");
        assertNotNull(skills);
        assertEquals(3,        skills.size());
        assertEquals("Java",   skills.get(0));
        assertEquals("Python", skills.get(1));
        assertEquals("Go",     skills.get(2));
    }

    @Test
    @SuppressWarnings("unchecked")
    void import_colonnesManquantes(@TempDir Path tempDir) throws IOException {
        // employee[1] n'a pas de projet[1] → la cellule est vide → projet[1] absent dans la map
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile,
                "employees.0.id;employees.0.projects.0.name;employees.0.projects.1.name\n" +
                "E01;Alpha;Beta\n" +
                "E02;Gamma;\n");   // pas de projet[1] pour E02

        Map<String, Object> result = new CSVImport(csvFile).import_();

        List<Map<String, Object>> employees = (List<Map<String, Object>>) result.get("employees");
        assertEquals(2, employees.size());

        // E01 a 2 projets
        List<Map<String, Object>> proj1 = (List<Map<String, Object>>) employees.get(0).get("projects");
        assertEquals("Alpha", proj1.get(0).get("name"));
        assertEquals("Beta",  proj1.get(1).get("name"));

        // E02 a 1 projet (la cellule vide est ignorée)
        List<Map<String, Object>> proj2 = (List<Map<String, Object>>) employees.get(1).get("projects");
        assertEquals(1, proj2.size());
        assertEquals("Gamma", proj2.get(0).get("name"));
    }

    // =========================================================
    // Inférence de types
    // =========================================================

    @Test
    void import_inferenceInteger(@TempDir Path tempDir) throws IOException {
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "val\n42\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();
        assertInstanceOf(Integer.class, result.get("val"));
        assertEquals(42, result.get("val"));
    }

    @Test
    void import_inferenceDouble(@TempDir Path tempDir) throws IOException {
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "val\n3.14\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();
        assertInstanceOf(Number.class, result.get("val"));
        assertEquals(3.14, ((Number) result.get("val")).doubleValue(), 0.001);
    }

    @Test
    void import_inferenceBoolean(@TempDir Path tempDir) throws IOException {
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "a;b\ntrue;false\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();
        assertEquals(true,  result.get("a"));
        assertEquals(false, result.get("b"));
    }

    @Test
    void import_inferenceString(@TempDir Path tempDir) throws IOException {
        // Une valeur non numérique et non booléenne reste une String
        Path csvFile = tempDir.resolve("test.csv");
        Files.writeString(csvFile, "val\nhello\n");

        Map<String, Object> result = new CSVImport(csvFile).import_();
        assertInstanceOf(String.class, result.get("val"));
        assertEquals("hello", result.get("val"));
    }
}