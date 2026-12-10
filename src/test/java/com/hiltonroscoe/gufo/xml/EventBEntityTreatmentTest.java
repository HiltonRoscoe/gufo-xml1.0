package com.hiltonroscoe.gufo.xml;

import com.hiltonroscoe.gufo.harness.eventb.CamilleProject;
import com.hiltonroscoe.gufo.harness.eventb.EventBText;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The entity-treatment development lives with the physical module and is
 * unloaded by the spine. Camille text is the source. The test generates the
 * Rodin save and checks that. The nine treatment individuals stay in the module.
 */
class EventBEntityTreatmentTest {

    private static final Path ROOT = Path.of(System.getProperty("project.root", ".")).toAbsolutePath();
    private static Path project;

    @BeforeAll
    static void translateCamille() throws Exception {
        project = CamilleProject.generate(ROOT.resolve("eventb/entity-treatment"));
    }
    private static final String VOCABULARY = "https://hiltonroscoe.com/ns/gufo/eventb-coverage#";
    private static final List<String> NINE = List.of(
            "TreatmentNotRecognized",
            "TreatmentIncluded",
            "TreatmentIncludedIfValidating",
            "TreatmentForbidden",
            "TreatmentIncludedInLiteral",
            "TreatmentNotify",
            "TreatmentBypassed",
            "TreatmentIncludedAsPE",
            "TreatmentError");

    @Test
    void physicalModuleDoesNotImportTheEventBVocabulary() throws Exception {
        for (String file : List.of(
                "ontology/foundational.ttl",
                "ontology/physical.ttl",
                "ontology/physical-abox.ttl",
                "ontology/conformance.ttl",
                "ontology/coverage.ttl",
                "cq/physical-cq.ttl")) {
            String text = Files.readString(ROOT.resolve(file), StandardCharsets.UTF_8);
            assertFalse(text.contains(VOCABULARY), file + " names the Event-B coverage vocabulary");
            assertFalse(text.contains("eventb/"), file + " points at the Event-B directory");
        }
    }

    @Test
    void coverageRowsMatchTheRodinComponents() throws Exception {
        String registry = Files.readString(
                ROOT.resolve("eventb/entity-treatment-coverage.ttl"), StandardCharsets.UTF_8);
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#>"));
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#physical>"));

        Set<String> ids = EventBText.check(project, registry, "xml1:EventB-phys-");
        for (String id : List.of(
                "xml1:EventB-phys-context",
                "xml1:EventB-phys-treatment",
                "xml1:EventB-phys-table",
                "xml1:EventB-phys-resolve",
                "xml1:EventB-phys-include",
                "xml1:EventB-phys-forbid",
                "xml1:EventB-phys-glue",
                "xml1:EventB-phys-included",
                "xml1:EventB-phys-nine",
                "xml1:EventB-phys-rules",
                "xml1:EventB-phys-recursion",
                "xml1:EventB-phys-4_4_9")) {
            assertTrue(ids.contains(id), id);
        }
        assertFalse(ids.contains("xml1:EventB-4_4_4"), "the fatal-error row is a different registry");
    }

    @Test
    void contextDoesNotCopyTheNineTreatments() throws Exception {
        String context = Files.readString(project.resolve("XmlEntityTreatment.buc"), StandardCharsets.UTF_8);
        String abstraction = Files.readString(project.resolve("EntitySubstitution.bum"), StandardCharsets.UTF_8);
        String concrete = Files.readString(project.resolve("EntitySubstitution_effect.bum"), StandardCharsets.UTF_8);
        for (String name : NINE) {
            for (String text : List.of(context, abstraction, concrete)) {
                assertFalse(text.contains("org.eventb.core.identifier=\"" + name + "\""), name);
                assertFalse(text.contains("predicate=\"" + name), name);
                assertFalse(text.matches("(?s).*org\\.eventb\\.core\\.predicate=\"[^\"]*" + name + ".*"), name);
            }
        }
        assertTrue(context.contains("treatment∈ReferenceContext×ReferenceKind→EntityTreatment"));
        assertTrue(context.contains("including⊆EntityTreatment"));
        assertTrue(context.contains("forbidding⊆EntityTreatment"));
        assertTrue(context.contains("including∩forbidding=∅"));
        assertFalse(context.contains("Rule_"));
    }

