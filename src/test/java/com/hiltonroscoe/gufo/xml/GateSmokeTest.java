package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.gate.CqSpec;
import com.hiltonroscoe.gufo.harness.gate.Gate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Phase 0. The gate runs on a one-class ontology that imports gUFO and not SGML. */
class GateSmokeTest {

    private static final Path ONTOLOGY = OntologyLayout.ont("smoke-test.ttl");

    static boolean allFilesPresent() {
        return Files.isRegularFile(ONTOLOGY);
    }

    @Test
    @EnabledIf("allFilesPresent")
    void smokeTestModulePassesGate() throws Exception {
        var cqs = List.of(
                new CqSpec("cq1", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>
                        ASK WHERE { xml1:Element rdfs:subClassOf gufo:Object }
                        """, 1),
                new CqSpec("cq2", """
                        PREFIX xml1: <https://hiltonroscoe.com/ns/gufo/xml#>
                        PREFIX gufo: <http://purl.org/nemo/gufo#>
                        SELECT ?c WHERE {
                            ?c a gufo:Kind .
                            FILTER(STRSTARTS(STR(?c), "https://hiltonroscoe.com/ns/gufo/xml#"))
                        }
                        """, 1)
        );
        var result = Gate.withGufo(
                OntologyLayout.ONTOLOGY_IRI,
                List.of(ONTOLOGY),
                OntologyLayout.GUFO,
                List.of(OntologyLayout.GUFO_SHAPES),
                cqs,
                null).run();
        System.out.println(result.report());
        assertTrue(result.passed(), result.report());
    }
}
