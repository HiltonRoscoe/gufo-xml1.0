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
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The developments added after the fatal-error stop and the entity-treatment
 * substitution. Camille text is the source. Each test generates that
 * development's Rodin save, checks it against the coverage rows, and walks
 * the concrete states. Sentences that stay in OWL are the remaining registry.
 */
class EventBBehaviorTest {

    private static final Path ROOT = Path.of(System.getProperty("project.root", ".")).toAbsolutePath();
    private static final String VOCABULARY = "https://hiltonroscoe.com/ns/gufo/eventb-coverage#";

    private static final Map<String, Path> PROJECTS = new LinkedHashMap<>();

    @BeforeAll
    static void translateCamille() throws Exception {
        for (String development : List.of(
                "end-of-line",
                "attribute-normalization",
                "conditional-section",
                "attribute-default",
                "declaration-cutoff",
                "external-entity-notice",
                "included-in-literal",
                "notify",
                "bypassed",
                "parameter-entity",
                "processing-instruction",
                "character-passing",
                "whitespace-report",
                "replacement-text",
                "predefined-entity",
                "notation-notice",
                "encoding-acceptance",
                "validating-read",
                "attribute-list-merge",
                "attribute-binding",
                "entity-binding")) {
            PROJECTS.put(development, CamilleProject.generate(ROOT.resolve("eventb").resolve(development)));
        }
    }

