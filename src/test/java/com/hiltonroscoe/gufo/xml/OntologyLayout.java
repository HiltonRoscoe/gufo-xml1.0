package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.Bundled;
import com.hiltonroscoe.gufo.harness.gate.CoverageSpec;
import com.hiltonroscoe.gufo.harness.gate.SupportOntology;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Shared paths for the phase gates. */
final class OntologyLayout {

    static final String ONTOLOGY_IRI = "https://hiltonroscoe.com/ns/gufo/xml#";
    static final String SPEC_QUOTE = ONTOLOGY_IRI + "specQuote";
    static final Path ROOT = Path.of(System.getProperty("project.root", ".")).toAbsolutePath();
    static final Path GUFO = Bundled.gufoOntology();
    static final Path MARKUP = ROOT.resolve("../gufo-markup/ontology/foundational.ttl").normalize();
    static final Path MANIFEST = ont("clauses.ttl");
    static final Path COVERAGE = ont("coverage.ttl");
    static final Path GUFO_SHAPES = Bundled.gufoShapes();
    static final Path XML_SHAPES = shacl("xml-shapes.ttl");
    static final Path CYCLE_SHAPES = shacl("xml-cycle-shapes.ttl");

    static Path ont(String name) {
        return ROOT.resolve("ontology").resolve(name);
    }

    static Path shacl(String name) {
        return ROOT.resolve("tests/shacl").resolve(name);
    }

    static List<Path> shapes() {
        return List.of(GUFO_SHAPES, XML_SHAPES, CYCLE_SHAPES);
    }

    static CoverageSpec coverage(String phase) {
        return new CoverageSpec(MANIFEST, COVERAGE, null, null, phase);
    }

    /** gUFO, the XML spine, and each named module or A-box IRI. */
    static List<SupportOntology> support(String... locals) {
        var list = new ArrayList<SupportOntology>();
        list.add(new SupportOntology("http://purl.org/nemo/gufo#", GUFO));
        list.add(new SupportOntology("https://hiltonroscoe.com/ns/gufo/markup#", MARKUP));
        list.add(new SupportOntology("https://hiltonroscoe.com/ns/gufo/xml#", ont("foundational.ttl")));
        for (String local : locals) {
            list.add(new SupportOntology("https://hiltonroscoe.com/ns/gufo/xml#" + local, ont(local + ".ttl")));
        }
        return List.copyOf(list);
    }

    private OntologyLayout() {}
}
