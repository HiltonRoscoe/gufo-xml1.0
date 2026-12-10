package com.hiltonroscoe.gufo.xml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Digest and locator gate for the Fifth Edition pins. Not a reasoner run. */
class SourceTraceGateTest {

    private static final Path ROOT = Path.of(System.getProperty("project.root", ".")).toAbsolutePath().normalize();
    private static final String XML = "https://hiltonroscoe.com/ns/gufo/xml#";

    @Test
    void fifthEditionCachesMatchAndSectionLocatorsResolve() throws Exception {
        SourceTrace.Result result = SourceTrace.check(
                ROOT,
                ROOT.resolve("ontology/references.ttl"),
                ROOT.resolve("ontology/clauses.ttl"));
        assertTrue(result.missingCaches().isEmpty(), result.missingCaches().toString());
        assertEquals(Map.of(
                XML + "Clause-1", "element(sec-intro)",
                XML + "Clause-2", "element(sec-documents)",
                XML + "Clause-3", "element(sec-logical-struct)",
                XML + "Clause-4", "element(sec-physical-struct)",
                XML + "Clause-5", "element(sec-conformance)",
                XML + "Clause-6", "element(sec-notation)"
        ), result.locators());
        String references = Files.readString(ROOT.resolve("ontology/references.ttl"));
        assertTrue(references.contains(
                "cit:canonicalUrl \"https://www.w3.org/TR/2008/REC-xml-20081126/\"^^xsd:anyURI"));
        assertTrue(references.contains("cit:evaluationCopy true"));
        assertTrue(references.contains("cit:evaluationCopy false"));
        assertFalse(references.contains("specQuote"));
        assertFalse(Files.readString(ROOT.resolve("ontology/clauses.ttl")).contains("specQuote"));
    }

    @Test
    void missingCacheIsNotADigestFailure(@TempDir Path root) throws Exception {
        write(root.resolve("ontology/references.ttl"), source("""
                ex:pin
                    cit:sourceDigest "sha256:0000000000000000000000000000000000000000000000000000000000000000" ;
                    cit:cachePath "references/absent.xml" ;
                    cit:mediaType "application/xml" ;
                    cit:evaluationCopy false .
                ex:pub cit:hasSource ex:pin .
                """));
        write(root.resolve("ontology/clauses.ttl"), clauses(""));
        SourceTrace.Result result = SourceTrace.check(
                root,
                root.resolve("ontology/references.ttl"),
                root.resolve("ontology/clauses.ttl"));
        assertEquals(java.util.List.of("references/absent.xml"), result.missingCaches());
    }

    @Test
    void presentCacheWithADifferentDigestFails(@TempDir Path root) throws Exception {
        write(root.resolve("references/pin.xml"), "<root/>");
        write(root.resolve("ontology/references.ttl"), source("""
                ex:pin
                    cit:sourceDigest "sha256:0000000000000000000000000000000000000000000000000000000000000000" ;
                    cit:cachePath "references/pin.xml" ;
                    cit:mediaType "application/xml" ;
                    cit:evaluationCopy false .
                ex:pub cit:hasSource ex:pin .
                """));
        write(root.resolve("ontology/clauses.ttl"), clauses(""));
        assertThrows(IllegalStateException.class, () -> SourceTrace.check(
                root,
                root.resolve("ontology/references.ttl"),
                root.resolve("ontology/clauses.ttl")));
    }

