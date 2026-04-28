package org.example.filecomparator;

import java.util.Objects;

/**
 * Représente une différence trouvée entre deux fichiers.
 */
public class Difference {
    private final int position;
    private final OperationType operationType;
    private final char originalChar;
    private final char newChar;
    private final String context;

    /**
     * Constructeur pour une différence.
     *
     * @param position      Position de la différence dans le texte
     * @param operationType Type d'opération (SUBSTITUTION, INSERTION, SUPPRESSION)
     * @param originalChar  Caractère original (ou '\0' pour une insertion)
     * @param newChar       Nouveau caractère (ou '\0' pour une suppression)
     * @param context       Contexte autour de la différence
     */
    public Difference(int position, OperationType operationType, char originalChar, char newChar, String context) {
        this.position = position;
        this.operationType = operationType;
        this.originalChar = originalChar;
        this.newChar = newChar;
        this.context = context;
    }

    public int getPosition() {
        return position;
    }

    public OperationType getOperationType() {
        return operationType;
    }

    public char getOriginalChar() {
        return originalChar;
    }

    public char getNewChar() {
        return newChar;
    }

    public String getContext() {
        return context;
    }

    @Override
    public String toString() {
        String charInfo;
        switch (operationType) {
            case SUBSTITUTION:
                charInfo = String.format("'%s' → '%s'",
                    escapeChar(originalChar), escapeChar(newChar));
                break;
            case INSERTION:
                charInfo = String.format("'' → '%s'", escapeChar(newChar));
                break;
            case SUPPRESSION:
                charInfo = String.format("'%s' → ''", escapeChar(originalChar));
                break;
            case TYPE_DIFF:
                // Pour TYPE_DIFF, le contexte contient déjà toute l'information
                return String.format("Position %d: %s", position, context);
            default:
                charInfo = "";
        }

        return String.format("Position %d: %s %s | Contexte: \"%s\"",
            position, operationType, charInfo, context);
    }

    /**
     * Échappe les caractères spéciaux pour l'affichage.
     */
    private String escapeChar(char c) {
        switch (c) {
            case '\n': return "\\n";
            case '\r': return "\\r";
            case '\t': return "\\t";
            case '\0': return "\\0";
            case ' ': return "·";  // Point médian pour visualiser les espaces
            default: return String.valueOf(c);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Difference that = (Difference) o;
        return position == that.position &&
               originalChar == that.originalChar &&
               newChar == that.newChar &&
               operationType == that.operationType;
    }

    @Override
    public int hashCode() {
        return Objects.hash(position, operationType, originalChar, newChar);
    }
}
