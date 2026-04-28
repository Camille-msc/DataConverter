package org.example.csv;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour CSVExport.
 *
 * COMPORTEMENT ATTENDU :
 *   - La première liste d'objets à la racine devient la "liste principale" : une ligne par élément.
 *   - Les listes imbriquées sont aplaties en colonnes indexées (ex: projects.0.name, projects.1.name).
 *   - Les listes de valeurs simples sont aussi aplaties (ex: skills.0, skills.1).
 *   - En-têtes sans aucun suffixe de type.
 *   - Si aucune liste à la racine : une seule ligne.
 */
class CSVExportTest {

    // =========================================================
    // Cas sans liste à la racine → une seule ligne
    // =========================================================

    @Test
    void export_mapSimple(@TempDir Path tempDir) throws IOException {
        // Map plate sans liste : name, age, active
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name",   "Alice");
        data.put("age",    25);
        data.put("active", true);

        String content = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")));

        // En-tête : noms bruts, sans suffixe de type
        assertTrue(content.contains("name"),   "colonne 'name' absente du header");
        assertTrue(content.contains("age"),    "colonne 'age' absente du header");
        assertTrue(content.contains("active"), "colonne 'active' absente du header");

        // Valeurs présentes dans les données
        assertTrue(content.contains("Alice"));
        assertTrue(content.contains("25"));
        assertTrue(content.contains("true"));

        // Exactement 1 ligne de données (hors en-tête)
        assertEquals(1, content.lines().skip(1).filter(l -> !l.isBlank()).count());
    }

    @Test
    void export_mapAvecDouble(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("label", "test");
        data.put("score", 9.99);

        String content = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")));

        // En-tête brut, sans ":DOUBLE"
        assertTrue(content.contains("score"));
        assertTrue(content.contains("9.99"));
        assertTrue(content.contains("test"));

        assertEquals(1, content.lines().skip(1).filter(l -> !l.isBlank()).count());
    }

    @Test
    void export_mapImbriquee(@TempDir Path tempDir) throws IOException {
        // Map avec sous-map : address est un objet, pas une liste → une seule ligne
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("city", "Paris");
        address.put("zip",  "75001");
        data.put("name",    "Alice");
        data.put("address", address);

        String content = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")));

        // En-tête : chemins pointés sans marqueur ":MAP"
        assertTrue(content.contains("address.city"), "colonne 'address.city' absente");
        assertTrue(content.contains("address.zip"),  "colonne 'address.zip' absente");
        assertTrue(content.contains("Paris"));
        assertTrue(content.contains("75001"));
        assertTrue(content.contains("Alice"));

        assertEquals(1, content.lines().skip(1).filter(l -> !l.isBlank()).count());
    }

    @Test
    void export_mapAvecTableauSimple(@TempDir Path tempDir) throws IOException {
        // Liste de valeurs simples (pas d'objets) → aplatie en colonnes indexées
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name",   "Dev");
        data.put("skills", List.of("Java", "Python", "Go"));

        String content = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")));

        // Les skills sont aplatis en skills.0, skills.1, skills.2
        assertTrue(content.contains("skills.0"), "colonne 'skills.0' absente");
        assertTrue(content.contains("skills.1"), "colonne 'skills.1' absente");
        assertTrue(content.contains("skills.2"), "colonne 'skills.2' absente");

        // Valeurs présentes
        assertTrue(content.contains("Java"));
        assertTrue(content.contains("Python"));
        assertTrue(content.contains("Go"));

        assertEquals(1, content.lines().skip(1).filter(l -> !l.isBlank()).count());
    }

    // =========================================================
    // Cas avec liste d'objets à la racine → une ligne par élément
    // =========================================================

    @Test
    void export_mapAvecListe(@TempDir Path tempDir) throws IOException {
        // "users" est une liste d'objets → 2 éléments = 2 lignes
        Map<String, Object> data = new LinkedHashMap<>();
        List<Map<String, Object>> users = new ArrayList<>();

        Map<String, Object> user1 = new LinkedHashMap<>();
        user1.put("name", "Alice");
        user1.put("age",  25);

        Map<String, Object> user2 = new LinkedHashMap<>();
        user2.put("name", "Bob");
        user2.put("age",  30);

        users.add(user1);
        users.add(user2);
        data.put("users", users);

        String content = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")));

        // En-tête : chemins indexés avec ".0." comme référence
        assertTrue(content.contains("users.0.name"), "colonne 'users.0.name' absente");
        assertTrue(content.contains("users.0.age"),  "colonne 'users.0.age' absente");

        // Les deux éléments dans les données
        assertTrue(content.contains("Alice"));
        assertTrue(content.contains("25"));
        assertTrue(content.contains("Bob"));
        assertTrue(content.contains("30"));

        // Exactement 2 lignes de données (une par utilisateur)
        assertEquals(2, content.lines().skip(1).filter(l -> !l.isBlank()).count());
    }

