package com.hiltonroscoe.gufo.xml;

import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAnnotationAssertionAxiom;
import org.semanticweb.owlapi.model.OWLDataPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Source-copy digests and clause locators. A missing cache is reported and is
 * not a hash failure. A present file with a different hash is a failure.
 */
class SourceTraceTest {

    private static final String CIT = "https://hiltonroscoe.com/ns/gufo/citation#";
    private static final String XML = "https://hiltonroscoe.com/ns/gufo/xml#";
    private static final String XML_NS = "http://www.w3.org/XML/1998/namespace";
    private static final Pattern CLAUSE_NUMBER = Pattern.compile("cov:clauseNumber\\s+\"([^\"]+)\"");
    private static final Pattern DIGEST = Pattern.compile("sha256:[0-9a-f]{64}");
    private static final List<String> SPINE = List.of(
            "foundational.ttl",
            "documents.ttl",
            "logical.ttl",
            "physical.ttl",
            "conformance.ttl",
            "appendices.ttl",
            "foundational-abox.ttl",
            "documents-abox.ttl",
            "logical-abox.ttl",
            "physical-abox.ttl",
            "conformance-abox.ttl",
            "appendices-abox.ttl");

    @Test
    void fifthEditionCachesAndLocators() throws Exception {
        Path root = repo();
        OWLOntology citations = load(root.resolve("ontology/citations.ttl"));
        OWLOntology clauses = load(root.resolve("ontology/clauses.ttl"));
        Map<String, Copy> copies = copies(citations);
        Map<String, List<String>> publications = publications(citations);

        Copy xml = copies.get(XML + "recXml");
        Copy html = copies.get(XML + "recHtml");
        assertEquals(List.of(XML + "recXml", XML + "recHtml"), publications.get(XML + "fifthEdition"));
        assertTrue(xml.evaluation());
        assertFalse(html.evaluation());
        assertEquals("application/xml", xml.mediaType());
        assertEquals("text/html", html.mediaType());
        assertEquals("references/REC-xml-20081126.xml", xml.cachePath());
        assertEquals("references/REC-xml-20081126.html", html.cachePath());
        assertNull(xml.canonicalUrl());
        assertEquals("https://www.w3.org/TR/2008/REC-xml-20081126/", html.canonicalUrl());
        assertEquals("Fifth Edition, 26 November 2008", literal(citations, XML + "fifthEdition", "citedEdition"));
        assertEquals(List.of(XML), objects(citations, XML + "fifthEdition", "modeledBy"));
        assertEquals("Fifth Edition, 26 November 2008", literal(citations, XML, "modeledEdition"));

        List<String> missing = verifyDigests(root, copies);
        assertTrue(missing.isEmpty(), "pinned cache missing: " + missing);
        verifyEvaluationCopies(publications, copies);

        List<Locator> locators = locators(clauses);
        Map<String, String> byClause = new LinkedHashMap<>();
        for (Locator locator : locators) {
            byClause.put(locator.clause(), locator.locator());
            assertEquals(XML + "recXml", locator.locatedIn());
        }
        assertEquals("element(sec-intro)", byClause.get(XML + "Clause-1"));
        assertEquals("element(sec-origin-goals)", byClause.get(XML + "Clause-1_1"));
        assertEquals("element(sec-documents)", byClause.get(XML + "Clause-2"));
        assertEquals("element(sec-well-formed)", byClause.get(XML + "Clause-2_1"));
        assertEquals("element(sec-logical-struct)", byClause.get(XML + "Clause-3"));
        assertEquals(5, locators.size());
        verifyLocators(root, copies, locators);
        verifyClauseNumbers(root);
        verifySpineLeavesCitationOut(root);
    }

