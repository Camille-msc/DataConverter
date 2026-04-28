package org.example.filecomparator;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Comparateur de fichiers caractère par caractère.
 * Identifie et rapporte toutes les différences avec position et contexte.
 */
public class FileComparator {

    private static final int CONTEXT_SIZE = 5; // caractères de contexte affichés de chaque côté d'une différence

    /**
     * Compare deux fichiers et retourne la liste des différences.
     *
     * Entrée  : path1            – chemin du premier fichier
     *           path2            – chemin du second fichier
     *           ignoreWhitespace – si true, supprime les espaces/tabs/retours avant la comparaison
     * Sortie  : liste des différences trouvées (vide si les fichiers sont identiques)
     */
    public List<Difference> compareFiles(String path1, String path2, boolean ignoreWhitespace)
            throws FileComparatorException {

        validateInputs(path1, path2);

        String content1 = readFile(path1);
        String content2 = readFile(path2);

        if (ignoreWhitespace) {
            content1 = removeWhitespace(content1);
            content2 = removeWhitespace(content2);
        }

        return computeDifferences(content1, content2);
    }

    /**
     * Vérifie que les deux chemins sont non-nuls, non-vides, et pointent vers des fichiers lisibles.
     *
     * Entrée  : path1, path2 – chemins à valider
     * Sortie  : void ; lève FileNotFoundException ou FileReadException si invalide
     */
    private void validateInputs(String path1, String path2) throws FileComparatorException {
        if (path1 == null || path2 == null) {
            throw new IllegalArgumentException("Les chemins de fichiers ne peuvent pas être null");
        }

        if (path1.trim().isEmpty() || path2.trim().isEmpty()) {
            throw new IllegalArgumentException("Les chemins de fichiers ne peuvent pas être vides");
        }

        File file1 = new File(path1);
        File file2 = new File(path2);

        if (!file1.exists()) {
            throw new FileNotFoundException(path1);
        }

        if (!file2.exists()) {
            throw new FileNotFoundException(path2);
        }

        if (!file1.canRead()) {
            throw new FileReadException(path1,
                new IOException("Permissions de lecture insuffisantes"));
        }

        if (!file2.canRead()) {
            throw new FileReadException(path2,
                new IOException("Permissions de lecture insuffisantes"));
        }
    }

    /**
     * Lit le contenu complet d'un fichier en UTF-8.
     *
     * Entrée  : path – chemin du fichier
     * Sortie  : contenu sous forme de String ; lève FileReadException si la lecture échoue
     */
    private String readFile(String path) throws FileReadException {
        try {
            byte[] bytes = Files.readAllBytes(Paths.get(path));
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new FileReadException(path, e);
        }
    }

    /**
     * Supprime tous les espaces blancs d'une chaîne (espaces, tabs, sauts de ligne).
     *
     * Entrée  : content – chaîne brute
     * Sortie  : chaîne sans aucun espace blanc
     */
    private String removeWhitespace(String content) {
        return content.replaceAll("\\s+", "");
    }

    /**
     * Choisit l'algorithme de comparaison selon la taille des chaînes :
     * DP (précis) pour les petits fichiers, linéaire (rapide) pour les grands.
     *
     * Entrée  : text1, text2 – chaînes à comparer (éventuellement nettoyées)
     * Sortie  : liste des différences
     */
    private List<Difference> computeDifferences(String text1, String text2) {
        List<Difference> differences = new ArrayList<>();

        if (text1.equals(text2)) {
            return differences;
        }

        int n = text1.length();
        int m = text2.length();

        // Pour les fichiers de taille raisonnable, utiliser la DP classique
        if (n * m < 10_000_000) { // Environ 3000x3000 caractères
            return computeDifferencesDP(text1, text2);
        }

        // Pour les gros fichiers, utiliser une approche simple
        return computeDifferencesSimple(text1, text2);
    }

    /**
     * Calcule les différences via la Longest Common Subsequence (DP).
     * Précis mais O(n×m) en mémoire — limité aux petits fichiers.
     *
     * Entrée  : text1, text2 – chaînes à comparer
     * Sortie  : liste ordonnée des opérations d'édition (substitution, insertion, suppression)
     */
    private List<Difference> computeDifferencesDP(String text1, String text2) {
        List<Difference> differences = new ArrayList<>();
        int n = text1.length();
        int m = text2.length();

        int[][] dp = new int[n + 1][m + 1]; // matrice LCS (n+1) × (m+1)

        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                if (text1.charAt(i - 1) == text2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }

        List<EditOperation> operations = backtrackDP(text1, text2, dp, n, m);

        for (EditOperation op : operations) {
            String context = generateContext(op, text1, text2);
            differences.add(new Difference(op.position, op.type, op.originalChar, op.newChar, context));
        }

        return differences;
    }