    @Test
    void reasonedModulesDoNotImportTheEventBVocabulary() throws Exception {
        List<Path> files = new ArrayList<>();
        try (var ontology = Files.list(ROOT.resolve("ontology"))) {
            ontology.filter(path -> path.toString().endsWith(".ttl")).forEach(files::add);
        }
        try (var questions = Files.list(ROOT.resolve("cq"))) {
            questions.filter(path -> path.toString().endsWith(".ttl")).forEach(files::add);
        }
        for (Path file : files) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            assertFalse(text.contains(VOCABULARY), file + " names the Event-B coverage vocabulary");
            assertFalse(text.contains("eventb/"), file + " points at the Event-B directory");
        }
    }

    @Test
    void endOfLineNormalizationEnablesProcessingOnlyAfterTheRewrite() throws Exception {
        String registry = registry("end-of-line-coverage.ttl");
        assertDoesNotImportTheDomain(registry);
        Set<String> ids = EventBText.check(PROJECTS.get("end-of-line"), registry, "xml1:EventB-eol-");
        assertTrue(ids.contains("xml1:EventB-eol-normalize"));
        assertTrue(ids.contains("xml1:EventB-eol-characters"));
        Set<String> seen = walk(
                PROJECTS.get("end-of-line").resolve("EndOfLineNormalization_flag.bum"),
                List.of("phase", "normalized"),
                state -> "ready".equals(state.get("phase")) == "TRUE".equals(state.get("normalized")));
        assertEquals(Set.of("raw,FALSE", "ready,TRUE"), seen);
        Map<String, EventSpec> events = events(
                PROJECTS.get("end-of-line").resolve("EndOfLineNormalization_flag.bum"));
        assertFalse(enabled(events.get("proceed"), Map.of("phase", "raw", "normalized", "FALSE"),
                List.of("phase", "normalized")));
        assertFalse(enabled(events.get("normalize"), Map.of("phase", "ready", "normalized", "TRUE"),
                List.of("phase", "normalized")));
        assertTrue(enabled(events.get("proceed"), Map.of("phase", "ready", "normalized", "TRUE"),
                List.of("phase", "normalized")));
    }

    @Test
    void attributeNormalizationCollapsesSpacesOnlyForNonCdata() throws Exception {
        String registry = registry("attribute-normalization-coverage.ttl");
        assertDoesNotImportTheDomain(registry);
        Set<String> ids = EventBText.check(
                PROJECTS.get("attribute-normalization"), registry, "xml1:EventB-avn-");
        assertTrue(ids.contains("xml1:EventB-avn-collapse"));
        assertTrue(ids.contains("xml1:EventB-avn-keep"));
        assertTrue(ids.contains("xml1:EventB-avn-steps"));
        Set<String> seen = walk(
                PROJECTS.get("attribute-normalization").resolve("AttributeNormalization_effect.bum"),
                List.of("phase", "done", "spacesCollapsed"),
                state -> "normalized".equals(state.get("phase")) == "TRUE".equals(state.get("done")));
        assertEquals(Set.of(
                "literal,FALSE,FALSE",
                "normalized,TRUE,TRUE",
                "normalized,TRUE,FALSE"), seen);
        Map<String, EventSpec> events = events(
                PROJECTS.get("attribute-normalization").resolve("AttributeNormalization_effect.bum"));
        List<String> variables = List.of("phase", "done", "spacesCollapsed");
        assertFalse(enabled(events.get("pass"),
                Map.of("phase", "literal", "done", "FALSE", "spacesCollapsed", "FALSE"), variables));
        assertFalse(enabled(events.get("collapse"),
                Map.of("phase", "normalized", "done", "TRUE", "spacesCollapsed", "TRUE"), variables));
        assertTrue(events.get("collapse").guards.contains("t∈tokenized"));
        assertTrue(events.get("keep").guards.contains("t∈cdata"));
        assertEquals("normalize", events.get("collapse").refines);
        assertEquals("normalize", events.get("keep").refines);
        String context = Files.readString(
                PROJECTS.get("attribute-normalization").resolve("XmlAttributeNormalization.buc"),
                StandardCharsets.UTF_8);
        assertFalse(context.contains("org.eventb.core.identifier=\"kindCDATA\""));
    }

    @Test
    void conditionalSectionIncludeIsDisabledInsideIgnore() throws Exception {
        String registry = registry("conditional-section-coverage.ttl");
        assertDoesNotImportTheDomain(registry);
        Set<String> ids = EventBText.check(
                PROJECTS.get("conditional-section"), registry, "xml1:EventB-cond-");
        assertTrue(ids.contains("xml1:EventB-cond-nested"));
        assertTrue(ids.contains("xml1:EventB-cond-grammar"));
        Set<String> seen = walk(
                PROJECTS.get("conditional-section").resolve("ConditionalSection_effect.bum"),
                List.of("phase", "inDtd"),
                state -> "included".equals(state.get("phase")) == "TRUE".equals(state.get("inDtd")));
        assertEquals(Set.of("pending,FALSE", "included,TRUE", "ignored,FALSE"), seen);
        Map<String, EventSpec> events = events(
                PROJECTS.get("conditional-section").resolve("ConditionalSection_effect.bum"));
        List<String> variables = List.of("phase", "inDtd");
        for (String event : List.of("include", "ignore", "ignoreNested")) {
            assertFalse(enabled(events.get(event), Map.of("phase", "included", "inDtd", "TRUE"), variables));
            assertFalse(enabled(events.get(event), Map.of("phase", "ignored", "inDtd", "FALSE"), variables));
            assertEquals("process", events.get(event).refines);
        }
        assertTrue(events.get("include").guards.contains("outer∈including"));
        assertTrue(events.get("ignoreNested").guards.contains("outer∈ignoring"));
        String context = Files.readString(
                PROJECTS.get("conditional-section").resolve("XmlConditionalSection.buc"),
                StandardCharsets.UTF_8);
        assertTrue(context.contains("top∈including"));
    }

    @Test
    void attributeDefaultIsReportedOnlyForASupplyingKind() throws Exception {
        String registry = registry("attribute-default-coverage.ttl");
        assertDoesNotImportTheDomain(registry);
        Set<String> ids = EventBText.check(PROJECTS.get("attribute-default"), registry, "xml1:EventB-def-");
        assertTrue(ids.contains("xml1:EventB-def-supply"));
        assertTrue(ids.contains("xml1:EventB-def-four"));
        Set<String> seen = walk(
                PROJECTS.get("attribute-default").resolve("AttributeDefaulting_effect.bum"),
                List.of("phase", "reported"),
                state -> "supplied".equals(state.get("phase")) == "TRUE".equals(state.get("reported")));
        assertEquals(Set.of("pending,FALSE", "supplied,TRUE", "withheld,FALSE"), seen);
        Map<String, EventSpec> events = events(
                PROJECTS.get("attribute-default").resolve("AttributeDefaulting_effect.bum"));
        List<String> variables = List.of("phase", "reported");
        assertFalse(enabled(events.get("supply"),
                Map.of("phase", "supplied", "reported", "TRUE"), variables));
        assertFalse(enabled(events.get("withhold"),
                Map.of("phase", "withheld", "reported", "FALSE"), variables));
        assertTrue(events.get("supply").guards.contains("k∈supplying"));
        assertTrue(events.get("withhold").guards.contains("k∈withholding"));
        String context = Files.readString(
                PROJECTS.get("attribute-default").resolve("XmlAttributeDefault.buc"),
                StandardCharsets.UTF_8);
        assertFalse(context.contains("org.eventb.core.identifier=\"defaultRequired\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"defaultFixed\""));
    }

    @Test
    void unreadParameterEntityDisablesLaterDeclarations() throws Exception {
        String registry = registry("declaration-cutoff-coverage.ttl");
        assertDoesNotImportTheDomain(registry);
        Set<String> ids = EventBText.check(
                PROJECTS.get("declaration-cutoff"), registry, "xml1:EventB-cut-");
        assertTrue(ids.contains("xml1:EventB-cut-no"));
        assertFalse(ids.contains("xml1:EventB-cut-report"));
        assertFalse(ids.contains("xml1:EventB-cut-report-flag"));
        assertTrue(ids.contains("xml1:EventB-cut-undefined"));
        Set<String> seen = walk(
                PROJECTS.get("declaration-cutoff").resolve("DeclarationCutoff_flag.bum"),
                List.of("phase", "unread"),
                state -> "blocked".equals(state.get("phase")) == "TRUE".equals(state.get("unread")));
        assertEquals(Set.of("scanning,FALSE", "blocked,TRUE"), seen);
        Map<String, EventSpec> events = events(
                PROJECTS.get("declaration-cutoff").resolve("DeclarationCutoff_flag.bum"));
        List<String> variables = List.of("phase", "unread");
        Map<String, String> blocked = Map.of("phase", "blocked", "unread", "TRUE");
        assertFalse(enabled(events.get("process"), blocked, variables));
        assertFalse(events.containsKey("reportValid"));
        assertFalse(enabled(events.get("missNo"), blocked, variables));
        assertTrue(enabled(events.get("process"),
                Map.of("phase", "scanning", "unread", "FALSE"), variables));
        assertTrue(events.get("missNo").guards.contains("s=FALSE"));
        assertTrue(events.get("missNo").guards.contains("p∈nonvalidating"));
        assertTrue(events.get("missYes").guards.contains("s=TRUE"));
        assertTrue(events.get("missYes").guards.contains("p∈nonvalidating"));
        assertEquals("miss", events.get("missNo").refines);
        String context = Files.readString(
                PROJECTS.get("declaration-cutoff").resolve("XmlDeclarationCutoff.buc"),
                StandardCharsets.UTF_8);
        assertTrue(context.contains("nonvalidating"));
        assertFalse(context.contains("org.eventb.core.identifier=\"standaloneYes\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"standaloneNo\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"NonValidatingProcessor\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"ValidatingProcessor\""));
    }

    @Test
    void withheldExternalEntityMustBeReportedAndCannotBeWithheldWhileValidating() throws Exception {
        String registry = registry("external-entity-notice-coverage.ttl");
        assertDoesNotImportTheDomain(registry);
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#physical>"));
        Set<String> ids = EventBText.check(
                PROJECTS.get("external-entity-notice"), registry, "xml1:EventB-ext-");
        assertTrue(ids.contains("xml1:EventB-ext-inform-flag"));
        assertTrue(ids.contains("xml1:EventB-ext-withhold"));
        assertTrue(ids.contains("xml1:EventB-ext-nine"));
        assertTrue(ids.contains("xml1:EventB-ext-forbidden"));
        assertTrue(ids.contains("xml1:EventB-ext-bypassed"));
        assertTrue(ids.contains("xml1:EventB-ext-parameter"));
        Set<String> seen = walk(
                PROJECTS.get("external-entity-notice").resolve("ExternalEntityNotice_flag.bum"),
                List.of("phase", "includedFlag", "informedFlag"),
                state -> "included".equals(state.get("phase")) == "TRUE".equals(state.get("includedFlag"))
                        && "informed".equals(state.get("phase")) == "TRUE".equals(state.get("informedFlag")));
        assertEquals(Set.of(
                "recognized,FALSE,FALSE",
                "included,TRUE,FALSE",
                "unread,FALSE,FALSE",
                "informed,FALSE,TRUE"), seen);
        Map<String, EventSpec> events = events(
                PROJECTS.get("external-entity-notice").resolve("ExternalEntityNotice_flag.bum"));
        List<String> variables = List.of("phase", "includedFlag", "informedFlag");
        Map<String, String> unread = Map.of(
                "phase", "unread", "includedFlag", "FALSE", "informedFlag", "FALSE");
        assertTrue(enabled(events.get("inform"), unread, variables));
        assertFalse(enabled(events.get("include"), unread, variables));
        assertFalse(enabled(events.get("withhold"), unread, variables));
        assertFalse(enabled(events.get("inform"), Map.of(
                "phase", "recognized", "includedFlag", "FALSE", "informedFlag", "FALSE"), variables));
        assertFalse(enabled(events.get("inform"), Map.of(
                "phase", "included", "includedFlag", "TRUE", "informedFlag", "FALSE"), variables));
        assertTrue(events.get("withhold").guards.contains("v=FALSE"));
        assertTrue(events.get("withhold").guards.contains("c∈content"));
        assertTrue(events.get("withhold").guards.contains("k∈externalParsed"));
        assertTrue(events.get("withhold").guards.contains("treatment(c↦k)=t"));
        assertTrue(events.get("inform").guards.contains("c∈content"));
        assertTrue(events.get("inform").guards.contains("k∈externalParsed"));
        assertFalse(events.get("include").guards.contains("v=FALSE"));
        assertEquals("choose", events.get("withhold").refines);
        assertEquals("inform", events.get("inform").refines);
        String context = Files.readString(
                PROJECTS.get("external-entity-notice").resolve("XmlExternalNotice.buc"),
                StandardCharsets.UTF_8);
        assertTrue(context.contains("treatment"));
        assertFalse(context.contains("org.eventb.core.identifier=\"Entity\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"TreatmentIncluded\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"TreatmentIncludedIfValidating\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"ContextContent\""));
        assertFalse(context.contains("org.eventb.core.identifier=\"RefExternalParsedGeneral\""));
    }

    @Test
    void editionLawsReachTheAfterStateTheSentenceNames() throws Exception {
        record Law(String directory, String registry, String prefix, String id, String machine,
                   List<String> variables, Set<String> states, String guard) {
        }
        List<Law> laws = List.of(
                new Law("included-in-literal", "included-in-literal-coverage.ttl", "xml1:EventB-lit-",
                        "xml1:EventB-lit-include", "IncludedInLiteral_flag.bum",
                        List.of("phase", "quotesAreData"),
                        Set.of("pending,FALSE", "included,TRUE"), "c∈literalContext"),
                new Law("notify", "notify-coverage.ttl", "xml1:EventB-ntf-",
                        "xml1:EventB-ntf-notify", "UnparsedNotify_flag.bum",
                        List.of("phase", "told"),
                        Set.of("pending,FALSE", "informed,TRUE"), "v=TRUE"),
                new Law("bypassed", "bypassed-coverage.ttl", "xml1:EventB-byp-",
                        "xml1:EventB-byp-bypass", "EntityValueBypass_flag.bum",
                        List.of("phase", "leftAsIs"),
                        Set.of("pending,FALSE", "bypassed,TRUE"), "c∈entityValue"),
                new Law("parameter-entity", "parameter-entity-coverage.ttl", "xml1:EventB-pe-",
                        "xml1:EventB-pe-process", "ParameterEntity_effect.bum",
                        List.of("phase", "spacesAttached"),
                        Set.of("pending,FALSE", "enlarged,TRUE", "omitted,FALSE"), "v=FALSE"),
                new Law("processing-instruction", "processing-instruction-coverage.ttl", "xml1:EventB-pi-",
                        "xml1:EventB-pi-pass", "ProcessingInstructionPass_flag.bum",
                        List.of("phase", "delivered"),
                        Set.of("pending,FALSE", "passed,TRUE"), "instruction∈ProcessingInstruction"),
                new Law("character-passing", "character-passing-coverage.ttl", "xml1:EventB-chr-",
                        "xml1:EventB-chr-pass", "CharacterPassing_flag.bum",
                        List.of("phase", "delivered"),
                        Set.of("pending,FALSE", "passed,TRUE"), "fatal=FALSE"),
                new Law("whitespace-report", "whitespace-report-coverage.ttl", "xml1:EventB-wsp-",
                        "xml1:EventB-wsp-inform", "WhitespaceReport_flag.bum",
                        List.of("phase", "reported"),
                        Set.of("pending,FALSE", "informed,TRUE"), "inContent=TRUE"),
                new Law("replacement-text", "replacement-text-coverage.ttl", "xml1:EventB-rep-",
                        "xml1:EventB-rep-construct", "ReplacementText_effect.bum",
                        List.of("phase", "parametersExpanded", "charactersIncluded", "generalLeft", "declarationStripped"),
                        Set.of("literal,FALSE,FALSE,FALSE,FALSE",
                                "expanded,TRUE,TRUE,TRUE,FALSE",
                                "stripped,FALSE,FALSE,FALSE,TRUE"),
                        "form=internalForm"),
                new Law("predefined-entity", "predefined-entity-coverage.ttl", "xml1:EventB-pre-",
                        "xml1:EventB-pre-recognize", "PredefinedRecognition_effect.bum",
                        List.of("phase", "known"),
                        Set.of("unseen,FALSE", "recognized,TRUE"), "declared=FALSE"),
                new Law("notation-notice", "notation-notice-coverage.ttl", "xml1:EventB-ntn-",
                        "xml1:EventB-ntn-provide", "NotationNotice_flag.bum",
                        List.of("phase", "given"),
                        Set.of("pending,FALSE", "provided,TRUE"), "n∈Notation"),
                new Law("encoding-acceptance", "encoding-acceptance-coverage.ttl", "xml1:EventB-enc-",
                        "xml1:EventB-enc-accept", "EncodingAcceptance_flag.bum",
                        List.of("phase", "accepted"),
                        Set.of("unread,FALSE", "read,TRUE"), "enc∈required"),
                new Law("validating-read", "validating-read-coverage.ttl", "xml1:EventB-val-",
                        "xml1:EventB-val-readAll", "ValidatingRead_flag.bum",
                        List.of("phase", "readComplete"),
                        Set.of("pending,FALSE", "read,TRUE"), "processor∈ValidatingProcessor"),
                new Law("attribute-list-merge", "attribute-list-merge-coverage.ttl", "xml1:EventB-alm-",
                        "xml1:EventB-alm-merge", "AttributeListMerge_flag.bum",
                        List.of("phase", "combined"),
                        Set.of("one,FALSE", "merged,TRUE"), "list∈AttributeListDeclaration"),
                new Law("attribute-binding", "attribute-binding-coverage.ttl", "xml1:EventB-abd-",
                        "xml1:EventB-abd-declare", "AttributeBinding_effect.bum",
                        List.of("phase", "first"),
                        Set.of("unbound,FALSE", "bound,TRUE"), "phase=unbound"),
                new Law("entity-binding", "entity-binding-coverage.ttl", "xml1:EventB-ebd-",
                        "xml1:EventB-ebd-declare", "EntityBinding_effect.bum",
                        List.of("phase", "first"),
                        Set.of("unbound,FALSE", "bound,TRUE"), "decl∈EntityDeclaration"));
        for (Law law : laws) {
            String registry = registry(law.registry);
            assertDoesNotImportTheDomain(registry);
            assertTrue(registry.contains("event: "), law.directory);
            Set<String> ids = EventBText.check(PROJECTS.get(law.directory), registry, law.prefix);
            assertTrue(ids.contains(law.id), law.id);
            Set<String> seen = walk(
                    PROJECTS.get(law.directory).resolve(law.machine),
                    law.variables,
                    state -> true);
            assertEquals(law.states, seen, law.directory);
            Map<String, EventSpec> events = events(PROJECTS.get(law.directory).resolve(law.machine));
            assertTrue(events.values().stream().anyMatch(event -> event.guards.contains(law.guard)), law.guard);
        }
        String validating = Files.readString(
                PROJECTS.get("validating-read").resolve("XmlValidatingRead.buc"), StandardCharsets.UTF_8);
        assertFalse(validating.contains("org.eventb.core.identifier=\"NonValidatingProcessor\""));
        String predefined = Files.readString(
                PROJECTS.get("predefined-entity").resolve("XmlPredefinedEntity.buc"), StandardCharsets.UTF_8);
        for (String name : List.of("amp", "lt", "gt", "apos", "quot")) {
            assertFalse(predefined.contains("org.eventb.core.identifier=\"" + name + "\""), name);
        }
        Map<String, EventSpec> parameter = events(
                PROJECTS.get("parameter-entity").resolve("ParameterEntity_effect.bum"));
        assertTrue(parameter.get("omit").guards.contains("v=FALSE"));
        assertFalse(parameter.get("include").guards.contains("v=FALSE"));
        assertEquals("process", parameter.get("omit").refines);
        Map<String, EventSpec> replacement = events(
                PROJECTS.get("replacement-text").resolve("ReplacementText_effect.bum"));
        assertTrue(replacement.get("strip").guards.contains("form=externalForm"));
        assertEquals("construct", replacement.get("expand").refines);
        Map<String, EventSpec> encoding = events(
                PROJECTS.get("encoding-acceptance").resolve("EncodingAcceptance_flag.bum"));
        assertTrue(encoding.get("distinguish").guards.contains("sig=TRUE"));
        assertEquals("accept", encoding.get("distinguish").refines);
        Map<String, EventSpec> attribute = events(
                PROJECTS.get("attribute-binding").resolve("AttributeBinding_effect.bum"));
        assertTrue(attribute.get("ignore").guards.contains("phase=bound"));
        assertEquals("declare", attribute.get("bind").refines);
    }

    @Test
    void sentencesLeftInOwlNameTheReason() throws Exception {
        String registry = registry("remaining-coverage.ttl");
        assertDoesNotImportTheDomain(registry);
        Set<String> ids = EventBText.check(PROJECTS.get("end-of-line"), registry, "xml1:EventB-owl-");
        for (String id : List.of(
                "xml1:EventB-owl-1_2-option",
                "xml1:EventB-owl-2_6",
                "xml1:EventB-owl-2_10",
                "xml1:EventB-owl-3_2",
                "xml1:EventB-owl-4_5",
                "xml1:EventB-owl-4_7",
                "xml1:EventB-owl-4_8",
                "xml1:EventB-owl-5_2",
                "xml1:EventB-owl-appendix",
                "xml1:EventB-owl-errata",
                "xml1:EventB-owl-constraints",
                "xml1:EventB-owl-shacl",
                "xml1:EventB-owl-4_4-rest")) {
            assertTrue(ids.contains(id), id);
        }
        assertFalse(ids.contains("xml1:EventB-eol-normalize"),
                "the end-of-line rows are a different registry");
    }

    private static String registry(String name) throws Exception {
        return Files.readString(ROOT.resolve("eventb").resolve(name), StandardCharsets.UTF_8);
    }

    private static void assertDoesNotImportTheDomain(String registry) {
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#>"));
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#physical>"));
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#logical>"));
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#documents>"));
        assertFalse(registry.contains("owl:imports <https://hiltonroscoe.com/ns/gufo/xml#conformance>"));
    }

    private static Set<String> walk(Path machine, List<String> variables, java.util.function.Predicate<Map<String, String>> glue)
            throws Exception {
        Map<String, EventSpec> specs = events(machine);
        Map<String, String> start = apply(new LinkedHashMap<>(), specs.get("INITIALISATION").actions);
        Set<String> seen = new LinkedHashSet<>();
        ArrayDeque<Map<String, String>> pending = new ArrayDeque<>();
        pending.add(start);
        while (!pending.isEmpty()) {
            Map<String, String> state = pending.remove();
            String key = key(variables, state);
            if (!seen.add(key)) {
                continue;
            }
            assertTrue(glue.test(state), key);
            for (EventSpec event : specs.values()) {
                if (event.label.equals("INITIALISATION") || !enabled(event, state, variables)) {
                    continue;
                }
                pending.add(apply(state, event.actions));
            }
        }
        return seen;
    }

    private static boolean enabled(EventSpec event, Map<String, String> state, List<String> variables) {
        for (String guard : event.guards) {
            if (guard.contains("∈") || !guard.contains("=")) {
                continue;
            }
            int eq = guard.indexOf('=');
            String left = guard.substring(0, eq);
            String right = guard.substring(eq + 1);
            if (!variables.contains(left)) {
                continue;
            }
            if (!right.equals(state.get(left))) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, String> apply(Map<String, String> state, List<String> actions) {
        Map<String, String> next = new LinkedHashMap<>(state);
        for (String action : actions) {
            if (action.contains(":∈")) {
                throw new AssertionError("concrete action is nondeterministic: " + action);
            }
            int becomes = action.indexOf(" ≔ ");
            if (becomes < 0) {
                throw new AssertionError("unparsed action " + action);
            }
            next.put(action.substring(0, becomes), action.substring(becomes + " ≔ ".length()));
        }
        return next;
    }

    private static String key(List<String> variables, Map<String, String> state) {
        return variables.stream().map(state::get).collect(Collectors.joining(","));
    }

    private static Map<String, EventSpec> events(Path file) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        Document document = factory.newDocumentBuilder().parse(file.toFile());
        Map<String, EventSpec> specs = new LinkedHashMap<>();
        collect(document.getDocumentElement(), specs);
        return specs;
    }

    private static void collect(Element element, Map<String, EventSpec> specs) {
        if (element.getTagName().endsWith(".event")) {
            String label = element.getAttribute("org.eventb.core.label");
            specs.put(label, eventSpec(label, element));
        }
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element nested) {
                collect(nested, specs);
            }
        }
    }

    private static EventSpec eventSpec(String label, Element event) {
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
        return new EventSpec(label, guards, actions, refines);
    }

    private record EventSpec(String label, List<String> guards, List<String> actions, String refines) {
    }
}
