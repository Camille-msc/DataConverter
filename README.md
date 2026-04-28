# DataConverter

Outil de conversion de données entre formats **JSON**, **CSV** et **XML**, développé en Java avec Maven.

---

## Prérequis

| Outil | Version minimale |
|-------|-----------------|
| Java (JDK) | 17 |
| Apache Maven | 3.8+ (testé avec 4.0.0) |

## Dépendances

Gérées automatiquement par Maven :

| Bibliothèque | Version |
|-------------|---------|
| Google Gson | 2.10.1 |
| Jackson Databind | 2.17.2 |
| Jackson Core | 2.17.2 |

---

## Installation

```bash
# Cloner le dépôt
git clone <url-du-depot>
cd DataConverter

# Compiler le projet
mvn clean compile

# (Optionnel) Générer le JAR
mvn clean package
```

---

## Utilisation

Les fichiers d'exemple sont dans `src/main/resources/Imported/`.

### Lancer le projet

```bash
mvn exec:java -Dexec.mainClass="org.example.Main"
```

Ou depuis un IDE (IntelliJ IDEA recommandé) : ouvrir le projet Maven et exécuter `Main.java`.

### Exemples de conversion

**JSON → CSV**
```java
JSONImport jsonImport = new JSONImport(Path.of("input.json"));
Map<String, Object> data = jsonImport.import_();

CSVExport csvExport = new CSVExport(data);
csvExport.export_(data, Path.of("output.csv"));
```

**CSV → XML**
```java
CSVImport csvImport = new CSVImport(Path.of("input.csv"));
Map<String, Object> data = csvImport.import_();

XMLExport xmlExport = new XMLExport(data);
xmlExport.export_(data, Path.of("output.xml"));
```

---

## Structure du projet

```
DataConverter/
├── pom.xml
└── src/
    └── main/
        ├── java/org/example/
        │   ├── Main.java
        │   ├── csv/          (CSVImport, CSVExport)
        │   ├── json/         (JSONImport, JSONExport)
        │   ├── xml/          (XMLImport, XMLExport)
        │   └── filecomparator/
        └── resources/
            ├── Imported/     ← fichiers d'entrée
            └── Exported/     ← fichiers générés
```
