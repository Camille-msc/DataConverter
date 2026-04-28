package org.example;

import java.io.IOException;
import java.util.Map;

/** Contrat commun à tous les importeurs du projet. */
public interface Importer {

    /**
     * Lit le fichier source et reconstruit la Map<String, Object> imbriquée.
     *
     * Entrée  : (implicite) le chemin passé au constructeur de l'implémentation
     * Sortie  : Map imbriquée représentant les données du fichier
     */
    Map<String, Object> import_() throws IOException;
}