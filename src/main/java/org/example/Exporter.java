package org.example;

import java.nio.file.Path;
import java.util.Map;

/** Contrat commun à tous les exporteurs du projet. */
public interface Exporter {

    /**
     * Sérialise javaMap dans un fichier au format cible.
     *
     * Entrée  : javaMap     – la Map imbriquée à exporter
     *           newFilePath – chemin de destination souhaité (ex: "Exported/data.json")
     * Sortie  : chemin du fichier effectivement écrit (peut différer si le nom était déjà pris)
     */
    Path export_(Map<String, Object> javaMap, Path newFilePath);
}