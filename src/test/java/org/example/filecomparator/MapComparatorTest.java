package org.example.filecomparator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MapComparatorTest {

    private MapComparator comparator;

    @BeforeEach
    void setUp() {
        comparator = new MapComparator();
    }

    // =========================================================
    // Cas simples
    // =========================================================

    @Test
    void compareMaps_identiques() {
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("name", "Alice");
        map1.put("age", 25);

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("name", "Alice");
        map2.put("age", 25);

        assertTrue(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_vides() {
        assertTrue(comparator.compareMaps(new LinkedHashMap<>(), new LinkedHashMap<>()));
    }

    @Test
    void compareMaps_deuxNull() {
        assertTrue(comparator.compareMaps(null, null));
    }

    @Test
    void compareMaps_unNull() {
        assertFalse(comparator.compareMaps(null, new LinkedHashMap<>()));
        assertFalse(comparator.compareMaps(new LinkedHashMap<>(), null));
    }

    // =========================================================
    // Différences de clés / valeurs
    // =========================================================

    @Test
    void compareMaps_clesDifferentes() {
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("name", "Alice");

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("age", 25);

        assertFalse(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_valeursDifferentes() {
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("name", "Alice");

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("name", "Bob");

        assertFalse(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_booleansOpposés() {
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("active", true);

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("active", false);

        assertFalse(comparator.compareMaps(map1, map2));
    }

    // =========================================================
    // Tolérance sur les types numériques
    // =========================================================

    @Test
    void compareMaps_intEtDoubleEquivalents() {
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("score", 5);       // int

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("score", 5.0);     // double

        // Les valeurs sont numériquement équivalentes → true
        assertTrue(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_nombresDifferents() {
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("score", 5);

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("score", 6);

        assertFalse(comparator.compareMaps(map1, map2));
    }

    // =========================================================
    // Imbrication
    // =========================================================

    @Test
    void compareMaps_imbriquesIdentiques() {
        Map<String, Object> inner1 = new LinkedHashMap<>();
        inner1.put("city", "Paris");
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("address", inner1);

        Map<String, Object> inner2 = new LinkedHashMap<>();
        inner2.put("city", "Paris");
        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("address", inner2);

        assertTrue(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_imbriquesValeursDifferentes() {
        Map<String, Object> inner1 = new LinkedHashMap<>();
        inner1.put("city", "Paris");
        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("address", inner1);

        Map<String, Object> inner2 = new LinkedHashMap<>();
        inner2.put("city", "Lyon");
        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("address", inner2);

        assertFalse(comparator.compareMaps(map1, map2));
    }

    // =========================================================
    // Listes
    // =========================================================

    @Test
    void compareMaps_listesIdentiques() {
        List<Object> list1 = new ArrayList<>(Arrays.asList("a", "b", "c"));
        List<Object> list2 = new ArrayList<>(Arrays.asList("a", "b", "c"));

        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("items", list1);

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("items", list2);

        assertTrue(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_listesValeursDifferentes() {
        List<Object> list1 = new ArrayList<>(Arrays.asList("a", "b"));
        List<Object> list2 = new ArrayList<>(Arrays.asList("a", "x"));

        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("items", list1);

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("items", list2);

        assertFalse(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_listesTaillesDifferentes() {
        List<Object> list1 = new ArrayList<>(Arrays.asList("a", "b", "c"));
        List<Object> list2 = new ArrayList<>(Arrays.asList("a", "b"));

        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("items", list1);

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("items", list2);

        assertFalse(comparator.compareMaps(map1, map2));
    }

    @Test
    void compareMaps_listesDeMapIdentiques() {
        Map<String, Object> user1a = new LinkedHashMap<>();
        user1a.put("name", "Alice");
        Map<String, Object> user1b = new LinkedHashMap<>();
        user1b.put("name", "Alice");

        Map<String, Object> map1 = new LinkedHashMap<>();
        map1.put("users", new ArrayList<>(List.of(user1a)));

        Map<String, Object> map2 = new LinkedHashMap<>();
        map2.put("users", new ArrayList<>(List.of(user1b)));

        assertTrue(comparator.compareMaps(map1, map2));
    }
}