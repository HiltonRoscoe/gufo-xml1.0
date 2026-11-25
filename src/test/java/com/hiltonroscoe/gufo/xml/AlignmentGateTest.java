package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import com.hiltonroscoe.gufo.harness.gate.SupportOntology;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Alignment gate. The only load that imports gUFO-SGML.
 * A positive answer keeps the memo an XML document that aligns with an SGML document.
 * A negative answer refuses the subclass.
 * The executable questions are the {@link com.hiltonroscoe.gufo.harness.gate.CqSpec} records below.
 * The catalog is {@code cq/alignment-sgml-cq.ttl}.
 */
class AlignmentGateTest {

    private static final Path SGML = OntologyLayout.ROOT.resolve("../gufo-sgml/ontology/foundational.ttl").normalize();

    @Test
    void alignmentDoesNotImportSgmlConstraints() throws Exception {
        assertTrue(Files.isRegularFile(SGML), "sibling SGML foundational ontology is required");
        var cqs = List.of(
                new CqSpec("memo-is-xml-and-aligned", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX sgml: <https://hiltonroscoe.com/ns/gufo/sgml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:memoDoc a xml1:memoDocType .
                            xml1:memoDocType rdfs:subClassOf xml1:Document .
                            xml1:Document markup:alignsWith sgml:SGMLDocument .
                        }
                        """, 1),
                new CqSpec("element-aligns-with-element", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX sgml: <https://hiltonroscoe.com/ns/gufo/sgml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        ASK WHERE { xml1:Element markup:alignsWith sgml:Element }
                        """, 1),
                new CqSpec("memo-is-not-an-sgml-document", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX sgml: <https://hiltonroscoe.com/ns/gufo/sgml#>
                        ASK WHERE { xml1:memoDoc a sgml:SGMLDocument }
                        """, 0),
                new CqSpec("document-is-not-subclass-of-sgml-document", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX sgml: <https://hiltonroscoe.com/ns/gufo/sgml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Document rdfs:subClassOf sgml:SGMLDocument }
                        """, 0),
                new CqSpec("element-is-not-subclass-of-sgml-element", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX sgml: <https://hiltonroscoe.com/ns/gufo/sgml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Element rdfs:subClassOf sgml:Element }
                        """, 0),
                new CqSpec("no-sgml-declaration-on-the-document", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX sgml: <https://hiltonroscoe.com/ns/gufo/sgml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Document rdfs:subClassOf sgml:SGMLDeclaration }
                        """, 0)
        );
        var support = new ArrayList<>(OntologyLayout.support("foundational-abox"));
        support.add(new SupportOntology("https://hiltonroscoe.com/ns/gufo/sgml#", SGML));
        var gate = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(OntologyLayout.ont("alignment-sgml.ttl"), OntologyLayout.ont("alignment-sgml-abox.ttl")),
                support, OntologyLayout.shapes(), cqs, null);
        var result = gate.run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
