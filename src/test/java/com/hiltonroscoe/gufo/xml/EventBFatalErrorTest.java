package com.hiltonroscoe.gufo.xml;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The fatal-error Rodin project is unloaded by the spine.
 * Coverage rows name the Rodin labels they formalize, and the concrete
 * machine keeps a reported fatal error from enabling delivery.
 */
class EventBFatalErrorTest {

    private static final Path ROOT = Path.of(System.getProperty("project.root", ".")).toAbsolutePath();
    private static final Path PROJECT = ROOT.resolve("eventb/fatal-error");
    private static final String VOCABULARY = "https://hiltonroscoe.com/ns/gufo/eventb-coverage#";
    private static final Set<String> STATUSES = Set.of(
            "context", "machine", "refinement", "recorded", "left-in-owl");
    private static final Pattern ROW = Pattern.compile(
            "(xml1:EventB-[A-Za-z0-9_-]+) a ebcov:EventBCoverage ;(.*?)"
                    + "(?=\\nxml1:EventB-|\\Z)",
            Pattern.DOTALL);
    private static final Pattern LITERAL = Pattern.compile("\"([^\"]*)\"");

    @Test
    void spineDoesNotImportTheEventBVocabulary() throws Exception {
        for (String file : List.of(
                "ontology/foundational.ttl",
                "ontology/foundational-abox.ttl",
                "ontology/physical.ttl",
                "ontology/conformance.ttl",
                "ontology/coverage.ttl")) {
            String text = Files.readString(ROOT.resolve(file), StandardCharsets.UTF_8);
            assertFalse(text.contains(VOCABULARY), file + " names the Event-B coverage vocabulary");
            assertFalse(text.contains("eventb/"), file + " points at the Event-B directory");
        }
    }

    @Test
    void coverageRowsMatchTheRodinComponents() throws Exception {
        String registry = Files.readString(
                ROOT.resolve("eventb/fatal-error-coverage.ttl"), StandardCharsets.UTF_8);
        String vocabulary = Files.readString(
                ROOT.resolve("eventb/eventb-coverage.ttl"), StandardCharsets.UTF_8);
        assertTrue(vocabulary.contains(VOCABULARY));
        for (String status : STATUSES) {
            assertTrue(vocabulary.contains(status), status);
        }
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#>"));

        Matcher rows = ROW.matcher(registry);
        Set<String> ids = new LinkedHashSet<>();
        while (rows.find()) {
            ids.add(rows.group(1));
            String body = rows.group(2);
            String status = one(body, "ebcov:status");
            assertTrue(STATUSES.contains(status), rows.group(1) + " status " + status);
            if (status.equals("recorded") || status.equals("left-in-owl")) {
                assertFalse(one(body, "ebcov:rationale").isBlank(), rows.group(1));
                continue;
            }
            String component = one(body, "ebcov:rodinComponent");
            String element = one(body, "ebcov:rodinElement");
            assertFalse(component.isBlank(), rows.group(1));
            assertFalse(element.isBlank(), rows.group(1));
            Map<String, ElementSpec> specs = components(PROJECT.resolve(component));
            assertTrue(specs.containsKey(element), component + " lacks " + element);
            ElementSpec spec = specs.get(element);
            for (String guard : all(body, "ebcov:guard")) {
                assertTrue(spec.guards.contains(guard), element + " guard " + guard);
            }
            for (String action : all(body, "ebcov:action")) {
                assertTrue(spec.actions.contains(action), element + " action " + action);
            }
            String refines = one(body, "ebcov:refines");
            if (!refines.isBlank()) {
                assertEquals(refines, spec.refines, element);
            }
        }
        for (String id : List.of(
                "xml1:EventB-1_0-processor",
                "xml1:EventB-1_0-application",
                "xml1:EventB-2_1",
                "xml1:EventB-phase",
                "xml1:EventB-1_2-report",
                "xml1:EventB-1_2-deliver",
                "xml1:EventB-1_2-report-flag",
                "xml1:EventB-1_2-deliver-flag",
                "xml1:EventB-glue",
                "xml1:EventB-fatalError",
                "xml1:EventB-1_2-error",
                "xml1:EventB-4_4_4",
                "xml1:EventB-5_1-parse")) {
            assertTrue(ids.contains(id), id);
        }
    }

