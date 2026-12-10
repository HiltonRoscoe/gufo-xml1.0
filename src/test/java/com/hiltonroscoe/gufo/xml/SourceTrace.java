package com.hiltonroscoe.gufo.xml;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Digest and locator checks for a citation-record module.
 * A missing cache is reported and is not a failure. A present file with a
 * different hash is a failure. A locator must return one element of the
 * evaluation copy. This does not run a reasoner and does not copy element text.
 */
final class SourceTrace {

    static final String CIT = "https://hiltonroscoe.com/ns/gufo/citation#";
    static final String HAS_SOURCE = CIT + "hasSource";
    static final String SOURCE_DIGEST = CIT + "sourceDigest";
    static final String CACHE_PATH = CIT + "cachePath";
    static final String CANONICAL_URL = CIT + "canonicalUrl";
    static final String MEDIA_TYPE = CIT + "mediaType";
    static final String EVALUATION_COPY = CIT + "evaluationCopy";
    static final String XPATH_CONTEXT = CIT + "xpathContext";
    static final String LOCATOR = CIT + "locator";
    static final String LOCATED_IN = CIT + "locatedIn";
    static final String XML_ID = "http://www.w3.org/XML/1998/namespace";

    private static final String RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";

    private SourceTrace() {}

    record Result(List<String> missingCaches, Map<String, String> locators) {}

    static Result check(Path root, Path references, Path clauses) throws IOException {
        TurtleGraph cites = TurtleGraph.parse(Files.readString(references));
        TurtleGraph manifest = TurtleGraph.parse(Files.readString(clauses));
        Path base = root.toAbsolutePath().normalize();

        Map<String, Source> sources = sources(cites);
        Map<String, List<String>> publications = publications(cites);
        List<String> missing = new ArrayList<>();
        for (Source source : sources.values()) {
            filesPresent(base, source, missing);
        }
        oneEvaluationCopy(publications, sources);
        Map<String, String> locators = locators(base, manifest, sources);
        return new Result(List.copyOf(missing), Map.copyOf(locators));
    }

    private static Map<String, Source> sources(TurtleGraph cites) {
        Map<String, Source> sources = new LinkedHashMap<>();
        for (String subject : cites.subjects()) {
            boolean claimed = !cites.values(subject, CACHE_PATH).isEmpty()
                    || !cites.values(subject, SOURCE_DIGEST).isEmpty()
                    || !cites.values(subject, EVALUATION_COPY).isEmpty()
                    || !cites.values(subject, MEDIA_TYPE).isEmpty();
            if (!claimed) continue;
            String path = oneLiteral(cites, subject, CACHE_PATH);
            String digest = oneLiteral(cites, subject, SOURCE_DIGEST);
            String media = oneLiteral(cites, subject, MEDIA_TYPE);
            String flag = oneLiteral(cites, subject, EVALUATION_COPY);
            if (!flag.equals("true") && !flag.equals("false")) {
                throw fail(subject + " cit:evaluationCopy is not true or false");
            }
            List<TurtleGraph.Node> urls = cites.values(subject, CANONICAL_URL);
            String url = null;
            if (urls.size() > 1) throw fail(subject + " has more than one cit:canonicalUrl");
            if (urls.size() == 1) {
                if (urls.get(0).iri() != null) throw fail(subject + " cit:canonicalUrl is not a literal");
                url = urls.get(0).lexical();
            }
            String context = null;
            List<TurtleGraph.Node> contexts = cites.values(subject, XPATH_CONTEXT);
            if (contexts.size() > 1) throw fail(subject + " has more than one cit:xpathContext");
            if (contexts.size() == 1) {
                if (contexts.get(0).iri() != null) throw fail(subject + " cit:xpathContext is not a literal");
                context = contexts.get(0).lexical();
            }
            checkCachePath(path);
            checkDigest(digest);
            if (url != null && !url.matches("https://\\S+")) {
                throw fail(subject + " cit:canonicalUrl is not an absolute https URI");
            }
            sources.put(subject, new Source(subject, digest, path, media, flag.equals("true"), context));
        }
        return sources;
    }