    @Test
    void elementAndXpathLocatorsReturnOneElement() throws Exception {
        Path root = Files.createTempDirectory("xml-source-trace");
        try {
            String xml = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <doc xmlns:ex="https://example.test/ns">
                      <div xml:id="sec-intro">Intro</div>
                      <div id="plain">Plain</div>
                      <ex:note xml:id="note">Note</ex:note>
                    </doc>
                    """;
            writeCache(root, "references/sample.xml", xml);
            write(root.resolve("ontology/citations.ttl"), citation("""
                    ex:pub cit:hasSource ex:xml .
                    ex:xml
                        cit:sourceDigest "%s" ;
                        cit:cachePath "references/sample.xml" ;
                        cit:mediaType "application/xml" ;
                        cit:evaluationCopy true ;
                        cit:xpathContext "ex=https://example.test/ns" .
                    """.formatted(digest(xml))));
            write(root.resolve("ontology/clauses.ttl"), clauses("""
                    ex:Clause-1 cit:locatedIn ex:xml ; cit:locator "element(sec-intro)" .
                    ex:Clause-2 cit:locatedIn ex:xml ; cit:locator "element(plain)" .
                    ex:Clause-3 cit:locatedIn ex:xml ; cit:locator "xpath(//ex:note)" .
                    """));
            Map<String, Copy> copies = copies(load(root.resolve("ontology/citations.ttl")));
            assertTrue(verifyDigests(root, copies).isEmpty());
            verifyLocators(root, copies, locators(load(root.resolve("ontology/clauses.ttl"))));
        } finally {
            delete(root);
        }
    }

    @Test
    void missingCacheIsReportedAndNotAFailure() throws Exception {
        Path root = Files.createTempDirectory("xml-source-trace");
        try {
            write(root.resolve("ontology/citations.ttl"), citation("""
                    ex:pub cit:hasSource ex:xml .
                    ex:xml
                        cit:sourceDigest "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef" ;
                        cit:cachePath "references/absent.xml" ;
                        cit:mediaType "application/xml" ;
                        cit:evaluationCopy true .
                    """));
            List<String> missing = verifyDigests(root, copies(load(root.resolve("ontology/citations.ttl"))));
            assertEquals(List.of("references/absent.xml"), missing);
        } finally {
            delete(root);
        }
    }

    @Test
    void presentCacheWithADifferentDigestFails() throws Exception {
        Path root = Files.createTempDirectory("xml-source-trace");
        try {
            writeCache(root, "references/sample.xml", "<doc/>");
            write(root.resolve("ontology/citations.ttl"), citation("""
                    ex:pub cit:hasSource ex:xml .
                    ex:xml
                        cit:sourceDigest "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef" ;
                        cit:cachePath "references/sample.xml" ;
                        cit:mediaType "application/xml" ;
                        cit:evaluationCopy true .
                    """));
            Map<String, Copy> copies = copies(load(root.resolve("ontology/citations.ttl")));
            assertThrows(AssertionError.class, () -> verifyDigests(root, copies));
        } finally {
            delete(root);
        }
    }

    @Test
    void twoEvaluationCopiesFail() throws Exception {
        Path root = Files.createTempDirectory("xml-source-trace");
        try {
            write(root.resolve("ontology/citations.ttl"), citation("""
                    ex:pub cit:hasSource ex:a , ex:b .
                    ex:a cit:sourceDigest "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef" ;
                        cit:cachePath "references/a.xml" ; cit:mediaType "application/xml" ; cit:evaluationCopy true .
                    ex:b cit:sourceDigest "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef" ;
                        cit:cachePath "references/b.xml" ; cit:mediaType "application/xml" ; cit:evaluationCopy true .
                    """));
            OWLOntology ontology = load(root.resolve("ontology/citations.ttl"));
            Map<String, Copy> copies = copies(ontology);
            Map<String, List<String>> publications = publications(ontology);
            assertThrows(AssertionError.class, () -> verifyEvaluationCopies(publications, copies));
        } finally {
            delete(root);
        }
    }

    @Test
    void locatorOnHtmlFails() throws Exception {
        Path root = Files.createTempDirectory("xml-source-trace");
        try {
            String html = "<html><body id=\"sec\">x</body></html>";
            writeCache(root, "references/sample.html", html);
            write(root.resolve("ontology/citations.ttl"), citation("""
                    ex:pub cit:hasSource ex:html .
                    ex:html
                        cit:sourceDigest "%s" ;
                        cit:cachePath "references/sample.html" ;
                        cit:mediaType "text/html" ;
                        cit:evaluationCopy true .
                    """.formatted(digest(html))));
            write(root.resolve("ontology/clauses.ttl"), clauses("""
                    ex:Clause-1 cit:locatedIn ex:html ; cit:locator "element(sec)" .
                    """));
            Map<String, Copy> copies = copies(load(root.resolve("ontology/citations.ttl")));
            List<Locator> locators = locators(load(root.resolve("ontology/clauses.ttl")));
            assertThrows(AssertionError.class, () -> verifyLocators(root, copies, locators));
        } finally {
            delete(root);
        }
    }

    @Test
    void xpathThatReturnsTwoElementsFails() throws Exception {
        Path root = Files.createTempDirectory("xml-source-trace");
        try {
            String xml = "<doc><div id=\"a\"/><div id=\"b\"/></doc>";
            writeCache(root, "references/sample.xml", xml);
            write(root.resolve("ontology/citations.ttl"), citation("""
                    ex:pub cit:hasSource ex:xml .
                    ex:xml
                        cit:sourceDigest "%s" ;
                        cit:cachePath "references/sample.xml" ;
                        cit:mediaType "application/xml" ;
                        cit:evaluationCopy true .
                    """.formatted(digest(xml))));
            write(root.resolve("ontology/clauses.ttl"), clauses("""
                    ex:Clause-1 cit:locatedIn ex:xml ; cit:locator "xpath(//div)" .
                    """));
            Map<String, Copy> copies = copies(load(root.resolve("ontology/citations.ttl")));
            List<Locator> locators = locators(load(root.resolve("ontology/clauses.ttl")));
            assertThrows(AssertionError.class, () -> verifyLocators(root, copies, locators));
        } finally {
            delete(root);
        }
    }

    private static Path repo() {
        return Path.of(System.getProperty("project.root", ".")).toAbsolutePath().normalize();
    }

    private static void verifyClauseNumbers(Path root) throws IOException {
        Map<String, Integer> manifest = new LinkedHashMap<>();
        Matcher manifestMatcher = CLAUSE_NUMBER.matcher(
                Files.readString(root.resolve("ontology/clauses.ttl"), StandardCharsets.UTF_8));
        while (manifestMatcher.find()) {
            manifest.merge(manifestMatcher.group(1), 1, Integer::sum);
        }
        for (var entry : manifest.entrySet()) {
            assertEquals(1, entry.getValue().intValue(), "duplicate clause " + entry.getKey());
        }
        try (Stream<Path> paths = Files.list(root.resolve("ontology"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".ttl")).sorted().toList()) {
                if (path.getFileName().toString().equals("clauses.ttl")) continue;
                Matcher matcher = CLAUSE_NUMBER.matcher(Files.readString(path, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String number = matcher.group(1);
                    assertEquals(1, manifest.getOrDefault(number, 0).intValue(),
                            path.getFileName() + " clause " + number);
                }
            }
        }
    }

    private static void verifySpineLeavesCitationOut(Path root) throws IOException {
        for (String name : SPINE) {
            String text = Files.readString(root.resolve("ontology").resolve(name), StandardCharsets.UTF_8);
            assertFalse(text.contains(CIT), name);
            assertFalse(text.contains("citations.ttl"), name);
        }
    }

    private static List<String> verifyDigests(Path root, Map<String, Copy> copies) throws Exception {
        var missing = new ArrayList<String>();
        for (Copy copy : copies.values()) {
            assertTrue(DIGEST.matcher(copy.digest()).matches(), copy.iri());
            assertTrue(legalCachePath(copy.cachePath()), copy.cachePath());
            Path file = resolveCache(root, copy.cachePath());
            if (!Files.isRegularFile(file)) {
                System.out.println("cache missing: " + copy.cachePath());
                missing.add(copy.cachePath());
                continue;
            }
            assertEquals(copy.digest(), "sha256:" + sha256(file), copy.cachePath());
        }
        return missing;
    }

    private static void verifyEvaluationCopies(Map<String, List<String>> publications, Map<String, Copy> copies) {
        var linked = new java.util.HashSet<String>();
        for (var entry : publications.entrySet()) {
            long trues = entry.getValue().stream().filter(iri -> copies.get(iri).evaluation()).count();
            assertTrue(trues <= 1, entry.getKey() + " has " + trues + " evaluation copies");
            linked.addAll(entry.getValue());
        }
        for (String iri : copies.keySet()) {
            assertTrue(linked.contains(iri), iri + " is not hasSource of a publication");
        }
    }

    private static void verifyLocators(Path root, Map<String, Copy> copies, List<Locator> locators) throws Exception {
        var documents = new LinkedHashMap<String, Document>();
        for (Locator locator : locators) {
            Copy copy = copies.get(locator.locatedIn());
            assertTrue(copy != null, locator.clause() + " locatedIn is not a source copy");
            assertTrue(copy.evaluation(), locator.clause() + " is not on the evaluation copy");
            assertTrue(copy.mediaType().equals("application/xml")
                            || copy.mediaType().equals("application/xhtml+xml"),
                    locator.clause() + " locator on " + copy.mediaType());
            Path file = resolveCache(root, copy.cachePath());
            assertTrue(Files.isRegularFile(file), "locator cache missing: " + copy.cachePath());
            Document document = documents.get(copy.cachePath());
            if (document == null) {
                document = parseXml(file);
                documents.put(copy.cachePath(), document);
            }
            List<Element> found = locate(document, locator.locator(), copy.xpathContext());
            assertEquals(1, found.size(), locator.clause() + " " + locator.locator());
        }
    }

    private static List<Element> locate(Document document, String locator, String xpathContext) {
        if (locator.startsWith("element(") && locator.endsWith(")")) {
            String id = locator.substring("element(".length(), locator.length() - 1);
            assertFalse(id.isEmpty() || id.chars().anyMatch(Character::isWhitespace), locator);
            return elementsById(document, id);
        }
        if (locator.startsWith("xpath(") && locator.endsWith(")")) {
            String expression = locator.substring("xpath(".length(), locator.length() - 1);
            assertFalse(expression.isBlank(), locator);
            return xpath(document, expression, xpathContext);
        }
        fail("unsupported locator scheme: " + locator);
        return List.of();
    }

    private static List<Element> elementsById(Document document, String id) {
        var xml = new ArrayList<Element>();
        var plain = new ArrayList<Element>();
        NodeList all = document.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Element element = (Element) all.item(i);
            if (id.equals(xmlId(element))) xml.add(element);
            else if (id.equals(plainId(element))) plain.add(element);
        }
        return xml.isEmpty() ? plain : xml;
    }

    private static String xmlId(Element element) {
        if (element.hasAttributeNS(XML_NS, "id")) return element.getAttributeNS(XML_NS, "id");
        if (element.hasAttribute("xml:id")) return element.getAttribute("xml:id");
        return null;
    }

    private static String plainId(Element element) {
        var attr = element.getAttributeNode("id");
        if (attr != null && attr.getNamespaceURI() == null) return attr.getValue();
        return null;
    }

    private static List<Element> xpath(Document document, String expression, String xpathContext) {
        var prefixes = prefixes(xpathContext);
        var compiled = XPathFactory.newInstance().newXPath();
        compiled.setNamespaceContext(new NamespaceContext() {
            @Override
            public String getNamespaceURI(String prefix) {
                return prefixes.getOrDefault(prefix, XMLConstants.NULL_NS_URI);
            }

            @Override
            public String getPrefix(String namespaceURI) {
                return null;
            }

            @Override
            public Iterator<String> getPrefixes(String namespaceURI) {
                return prefixes.keySet().iterator();
            }
        });
        try {
            NodeList nodes = (NodeList) compiled.evaluate(expression, document, XPathConstants.NODESET);
            var elements = new ArrayList<Element>();
            for (int i = 0; i < nodes.getLength(); i++) {
                Node node = nodes.item(i);
                if (node.getNodeType() == Node.ELEMENT_NODE) elements.add((Element) node);
            }
            return elements;
        } catch (XPathExpressionException e) {
            fail(expression + ": " + e.getMessage());
            return List.of();
        }
    }

    private static Map<String, String> prefixes(String context) {
        var map = new LinkedHashMap<String, String>();
        if (context == null || context.isBlank()) return map;
        for (String pair : context.trim().split("\\s+")) {
            int eq = pair.indexOf('=');
            assertTrue(eq > 0, "bad xpath context: " + context);
            map.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return map;
    }

    private static Document parseXml(Path file) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory.newDocumentBuilder().parse(file.toFile());
    }

    private static Map<String, Copy> copies(OWLOntology ontology) {
        var digests = literals(ontology, "sourceDigest");
        var paths = literals(ontology, "cachePath");
        var urls = literals(ontology, "canonicalUrl");
        var types = literals(ontology, "mediaType");
        var evaluation = literals(ontology, "evaluationCopy");
        var contexts = literals(ontology, "xpathContext");
        var copies = new LinkedHashMap<String, Copy>();
        for (String iri : digests.keySet()) {
            copies.put(iri, new Copy(
                    iri,
                    one(digests.get(iri), iri + " sourceDigest"),
                    one(paths.get(iri), iri + " cachePath"),
                    optional(urls.get(iri), iri + " canonicalUrl"),
                    one(types.get(iri), iri + " mediaType"),
                    "true".equals(one(evaluation.get(iri), iri + " evaluationCopy")),
                    optional(contexts.get(iri), iri + " xpathContext")));
        }
        return copies;
    }

    private static Map<String, List<String>> publications(OWLOntology ontology) {
        var publications = new LinkedHashMap<String, List<String>>();
        for (OWLObjectPropertyAssertionAxiom axiom : ontology.getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION)) {
            if (!named(axiom.getProperty().asOWLObjectProperty().getIRI(), "hasSource")) continue;
            if (!axiom.getSubject().isNamed() || !axiom.getObject().isNamed()) continue;
            publications.computeIfAbsent(axiom.getSubject().asOWLNamedIndividual().getIRI().toString(),
                    key -> new ArrayList<>()).add(axiom.getObject().asOWLNamedIndividual().getIRI().toString());
        }
        return publications;
    }

    private static List<Locator> locators(OWLOntology ontology) {
        var locators = new LinkedHashMap<String, String>();
        var located = new LinkedHashMap<String, String>();
        for (OWLAnnotationAssertionAxiom axiom : ontology.getAxioms(AxiomType.ANNOTATION_ASSERTION)) {
            if (!axiom.getSubject().isIRI()) continue;
            String clause = axiom.getSubject().toString();
            if (named(axiom.getProperty().getIRI(), "locator")) {
                assertTrue(axiom.getValue().asLiteral().isPresent(), clause);
                String previous = locators.put(clause, axiom.getValue().asLiteral().orElseThrow().getLiteral());
                assertNull(previous, clause + " has more than one locator");
            } else if (named(axiom.getProperty().getIRI(), "locatedIn")) {
                assertTrue(axiom.getValue().asIRI().isPresent(), clause);
                String previous = located.put(clause, axiom.getValue().asIRI().orElseThrow().toString());
                assertNull(previous, clause + " has more than one locatedIn");
            }
        }
        var result = new ArrayList<Locator>();
        for (var entry : locators.entrySet()) {
            String target = located.get(entry.getKey());
            assertTrue(target != null, entry.getKey() + " locator has no locatedIn");
            result.add(new Locator(entry.getKey(), entry.getValue(), target));
        }
        return result;
    }

    private static String literal(OWLOntology ontology, String subject, String property) {
        return one(literals(ontology, property).get(subject), subject + " " + property);
    }

    private static List<String> objects(OWLOntology ontology, String subject, String property) {
        var values = new ArrayList<String>();
        for (OWLObjectPropertyAssertionAxiom axiom : ontology.getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION)) {
            if (!named(axiom.getProperty().asOWLObjectProperty().getIRI(), property)) continue;
            if (!axiom.getSubject().isNamed()) continue;
            if (!axiom.getSubject().asOWLNamedIndividual().getIRI().toString().equals(subject)) continue;
            if (!axiom.getObject().isNamed()) continue;
            values.add(axiom.getObject().asOWLNamedIndividual().getIRI().toString());
        }
        return values;
    }

    private static Map<String, List<String>> literals(OWLOntology ontology, String property) {
        var values = new LinkedHashMap<String, List<String>>();
        for (OWLDataPropertyAssertionAxiom axiom : ontology.getAxioms(AxiomType.DATA_PROPERTY_ASSERTION)) {
            if (!axiom.getProperty().isNamed()) continue;
            if (!named(axiom.getProperty().asOWLDataProperty().getIRI(), property)) continue;
            if (!axiom.getSubject().isNamed()) continue;
            values.computeIfAbsent(axiom.getSubject().asOWLNamedIndividual().getIRI().toString(),
                    key -> new ArrayList<>()).add(axiom.getObject().getLiteral());
        }
        return values;
    }

    private static boolean named(IRI iri, String local) {
        return iri.toString().equals(CIT + local);
    }

    private static String one(List<String> values, String label) {
        assertTrue(values != null && values.size() == 1, label);
        return values.get(0);
    }

    private static String optional(List<String> values, String label) {
        if (values == null || values.isEmpty()) return null;
        assertEquals(1, values.size(), label);
        return values.get(0);
    }

    private static boolean legalCachePath(String path) {
        if (path == null || path.isEmpty() || path.startsWith("/") || path.contains("\\") || path.contains("//")) {
            return false;
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) return false;
        }
        return true;
    }

    private static Path resolveCache(Path root, String cachePath) {
        Path base = root.toAbsolutePath().normalize();
        Path file = base.resolve(cachePath).normalize();
        if (!file.startsWith(base)) fail("cache path escapes the repository: " + cachePath);
        return file;
    }

    private static String sha256(Path file) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
    }

    private static String digest(String text) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        return "sha256:" + HexFormat.of().formatHex(hash);
    }

    private static OWLOntology load(Path path) throws Exception {
        return OWLManager.createOWLOntologyManager().loadOntologyFromOntologyDocument(path.toFile());
    }

    private static String citation(String body) {
        return """
                @prefix ex: <https://example.test/> .
                @prefix cit: <https://hiltonroscoe.com/ns/gufo/citation#> .
                @prefix owl: <http://www.w3.org/2002/07/owl#> .
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                cit:hasSource a owl:ObjectProperty .
                cit:sourceDigest a owl:DatatypeProperty .
                cit:cachePath a owl:DatatypeProperty .
                cit:mediaType a owl:DatatypeProperty .
                cit:evaluationCopy a owl:DatatypeProperty .
                cit:xpathContext a owl:DatatypeProperty .
                """ + body;
    }

    private static String clauses(String body) {
        return """
                @prefix ex: <https://example.test/> .
                @prefix cit: <https://hiltonroscoe.com/ns/gufo/citation#> .
                @prefix owl: <http://www.w3.org/2002/07/owl#> .
                cit:locator a owl:AnnotationProperty .
                cit:locatedIn a owl:AnnotationProperty .
                """ + body;
    }

    private static void writeCache(Path root, String relative, String text) throws IOException {
        Path file = root.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static void delete(Path root) throws IOException {
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private record Copy(
            String iri,
            String digest,
            String cachePath,
            String canonicalUrl,
            String mediaType,
            boolean evaluation,
            String xpathContext) {
    }

    private record Locator(String clause, String locator, String locatedIn) {
    }
}