    /**
     * Calcule les différences par parcours linéaire (O(n)) — utilisé pour les grands fichiers.
     * Moins précis que la DP : signale des substitutions là où la DP détecterait insertions/suppressions.
     * Détecte aussi les différences de type String↔Number dans les valeurs JSON.
     *
     * Entrée  : text1, text2 – chaînes à comparer
     * Sortie  : liste des différences
     */
    private List<Difference> computeDifferencesSimple(String text1, String text2) {
        List<Difference> differences = new ArrayList<>();
        int n = text1.length();
        int m = text2.length();
        int i = 0, j = 0, pos = 0;

        while (i < n || j < m) {
            if (i < n && j < m && text1.charAt(i) == text2.charAt(j)) {
                i++;
                j++;
                pos++;
            } else if (i < n && j < m) {
                // NOUVEAU : Essayer de détecter une différence de type
                TypeDifferenceInfo typeDiff = detectTypeDifference(text1, text2, i, j);

                if (typeDiff != null) {
                    // Différence de type détectée
                    String typeContext = String.format("TYPE_DIFF %s(\"%s\") → %s(%s)",
                        typeDiff.type1, typeDiff.value1, typeDiff.type2, typeDiff.value2);

                    differences.add(new Difference(pos, OperationType.TYPE_DIFF, '\0', '\0', typeContext));

                    // RESYNCHRONISER : avancer les deux pointeurs
                    i = typeDiff.newPos1;
                    j = typeDiff.newPos2;
                    pos = typeDiff.newPos1;  // Position de référence

                    continue; // Continuer la comparaison
                }

                // Sinon, substitution normale
                EditOperation op = new EditOperation(OperationType.SUBSTITUTION, pos,
                    text1.charAt(i), text2.charAt(j));
                String context = generateContext(op, text1, text2);
                differences.add(new Difference(pos, op.type, op.originalChar, op.newChar, context));
                i++;
                j++;
                pos++;
            } else if (j < m) {
                // Insertion
                EditOperation op = new EditOperation(OperationType.INSERTION, pos, '\0', text2.charAt(j));
                String context = generateContext(op, text1, text2);
                differences.add(new Difference(pos, op.type, op.originalChar, op.newChar, context));
                j++;
            } else {
                // Suppression
                EditOperation op = new EditOperation(OperationType.SUPPRESSION, pos, text1.charAt(i), '\0');
                String context = generateContext(op, text1, text2);
                differences.add(new Difference(pos, op.type, op.originalChar, op.newChar, context));
                i++;
                pos++;
            }
        }

        return differences;
    }

    /**
     * Reconstruit les opérations d'édition à partir de la matrice LCS (backtracking).
     *
     * Entrée  : text1, text2 – chaînes source
     *           dp           – matrice LCS remplie par computeDifferencesDP
     *           i, j         – dimensions (longueurs de text1, text2)
     * Sortie  : liste ordonnée d'opérations SUBSTITUTION, INSERTION ou SUPPRESSION
     */
    private List<EditOperation> backtrackDP(String text1, String text2, int[][] dp, int i, int j) {
        List<EditOperation> operations = new ArrayList<>();
        int pos1 = 0;
        int idx1 = 0;
        int idx2 = 0;

        while (idx1 < i || idx2 < j) {
            if (idx1 < i && idx2 < j && text1.charAt(idx1) == text2.charAt(idx2)) {
                idx1++;
                idx2++;
                pos1++;
            } else if (idx1 < i && idx2 < j && (idx1 + 1 >= i || idx2 + 1 >= j ||
                       dp[idx1 + 1][idx2] <= dp[idx1][idx2 + 1])) {
                // Substitution
                operations.add(new EditOperation(
                    OperationType.SUBSTITUTION,
                    pos1,
                    text1.charAt(idx1),
                    text2.charAt(idx2)
                ));
                idx1++;
                idx2++;
                pos1++;
            } else if (idx2 < j && (idx1 >= i || dp[idx1][idx2 + 1] >= dp[idx1 + 1][idx2])) {
                // Insertion
                operations.add(new EditOperation(
                    OperationType.INSERTION,
                    pos1,
                    '\0',
                    text2.charAt(idx2)
                ));
                idx2++;
            } else if (idx1 < i) {
                // Suppression
                operations.add(new EditOperation(
                    OperationType.SUPPRESSION,
                    pos1,
                    text1.charAt(idx1),
                    '\0'
                ));
                idx1++;
                pos1++;
            }
        }

        return operations;
    }

