package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 6. Non-normative appendices. Appendix C is a design claim.
 * The executable questions are the {@link com.hiltonroscoe.gufo.harness.gate.CqSpec} records below.
 * The catalog is {@code cq/appendices-cq.ttl}.
 */
class AppendicesGateTest {

    static boolean allFilesPresent() {
        return Files.isRegularFile(OntologyLayout.ont("appendices.ttl"))
                && Files.isRegularFile(OntologyLayout.ont("appendices-abox.ttl"))
                && Files.isRegularFile(OntologyLayout.MANIFEST);
    }

    @Test
    @EnabledIf("allFilesPresent")
    void appendicesModulePassesGate() throws Exception {
        var cqs = List.of(
                new CqSpec("design-claim-cites-sgml", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:SgmlDesignClaim xml1:cites xml1:refISO8879 }
                        """, 1),
                new CqSpec("design-claim-cites-clark", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:SgmlDesignClaim xml1:cites xml1:refClark }
                        """, 1),
                new CqSpec("name-advice-is-not-the-name-production", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:SuggestedNamePractice rdfs:subClassOf xml1:Name }
                        """, 0),
                new CqSpec("autodetection-is-encoded", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX owl: <http://www.w3.org/2002/07/owl#>
                        ASK WHERE { xml1:EncodingAutodetection a owl:Class }
                        """, 1)
        );
        var support = OntologyLayout.support(
                "documents", "logical", "physical", "conformance",
                "foundational-abox", "documents-abox", "logical-abox",
                "physical-abox", "conformance-abox");
        var gate = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(OntologyLayout.ont("appendices.ttl"), OntologyLayout.ont("appendices-abox.ttl")),
                support, OntologyLayout.shapes(), cqs, OntologyLayout.coverage("P6"));
        var result = gate.run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
