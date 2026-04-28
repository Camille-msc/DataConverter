package org.example.filecomparator;


/**
 * Exception levée quand un fichier ne peut pas être lu.
 */
public class FileReadException extends FileComparatorException {
    public FileReadException(String filePath, Throwable cause) {
        super("Impossible de lire le fichier: " + filePath, cause);
    }
}