    private static Map<String, List<String>> publications(TurtleGraph cites) {
        Map<String, List<String>> publications = new LinkedHashMap<>();
        for (String subject : cites.subjects()) {
            List<TurtleGraph.Node> copies = cites.values(subject, HAS_SOURCE);
            if (copies.isEmpty()) continue;
            List<String> iris = new ArrayList<>();
            for (TurtleGraph.Node copy : copies) {
                if (copy.iri() == null) throw fail(subject + " cit:hasSource is not an IRI");
                iris.add(copy.iri());
            }
            publications.put(subject, List.copyOf(iris));
        }
        return publications;
    }

    private static void filesPresent(Path root, Source source, List<String> missing) throws IOException {
        Path file = resolveCache(root, source.cachePath);
        if (!Files.isRegularFile(file)) {
            System.out.println("cache absent (not a digest failure): " + source.cachePath);
            missing.add(source.cachePath);
            return;
        }
        String actual = "sha256:" + sha256(file);
        if (!actual.equals(source.digest)) {
            throw fail(source.iri + " digest does not match " + source.cachePath);
        }
    }

    private static void oneEvaluationCopy(Map<String, List<String>> publications, Map<String, Source> sources) {
        for (Map.Entry<String, List<String>> publication : publications.entrySet()) {
            if (publication.getValue().isEmpty()) {
                throw fail(publication.getKey() + " cit:hasSource has no copy");
            }
            int trues = 0;
            for (String iri : publication.getValue()) {
                Source source = sources.get(iri);
                if (source == null) throw fail(publication.getKey() + " cit:hasSource is not a source copy: " + iri);
                if (source.evaluation) trues++;
            }
            if (trues > 1) {
                throw fail(publication.getKey() + " has more than one cit:evaluationCopy true");
            }
        }
        for (Source source : sources.values()) {
            if (!source.evaluation) continue;
            boolean linked = publications.values().stream().anyMatch(list -> list.contains(source.iri));
            if (!linked) throw fail(source.iri + " is an evaluation copy of no publication");
            if (!source.mediaType.equals("application/xml") && !source.mediaType.equals("application/xhtml+xml")) {
                throw fail(source.iri + " evaluation copy is not XML");
            }
        }
    }

    private static Map<String, String> locators(Path root, TurtleGraph manifest, Map<String, Source> sources)
            throws IOException {
        Map<String, String> found = new LinkedHashMap<>();
        Map<String, Document> documents = new LinkedHashMap<>();
        for (String subject : manifest.subjects()) {
            List<TurtleGraph.Node> locators = manifest.values(subject, LOCATOR);
            if (locators.isEmpty()) continue;
            if (locators.size() != 1 || locators.get(0).iri() != null) {
                throw fail(subject + " cit:locator is not one string");
            }
            String locator = locators.get(0).lexical();
            List<TurtleGraph.Node> located = manifest.values(subject, LOCATED_IN);
            if (located.size() != 1 || located.get(0).iri() == null) {
                throw fail(subject + " cit:locatedIn is not one IRI");
            }
            Source source = sources.get(located.get(0).iri());
            if (source == null || !source.evaluation) {
                throw fail(subject + " cit:locatedIn is not the evaluation copy");
            }
            if (!source.mediaType.equals("application/xml") && !source.mediaType.equals("application/xhtml+xml")) {
                throw fail(subject + " locator is on a non-XML copy");
            }
            Path file = resolveCache(root, source.cachePath);
            if (!Files.isRegularFile(file)) {
                throw fail(subject + " evaluation copy is absent: " + source.cachePath);
            }
            Document document = documents.get(source.iri);
            if (document == null) {
                document = parseXml(file);
                documents.put(source.iri, document);
            }
            selectOne(document, locator, source.xpathContext, subject);
            found.put(subject, locator);
        }
        return found;
    }

