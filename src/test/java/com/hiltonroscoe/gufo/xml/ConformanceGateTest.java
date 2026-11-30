package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 5. Conformance, references, orphaned character classes, and errata.
 * The executable questions are the {@link com.hiltonroscoe.gufo.harness.gate.CqSpec} records below.
 * The catalog is {@code cq/conformance-cq.ttl}.
 */
class ConformanceGateTest {

    static boolean allFilesPresent() {
        return Files.isRegularFile(OntologyLayout.ont("conformance.ttl"))
                && Files.isRegularFile(OntologyLayout.ont("conformance-abox.ttl"))
                && Files.isRegularFile(OntologyLayout.MANIFEST);
    }

    @Test
    @EnabledIf("allFilesPresent")
    void conformanceModulePassesGate() throws Exception {
        var cqs = List.of(
                new CqSpec("s01-amends-the-recommendation", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:ErratumS01 xml1:amends xml1:XML10FifthEdition }
                        """, 1),
                CqSpec.inconsistency("s01-is-not-in-force", """
                        @prefix xml1: <https://hiltonroscoe.com/ns/gufo/xml#> .
                        @prefix owl: <http://www.w3.org/2002/07/owl#> .
                        xml1:inForce a owl:DatatypeProperty .
                        xml1:ErratumS01 xml1:inForce true .
                        """),
                CqSpec.inconsistency("erratum-is-not-the-recommendation", """
                        @prefix xml1: <https://hiltonroscoe.com/ns/gufo/xml#> .
                        xml1:ErratumS01 a xml1:Recommendation .
                        """),
                CqSpec.disjoint(
                        "validating-is-not-non-validating",
                        "https://hiltonroscoe.com/ns/gufo/xml#ValidatingProcessor",
                        "https://hiltonroscoe.com/ns/gufo/xml#NonValidatingProcessor"),
                new CqSpec("iso-8879-is-cited", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:refISO8879 a xml1:ReferencedDocument }
                        """, 1),
                new CqSpec("letter-production-is-orphaned", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:GS_Letter a xml1:OrphanedNameCharacterClass }
                        """, 1),
                CqSpec.inconsistency("specification-document-is-not-a-kind", """
                        @prefix xml1: <https://hiltonroscoe.com/ns/gufo/xml#> .
                        @prefix gufo: <http://purl.org/nemo/gufo#> .
                        xml1:SpecificationDocument a gufo:Kind .
                        """),
                new CqSpec("recommendation-specializes-markup", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:SpecificationDocument a gufo:SubKind .
                            xml1:SpecificationDocument rdfs:subClassOf markup:NormativePublication .
                            xml1:Recommendation rdfs:subClassOf markup:Recommendation .
                            xml1:Erratum rdfs:subClassOf markup:Erratum .
                        }
                        """, 1),
                new CqSpec("fifth-edition-is-shared-individual", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        PREFIX owl: <http://www.w3.org/2002/07/owl#>
                        ASK WHERE {
                            {
                                xml1:XML10FifthEdition owl:sameAs markup:xml10FifthEdition
                            } UNION {
                                markup:xml10FifthEdition owl:sameAs xml1:XML10FifthEdition
                            }
                        }
                        """, 1),
                new CqSpec("referenced-document-is-a-role", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX owl: <http://www.w3.org/2002/07/owl#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:ReferencedDocument a gufo:Role .
                            xml1:ReferencedDocument rdfs:subClassOf markup:NormativePublication .
                            FILTER NOT EXISTS { xml1:ReferencedDocument a gufo:Kind }
                            {
                                xml1:ReferencedDocument owl:equivalentClass markup:ReferencedPublication
                            } UNION {
                                markup:ReferencedPublication owl:equivalentClass xml1:ReferencedDocument
                            }
                        }
                        """, 1),
                new CqSpec("validating-processor-is-a-role", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:ValidatingProcessor a gufo:Role .
                            xml1:NonValidatingProcessor a gufo:Role .
                            xml1:ValidatingProcessor rdfs:subClassOf xml1:XMLProcessor .
                            xml1:NonValidatingProcessor rdfs:subClassOf xml1:XMLProcessor .
                            FILTER NOT EXISTS { xml1:ValidatingProcessor a gufo:SubKind }
                            FILTER NOT EXISTS { xml1:NonValidatingProcessor a gufo:SubKind }
                            FILTER NOT EXISTS { xml1:ValidatingProcessor rdfs:subClassOf xml1:NonValidatingProcessor }
                            FILTER NOT EXISTS { xml1:NonValidatingProcessor rdfs:subClassOf xml1:ValidatingProcessor }
                        }
                        """, 1),
                new CqSpec("document-without-dtd-is-not-valid", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE {
                            xml1:noDtdDoc a xml1:Document .
                            xml1:ValidDocument a gufo:Role .
                            xml1:ValidDocument rdfs:subClassOf xml1:Document .
                            FILTER NOT EXISTS { xml1:noDtdDoc a xml1:ValidDocument }
                            FILTER NOT EXISTS { xml1:ValidDocument a gufo:SubKind }
                            FILTER NOT EXISTS { xml1:Document rdfs:subClassOf xml1:ValidDocument }
                            FILTER NOT EXISTS { ?dtd a xml1:DTD . ?dtd xml1:declares xml1:noDtdDocType }
                        }
                        """, 1),
                new CqSpec("iso-8879-is-shared-individual", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX markup: <https://hiltonroscoe.com/ns/gufo/markup#>
                        PREFIX owl: <http://www.w3.org/2002/07/owl#>
                        ASK WHERE {
                            {
                                xml1:refISO8879 owl:sameAs markup:iso8879
                            } UNION {
                                markup:iso8879 owl:sameAs xml1:refISO8879
                            }
                            {
                                xml1:refISO10744 owl:sameAs markup:iso10744
                            } UNION {
                                markup:iso10744 owl:sameAs xml1:refISO10744
                            }
                        }
                        """, 1)
        );
        var support = OntologyLayout.support(
                "documents", "logical", "physical",
                "foundational-abox", "documents-abox", "logical-abox", "physical-abox");
        var gate = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(OntologyLayout.ont("conformance.ttl"), OntologyLayout.ont("conformance-abox.ttl")),
                support, OntologyLayout.shapes(), cqs, OntologyLayout.coverage("P5"));
        var result = gate.run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