    @Test
    void export_listePrincipaleAvecListesImbriquees(@TempDir Path tempDir) throws IOException {
        // Chaque employee a des projets → projets aplatis en colonnes
        Map<String, Object> data = new LinkedHashMap<>();
        List<Map<String, Object>> employees = new ArrayList<>();

        Map<String, Object> emp = new LinkedHashMap<>();
        emp.put("id", "E01");

        List<Map<String, Object>> projects = new ArrayList<>();
        Map<String, Object> p1 = new LinkedHashMap<>(); p1.put("name", "Alpha");
        Map<String, Object> p2 = new LinkedHashMap<>(); p2.put("name", "Beta");
        projects.add(p1);
        projects.add(p2);
        emp.put("projects", projects);

        employees.add(emp);
        data.put("employees", employees);

        String content = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")));

        // Projets aplatis en colonnes indexées dans l'en-tête
        assertTrue(content.contains("employees.0.projects.0.name"), "colonne project[0] absente");
        assertTrue(content.contains("employees.0.projects.1.name"), "colonne project[1] absente");

        assertTrue(content.contains("Alpha"));
        assertTrue(content.contains("Beta"));

        // 1 employé = 1 ligne
        assertEquals(1, content.lines().skip(1).filter(l -> !l.isBlank()).count());
    }

    @Test
    void export_unionColonnesEntreElements(@TempDir Path tempDir) throws IOException {
        // employee[0] a 2 projets, employee[1] a 1 projet
        // → l'en-tête doit couvrir les 2 colonnes de projets, employee[1] a une cellule vide
        Map<String, Object> data = new LinkedHashMap<>();
        List<Map<String, Object>> employees = new ArrayList<>();

        Map<String, Object> emp1 = new LinkedHashMap<>();
        emp1.put("id", "E01");
        List<Map<String, Object>> projects1 = new ArrayList<>();
        projects1.add(Map.of("name", "P1"));
        projects1.add(Map.of("name", "P2"));
        emp1.put("projects", projects1);

        Map<String, Object> emp2 = new LinkedHashMap<>();
        emp2.put("id", "E02");
        List<Map<String, Object>> projects2 = new ArrayList<>();
        projects2.add(Map.of("name", "P3"));
        emp2.put("projects", projects2);

        employees.add(emp1);
        employees.add(emp2);
        data.put("employees", employees);

        String content = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")));

        // Les deux colonnes de projets sont dans l'en-tête
        assertTrue(content.contains("employees.0.projects.0.name"));
        assertTrue(content.contains("employees.0.projects.1.name"));

        // 2 lignes de données
        assertEquals(2, content.lines().skip(1).filter(l -> !l.isBlank()).count());
    }

    @Test
    void export_champsRacineRepetesParLigne(@TempDir Path tempDir) throws IOException {
        // Un champ scalaire à la racine + une liste → le scalaire apparaît dans chaque ligne
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("company", "Acme");

        List<Map<String, Object>> employees = new ArrayList<>();
        employees.add(Map.of("name", "Alice"));
        employees.add(Map.of("name", "Bob"));
        data.put("employees", employees);

        String[] lines = Files.readString(
                new CSVExport().export_(data, tempDir.resolve("output.csv")))
                .split("\n");

        // "company" dans l'en-tête
        assertTrue(lines[0].contains("company"));

        // "Acme" dans les deux lignes de données
        assertTrue(lines[1].contains("Acme"), "Acme absent de la ligne 1");
        assertTrue(lines[2].contains("Acme"), "Acme absent de la ligne 2");
    }

    // =========================================================
    // Cas limites
    // =========================================================

    @Test
    void export_fichierExistantEstIncremente(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("val", "test");

        CSVExport exporter = new CSVExport();
        Path basePath = tempDir.resolve("output.csv");

        Path result1 = exporter.export_(data, basePath);
        Path result2 = exporter.export_(data, basePath);

        assertTrue(Files.exists(result1));
        assertTrue(Files.exists(result2));
        assertNotEquals(result1.getFileName().toString(), result2.getFileName().toString());
        assertEquals("output_1.csv", result2.getFileName().toString());
    }

    @Test
    void export_mapVide(@TempDir Path tempDir) {
        // Ne doit pas lever d'exception
        assertDoesNotThrow(() ->
                new CSVExport().export_(new LinkedHashMap<>(), tempDir.resolve("empty.csv")));
    }
}