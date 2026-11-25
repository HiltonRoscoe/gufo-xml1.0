package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 1. Spine, powertypes, and the negative probe that an application is not a processor.
 * The executable questions are the {@link com.hiltonroscoe.gufo.harness.gate.CqSpec} records below.
 * The catalog is {@code cq/foundational-cq.ttl}.
 */
class FoundationalGateTest {

    static boolean allFilesPresent() {
        return Files.isRegularFile(OntologyLayout.ont("foundational.ttl"))
                && Files.isRegularFile(OntologyLayout.ont("foundational-abox.ttl"))
                && Files.isRegularFile(OntologyLayout.MANIFEST)
                && Files.isRegularFile(OntologyLayout.COVERAGE);
    }

    @Test
    @EnabledIf("allFilesPresent")
    void foundationalModulePassesGate() throws Exception {
        var cqs = List.of(
                new CqSpec("document-is-object", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Document rdfs:subClassOf* gufo:Object }
                        """, 1),
                new CqSpec("attribute-is-mode", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Attribute rdfs:subClassOf* gufo:IntrinsicMode }
                        """, 1),
                new CqSpec("element-type-categorizes", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        ASK WHERE { xml1:ElementType gufo:categorizes xml1:Element }
                        """, 1),
                new CqSpec("memo-both-facets", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:memo a xml1:ElementType .
                            xml1:memo rdfs:subClassOf xml1:Element .
                        }
                        """, 1),
                new CqSpec("dtd-declares-element-type", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        SELECT ?et WHERE {
                            xml1:memoDtd xml1:declares ?et .
                            ?et a xml1:ElementType .
                        }
                        """, 1),
                new CqSpec("memo-document", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        SELECT ?doc WHERE {
                            ?doc a xml1:memoDocType .
                            ?doc a xml1:Document .
                        }
                        """, 1),
                new CqSpec("parse-brings-conformance", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        ASK WHERE {
                            ?p a xml1:Parse .
                            ?c a xml1:Conformance .
                            ?p gufo:broughtAbout ?c .
                        }
                        """, 1),
                new CqSpec("two-powertypes", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        SELECT ?c WHERE {
                            ?c gufo:categorizes ?base .
                            FILTER(STRSTARTS(STR(?c), "https://hiltonroscoe.com/ns/gufo/xml#"))
                        }
                        """, 2),
                new CqSpec("application-is-not-processor", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Application rdfs:subClassOf xml1:XMLProcessor }
                        """, 0),
                new CqSpec("element-is-not-event", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Element rdfs:subClassOf* gufo:Event }
                        """, 0),
                new CqSpec("validity-constraint-is-markup-constraint", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:ValidityConstraint rdfs:subClassOf markup:Constraint .
                            xml1:WellFormednessConstraint rdfs:subClassOf markup:Constraint .
                        }
                        """, 1),
                new CqSpec("error-is-a-violation", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:Error rdfs:subClassOf markup:Violation .
                            xml1:Error a gufo:SituationType .
                            xml1:FatalError rdfs:subClassOf xml1:Error .
                            xml1:FatalError a gufo:SituationType .
                        }
                        """, 1),
                new CqSpec("attribute-value-inheres-in-attribute", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:AttributeValue a gufo:Kind .
                            xml1:AttributeValue rdfs:subClassOf gufo:Quality .
                            xml1:memoIdValue xml1:isValueOf xml1:memoId .
                            xml1:memoId xml1:isAttributeOf xml1:memoEl .
                        }
                        """, 1),
                new CqSpec("has-parent-is-component", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:hasParent rdfs:subPropertyOf gufo:isComponentOf }
                        """, 1)
        );
        var result = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(OntologyLayout.ont("foundational.ttl"), OntologyLayout.ont("foundational-abox.ttl")),
                OntologyLayout.support(),
                OntologyLayout.shapes(),
                cqs,
                OntologyLayout.coverage("P1")).run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