    @Test
    void reportedFatalErrorDisablesDelivery() throws Exception {
        Map<String, ElementSpec> concrete = components(PROJECT.resolve("FatalErrorStop_flag.bum"));
        assertEquals("phase=stopped⇔fatalError=TRUE", concrete.get("glue").predicate);
        State start = apply(new State(null, null), concrete.get("INITIALISATION").actions);
        assertEquals(new State("normal", false), start);

        Set<State> seen = new LinkedHashSet<>();
        ArrayDeque<State> pending = new ArrayDeque<>();
        pending.add(start);
        while (!pending.isEmpty()) {
            State state = pending.remove();
            if (!seen.add(state)) {
                continue;
            }
            assertTrue(glue(state), state.toString());
            for (String event : List.of("report", "deliver")) {
                if (!enabled(concrete.get(event), state)) {
                    continue;
                }
                pending.add(apply(state, concrete.get(event).actions));
            }
        }
        assertEquals(Set.of(
                new State("normal", false),
                new State("stopped", true)), seen);
        assertFalse(enabled(concrete.get("deliver"), new State("stopped", true)));
        assertFalse(enabled(concrete.get("report"), new State("stopped", true)));
        assertTrue(enabled(concrete.get("deliver"), new State("normal", false)));

        Map<String, ElementSpec> abs = components(PROJECT.resolve("FatalErrorStop.bum"));
        assertEquals("stopped",
                apply(new State("normal", false), abs.get("report").actions).phase);
        assertEquals("normal",
                apply(new State("normal", false), abs.get("deliver").actions).phase);
        assertFalse(enabled(abs.get("deliver"), new State("stopped", false)));
    }

    private static boolean glue(State state) {
        return state.phase.equals("stopped") == state.fatalError;
    }

    private static boolean enabled(ElementSpec event, State state) {
        for (String guard : event.guards) {
            if (guard.startsWith("phase=")) {
                if (!state.phase.equals(guard.substring("phase=".length()))) {
                    return false;
                }
            } else if (guard.contains("∈")) {
                continue;
            } else {
                throw new AssertionError("unparsed guard " + guard);
            }
        }
        return true;
    }

    private static State apply(State state, List<String> actions) {
        List<State> next = applyNondeterministic(state, actions);
        assertEquals(1, next.size(), actions.toString());
        return next.get(0);
    }

    private static List<State> applyNondeterministic(State state, List<String> actions) {
        List<State> states = List.of(state);
        for (String action : actions) {
            List<State> next = new ArrayList<>();
            for (State current : states) {
                next.addAll(assign(current, action));
            }
            states = next;
        }
        return states;
    }

    private static List<State> assign(State state, String action) {
        if (action.startsWith("phase ≔ ")) {
            return List.of(new State(action.substring("phase ≔ ".length()), state.fatalError));
        }
        if (action.equals("fatalError ≔ FALSE")) {
            return List.of(new State(state.phase, false));
        }
        if (action.equals("fatalError ≔ TRUE")) {
            return List.of(new State(state.phase, true));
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

    private static String one(String body, String predicate) {
        List<String> values = all(body, predicate);
        return values.isEmpty() ? "" : values.get(0);
    }

    private static List<String> all(String body, String predicate) {
        List<String> values = new ArrayList<>();
        int from = 0;
        String token = predicate + " ";
        while (from < body.length()) {
            int at = body.indexOf(token, from);
            if (at < 0) {
                return values;
            }
            Matcher literal = LITERAL.matcher(body.substring(at + token.length()));
            assertTrue(literal.find(), predicate);
            values.add(literal.group(1));
            from = at + token.length() + literal.end();
        }
        return values;
    }

    private record State(String phase, Boolean fatalError) {
    }

    private record ElementSpec(String predicate, List<String> guards, List<String> actions, String refines) {
    }
}
