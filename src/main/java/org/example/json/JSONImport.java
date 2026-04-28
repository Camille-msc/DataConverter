package org.example.json;

import com.google.gson.*;
import org.example.Importer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Importe un fichier JSON et reconstruit la Map<String, Object> imbriquée. */
public class JSONImport implements Importer {

    private final Path jsonPath;

    public JSONImport(Path jsonPath) {
        this.jsonPath = jsonPath;
    }

    /**
     * Lit le fichier JSON et retourne la structure en Map imbriquée.
     * Si le JSON racine est un tableau, il est encapsulé dans {"items": [...]}.
     *
     * Entrée  : (implicite) this.jsonPath – chemin vers le fichier JSON
     * Sortie  : Map imbriquée, ex: {"employees": [{"id": "E001", ...}, ...]}
     */
    @Override
    public Map<String, Object> import_() {
        try {
            String jsonContent = Files.readString(jsonPath);
            JsonElement root = new JsonParser().parse(jsonContent);
            Object converted = convertJsonElementToMap(root);

            if (converted instanceof List) {
                // Tableau JSON racine → encapsulé sous "items" pour respecter le contrat Map
                Map<String, Object> wrapper = new LinkedHashMap<>();
                wrapper.put("items", converted);
                return wrapper;
            }

            if (!(converted instanceof Map)) {
                throw new RuntimeException("Le JSON racine doit être un objet ou un tableau");
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) converted;
            return result;

        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la lecture du fichier JSON : " + jsonPath, e);
        }
    }

    /**
     * Convertit récursivement un JsonElement Gson en type Java natif (Map, List, ou scalaire).
     *
     * Entrée  : element – élément Gson à convertir
     * Sortie  : Map<String,Object>, List<Object>, String, Integer, Long, Float, Double, Boolean, ou null
     */
    private Object convertJsonElementToMap(JsonElement element) {
        if (element.isJsonObject())    return convertJsonObject(element.getAsJsonObject());
        if (element.isJsonArray())     return convertJsonArray(element.getAsJsonArray());
        if (element.isJsonPrimitive()) return convertJsonPrimitive(element.getAsJsonPrimitive());
        return null; // JsonNull
    }

    /**
     * Convertit un objet JSON en LinkedHashMap (préserve l'ordre des clés).
     *
     * Entrée  : jsonObject – objet JSON Gson, ex: {"id": "E001", "age": 30}
     * Sortie  : LinkedHashMap avec les mêmes paires clé/valeur
     */
    private Map<String, Object> convertJsonObject(JsonObject jsonObject) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : jsonObject.entrySet()) {
            map.put(entry.getKey(), convertJsonElementToMap(entry.getValue()));
        }
        return map;
    }

    /**
     * Convertit un tableau JSON en List<Object>.
     *
     * Entrée  : jsonArray – tableau JSON Gson, ex: [{"name": "P1"}, {"name": "P2"}]
     * Sortie  : ArrayList avec les éléments convertis
     */
    private List<Object> convertJsonArray(JsonArray jsonArray) {
        List<Object> list = new ArrayList<>();
        for (JsonElement element : jsonArray) {
            list.add(convertJsonElementToMap(element));
        }
        return list;
    }

    /**
     * Convertit une valeur primitive JSON en type Java natif.
     *
     * Entrée  : primitive – valeur primitive Gson (booléen, nombre ou chaîne)
     * Sortie  : Boolean, Integer, Long, Float, Double, ou String
     */
    private Object convertJsonPrimitive(JsonPrimitive primitive) {
        if (primitive.isBoolean()) return primitive.getAsBoolean();
        if (primitive.isNumber())  return convertNumber(primitive);
        if (primitive.isString())  return primitive.getAsString();
        return null;
    }

    /**
     * Choisit le type numérique Java le plus précis pour une valeur JSON.
     * Préfère Integer ou Long pour les entiers, Float ou Double pour les décimaux.
     *
     * Entrée  : primitive – valeur numérique Gson, ex: 42 ou 3.14
     * Sortie  : Integer, Long, Float, ou Double
     */
    private Object convertNumber(JsonPrimitive primitive) {
        String numStr = primitive.getAsString();

        if (numStr.contains(".") || numStr.contains("e") || numStr.contains("E")) {
            double value = primitive.getAsDouble();
            // Utiliser Float si la conversion ne perd pas de précision
            if (value == (float) value) return (float) value;
            return value;
        } else {
            long value = primitive.getAsLong();
            if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) return (int) value;
            return value;
        }
    }
}