package org.example.xml;

import org.example.Importer;

import java.nio.file.Path;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Attr;

/**
 * Importe un fichier XML et reconstruit la Map<String, Object> imbriquée d'origine.
 * Supporte le round-trip JSON → XML → JSON en préservant la structure et les types.
 */
public class XMLImport implements Importer {

    private final Path xmlPath;

    public XMLImport(Path xmlPath) {
        this.xmlPath = xmlPath;
    }

    /**
     * Lit le fichier XML, le convertit en map structurée, puis l'aplatit
     * pour retrouver la structure JSON d'origine.
     *
     * Entrée  : (implicite) this.xmlPath – chemin vers le fichier XML
     * Sortie  : Map imbriquée, ex: {"employees": [{"id": "E001", ...}, ...]}
     */
    @Override
    public Map<String, Object> import_() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setIgnoringElementContentWhitespace(false);
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document document = builder.parse(xmlPath.toFile());
            document.getDocumentElement().normalize();

            Element root = document.getDocumentElement();
            Map<String, Object> xmlStructure = parseUniversalElement(root);
            return flattenXMLStructure(xmlStructure);

        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la lecture du fichier XML : " + xmlPath, e);
        }
    }

    /**
     * Convertit récursivement un élément DOM en map structurée contenant
     * tagName, namespace, attributes, textContent, cdata, comments, children.
     *
     * Entrée  : element – nœud DOM Element à convertir
     * Sortie  : map avec les clés : "tagName", "namespace" (optionnel), "attributes" (optionnel),
     *           "textContent" (optionnel), "cdata" (optionnel), "comments" (optionnel),
     *           "children" (optionnel), "simpleText" (optionnel)
     */
    private Map<String, Object> parseUniversalElement(Element element) {
        Map<String, Object> result = new LinkedHashMap<>();

        result.put("tagName", element.getTagName()); // ex: "employee", "root"

        if (element.getNamespaceURI() != null) {
            result.put("namespace", element.getNamespaceURI()); // ex: "http://www.w3.org/2001/XMLSchema"
        }

        NamedNodeMap attributes = element.getAttributes();
        if (attributes != null && attributes.getLength() > 0) {
            Map<String, String> attrs = new LinkedHashMap<>();
            for (int i = 0; i < attributes.getLength(); i++) {
                Attr attr = (Attr) attributes.item(i);
                attrs.put(attr.getName(), attr.getValue()); // ex: {"id": "E001"}
            }
            result.put("attributes", attrs);
        }

        StringBuilder directText = new StringBuilder();
        List<Object> children    = new ArrayList<>();

        NodeList childNodes = element.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node child = childNodes.item(i);
            switch (child.getNodeType()) {
                case Node.ELEMENT_NODE -> children.add(parseUniversalElement((Element) child));
                case Node.TEXT_NODE -> {
                    String textValue = child.getNodeValue();
                    if (textValue != null) directText.append(textValue);
                }
                case Node.CDATA_SECTION_NODE -> {
                    String cdataValue = child.getNodeValue();
                    if (cdataValue != null) {
                        if (result.get("cdata") == null) result.put("cdata", new ArrayList<String>());
                        @SuppressWarnings("unchecked")
                        List<String> cdataList = (List<String>) result.get("cdata");
                        cdataList.add(cdataValue);
                    }
                }
                case Node.COMMENT_NODE -> {
                    String commentValue = child.getNodeValue();
                    if (commentValue != null) {
                        if (result.get("comments") == null) result.put("comments", new ArrayList<String>());
                        @SuppressWarnings("unchecked")
                        List<String> commentsList = (List<String>) result.get("comments");
                        commentsList.add(commentValue);
                    }
                }
            }
        }

        String trimmedText = directText.toString().trim();
        if (!trimmedText.isEmpty()) result.put("textContent", trimmedText);
        if (!children.isEmpty())    result.put("children", children);

        // Marquer les éléments simples (texte seul, sans enfants ni attributs) pour simplifier la sortie
        boolean isSimple = children.isEmpty()
                && result.get("cdata")       == null
                && result.get("comments")    == null
                && (result.get("attributes") == null || ((Map<?, ?>) result.get("attributes")).isEmpty())
                && trimmedText.length() > 0;
        if (isSimple) result.put("simpleText", true);

        return result;
    }

    /**
     * Transforme la map structurée XML (avec tagName, children, etc.) en map Java plate
     * représentant la structure JSON d'origine.
     *
     * Entrée  : xmlStructure – map produite par parseUniversalElement pour l'élément racine
     * Sortie  : map imbriquée, ex: {"employees": [...]} ou {"items": [...]}
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> flattenXMLStructure(Map<String, Object> xmlStructure) {
        String tagName = (String) xmlStructure.get("tagName");

        if ("root".equals(tagName) && xmlStructure.containsKey("children")) {
            List<Object> children = (List<Object>) xmlStructure.get("children");

            // Vérifier si tous les enfants sont des _jsonArrayElement (= tableau JSON racine)
            boolean isRootArray = !children.isEmpty();
            for (Object child : children) {
                if (child instanceof Map) {
                    String childTag = (String) ((Map<?, ?>) child).get("tagName");
                    if (!"_jsonArrayElement".equals(childTag)) { isRootArray = false; break; }
                }
            }

            if (isRootArray) {
                // Tableau racine → encapsuler sous "items"
                List<Object> array = new ArrayList<>();
                for (Object child : children) {
                    if (child instanceof Map) array.add(flattenItemElement((Map<String, Object>) child));
                }
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("items", array);
                return result;
            } else {
                // Objet normal → chaque enfant devient une entrée clé/valeur
                Map<String, Object> result = new LinkedHashMap<>();
                for (Object child : children) {
                    if (child instanceof Map) {
                        Map<String, Object> childMap = (Map<String, Object>) child;
                        String childTagName = (String) childMap.get("tagName");
                        result.put(childTagName, flattenElement(childMap));
                    }
                }
                return result;
            }
        }

        // Élément racine non-"root" → envelopper dans une map avec son tagName comme clé
        Map<String, Object> result = new LinkedHashMap<>();
        result.put(tagName, flattenElement(xmlStructure));
        return result;
    }

    /**
     * Aplatit un élément XML individuel en valeur Java (Map, List, scalaire ou map vide).
     *
     * Entrée  : element – map structurée d'un élément XML (produite par parseUniversalElement)
     * Sortie  : valeur Java reconstituée : Map, List, String, Integer, Boolean, etc.
     */
    @SuppressWarnings("unchecked")
    private Object flattenElement(Map<String, Object> element) {
        // Élément texte simple → convertir en type Java approprié
        if (element.containsKey("simpleText") && element.containsKey("textContent")) {
            return convertStringToType((String) element.get("textContent"));
        }

        // Attribut _isJsonArray="true" → liste vide originelle
        if (element.containsKey("attributes")) {
            Map<String, String> attributes = (Map<String, String>) element.get("attributes");
            if ("true".equals(attributes.get("_isJsonArray"))) return new ArrayList<>();
        }

        if (element.containsKey("children")) {
            List<Object> children = (List<Object>) element.get("children");

            // Vérifier si c'est un tableau (tous les enfants sont des _jsonArrayElement avec attributs)
            boolean isArray = !children.isEmpty();
            for (Object child : children) {
                if (child instanceof Map) {
                    Map<String, Object> childMap = (Map<String, Object>) child;
                    if (!"_jsonArrayElement".equals(childMap.get("tagName")) || !childMap.containsKey("attributes")) {
                        isArray = false; break;
                    }
                }
            }

            if (isArray) {
                List<Object> array = new ArrayList<>();
                for (Object child : children) {
                    if (child instanceof Map) array.add(flattenItemElement((Map<String, Object>) child));
                }
                return array;
            } else {
                Map<String, Object> obj = new LinkedHashMap<>();
                for (Object child : children) {
                    if (child instanceof Map) {
                        Map<String, Object> childMap = (Map<String, Object>) child;
                        obj.put((String) childMap.get("tagName"), flattenElement(childMap));
                    }
                }
                return obj;
            }
        }

        if (element.containsKey("textContent")) {
            return convertStringToType((String) element.get("textContent"));
        }

        return new LinkedHashMap<>();
    }

    /**
     * Aplatit un élément enfant d'un tableau JSON (_jsonArrayElement).
     * Retourne la valeur scalaire si l'élément est simple, ou une map si l'élément a des enfants.
     *
     * Entrée  : itemElement – map structurée d'un _jsonArrayElement
     * Sortie  : valeur Java reconstituée (Map, String, Integer, etc.)
     */
    @SuppressWarnings("unchecked")
    private Object flattenItemElement(Map<String, Object> itemElement) {
        if (itemElement.containsKey("simpleText") && itemElement.containsKey("textContent")) {
            return convertStringToType((String) itemElement.get("textContent"));
        }
        if (itemElement.containsKey("textContent") && !itemElement.containsKey("children")) {
            return convertStringToType((String) itemElement.get("textContent"));
        }
        if (itemElement.containsKey("children")) {
            List<Object> children = (List<Object>) itemElement.get("children");
            if (children.size() == 1 && children.get(0) instanceof Map) {
                Map<String, Object> onlyChild = (Map<String, Object>) children.get(0);
                if (onlyChild.containsKey("simpleText") && onlyChild.containsKey("textContent")) {
                    return convertStringToType((String) onlyChild.get("textContent"));
                }
            }
            Map<String, Object> obj = new LinkedHashMap<>();
            for (Object child : children) {
                if (child instanceof Map) {
                    Map<String, Object> childMap = (Map<String, Object>) child;
                    obj.put((String) childMap.get("tagName"), flattenElement(childMap));
                }
            }
            return obj;
        }
        return new LinkedHashMap<>();
    }

    /**
     * Convertit une chaîne en son type Java approprié : Boolean, Integer, Long, Float, Double ou String.
     * Les chaînes avec des lettres non-booléennes restent des String.
     *
     * Entrée  : value – chaîne à convertir, ex: "42", "3.14", "true", "hello"
     * Sortie  : valeur typée, ex: Integer(42), Double(3.14), Boolean(true), "hello"
     */
    private Object convertStringToType(String value) {
        if (value == null || value.isEmpty()) return value;

        if ("true".equalsIgnoreCase(value))  return true;
        if ("false".equalsIgnoreCase(value)) return false;

        boolean hasLetter = false;
        for (char c : value.toCharArray()) {
            if (Character.isLetter(c)) { hasLetter = true; break; }
        }
        if (hasLetter) {
            return value.length() == 1 ? value.charAt(0) : value; // char ou String
        }

        try {
            if (value.contains(".") || value.contains("e") || value.contains("E")) {
                double d = Double.parseDouble(value);
                float  f = (float) d;
                // Utiliser Float si la précision n'est pas perdue, Double sinon
                if (Math.abs(d - f) <= 1e-6 * Math.abs(d) && Math.abs(d) <= Float.MAX_VALUE) return f;
                return d;
            } else {
                long l = Long.parseLong(value);
                if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return (int) l;
                return l;
            }
        } catch (NumberFormatException e) {
            return value;
        }
    }
}