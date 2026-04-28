package org.example.json;

import org.example.Exporter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Exporte une Map<String, Object> imbriquée vers un fichier JSON. */
public class JSONExport implements Exporter {

    @Override
    public Path export_(Map<String, Object> javaMap, Path newFilePath) {
        try {
            Files.createDirectories(newFilePath.getParent());

            try (BufferedWriter writer = Files.newBufferedWriter(newFilePath)) {
                // Cas particulier : si la map encapsule un tableau racine sous la clé "items",
                // écrire le tableau JSON directement plutôt qu'un objet {items: [...]}
                if (javaMap.size() == 1 && javaMap.containsKey("items") && javaMap.get("items") instanceof List) {
                    writeJson(writer, javaMap.get("items"), 0);
                } else {
                    writeJson(writer, javaMap, 0);
                }
                writer.write("\n");
            }

            return newFilePath;

        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de l'écriture du JSON : " + newFilePath, e);
        }
    }

    /**
     * Écrit une valeur JSON quelconque (objet, tableau, chaîne, nombre, booléen, null).
     *
     * Entrée  : writer – flux d'écriture
     *           value  – valeur Java à sérialiser (Map, List, String, Number, Boolean, ou null)
     *           indent – niveau d'indentation courant (une unité = 2 espaces)
     */
    private void writeJson(BufferedWriter writer, Object value, int indent) throws IOException {
        if (value == null) {
            writer.write("null");
        } else if (value instanceof Map) {
            writeObject(writer, (Map<?, ?>) value, indent);
        } else if (value instanceof List) {
            writeArray(writer, (List<?>) value, indent);
        } else if (value instanceof String) {
            writeString(writer, (String) value);
        } else if (value instanceof Boolean) {
            writer.write(value.toString());
        } else if (value instanceof Integer) {
            writer.write(String.valueOf(value));
        } else if (value instanceof Long) {
            writer.write(String.valueOf(value));
        } else if (value instanceof Float) {
            Float f = (Float) value;
            String str = String.valueOf(f);
            if (!str.contains(".") && !str.contains("E")) str = str + ".0"; // garantir le point décimal
            writer.write(str);
        } else if (value instanceof Double) {
            Double d = (Double) value;
            String str = String.valueOf(d);
            if (!str.contains(".") && !str.contains("E")) str = str + ".0"; // garantir le point décimal
            writer.write(str);
        } else {
            writer.write("\"" + escapeString(value.toString()) + "\"");
        }
    }

    /**
     * Sérialise un objet JSON (accolades + paires clé:valeur).
     *
     * Entrée  : writer – flux d'écriture
     *           map    – map à sérialiser
     *           indent – niveau d'indentation courant
     */
    private void writeObject(BufferedWriter writer, Map<?, ?> map, int indent) throws IOException {
        if (map.isEmpty()) { writer.write("{}"); return; }

        writer.write("{\n");
        int count = 0;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (count > 0) writer.write(",\n");
            writeIndent(writer, indent + 1);
            writeString(writer, entry.getKey().toString());
            writer.write(": ");
            writeJson(writer, entry.getValue(), indent + 1);
            count++;
        }
        writer.write("\n");
        writeIndent(writer, indent);
        writer.write("}");
    }

    /**
     * Sérialise un tableau JSON (crochets + éléments).
     *
     * Entrée  : writer – flux d'écriture
     *           list   – liste à sérialiser
     *           indent – niveau d'indentation courant
     */
    private void writeArray(BufferedWriter writer, List<?> list, int indent) throws IOException {
        if (list.isEmpty()) { writer.write("[]"); return; }

        writer.write("[\n");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) writer.write(",\n");
            writeIndent(writer, indent + 1);
            writeJson(writer, list.get(i), indent + 1);
        }
        writer.write("\n");
        writeIndent(writer, indent);
        writer.write("]");
    }

    /**
     * Écrit une chaîne entourée de guillemets avec les caractères spéciaux échappés.
     *
     * Entrée  : writer – flux d'écriture
     *           str    – chaîne à écrire, ex: "Hello \"World\""
     */
    private void writeString(BufferedWriter writer, String str) throws IOException {
        writer.write("\"");
        writer.write(escapeString(str));
        writer.write("\"");
    }

    /**
     * Échappe les caractères spéciaux d'une chaîne pour la conformité JSON (RFC 8259).
     *
     * Entrée  : str – chaîne brute, ex: "line1\nline2"
     * Sortie  : chaîne échappée, ex: "line1\\nline2"
     */
    private String escapeString(String str) {
        if (str == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default   -> { if (c < ' ') sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        return sb.toString();
    }

    /**
     * Écrit l'indentation correspondant au niveau donné (2 espaces par niveau).
     *
     * Entrée  : writer – flux d'écriture
     *           indent – nombre de niveaux d'indentation
     */
    private void writeIndent(BufferedWriter writer, int indent) throws IOException {
        for (int i = 0; i < indent * 2; i++) writer.write(' ');
    }
}