    private static void selectOne(Document document, String locator, String xpathContext, String subject) {
        if (locator.startsWith("element(") && locator.endsWith(")")) {
            String ncname = locator.substring("element(".length(), locator.length() - 1);
            if (!ncname.matches("[A-Za-z_][A-Za-z0-9_.\\-]*")) {
                throw fail(subject + " element() id is not an NCName");
            }
            List<Element> xmlIds = new ArrayList<>();
            List<Element> ids = new ArrayList<>();
            collect(document.getDocumentElement(), ncname, xmlIds, ids);
            List<Element> matches = xmlIds.isEmpty() ? ids : xmlIds;
            if (matches.size() != 1) {
                throw fail(subject + " " + locator + " returned " + matches.size() + " elements");
            }
            return;
        }
        if (locator.startsWith("xpath(") && locator.endsWith(")")) {
            String expression = locator.substring("xpath(".length(), locator.length() - 1);
            if (expression.isBlank()) throw fail(subject + " xpath() is empty");
            Map<String, String> prefixes = prefixes(xpathContext, subject);
            int count = evaluate(document, expression, prefixes, subject);
            if (count != 1) {
                throw fail(subject + " xpath() returned " + count + " elements");
            }
            return;
        }
        throw fail(subject + " locator scheme is not element() or xpath()");
    }

    private static void collect(Node node, String ncname, List<Element> xmlIds, List<Element> ids) {
        if (node.getNodeType() != Node.ELEMENT_NODE) return;
        Element element = (Element) node;
        if (ncname.equals(element.getAttributeNS(XML_ID, "id"))) xmlIds.add(element);
        if (element.hasAttributeNS(null, "id") && ncname.equals(element.getAttributeNS(null, "id"))) {
            ids.add(element);
        }
        Node child = element.getFirstChild();
        while (child != null) {
            collect(child, ncname, xmlIds, ids);
            child = child.getNextSibling();
        }
    }

    private static Map<String, String> prefixes(String xpathContext, String subject) {
        Map<String, String> prefixes = new LinkedHashMap<>();
        if (xpathContext == null || xpathContext.isBlank()) return prefixes;
        for (String token : xpathContext.trim().split("\\s+")) {
            int eq = token.indexOf('=');
            if (eq <= 0 || eq == token.length() - 1) {
                throw fail(subject + " cit:xpathContext entry is not prefix=iri");
            }
            prefixes.put(token.substring(0, eq), token.substring(eq + 1));
        }
        return prefixes;
    }

    private static int evaluate(Document document, String expression, Map<String, String> prefixes, String subject) {
        try {
            XPath xpath = XPathFactory.newInstance().newXPath();
            xpath.setNamespaceContext(new MapContext(prefixes));
            NodeList nodes = (NodeList) xpath.evaluate(expression, document, XPathConstants.NODESET);
            int elements = 0;
            for (int i = 0; i < nodes.getLength(); i++) {
                if (nodes.item(i).getNodeType() == Node.ELEMENT_NODE) elements++;
            }
            if (elements != nodes.getLength()) {
                throw fail(subject + " xpath() did not return elements");
            }
            return elements;
        } catch (XPathExpressionException ex) {
            throw fail(subject + " xpath() did not return one element");
        }
    }