    @Test
    void illFormedTableFormulaIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> EventBText.checkFragment("Broken.buc", """
                <?xml version="1.0" encoding="UTF-8"?>
                <org.eventb.core.contextFile version="3" org.eventb.core.configuration="org.eventb.core.fwd">
                  <org.eventb.core.carrierSet name="EntityTreatment" org.eventb.core.identifier="EntityTreatment"/>
                  <org.eventb.core.constant name="including" org.eventb.core.identifier="including"/>
                  <org.eventb.core.axiom name="bad" org.eventb.core.label="bad"
                      org.eventb.core.predicate="including⊆Nope" org.eventb.core.theorem="false"/>
                </org.eventb.core.contextFile>
                """));
    }

    @Test
    void includingSubstitutesAndForbiddingStops() throws Exception {
        Map<String, ElementSpec> concrete = components(project.resolve("EntitySubstitution_effect.bum"));
        assertEquals("phase=stopped⇔fatalError=TRUE", concrete.get("glue").predicate);
        assertEquals("phase=included⇔substituted=TRUE", concrete.get("includedGlue").predicate);
        assertEquals("resolve", concrete.get("include").refines);
        assertEquals("resolve", concrete.get("forbid").refines);

        State start = apply(new State(null, null, null), concrete.get("INITIALISATION").actions);
        assertEquals(new State("pending", false, false), start);

        Set<State> seen = new LinkedHashSet<>();
        ArrayDeque<State> pending = new ArrayDeque<>();
        pending.add(start);
        while (!pending.isEmpty()) {
            State state = pending.remove();
            if (!seen.add(state)) {
                continue;
            }
            assertTrue(glue(state), state.toString());
            for (String event : List.of("include", "forbid")) {
                if (!enabled(concrete.get(event), state)) {
                    continue;
                }
                pending.add(apply(state, concrete.get(event).actions));
            }
        }
        assertEquals(Set.of(
                new State("pending", false, false),
                new State("included", false, true),
                new State("stopped", true, false)), seen);
        assertFalse(enabled(concrete.get("include"), new State("stopped", true, false)));
        assertFalse(enabled(concrete.get("forbid"), new State("included", false, true)));
        assertTrue(enabled(concrete.get("include"), new State("pending", false, false)));
        assertTrue(enabled(concrete.get("forbid"), new State("pending", false, false)));
        assertTrue(concrete.get("include").guards.contains("t∈including"));
        assertTrue(concrete.get("forbid").guards.contains("t∈forbidding"));
        assertTrue(concrete.get("include").guards.contains("treatment(c↦k)=t"));
    }

    private static boolean glue(State state) {
        return (state.phase.equals("stopped") == state.fatalError)
                && (state.phase.equals("included") == state.substituted);
    }

    private static boolean enabled(ElementSpec event, State state) {
        for (String guard : event.guards) {
            if (guard.startsWith("phase=")) {
                if (!state.phase.equals(guard.substring("phase=".length()))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static State apply(State state, List<String> actions) {
        State current = state;
        for (String action : actions) {
            current = assign(current, action);
        }
        return current;
    }

    private static State assign(State state, String action) {
        if (action.startsWith("phase ≔ ")) {
            return new State(action.substring("phase ≔ ".length()), state.fatalError, state.substituted);
        }
        if (action.equals("fatalError ≔ FALSE")) {
            return new State(state.phase, false, state.substituted);
        }
        if (action.equals("fatalError ≔ TRUE")) {
            return new State(state.phase, true, state.substituted);
        }
        if (action.equals("substituted ≔ FALSE")) {
            return new State(state.phase, state.fatalError, false);
        }
        if (action.equals("substituted ≔ TRUE")) {
            return new State(state.phase, state.fatalError, true);
        }
        throw new AssertionError("unparsed action " + action);
    }

    private static Map<String, ElementSpec> components(Path file) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        Document document = factory.newDocumentBuilder().parse(file.toFile());
        Map<String, ElementSpec> specs = new LinkedHashMap<>();
        collect(document.getDocumentElement(), specs);
        return specs;
    }

    private static void collect(Element element, Map<String, ElementSpec> specs) {
        String label = element.getAttribute("org.eventb.core.label");
        String identifier = element.getAttribute("org.eventb.core.identifier");
        String name = !label.isBlank() ? label : identifier;
        if (!name.isBlank() && element.hasAttribute("org.eventb.core.predicate")) {
            specs.put(name, new ElementSpec(
                    element.getAttribute("org.eventb.core.predicate"), List.of(), List.of(), ""));
        } else if (!name.isBlank() && (element.getTagName().endsWith(".event")
                || element.getTagName().endsWith(".carrierSet")
                || element.getTagName().endsWith(".variable"))) {
            specs.put(name, eventSpec(element));
        }
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element nested) {
                collect(nested, specs);
            }
        }
    }

    private static ElementSpec eventSpec(Element event) {
        List<String> guards = new ArrayList<>();
        List<String> actions = new ArrayList<>();
        String refines = "";
        NodeList children = event.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (!(child instanceof Element nested)) {
                continue;
            }
            if (nested.getTagName().endsWith(".guard")) {
                guards.add(nested.getAttribute("org.eventb.core.predicate"));
            } else if (nested.getTagName().endsWith(".action")) {
                actions.add(nested.getAttribute("org.eventb.core.assignment"));
            } else if (nested.getTagName().endsWith(".refinesEvent")) {
                refines = nested.getAttribute("org.eventb.core.target");
            }
        }
        return new ElementSpec("", guards, actions, refines);
    }

    private record State(String phase, Boolean fatalError, Boolean substituted) {
    }

    private record ElementSpec(String predicate, List<String> guards, List<String> actions, String refines) {
    }
}
