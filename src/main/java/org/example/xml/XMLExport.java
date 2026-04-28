package org.example.xml;

import org.example.Exporter;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Text;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Comment;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Exporte une Map<String, Object> imbriquée vers un fichier XML.
 *
 * La map est supposée avoir été produite par XMLImport : elle peut contenir
 * une clé "rootElement" (structure XML complète avec tagName/attributes/children)
 * ou être une map générique convertie en balises XML.
 */
public class XMLExport implements Exporter {

    @Override
    public Path export_(Map<String, Object> javaMap, Path newFilePath) {
        try {
            Files.createDirectories(newFilePath.getParent());

            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document document = builder.newDocument();

            Element rootElement = buildRootElement(document, javaMap);
            if (rootElement == null) throw new RuntimeException("Impossible de reconstruire l'élément racine");

            document.appendChild(rootElement);

            TransformerFactory transformerFactory = TransformerFactory.newInstance();
            Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");

            StringWriter stringWriter = new StringWriter();
            transformer.transform(new DOMSource(document), new StreamResult(stringWriter));

            // Préfixer avec la déclaration XML standard, puis écrire le fichier
            String finalXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" ?>\n" + stringWriter.toString();
            Files.write(newFilePath, finalXml.getBytes("UTF-8"));

            return newFilePath;

        } catch (IOException e) {
            throw new RuntimeException("Erreur lors de la création des répertoires : " + newFilePath, e);
        } catch (ParserConfigurationException e) {
            throw new RuntimeException("Erreur de configuration du parser XML", e);
        } catch (TransformerException e) {
            throw new RuntimeException("Erreur lors de l'écriture du XML", e);
        }
    }

    /**
     * Construit l'élément XML racine depuis la map Java.
     * Gère trois cas : map avec "rootElement", map avec "items" (tableau racine), map générique.
     *
     * Entrée  : document – document DOM à utiliser pour créer les nœuds
     *           javaMap  – map source
     * Sortie  : élément DOM racine, ou null si la map est vide/invalide
     */
    @SuppressWarnings("unchecked")
    private Element buildRootElement(Document document, Map<String, Object> javaMap) {
        if (javaMap.containsKey("rootElement")) {
            Object rootData = javaMap.get("rootElement");
            if (rootData instanceof Map) return reconstructElement(document, (Map<String, Object>) rootData);
        }

        if (javaMap.size() == 1 && javaMap.containsKey("items")) {
            // Tableau racine encapsulé sous "items" → élément <root> avec enfants indexés
            Element root = document.createElement("root");
            Object itemsData = javaMap.get("items");
            if (itemsData instanceof List) {
                List<?> itemsList = (List<?>) itemsData;
                for (int i = 0; i < itemsList.size(); i++) {
                    Element item = document.createElement("_jsonArrayElement");
                    item.setAttribute("_jsonArrayIndex", String.valueOf(i)); // ex: "0", "1"...
                    if (itemsList.get(i) instanceof Map) {
                        reconstructGenericMap(document, item, (Map<String, Object>) itemsList.get(i));
                    }
                    root.appendChild(item);
                }
            }
            return root;
        }

        return reconstructElement(document, javaMap);
    }

    /**
     * Reconstruit un élément XML depuis une map structurée (tagName, attributes, children, etc.).
     * Si la map ne contient pas de "tagName", délègue à fallbackReconstruction.
     *
     * Entrée  : document   – document DOM
     *           elementMap – map décrivant l'élément, ex: {"tagName":"employee","children":[...]}
     * Sortie  : élément DOM reconstruit
     */
    @SuppressWarnings("unchecked")
    private Element reconstructElement(Document document, Map<String, Object> elementMap) {
        String tagName = (String) elementMap.get("tagName");
        if (tagName == null) return fallbackReconstruction(document, elementMap);

        String namespace = (String) elementMap.get("namespace"); // ex: "http://www.w3.org/2001/XMLSchema"
        Element element = (namespace != null)
                ? document.createElementNS(namespace, tagName)
                : document.createElement(tagName);

        // Attributs
        Object attributesObj = elementMap.get("attributes");
        if (attributesObj instanceof Map) {
            Map<String, String> attributes = (Map<String, String>) attributesObj;
            for (Map.Entry<String, String> attr : attributes.entrySet()) {
                element.setAttribute(attr.getKey(), attr.getValue());
            }
        }

        // Contenu textuel direct
        String textContent = (String) elementMap.get("textContent");
        if (textContent != null && !textContent.isEmpty()) {
            element.appendChild(document.createTextNode(textContent));
        }

        // Sections CDATA
        Object cdataObj = elementMap.get("cdata");
        if (cdataObj instanceof List) {
            for (String cdataContent : (List<String>) cdataObj) {
                element.appendChild(document.createCDATASection(cdataContent));
            }
        }

        // Commentaires XML
        Object commentsObj = elementMap.get("comments");
        if (commentsObj instanceof List) {
            for (String commentContent : (List<String>) commentsObj) {
                element.appendChild(document.createComment(commentContent));
            }
        }

        // Éléments enfants
        Object childrenObj = elementMap.get("children");
        if (childrenObj instanceof List) {
            for (Object child : (List<Object>) childrenObj) {
                if (child instanceof Map) {
                    element.appendChild(reconstructElement(document, (Map<String, Object>) child));
                }
            }
        }

        return element;
    }