    private static Document parseXml(Path file) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setEntityResolver((publicId, systemId) -> {
                throw fail("refused external DTD " + systemId);
            });
            return builder.parse(file.toFile());
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            String detail = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
            if (detail.length() > 180) detail = detail.substring(0, 180);
            throw fail("could not parse " + file.getFileName() + " without an external DTD: " + detail);
        }
    }

    static String sha256(Path file) throws IOException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) hex.append(String.format(Locale.ROOT, "%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256", ex);
        }
    }

    private static Path resolveCache(Path root, String cachePath) {
        Path resolved = root.resolve(cachePath).normalize();
        if (!resolved.startsWith(root)) throw fail("cache path leaves the repository: " + cachePath);
        return resolved;
    }

    private static void checkCachePath(String path) {
        if (path.isEmpty() || path.startsWith("/") || path.contains("\\") || path.contains("//")) {
            throw fail("cache path: " + path);
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw fail("cache path: " + path);
            }
        }
    }

    private static void checkDigest(String digest) {
        if (!digest.matches("sha256:[0-9a-f]{64}")) {
            throw fail("digest is not sha256 and 64 lowercase hex digits");
        }
    }

    private static String oneLiteral(TurtleGraph graph, String subject, String predicate) {
        List<TurtleGraph.Node> values = graph.values(subject, predicate);
        if (values.size() != 1 || values.get(0).iri() != null) {
            throw fail(subject + " needs one literal " + predicate);
        }
        return values.get(0).lexical();
    }

    private static IllegalStateException fail(String message) {
        return new IllegalStateException(message);
    }

    private record Source(
            String iri,
            String digest,
            String cachePath,
            String mediaType,
            boolean evaluation,
            String xpathContext) {}

    private record MapContext(Map<String, String> prefixes) implements NamespaceContext {
        @Override
        public String getNamespaceURI(String prefix) {
            String uri = prefixes.get(prefix);
            return uri == null ? XMLConstants.NULL_NS_URI : uri;
        }

        @Override
        public String getPrefix(String namespaceURI) {
            return null;
        }

        @Override
        public Iterator<String> getPrefixes(String namespaceURI) {
            return prefixes.keySet().iterator();
        }
    }

    /** Turtle subset used by the citation module and the clause manifest. */
    static final class TurtleGraph {
        record Node(String iri, String lexical) {}

        private final Map<String, Map<String, List<Node>>> triples = new LinkedHashMap<>();

        List<String> subjects() {
            return List.copyOf(triples.keySet());
        }

        List<Node> values(String subject, String predicate) {
            Map<String, List<Node>> predicates = triples.get(subject);
            if (predicates == null) return List.of();
            return predicates.getOrDefault(predicate, List.of());
        }

        private void add(String subject, String predicate, Node object) {
            triples.computeIfAbsent(subject, key -> new LinkedHashMap<>())
                    .computeIfAbsent(predicate, key -> new ArrayList<>())
                    .add(object);
        }

        static TurtleGraph parse(String text) {
            Parser parser = new Parser(text);
            parser.parse();
            return parser.graph;
        }

        private static final class Parser {
            private final String text;
            private final TurtleGraph graph = new TurtleGraph();
            private final Map<String, String> prefixes = new LinkedHashMap<>();
            private int i;

            Parser(String text) {
                this.text = text;
            }

            void parse() {
                skip();
                while (i < text.length()) {
                    if (keyword("@prefix")) directivePrefix();
                    else if (keyword("@base")) directiveBase();
                    else statement();
                    skip();
                }
            }

            private void directivePrefix() {
                i += "@prefix".length();
                skip();
                String token = word();
                if (!token.endsWith(":")) throw error("bad prefix " + token);
                skip();
                expect('<');
                String iri = iriBody();
                expect('>');
                skip();
                expect('.');
                prefixes.put(token.substring(0, token.length() - 1), iri);
            }

            private void directiveBase() {
                i += "@base".length();
                skip();
                expect('<');
                iriBody();
                expect('>');
                skip();
                expect('.');
            }

            private void statement() {
                String subject = iriTerm();
                skip();
                while (true) {
                    String predicate = keyword("a") ? rdfType() : iriTerm();
                    skip();
                    while (true) {
                        graph.add(subject, predicate, object());
                        skip();
                        if (consume(',')) {
                            skip();
                            continue;
                        }
                        break;
                    }
                    if (consume(';')) {
                        skip();
                        if (peek('.')) break;
                        continue;
                    }
                    break;
                }
                expect('.');
            }

            private String rdfType() {
                i += 1;
                return RDF_TYPE;
            }

            private TurtleGraph.Node object() {
                if (peek('<')) return new Node(iriTerm(), null);
                if (peek('"') || peek('\'')) return literal();
                if (keyword("true")) {
                    i += 4;
                    return new Node(null, "true");
                }
                if (keyword("false")) {
                    i += 5;
                    return new Node(null, "false");
                }
                return new Node(iriTerm(), null);
            }

            private Node literal() {
                String lexical;
                if (text.startsWith("\"\"\"", i) || text.startsWith("'''", i)) {
                    String delimiter = text.substring(i, i + 3);
                    i += 3;
                    int end = text.indexOf(delimiter, i);
                    if (end < 0) throw error("unterminated string");
                    lexical = text.substring(i, end);
                    i = end + 3;
                } else {
                    char quote = text.charAt(i);
                    i++;
                    StringBuilder body = new StringBuilder();
                    while (i < text.length() && text.charAt(i) != quote) {
                        if (text.charAt(i) == '\\') {
                            body.append(escaped());
                        } else {
                            body.append(text.charAt(i));
                            i++;
                        }
                    }
                    expect(quote);
                    lexical = body.toString();
                }
                skip();
                if (consume('^')) {
                    expect('^');
                    iriTerm();
                } else if (consume('@')) {
                    word();
                }
                return new Node(null, lexical);
            }

            private char escaped() {
                i++;
                if (i >= text.length()) throw error("bad escape");
                char code = text.charAt(i);
                i++;
                return switch (code) {
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    case '\\', '"', '\'' -> code;
                    default -> throw error("bad escape");
                };
            }

            private String iriTerm() {
                skip();
                if (consume('<')) {
                    String iri = iriBody();
                    expect('>');
                    return iri;
                }
                String token = word();
                int colon = token.indexOf(':');
                if (colon < 0) throw error("expected an IRI, got " + token);
                String prefix = token.substring(0, colon);
                String local = token.substring(colon + 1);
                String base = prefixes.get(prefix);
                if (base == null) throw error("unknown prefix " + prefix);
                return base + local;
            }

            private String iriBody() {
                StringBuilder iri = new StringBuilder();
                while (i < text.length() && text.charAt(i) != '>') {
                    if (text.charAt(i) == '\\') iri.append(escaped());
                    else iri.append(text.charAt(i++));
                }
                return iri.toString();
            }

            private String word() {
                int start = i;
                while (i < text.length()) {
                    char c = text.charAt(i);
                    if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == ':' || c == '.') i++;
                    else break;
                }
                if (start == i) throw error("expected a name");
                return text.substring(start, i);
            }

            private boolean keyword(String token) {
                if (!text.startsWith(token, i)) return false;
                int next = i + token.length();
                if (next < text.length()) {
                    char c = text.charAt(next);
                    if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == ':' || c == '.') return false;
                }
                return true;
            }

            private void skip() {
                while (i < text.length()) {
                    char c = text.charAt(i);
                    if (c == '#') {
                        while (i < text.length() && text.charAt(i) != '\n') i++;
                    } else if (Character.isWhitespace(c)) {
                        i++;
                    } else {
                        break;
                    }
                }
            }

            private boolean peek(char c) {
                return i < text.length() && text.charAt(i) == c;
            }

            private boolean consume(char c) {
                if (!peek(c)) return false;
                i++;
                return true;
            }

            private void expect(char c) {
                if (!consume(c)) throw error("expected " + c);
            }

            private IllegalStateException error(String message) {
                int line = 1;
                for (int k = 0; k < i && k < text.length(); k++) {
                    if (text.charAt(k) == '\n') line++;
                }
                return fail(message + " at line " + line);
            }
        }
    }
}
