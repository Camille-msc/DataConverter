package org.example.filecomparator;

/**
 * Enumération représentant les types d'opérations de différence entre deux fichiers.
 */
public enum OperationType {
    /**
     * Un caractère a été remplacé par un autre
     */
    SUBSTITUTION,

    /**
     * Un caractère a été ajouté
     */
    INSERTION,

    /**
     * Un caractère a été supprimé
     */
    SUPPRESSION,

    /**
     * Une différence de type détectée (String vs Number avec valeurs équivalentes)
     */
    TYPE_DIFF
}