    @Test
    void locatorMustReturnOneElement(@TempDir Path root) throws Exception {
        String xml = """
                <?xml version="1.0"?>
                <root>
                  <div1 id="sec-logical-struct"/>
                  <div1 id="other"/>
                  <pair id="twice"/>
                  <pair id="twice"/>
                </root>
                """;
        write(root.resolve("references/pin.xml"), xml);
        String digest = "sha256:" + SourceTrace.sha256(root.resolve("references/pin.xml"));
        write(root.resolve("ontology/references.ttl"), source("""
                ex:pin
                    cit:sourceDigest "%s" ;
                    cit:cachePath "references/pin.xml" ;
                    cit:mediaType "application/xml" ;
                    cit:evaluationCopy true .
                ex:pub cit:hasSource ex:pin .
                """.formatted(digest)));
        write(root.resolve("ontology/clauses.ttl"), clauses("""
                ex:One cit:locatedIn ex:pin ; cit:locator "element(sec-logical-struct)" .
                ex:ByPath cit:locatedIn ex:pin ; cit:locator "xpath(//div1[@id='other'])" .
                """));
        SourceTrace.Result result = SourceTrace.check(
                root,
                root.resolve("ontology/references.ttl"),
                root.resolve("ontology/clauses.ttl"));
        assertEquals("element(sec-logical-struct)", result.locators().get("https://example.test/ns#One"));
        assertEquals("xpath(//div1[@id='other'])", result.locators().get("https://example.test/ns#ByPath"));

        write(root.resolve("ontology/clauses.ttl"), clauses(
                "ex:None cit:locatedIn ex:pin ; cit:locator \"element(missing)\" .\n"));
        assertThrows(IllegalStateException.class, () -> SourceTrace.check(
                root, root.resolve("ontology/references.ttl"), root.resolve("ontology/clauses.ttl")));

        write(root.resolve("ontology/clauses.ttl"), clauses(
                "ex:Two cit:locatedIn ex:pin ; cit:locator \"element(twice)\" .\n"));
        assertThrows(IllegalStateException.class, () -> SourceTrace.check(
                root, root.resolve("ontology/references.ttl"), root.resolve("ontology/clauses.ttl")));

        write(root.resolve("ontology/clauses.ttl"), clauses(
                "ex:Many cit:locatedIn ex:pin ; cit:locator \"xpath(//div1)\" .\n"));
        assertThrows(IllegalStateException.class, () -> SourceTrace.check(
                root, root.resolve("ontology/references.ttl"), root.resolve("ontology/clauses.ttl")));

        write(root.resolve("ontology/clauses.ttl"), clauses(
                "ex:Bad cit:locatedIn ex:pin ; cit:locator \"line(1)\" .\n"));
        assertThrows(IllegalStateException.class, () -> SourceTrace.check(
                root, root.resolve("ontology/references.ttl"), root.resolve("ontology/clauses.ttl")));
    }

    @Test
    void htmlCopyCannotCarryALocator(@TempDir Path root) throws Exception {
        write(root.resolve("references/pin.html"), "<html/>");
        String digest = "sha256:" + SourceTrace.sha256(root.resolve("references/pin.html"));
        write(root.resolve("ontology/references.ttl"), source("""
                ex:pin
                    cit:sourceDigest "%s" ;
                    cit:cachePath "references/pin.html" ;
                    cit:mediaType "text/html" ;
                    cit:evaluationCopy true .
                ex:pub cit:hasSource ex:pin .
                """.formatted(digest)));
        write(root.resolve("ontology/clauses.ttl"), clauses(
                "ex:Clause cit:locatedIn ex:pin ; cit:locator \"element(title)\" .\n"));
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> SourceTrace.check(
                root, root.resolve("ontology/references.ttl"), root.resolve("ontology/clauses.ttl")));
        assertTrue(ex.getMessage().contains("not XML") || ex.getMessage().contains("non-XML"));
    }

    @Test
    void twoEvaluationCopiesFail(@TempDir Path root) throws Exception {
        write(root.resolve("references/a.xml"), "<a/>");
        write(root.resolve("references/b.xml"), "<b/>");
        String a = "sha256:" + SourceTrace.sha256(root.resolve("references/a.xml"));
        String b = "sha256:" + SourceTrace.sha256(root.resolve("references/b.xml"));
        write(root.resolve("ontology/references.ttl"), source("""
                ex:a
                    cit:sourceDigest "%s" ;
                    cit:cachePath "references/a.xml" ;
                    cit:mediaType "application/xml" ;
                    cit:evaluationCopy true .
                ex:b
                    cit:sourceDigest "%s" ;
                    cit:cachePath "references/b.xml" ;
                    cit:mediaType "application/xml" ;
                    cit:evaluationCopy true .
                ex:pub cit:hasSource ex:a , ex:b .
                """.formatted(a, b)));
        write(root.resolve("ontology/clauses.ttl"), clauses(""));
        assertThrows(IllegalStateException.class, () -> SourceTrace.check(
                root, root.resolve("ontology/references.ttl"), root.resolve("ontology/clauses.ttl")));
    }

    private static String source(String body) {
        return """
                @prefix ex: <https://example.test/ns#> .
                @prefix cit: <https://hiltonroscoe.com/ns/gufo/citation#> .
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                """ + body;
    }

    private static String clauses(String body) {
        return """
                @prefix ex: <https://example.test/ns#> .
                @prefix cit: <https://hiltonroscoe.com/ns/gufo/citation#> .
                """ + body;
    }

    private static void write(Path path, String text) throws Exception {
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
    }
}