    /**
     * Génère une chaîne de contexte lisible autour d'une opération d'édition.
     * Encadre le caractère modifié de CONTEXT_SIZE caractères de part et d'autre, avec "..." si tronqué.
     * Exemples de sortie : "...abc[x→y]def...", "...abc[+z]def...", "...abc[-x]def..."
     *
     * Entrée  : edit  – opération d'édition (position, type, caractères original/nouveau)
     *           text1 – chaîne source
     *           text2 – chaîne cible
     * Sortie  : chaîne de contexte formatée, ex: "...abc[x→y]def..."
     */
    private String generateContext(EditOperation edit, String text1, String text2) {
        StringBuilder context = new StringBuilder();
        int pos = edit.position;

        // Déterminer le texte source pour le contexte
        String beforeText = text1;
        String afterText = edit.type == OperationType.SUPPRESSION ? text1 :
                          edit.type == OperationType.INSERTION ? text2 : text1;

        // Ajouter "..." au début si ce n'est pas le début du texte
        if (pos > 0) {
            context.append("...");
        }

        // Contexte avant
        int startBefore = Math.max(0, pos - CONTEXT_SIZE);
        if (pos > 0 && startBefore < beforeText.length()) {
            int endBefore = Math.min(pos, beforeText.length());
            context.append(escapeString(beforeText.substring(startBefore, endBefore)));
        }

        // Caractère modifié
        switch (edit.type) {
            case SUBSTITUTION:
                context.append("[")
                       .append(escapeChar(edit.originalChar))
                       .append("→")
                       .append(escapeChar(edit.newChar))
                       .append("]");
                break;
            case INSERTION:
                context.append("[+")
                       .append(escapeChar(edit.newChar))
                       .append("]");
                break;
            case SUPPRESSION:
                context.append("[-")
                       .append(escapeChar(edit.originalChar))
                       .append("]");
                break;
        }

        // Contexte après
        int afterPos = edit.type == OperationType.INSERTION ? pos : pos + 1;
        int endAfter = Math.min(afterText.length(), afterPos + CONTEXT_SIZE);

        if (afterPos < afterText.length()) {
            context.append(escapeString(afterText.substring(afterPos, endAfter)));
        }

        // Ajouter "..." à la fin si ce n'est pas la fin du texte
        if (endAfter < afterText.length()) {
            context.append("...");
        }

        return context.toString();
    }

    /**
     * Échappe chaque caractère spécial d'une chaîne pour l'affichage dans le contexte.
     *
     * Entrée  : str – chaîne brute, ex: "ab\nc"
     * Sortie  : chaîne lisible, ex: "ab\\nc"
     */
    private String escapeString(String str) {
        StringBuilder sb = new StringBuilder();
        for (char c : str.toCharArray()) {
            sb.append(escapeChar(c));
        }
        return sb.toString();
    }

    /**
     * Échappe un caractère spécial en sa représentation lisible.
     *
     * Entrée  : c – caractère brut, ex: '\n', '\t', ' '
     * Sortie  : représentation lisible, ex: "\\n", "\\t", "·"
     */
    private String escapeChar(char c) {
        switch (c) {
            case '\n': return "\\n";
            case '\r': return "\\r";
            case '\t': return "\\t";
            case '\0': return "\\0";
            case ' ': return "·";
            default: return String.valueOf(c);
        }
    }

    /**
     * Opération d'édition élémentaire issue du backtracking LCS.
     * Utilisée en interne avant d'être convertie en Difference pour le résultat final.
     */
    private static class EditOperation {
        final OperationType type;
        final int position;
        final char originalChar;
        final char newChar;

        EditOperation(OperationType type, int position, char originalChar, char newChar) {
            this.type = type;
            this.position = position;
            this.originalChar = originalChar;
            this.newChar = newChar;
        }
    }

    /**
     * Informations sur une différence de type JSON détectée (String↔Number).
     * Contient les valeurs extraites, leurs types, et les positions de resynchronisation.
     */
    private static class TypeDifferenceInfo {
        final int newPos1;     // position après la valeur dans text1 (resync), ex: 18
        final int newPos2;     // position après la valeur dans text2 (resync), ex: 16
        final String value1;   // valeur extraite de text1, ex: "42" (avec guillemets retirés)
        final String value2;   // valeur extraite de text2, ex: "42"
        final String type1;    // type détecté pour value1, ex: "String" ou "Number"
        final String type2;    // type détecté pour value2, ex: "Number" ou "String"

        TypeDifferenceInfo(int newPos1, int newPos2,
                           String value1, String value2, String type1, String type2) {
            this.newPos1 = newPos1;
            this.newPos2 = newPos2;
            this.value1 = value1;
            this.value2 = value2;
            this.type1 = type1;
            this.type2 = type2;
        }
    }

