package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import com.hiltonroscoe.gufo.harness.gate.PublicationTransform;
import com.hiltonroscoe.gufo.harness.gate.SupportOntology;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Full import closure, global coverage, and the publication guard. Alignment is separate. */
class IntegrationGateTest {

    private static final List<String> MODULES = List.of(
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
            "appendices-abox.ttl"
    );

    @Test
    void integratedOntologyPassesGate() throws Exception {
        var files = new ArrayList<Path>();
        for (String name : MODULES) {
            var path = OntologyLayout.ont(name);
            assertTrue(Files.isRegularFile(path), path.toString());
            files.add(path);
        }
        var cqs = List.of(
                new CqSpec("memo-has-child-and-entity", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE {
                            xml1:memoDoc xml1:hasDocumentElement xml1:memoEl .
                            xml1:pEl xml1:hasParent xml1:memoEl .
                            xml1:memoDoc xml1:hasDocumentEntity xml1:memoEntity .
                        }
                        """, 1),
                new CqSpec("parse-brings-conformance", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        ASK WHERE { xml1:memoParse gufo:broughtAbout xml1:memoConformance }
                        """, 1),
                new CqSpec("application-is-not-processor", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Application rdfs:subClassOf xml1:XMLProcessor }
                        """, 0),
                new CqSpec("s01-remains-out-of-force", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:ErratumS01 xml1:inForce true }
                        """, 0),
                new CqSpec("core-does-not-type-memo-as-sgml", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX sgml: <https://hiltonroscoe.com/ns/gufo/sgml#>
                        ASK WHERE { xml1:memoDoc a sgml:SGMLDocument }
                        """, 0)
        );
        var gate = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                files,
                List.of(
                        new SupportOntology("http://purl.org/nemo/gufo#", OntologyLayout.GUFO),
                        new SupportOntology("https://hiltonroscoe.com/ns/gufo/markup#", OntologyLayout.MARKUP)),
                OntologyLayout.shapes(),
                cqs,
                OntologyLayout.coverage(null));
        var result = gate.run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());

        try (Stream<Path> paths = Files.list(OntologyLayout.ROOT.resolve("ontology"))) {
            var published = paths.filter(p -> p.getFileName().toString().endsWith(".ttl")).toList();
            assertEquals(0, PublicationTransform.countSpecQuotes(OntologyLayout.SPEC_QUOTE, published));
        }
    }
}
