package org.example.filecomparator;

import java.util.List;
import java.util.Map;

/**
 * Comparateur de structures Map imbriquées.
 * Parcourt récursivement les maps, listes et valeurs scalaires.
 * Accepte les différences de type numérique à valeur équivalente (ex: Integer 42 vs Double 42.0).
 */
public class MapComparator {

    private int typeDifferenceCount = 0; // nombre de diff de type numérique acceptées dans la comparaison en cours

    /**
     * Point d'entrée public : compare deux maps en profondeur et affiche un résumé si des
     * différences de type numérique équivalentes ont été rencontrées.
     *
     * Entrée  : map1, map2 – maps à comparer
     * Sortie  : true si les maps sont structurellement et valentiellement identiques
     */
    public boolean compareMaps(Map<String, Object> map1, Map<String, Object> map2) {
        typeDifferenceCount = 0;
        boolean result = compareMapsRecursive(map1, map2, "");

        if (typeDifferenceCount > 0) {
            System.out.println("\nINFO: " + typeDifferenceCount + " différence(s) de type détectée(s) mais valeurs équivalentes");
        }

        return result;
    }

    /**
     * Compare deux maps récursivement, clé par clé.
     * Affiche les différences de clés ou de valeurs dans la console.
     *
     * Entrée  : map1, map2 – maps à comparer
     *           path       – chemin courant pour les messages, ex: "employees.0.address"
     * Sortie  : true si les maps ont les mêmes clés et valeurs
     */
    private boolean compareMapsRecursive(Map<String, Object> map1, Map<String, Object> map2, String path) {
        if (map1 == null && map2 == null) {
            return true;
        }

        if (map1 == null || map2 == null) {
            System.out.println("DIFF: Structure null différente au chemin: " + path);
            return false;
        }

        if (!map1.keySet().equals(map2.keySet())) {
            System.out.println("DIFF: Clés différentes au chemin: " + path);
            System.out.println("  Map1 keys: " + map1.keySet());
            System.out.println("  Map2 keys: " + map2.keySet());
            return false;
        }

        for (String key : map1.keySet()) {
            Object value1 = map1.get(key);
            Object value2 = map2.get(key);
            String currentPath = path.isEmpty() ? key : path + "." + key; // ex: "employees.0.name"

            if (!compareValues(value1, value2, currentPath)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Dispatch la comparaison selon le type des valeurs : Map, List, ou scalaire.
     *
     * Entrée  : value1, value2 – valeurs à comparer (peuvent être null, Map, List ou scalaire)
     *           path           – chemin courant pour les messages d'erreur
     * Sortie  : true si les deux valeurs sont équivalentes
     */
    @SuppressWarnings("unchecked")
    private boolean compareValues(Object value1, Object value2, String path) {
        if (value1 == null && value2 == null) return true;

        if (value1 == null || value2 == null) {
            System.out.println("DIFF: Valeur null différente au chemin: " + path);
            System.out.println("  Value1: " + value1);
            System.out.println("  Value2: " + value2);
            return false;
        }

        if (value1 instanceof Map && value2 instanceof Map) {
            return compareMapsRecursive((Map<String, Object>) value1, (Map<String, Object>) value2, path);
        }

        if (value1 instanceof List && value2 instanceof List) {
            return compareLists((List<Object>) value1, (List<Object>) value2, path);
        }

        return areValuesEqual(value1, value2, path);
    }

    /**
     * Compare deux listes élément par élément.
     *
     * Entrée  : list1, list2 – listes à comparer
     *           path         – chemin courant, ex: "employees.0.tags"
     * Sortie  : true si les listes ont la même taille et les mêmes éléments dans le même ordre
     */
    private boolean compareLists(List<Object> list1, List<Object> list2, String path) {
        if (list1.size() != list2.size()) {
            System.out.println("DIFF: Tailles de liste différentes au chemin: " + path);
            System.out.println("  Size1: " + list1.size());
            System.out.println("  Size2: " + list2.size());
            return false;
        }

        for (int i = 0; i < list1.size(); i++) {
            String currentPath = path + "[" + i + "]"; // ex: "employees.0.tags[2]"
            if (!compareValues(list1.get(i), list2.get(i), currentPath)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Compare deux valeurs scalaires en acceptant les équivalences numériques cross-type.
     * Cas couverts : Number vs Number (même valeur, types différents), String vs Number (si parsable),
     * tout autre type (equals strict).
     *
     * Entrée  : v1, v2 – valeurs scalaires non-null
     *           path   – chemin courant pour les messages d'erreur
     * Sortie  : true si les valeurs sont considérées équivalentes
     */
    private boolean areValuesEqual(Object v1, Object v2, String path) {
        if (isNumber(v1) && isNumber(v2)) {
            boolean numericallyEqual = compareNumbers(v1, v2);

            if (numericallyEqual && !v1.getClass().equals(v2.getClass())) {
                typeDifferenceCount++;
                System.out.println("INFO: Différence de type (valeurs équivalentes) au chemin: " + path);
                System.out.println("  " + v1.getClass().getSimpleName() + "(" + v1 + ") vs "
                    + v2.getClass().getSimpleName() + "(" + v2 + ")");
            }

            return numericallyEqual;
        }

        if ((v1 instanceof String && isNumber(v2)) || (isNumber(v1) && v2 instanceof String)) {
            String strValue = v1 instanceof String ? (String) v1 : (String) v2;
            Number numValue = isNumber(v1) ? (Number) v1 : (Number) v2;

            try {
                double strAsDouble = Double.parseDouble(strValue);
                double numAsDouble = numValue.doubleValue();

                if (Math.abs(strAsDouble - numAsDouble) < 1e-10) {
                    typeDifferenceCount++;
                    System.out.println("INFO: Différence de type (valeurs équivalentes) au chemin: " + path);
                    System.out.println("  " + v1.getClass().getSimpleName() + "(" + v1 + ") vs "
                        + v2.getClass().getSimpleName() + "(" + v2 + ")");
                    return true;
                } else {
                    System.out.println("DIFF: Valeurs numériques différentes au chemin: " + path);
                    System.out.println("  Value1: " + v1);
                    System.out.println("  Value2: " + v2);
                    return false;
                }
            } catch (NumberFormatException e) {
                System.out.println("DIFF: Types incompatibles au chemin: " + path);
                System.out.println("  Type1: " + v1.getClass().getSimpleName() + " = " + v1);
                System.out.println("  Type2: " + v2.getClass().getSimpleName() + " = " + v2);
                return false;
            }
        }

        boolean equal = v1.equals(v2);
        if (!equal) {
            System.out.println("DIFF: Valeurs différentes au chemin: " + path);
            System.out.println("  Value1: " + v1);
            System.out.println("  Value2: " + v2);
        }
        return equal;
    }

    /**
     * Indique si un objet est un type numérique Java standard.
     *
     * Entrée  : obj – objet à tester
     * Sortie  : true si Integer, Long, Float ou Double
     */
    private boolean isNumber(Object obj) {
        return obj instanceof Integer || obj instanceof Long ||
               obj instanceof Float || obj instanceof Double;
    }

    /**
     * Compare deux nombres en convertissant en double (tolérance 1e-10).
     *
     * Entrée  : v1, v2 – valeurs numériques (Integer, Long, Float ou Double)
     * Sortie  : true si |v1 - v2| < 1e-10
     */
    private boolean compareNumbers(Object v1, Object v2) {
        double d1 = ((Number) v1).doubleValue();
        double d2 = ((Number) v2).doubleValue();
        return Math.abs(d1 - d2) < 1e-10;
    }
}