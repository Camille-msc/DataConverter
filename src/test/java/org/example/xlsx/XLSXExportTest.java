package org.example.xlsx;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour XLSXExport.
 *
 * COMPORTEMENT ATTENDU (identique à CSVExport) :
 *   - La première liste d'objets à la racine devient la "liste principale" : une ligne par élément.
 *   - Les listes imbriquées sont aplaties en colonnes indexées (ex: projects.0.name, projects.1.name).
 *   - En-têtes sans aucun suffixe de type.
 *   - Si aucune liste à la racine : une seule ligne.
 *   - Les cellules sont typées nativement (NUMERIC, BOOLEAN, STRING).
 */
class XLSXExportTest {

    // =========================================================
    // Utilitaire : lit toutes les cellules du premier sheet
    // =========================================================

    /**
     * Lit le premier sheet et retourne chaque ligne comme une liste de valeurs String.
     * Utilise DataFormatter pour convertir les cellules numériques/booléennes en String.
     */
    private static List<List<String>> readSheet(Path xlsxPath) throws IOException {
        try (InputStream is = Files.newInputStream(xlsxPath);
             Workbook wb = new XSSFWorkbook(is)) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter(Locale.US);
            List<List<String>> rows = new ArrayList<>();
            for (Row row : sheet) {
                List<String> cells = new ArrayList<>();
                for (int i = 0; i < row.getLastCellNum(); i++) {
                    Cell cell = row.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    cells.add(cell != null ? fmt.formatCellValue(cell) : "");
                }
                rows.add(cells);
            }
            return rows;
        }
    }

    // =========================================================
    // Cas sans liste à la racine → une seule ligne
    // =========================================================

    @Test
    void export_mapSimple(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name",   "Alice");
        data.put("age",    25);
        data.put("active", true);

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        // En-tête (ligne 0)
        assertTrue(rows.get(0).contains("name"),   "colonne 'name' absente du header");
        assertTrue(rows.get(0).contains("age"),    "colonne 'age' absente du header");
        assertTrue(rows.get(0).contains("active"), "colonne 'active' absente du header");

        // Valeurs (ligne 1)
        String row1 = String.join("|", rows.get(1)).toLowerCase();
        assertTrue(row1.contains("alice"));
        assertTrue(row1.contains("25"));
        assertTrue(row1.contains("true"));

        // Header + 1 ligne de données
        assertEquals(2, rows.size());
    }

    @Test
    void export_mapAvecDouble(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("label", "test");
        data.put("score", 9.99);

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        assertTrue(rows.get(0).contains("score"));
        String row1 = String.join("|", rows.get(1));
        assertTrue(row1.contains("9.99"));
        assertTrue(row1.contains("test"));

        assertEquals(2, rows.size());
    }

    @Test
    void export_mapImbriquee(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> address = new LinkedHashMap<>();
        address.put("city", "Paris");
        address.put("zip",  "75001");
        data.put("name",    "Alice");
        data.put("address", address);

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        // En-tête : chemins pointés sans marqueur ":MAP"
        assertTrue(rows.get(0).contains("address.city"), "colonne 'address.city' absente");
        assertTrue(rows.get(0).contains("address.zip"),  "colonne 'address.zip' absente");

        String row1 = String.join("|", rows.get(1));
        assertTrue(row1.contains("Paris"));
        assertTrue(row1.contains("75001"));
        assertTrue(row1.contains("Alice"));

        assertEquals(2, rows.size());
    }

    @Test
    void export_mapAvecTableauSimple(@TempDir Path tempDir) throws IOException {
        // Liste de valeurs simples → aplatie en colonnes indexées
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name",   "Dev");
        data.put("skills", List.of("Java", "Python", "Go"));

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        // skills aplatis en skills.0, skills.1, skills.2
        assertTrue(rows.get(0).contains("skills.0"), "colonne 'skills.0' absente");
        assertTrue(rows.get(0).contains("skills.1"), "colonne 'skills.1' absente");
        assertTrue(rows.get(0).contains("skills.2"), "colonne 'skills.2' absente");

        String row1 = String.join("|", rows.get(1));
        assertTrue(row1.contains("Java"));
        assertTrue(row1.contains("Python"));
        assertTrue(row1.contains("Go"));

        assertEquals(2, rows.size());
    }

    // =========================================================
    // Cas avec liste d'objets à la racine → une ligne par élément
    // =========================================================

    @Test
    void export_mapAvecListe(@TempDir Path tempDir) throws IOException {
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

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        // En-tête : chemins indexés avec ".0."
        assertTrue(rows.get(0).contains("users.0.name"), "colonne 'users.0.name' absente");
        assertTrue(rows.get(0).contains("users.0.age"),  "colonne 'users.0.age' absente");

        // 2 lignes de données (une par utilisateur)
        assertEquals(3, rows.size()); // header + 2 data rows

        String row1 = String.join("|", rows.get(1));
        String row2 = String.join("|", rows.get(2));
        assertTrue(row1.contains("Alice") && row1.contains("25"));
        assertTrue(row2.contains("Bob")   && row2.contains("30"));
    }

    @Test
    void export_listePrincipaleAvecListesImbriquees(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        List<Map<String, Object>> employees = new ArrayList<>();

        Map<String, Object> emp = new LinkedHashMap<>();
        emp.put("id", "E01");

        List<Map<String, Object>> projects = new ArrayList<>();
        projects.add(Map.of("name", "Alpha"));
        projects.add(Map.of("name", "Beta"));
        emp.put("projects", projects);

        employees.add(emp);
        data.put("employees", employees);

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        // Projets aplatis en colonnes indexées
        assertTrue(rows.get(0).contains("employees.0.projects.0.name"), "colonne project[0] absente");
        assertTrue(rows.get(0).contains("employees.0.projects.1.name"), "colonne project[1] absente");

        String row1 = String.join("|", rows.get(1));
        assertTrue(row1.contains("Alpha"));
        assertTrue(row1.contains("Beta"));

        // 1 employé = 1 ligne
        assertEquals(2, rows.size());
    }

    @Test
    void export_unionColonnesEntreElements(@TempDir Path tempDir) throws IOException {
        // employee[0] a 2 projets, employee[1] a 1 projet → header couvre les 2 colonnes
        Map<String, Object> data = new LinkedHashMap<>();
        List<Map<String, Object>> employees = new ArrayList<>();

        Map<String, Object> emp1 = new LinkedHashMap<>();
        emp1.put("id", "E01");
        emp1.put("projects", List.of(Map.of("name", "P1"), Map.of("name", "P2")));

        Map<String, Object> emp2 = new LinkedHashMap<>();
        emp2.put("id", "E02");
        emp2.put("projects", List.of(Map.of("name", "P3")));

        employees.add(emp1);
        employees.add(emp2);
        data.put("employees", employees);

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        assertTrue(rows.get(0).contains("employees.0.projects.0.name"));
        assertTrue(rows.get(0).contains("employees.0.projects.1.name"));

        // 2 lignes de données
        assertEquals(3, rows.size());
    }

    @Test
    void export_champsRacineRepetesParLigne(@TempDir Path tempDir) throws IOException {
        // Champ scalaire à la racine + liste → le scalaire apparaît dans chaque ligne
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("company", "Acme");

        List<Map<String, Object>> employees = new ArrayList<>();
        employees.add(Map.of("name", "Alice"));
        employees.add(Map.of("name", "Bob"));
        data.put("employees", employees);

        Path out = new XLSXExport().export_(data, tempDir.resolve("output.xlsx"));
        List<List<String>> rows = readSheet(out);

        // "company" dans l'en-tête
        assertTrue(rows.get(0).contains("company"));

        // "Acme" dans les deux lignes de données
        assertTrue(String.join("|", rows.get(1)).contains("Acme"), "Acme absent de la ligne 1");
        assertTrue(String.join("|", rows.get(2)).contains("Acme"), "Acme absent de la ligne 2");
    }

    // =========================================================
    // Cas limites
    // =========================================================

    @Test
    void export_fichierExistantEstIncremente(@TempDir Path tempDir) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("val", "test");

        XLSXExport exporter = new XLSXExport();
        Path basePath = tempDir.resolve("output.xlsx");

        Path result1 = exporter.export_(data, basePath);
        Path result2 = exporter.export_(data, basePath);

        assertTrue(Files.exists(result1));
        assertTrue(Files.exists(result2));
        assertNotEquals(result1.getFileName().toString(), result2.getFileName().toString());
        assertEquals("output_1.xlsx", result2.getFileName().toString());
    }

    @Test
    void export_mapVide(@TempDir Path tempDir) {
        assertDoesNotThrow(() ->
                new XLSXExport().export_(new LinkedHashMap<>(), tempDir.resolve("empty.xlsx")));
    }
}