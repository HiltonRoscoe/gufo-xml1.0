package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 4. Entities, the treatment table, and the document entity.
 * The executable questions are the {@link com.hiltonroscoe.gufo.harness.gate.CqSpec} records below.
 * The catalog is {@code cq/physical-cq.ttl}.
 */
class PhysicalGateTest {

    static boolean allFilesPresent() {
        return Files.isRegularFile(OntologyLayout.ont("physical.ttl"))
                && Files.isRegularFile(OntologyLayout.ont("physical-abox.ttl"))
                && Files.isRegularFile(OntologyLayout.MANIFEST);
    }

    @Test
    @EnabledIf("allFilesPresent")
    void physicalModulePassesGate() throws Exception {
        var cqs = List.of(
                new CqSpec("one-document-entity", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        SELECT ?e WHERE { xml1:memoDoc xml1:hasDocumentEntity ?e }
                        """, 1),
                CqSpec.inconsistency("document-entity-has-no-name", """
                        @prefix xml1: <https://hiltonroscoe.com/ns/gufo/xml#> .
                        @prefix owl: <http://www.w3.org/2002/07/owl#> .
                        xml1:hasEntityName a owl:DatatypeProperty .
                        xml1:memoEntity xml1:hasEntityName "memo" .
                        """),
                new CqSpec("five-predefined", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        SELECT ?e WHERE { ?e a xml1:PredefinedEntity }
                        """, 5),
                CqSpec.inconsistency("unparsed-is-not-parsed", """
                        @prefix xml1: <https://hiltonroscoe.com/ns/gufo/xml#> .
                        xml1:pic a xml1:ParsedEntity .
                        """),
                new CqSpec("content-parameter-is-not-recognized", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE {
                            xml1:Rule_Content_Parameter xml1:appliesTreatment xml1:TreatmentNotRecognized
                        }
                        """, 1),
                new CqSpec("twenty-five-rules", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        SELECT ?r WHERE { ?r a xml1:TreatmentRule }
                        """, 25)
        );
        var support = OntologyLayout.support(
                "documents", "logical", "foundational-abox", "documents-abox", "logical-abox");
        var gate = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(OntologyLayout.ont("physical.ttl"), OntologyLayout.ont("physical-abox.ttl")),
                support, OntologyLayout.shapes(), cqs, OntologyLayout.coverage("P4"));
        var result = gate.run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
