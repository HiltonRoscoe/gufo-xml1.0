package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 2. Documents and the common syntactic constructs.
 * The executable questions are the {@link com.hiltonroscoe.gufo.harness.gate.CqSpec} records below.
 * The catalog is {@code cq/documents-cq.ttl}.
 */
class DocumentsGateTest {

    static boolean allFilesPresent() {
        return Files.isRegularFile(OntologyLayout.ont("documents.ttl"))
                && Files.isRegularFile(OntologyLayout.ont("documents-abox.ttl"))
                && Files.isRegularFile(OntologyLayout.MANIFEST);
    }

    @Test
    @EnabledIf("allFilesPresent")
    void documentsModulePassesGate() throws Exception {
        var cqs = List.of(
                new CqSpec("declaration-is-version-1-0", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:memoXmlDecl xml1:hasVersion xml1:version1_0 }
                        """, 1),
                new CqSpec("legal-pi-has-target", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:memoPi xml1:hasTarget xml1:styleTarget }
                        """, 1),
                new CqSpec("reserved-target-is-not-a-pi-target", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:xmlTarget a xml1:PITarget }
                        """, 0),
                new CqSpec("comment-is-not-character-data", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:memoComment a xml1:CharacterData }
                        """, 0),
                new CqSpec("pi-target-disjoint-from-reserved", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX owl: <http://www.w3.org/2002/07/owl#>
                        ASK WHERE { xml1:PITarget owl:disjointWith xml1:ReservedXmlTarget }
                        """, 1)
        );
        var support = OntologyLayout.support("foundational-abox");
        var gate = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(OntologyLayout.ont("documents.ttl"), OntologyLayout.ont("documents-abox.ttl")),
                support, OntologyLayout.shapes(), cqs, OntologyLayout.coverage("P2"));
        var result = gate.run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