    /**
     * Détecte si la différence aux positions courantes est un changement de type String↔Number.
     * Vérifie si l'un des textes a un guillemet et l'autre un chiffre/signe à la même position.
     *
     * Entrée  : text1, text2 – chaînes comparées
     *           pos1, pos2   – positions courantes dans chaque chaîne
     * Sortie  : TypeDifferenceInfo si une différence de type est confirmée, null sinon
     */
    private TypeDifferenceInfo detectTypeDifference(String text1, String text2, int pos1, int pos2) {
        // Cas 1: text1 a un guillemet, text2 a un chiffre ou signe négatif (String -> Number)
        if (pos1 < text1.length() && pos2 < text2.length() &&
            text1.charAt(pos1) == '"' && (Character.isDigit(text2.charAt(pos2)) || text2.charAt(pos2) == '-')) {

            return extractTypeDifference(text1, text2, pos1, pos2, true);
        }

        // Cas 2: text1 a un chiffre ou signe négatif, text2 a un guillemet (Number -> String)
        if (pos1 < text1.length() && pos2 < text2.length() &&
            (Character.isDigit(text1.charAt(pos1)) || text1.charAt(pos1) == '-') && text2.charAt(pos2) == '"') {

            return extractTypeDifference(text1, text2, pos1, pos2, false);
        }

        return null;
    }

    /**
     * Extrait les valeurs String et Number de part et d'autre et construit un TypeDifferenceInfo.
     * Retourne null si les valeurs ne sont pas numériquement équivalentes (pas une diff de type).
     *
     * Entrée  : text1, text2      – chaînes comparées
     *           pos1, pos2        – positions de départ des valeurs divergentes
     *           stringToNumber    – true si text1 a la String et text2 le Number, false sinon
     * Sortie  : TypeDifferenceInfo avec positions de resync, ou null si non applicable
     */
    private TypeDifferenceInfo extractTypeDifference(String text1, String text2,
                                                      int pos1, int pos2,
                                                      boolean stringToNumber) {
        try {
            if (stringToNumber) {
                // text1: "value", text2: value
                // Extraire la valeur entre guillemets dans text1
                int endQuote1 = text1.indexOf('"', pos1 + 1);
                if (endQuote1 == -1) return null;
                String stringValue = text1.substring(pos1 + 1, endQuote1);

                // Extraire la valeur numérique dans text2
                int endNum2 = findValueEnd(text2, pos2);
                String numberValue = text2.substring(pos2, endNum2);

                // Vérifier que stringValue est un nombre et égal à numberValue
                if (isNumericEqual(stringValue, numberValue)) {
                    return new TypeDifferenceInfo(
                        endQuote1 + 1,  // après le guillemet fermant
                        endNum2,         // après le dernier chiffre
                        stringValue, numberValue,
                        "String", "Number"
                    );
                }
            } else {
                // text1: value, text2: "value"
                // Extraire la valeur numérique dans text1
                int endNum1 = findValueEnd(text1, pos1);
                String numberValue = text1.substring(pos1, endNum1);

                // Extraire la valeur entre guillemets dans text2
                int endQuote2 = text2.indexOf('"', pos2 + 1);
                if (endQuote2 == -1) return null;
                String stringValue = text2.substring(pos2 + 1, endQuote2);

                // Vérifier que stringValue est un nombre et égal à numberValue
                if (isNumericEqual(numberValue, stringValue)) {
                    return new TypeDifferenceInfo(
                        endNum1,         // après le dernier chiffre
                        endQuote2 + 1,   // après le guillemet fermant
                        numberValue, stringValue,
                        "Number", "String"
                    );
                }
            }
        } catch (Exception e) {
            // En cas d'erreur, retourner null pour continuer avec la comparaison normale
            return null;
        }

        return null;
    }

    /**
     * Trouve la position de fin d'une valeur JSON scalaire (nombre ou booléen).
     * S'arrête au premier délimiteur JSON : ',', '}', ']' ou espace.
     *
     * Entrée  : text  – chaîne source, ex: "42,\"name\""
     *           start – index de début de la valeur, ex: 0
     * Sortie  : index du premier caractère après la valeur, ex: 2
     */
    private int findValueEnd(String text, int start) {
        int i = start;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == ',' || c == '}' || c == ']' || Character.isWhitespace(c)) {
                break;
            }
            i++;
        }
        return i;
    }

    /**
     * Vérifie si deux chaînes représentent la même valeur numérique (tolérance 1e-10).
     *
     * Entrée  : s1, s2 – chaînes à comparer, ex: "42" et "42.0"
     * Sortie  : true si les deux sont parsables et égales à 1e-10 près
     */
    private boolean isNumericEqual(String s1, String s2) {
        try {
            double d1 = Double.parseDouble(s1);
            double d2 = Double.parseDouble(s2);
            return Math.abs(d1 - d2) < 1e-10;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
