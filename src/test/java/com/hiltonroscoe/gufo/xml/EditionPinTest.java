package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.xml.extract.SpecExtractor;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pinned recommendation and errata are the source of every production, constraint, and erratum id. */
class EditionPinTest {

    private static final Pattern COMMENT = Pattern.compile("(?s)<!--.*?-->");
    private static final Pattern PROD_NUM = Pattern.compile("<prod\\b[^>]*\\bnum\\s*=\\s*['\"]([^'\"]+)['\"]");
    private static final Pattern NOTE_ID = Pattern.compile("<(?:wfc|vc)note\\b[^>]*\\bid\\s*=\\s*['\"]([^'\"]+)['\"]");
    private static final Pattern CLAUSE_NUMBER = Pattern.compile("cov:clauseNumber\\s+\"([^\"]+)\"");
    private static final String SGML_IMPORT = "<https://hiltonroscoe.com/ns/gufo/sgml#>";

    @Test
    void pinnedDocumentsDriveClauseNumbers() throws Exception {
        var root = OntologyLayout.ROOT;
        var xml = stripComments(Files.readString(root.resolve("references/REC-xml-20081126.xml"), StandardCharsets.UTF_8));
        var errata = Files.readString(root.resolve("references/xml-V10-5e-errata.html"), StandardCharsets.UTF_8);

        var productions = ids(PROD_NUM, xml);
        // [1]–[89] with gaps [33]–[38] and [79], plus [4a], [28a], and [28b].
        assertEquals(85, productions.size());
        assertFalse(productions.contains("ExternalDef"));
        assertTrue(productions.contains("4a"));
        assertTrue(productions.contains("28a"));
        assertTrue(productions.contains("28b"));
        assertFalse(productions.contains("79"));

        var notes = ids(NOTE_ID, xml);
        long wfcCount = notes.stream().filter(id -> isWfc(xml, id)).count();
        assertEquals(12L, wfcCount);
        assertEquals(26L, notes.size() - wfcCount);

        assertTrue(errata.contains("id=\"S01\""));
        assertTrue(errata.contains("id=\"E01\""));

        var clauseNumbers = clauseNumbers(root);
        for (String num : productions) {
            assertTrue(clauseNumbers.contains("NT-" + num), "missing production NT-" + num);
        }
        for (String id : notes) {
            String key = (isWfc(xml, id) ? "WFC-" : "VC-") + id;
            assertTrue(clauseNumbers.contains(key), "missing constraint " + key);
        }
        assertTrue(clauseNumbers.contains("ERR-S01"));
        assertTrue(clauseNumbers.contains("ERR-E01"));

        try (Stream<Path> paths = Files.list(root.resolve("ontology"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".ttl")).toList()) {
                String name = path.getFileName().toString();
                if (name.startsWith("alignment-sgml")) continue;
                String text = Files.readString(path, StandardCharsets.UTF_8);
                assertFalse(text.contains(SGML_IMPORT), name + " imports the SGML ontology");
            }
        }
    }

    @Test
    void extractorWritesGitignoredText() throws Exception {
        var root = OntologyLayout.ROOT;
        SpecExtractor.extract(root);
        var rec = Files.readString(root.resolve("extracted/REC-xml-20081126.txt"), StandardCharsets.UTF_8);
        var errata = Files.readString(root.resolve("extracted/xml-V10-5e-errata.txt"), StandardCharsets.UTF_8);
        assertTrue(rec.contains("Well-Formed XML Documents"));
        assertTrue(rec.contains("NameStartChar"));
        assertFalse(rec.contains("<prod"));
        assertTrue(errata.contains("S01"));
        assertTrue(errata.contains("E01"));
    }

    private static String stripComments(String xml) {
        return COMMENT.matcher(xml).replaceAll("");
    }

    private static Set<String> ids(Pattern pattern, String text) {
        var found = new HashSet<String>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) found.add(matcher.group(1));
        return found;
    }

    private static boolean isWfc(String xml, String id) {
        return xml.contains("<wfcnote id=\"" + id + "\"") || xml.contains("<wfcnote id='" + id + "'");
    }

    private static Set<String> clauseNumbers(Path root) throws Exception {
        var found = new HashSet<String>();
        try (Stream<Path> paths = Files.walk(root.resolve("ontology"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".ttl")).toList()) {
                String name = path.getFileName().toString();
                if (name.equals("clauses.ttl") || name.equals("coverage.ttl") || name.equals("smoke-test.ttl")) {
                    continue;
                }
                if (name.startsWith("alignment-sgml")) continue;
                Matcher matcher = CLAUSE_NUMBER.matcher(Files.readString(path, StandardCharsets.UTF_8));
                while (matcher.find()) found.add(matcher.group(1));
            }
        }
        return found;
    }
}
