package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 3. Elements, content models, attributes, and conditional sections.
 * The executable questions are the {@link com.hiltonroscoe.gufo.harness.gate.CqSpec} records below.
 * The catalog is {@code cq/logical-cq.ttl}.
 */
class LogicalGateTest {

    static boolean allFilesPresent() {
        return Files.isRegularFile(OntologyLayout.ont("logical.ttl"))
                && Files.isRegularFile(OntologyLayout.ont("logical-abox.ttl"))
                && Files.isRegularFile(OntologyLayout.MANIFEST);
    }

    @Test
    @EnabledIf("allFilesPresent")
    void logicalModulePassesGate() throws Exception {
        var cqs = List.of(
                new CqSpec("memo-content-is-a-sequence", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE {
                            xml1:memoElementDecl xml1:hasContentSpec xml1:memoContent .
                            xml1:memoContent xml1:hasRootGroup xml1:memoSeq .
                            xml1:memoSeq a xml1:Sequence .
                        }
                        """, 1),
                new CqSpec("two-particles", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        SELECT ?p WHERE { ?p xml1:partOf xml1:memoSeq }
                        """, 2),
                new CqSpec("empty-is-not-element-content", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:EmptyContent rdfs:subClassOf xml1:ElementContent }
                        """, 0),
                new CqSpec("br-is-empty", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:brDecl xml1:hasContentSpec xml1:brEmpty }
                        """, 1),
                new CqSpec("child-has-parent", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:pEl xml1:hasParent xml1:memoEl }
                        """, 1),
                new CqSpec("child-is-not-root", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        ASK WHERE { xml1:pEl a xml1:RootElement }
                        """, 0),
                new CqSpec("attribute-is-not-its-declaration", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Attribute rdfs:subClassOf xml1:AttributeDefinition }
                        """, 0)
        );
        var support = OntologyLayout.support(
                "documents", "foundational-abox", "documents-abox");
        var gate = new Gate(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(OntologyLayout.ont("logical.ttl"), OntologyLayout.ont("logical-abox.ttl")),
                support, OntologyLayout.shapes(), cqs, OntologyLayout.coverage("P3"));
        var result = gate.run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