    /**
     * Reconstruction de repli pour les maps sans "tagName" (structures JSON converties en XML générique).
     * Cherche d'abord une entrée "folder" ou "file", puis traite comme map générique.
     *
     * Entrée  : document – document DOM
     *           map      – map sans structure XML explicite
     * Sortie  : élément DOM
     */
    @SuppressWarnings("unchecked")
    private Element fallbackReconstruction(Document document, Map<String, Object> map) {
        if (map.containsKey("folder")) {
            return reconstructSpecializedElement(document, (Map<String, Object>) map.get("folder"), "folder");
        }
        if (map.containsKey("file")) {
            return reconstructSpecializedElement(document, (Map<String, Object>) map.get("file"), "file");
        }
        Element root = document.createElement("root");
        reconstructGenericMap(document, root, map);
        return root;
    }

    /**
     * Reconstruit un élément XML spécialisé de type "folder" ou "file".
     * Les attributs "name" et "type" deviennent des attributs XML ; "contents" devient les enfants.
     *
     * Entrée  : document    – document DOM
     *           elementData – données de l'élément, ex: {"name":"src","contents":[...]}
     *           elementType – nom de la balise XML à créer, ex: "folder" ou "file"
     * Sortie  : élément DOM
     */
    @SuppressWarnings("unchecked")
    private Element reconstructSpecializedElement(Document document, Map<String, Object> elementData, String elementType) {
        Element element = document.createElement(elementType);
        for (Map.Entry<String, Object> entry : elementData.entrySet()) {
            String key   = entry.getKey();
            Object value = entry.getValue();
            if ("name".equals(key) || "type".equals(key)) {
                element.setAttribute(key, value.toString());
            } else if ("contents".equals(key) && value instanceof List) {
                for (Object item : (List<Object>) value) {
                    if (item instanceof Map) {
                        Map<String, Object> itemMap = (Map<String, Object>) item;
                        if (itemMap.containsKey("folder")) {
                            element.appendChild(reconstructSpecializedElement(document,
                                    (Map<String, Object>) itemMap.get("folder"), "folder"));
                        } else if (itemMap.containsKey("file")) {
                            element.appendChild(reconstructSpecializedElement(document,
                                    (Map<String, Object>) itemMap.get("file"), "file"));
                        }
                    }
                }
            }
        }
        return element;
    }

    /**
     * Reconstruit récursivement les enfants d'un élément DOM depuis une map générique.
     * Chaque entrée de la map devient une balise XML enfant.
     * Les listes deviennent des éléments <_jsonArrayElement _jsonArrayIndex="i">.
     * Les maps vides reçoivent l'attribut _isJsonArray="true".
     *
     * Entrée  : document – document DOM
     *           parent   – élément DOM parent à remplir
     *           map      – map contenant les données à placer comme enfants
     */
    @SuppressWarnings("unchecked")
    private void reconstructGenericMap(Document document, Element parent, Map<String, Object> map) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key   = sanitizeElementName(entry.getKey()); // ex: "employee-id" → "employee_id"
            Object value = entry.getValue();
            Element element = document.createElement(key);
            parent.appendChild(element);

            if (value instanceof Map) {
                reconstructGenericMap(document, element, (Map<String, Object>) value);
            } else if (value instanceof List) {
                List<?> list = (List<?>) value;
                if (list.isEmpty()) {
                    element.setAttribute("_isJsonArray", "true"); // sentinelle pour liste vide
                }
                for (int i = 0; i < list.size(); i++) {
                    Element item = document.createElement("_jsonArrayElement");
                    item.setAttribute("_jsonArrayIndex", String.valueOf(i));
                    element.appendChild(item);
                    Object itemVal = list.get(i);
                    if (itemVal instanceof Map) {
                        reconstructGenericMap(document, item, (Map<String, Object>) itemVal);
                    } else {
                        item.setTextContent(itemVal != null ? itemVal.toString() : "");
                    }
                }
            } else {
                element.setTextContent(value != null ? value.toString() : "");
            }
        }
    }

    /**
     * Remplace les caractères interdits dans un nom de balise XML par '_'.
     * Préfixe "element_" si le nom commence par un chiffre.
     *
     * Entrée  : name – nom brut, ex: "123abc" ou "my-key!"
     * Sortie  : nom XML valide, ex: "element_123abc" ou "my-key_"
     */
    private String sanitizeElementName(String name) {
        if (name == null || name.isEmpty()) return "element";
        String sanitized = name.replaceAll("[^a-zA-Z0-9_-]", "_");
        if (!sanitized.matches("^[a-zA-Z_].*")) sanitized = "element_" + sanitized;
        return sanitized;
    }
}