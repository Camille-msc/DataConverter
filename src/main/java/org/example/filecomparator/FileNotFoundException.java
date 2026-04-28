package org.example.filecomparator;

/**
 * Exception levée quand un fichier n'existe pas.
 */
public class FileNotFoundException extends FileComparatorException {
    public FileNotFoundException(String filePath) {
        super("Le fichier n'existe pas: " + filePath);
    }
}
