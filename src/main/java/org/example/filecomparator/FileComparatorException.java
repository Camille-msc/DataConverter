package org.example.filecomparator;

/**
 * Exception de base pour les erreurs du FileComparator.
 */
public class FileComparatorException extends Exception {
    public FileComparatorException(String message) {
        super(message);
    }

    public FileComparatorException(String message, Throwable cause) {
        super(message, cause);
    }
}
