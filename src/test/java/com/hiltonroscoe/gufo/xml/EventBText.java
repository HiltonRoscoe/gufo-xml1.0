package com.hiltonroscoe.gufo.xml;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads committed Rodin component XML and rejects text that is not
 * well-formed Event-B in the fragment these developments use, or that
 * disagrees with the coverage-row guards and actions.
 *
 * <p>The fragment is predicates built from {@code =}, {@code ∈}, {@code ⊆},
 * {@code ⇔}, {@code partition}, and set extension; set expressions
 * {@code ∩}, {@code ×}, {@code →}, and {@code ∅}; maplets and function
 * application; and assignments {@code ≔} and {@code :∈}. Names are resolved
 * against the seen context, the machine variables, the event parameters,
 * and the BOOL prelude. This is not a Rodin proof, and it does not
 * discharge proof obligations.
 */
final class EventBText {

    private static final Pattern ROW = Pattern.compile(
            "((?:xquery31|xml1):EventB-[A-Za-z0-9_-]+) a ebcov:EventBCoverage ;(.*?)"
                    + "(?=\\n(?:xquery31|xml1):EventB-|\\Z)",
            Pattern.DOTALL);
    private static final Pattern LITERAL = Pattern.compile("\"([^\"]*)\"");
    private static final Set<String> FORMALIZED = Set.of("context", "machine", "refinement");

    private EventBText() {
    }

    static Set<String> check(Path directory, String registry, String rowPrefix) throws Exception {
        Model model = load(files(directory));
        return matchCoverage(model, registry, rowPrefix);
    }

    /** Syntax only. A type error is reported by {@link #checkFragment}. */
    static void parsePredicate(String text) {
        predicate(text);
    }

    /** Syntax only. */
    static void parseAssignment(String text) {
        assignment(text);
    }

    private static Expr predicate(String text) {
        Parser parser = new Parser(text);
        Expr expr = parser.parsePredicate();
        parser.end();
        return expr;
    }

    private static Assignment assignment(String text) {
        Parser parser = new Parser(text);
        Assignment parsed = parser.parseAssignment();
        parser.end();
        return parsed;
    }

    static void checkFragment(String fileName, String xml) throws Exception {
        load(List.of(new Source(fileName, xml.getBytes(StandardCharsets.UTF_8))));
    }

    private static Model load(List<Source> sources) throws Exception {
        Map<String, Component> components = new LinkedHashMap<>();
        for (Source source : sources) {
            Element root = parseXml(source);
            String stem = stem(source.name);
            if (root.getTagName().equals("org.eventb.core.contextFile")) {
                components.put(stem, readContext(stem, root));
            } else if (root.getTagName().equals("org.eventb.core.machineFile")) {
                components.put(stem, readMachine(stem, root));
            } else {
                throw new IllegalArgumentException(source.name + " is not a Rodin context or machine");
            }
        }
        Model model = new Model(components);
        model.typecheck();
        return model;
    }

    private static List<Source> files(Path directory) throws Exception {
        List<Source> sources = new ArrayList<>();
        try (var paths = Files.list(directory)) {
            for (Path path : paths.sorted().toList()) {
                String name = path.getFileName().toString();
                if (name.endsWith(".buc") || name.endsWith(".bum")) {
                    sources.add(new Source(name, Files.readAllBytes(path)));
                }
            }
        }
        if (sources.isEmpty()) {
            throw new IllegalArgumentException(directory + " has no Rodin components");
        }
        return sources;
    }

    private static Element parseXml(Source source) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Document document = factory.newDocumentBuilder().parse(
                new ByteArrayInputStream(source.bytes));
        Element root = document.getDocumentElement();
        if (root.getAttribute("version").isBlank()) {
            throw new IllegalArgumentException(source.name + " has no Rodin version");
        }
        if (!root.getAttribute("org.eventb.core.configuration").equals("org.eventb.core.fwd")) {
            throw new IllegalArgumentException(source.name + " is not a forward Event-B component");
        }
        return root;
    }

    private static Context readContext(String name, Element root) {
        Context context = new Context(name);
        for (Element child : children(root)) {
            switch (child.getTagName()) {
                case "org.eventb.core.comment" -> throw new IllegalArgumentException(
                        name + " stores a comment as an element; Rodin keeps org.eventb.core.comment as an attribute");
                case "org.eventb.core.carrierSet" -> context.sets.add(required(child, "org.eventb.core.identifier", name));
                case "org.eventb.core.constant" -> context.constants.add(required(child, "org.eventb.core.identifier", name));
                case "org.eventb.core.axiom" -> context.axioms.add(new Formula(
                        required(child, "org.eventb.core.label", name),
                        required(child, "org.eventb.core.predicate", name)));
                default -> throw new IllegalArgumentException(name + " has unexpected " + child.getTagName());
            }
        }
        requireDistinct(name, context.sets);
        requireDistinct(name, context.constants);
        requireDistinct(name, context.axioms.stream().map(Formula::label).toList());
        return context;
    }

    private static Machine readMachine(String name, Element root) {
        Machine machine = new Machine(name);
        for (Element child : children(root)) {
            switch (child.getTagName()) {
                case "org.eventb.core.comment" -> throw new IllegalArgumentException(
                        name + " stores a comment as an element; Rodin keeps org.eventb.core.comment as an attribute");
                case "org.eventb.core.seesContext" -> machine.sees.add(required(child, "org.eventb.core.target", name));
                case "org.eventb.core.refinesMachine" -> {
                    if (machine.refines != null) {
                        throw new IllegalArgumentException(name + " refines two machines");
                    }
                    machine.refines = required(child, "org.eventb.core.target", name);
                }
                case "org.eventb.core.variable" -> machine.variables.add(required(child, "org.eventb.core.identifier", name));
                case "org.eventb.core.invariant" -> machine.invariants.add(new Formula(
                        required(child, "org.eventb.core.label", name),
                        required(child, "org.eventb.core.predicate", name)));
                case "org.eventb.core.event" -> machine.events.add(readEvent(name, child));
                default -> throw new IllegalArgumentException(name + " has unexpected " + child.getTagName());
            }
        }
        requireDistinct(name, machine.variables);
        requireDistinct(name, machine.invariants.stream().map(Formula::label).toList());
        requireDistinct(name, machine.events.stream().map(event -> event.label).toList());
        if (machine.events.stream().noneMatch(event -> event.label.equals("INITIALISATION"))) {
            throw new IllegalArgumentException(name + " has no INITIALISATION");
        }
        return machine;
    }

    private static Event readEvent(String machine, Element element) {
        String label = required(element, "org.eventb.core.label", machine);
        Event event = new Event(label);
        for (Element child : children(element)) {
            switch (child.getTagName()) {
                case "org.eventb.core.comment" -> throw new IllegalArgumentException(
                        machine + "." + label + " stores a comment as an element; Rodin keeps org.eventb.core.comment as an attribute");
                case "org.eventb.core.refinesEvent" -> {
                    if (event.refines != null) {
                        throw new IllegalArgumentException(machine + "." + label + " refines two events");
                    }
                    event.refines = required(child, "org.eventb.core.target", machine);
                }
                case "org.eventb.core.parameter" -> event.parameters.add(required(child, "org.eventb.core.identifier", machine));
                case "org.eventb.core.guard" -> event.guards.add(required(child, "org.eventb.core.predicate", machine));
                case "org.eventb.core.action" -> event.actions.add(required(child, "org.eventb.core.assignment", machine));
                default -> throw new IllegalArgumentException(
                        machine + "." + label + " has unexpected " + child.getTagName());
            }
        }
        requireDistinct(machine + "." + label, event.parameters);
        Set<String> assigned = new LinkedHashSet<>();
        for (String action : event.actions) {
            String target = assignment(action).target;
            if (!assigned.add(target)) {
                throw new IllegalArgumentException(machine + "." + label + " assigns " + target + " twice");
            }
        }
        return event;
    }

    private static Set<String> matchCoverage(Model model, String registry, String rowPrefix) {
        Matcher rows = ROW.matcher(registry);
        Set<String> ids = new LinkedHashSet<>();
        while (rows.find()) {
            String id = rows.group(1);
            if (!id.startsWith(rowPrefix)) {
                continue;
            }
            ids.add(id);
            String body = rows.group(2);
            String status = one(body, "ebcov:status");
            if (status.equals("recorded") || status.equals("left-in-owl")) {
                if (one(body, "ebcov:rationale").isBlank()) {
                    throw new IllegalArgumentException(id + " needs a rationale");
                }
                continue;
            }
            if (!FORMALIZED.contains(status)) {
                throw new IllegalArgumentException(id + " has status " + status);
            }
            String componentName = one(body, "ebcov:rodinComponent");
            String element = one(body, "ebcov:rodinElement");
            if (componentName.isBlank() || element.isBlank()) {
                throw new IllegalArgumentException(id + " does not name a Rodin element");
            }
            Component component = model.component(stem(componentName));
            List<String> guards = all(body, "ebcov:guard");
            List<String> actions = all(body, "ebcov:action");
            String refines = one(body, "ebcov:refines");
            if (component instanceof Context context) {
                if (!context.sets.contains(element) && !context.constants.contains(element)
                        && context.axioms.stream().noneMatch(axiom -> axiom.label.equals(element))) {
                    throw new IllegalArgumentException(componentName + " has no " + element);
                }
                if (!guards.isEmpty() || !actions.isEmpty() || !refines.isBlank()) {
                    throw new IllegalArgumentException(id + " puts an event formula on a context element");
                }
            } else if (component instanceof Machine machine) {
                matchMachineRow(model, machine, id, element, guards, actions, refines);
            }
        }
        if (ids.isEmpty()) {
            throw new IllegalArgumentException("no coverage rows for " + rowPrefix);
        }
        return ids;
    }

    private static void matchMachineRow(Model model, Machine machine, String id, String element,
                                        List<String> guards, List<String> actions, String refines) {
        if (machine.variables.contains(element)) {
            if (!guards.isEmpty() || !actions.isEmpty() || !refines.isBlank()) {
                throw new IllegalArgumentException(id + " puts an event formula on a variable");
            }
            return;
        }
        Formula invariant = machine.invariants.stream().filter(item -> item.label.equals(element)).findFirst().orElse(null);
        if (invariant != null) {
            if (!guards.isEmpty() || !actions.isEmpty() || !refines.isBlank()) {
                throw new IllegalArgumentException(id + " puts an event formula on an invariant");
            }
            return;
        }
        Event event = machine.events.stream().filter(item -> item.label.equals(element)).findFirst().orElse(null);
        if (event == null) {
            throw new IllegalArgumentException(machine.name + " has no " + element);
        }
        for (String guard : guards) {
            if (!event.guards.contains(guard)) {
                throw new IllegalArgumentException(id + " guard is not the Rodin predicate: " + guard);
            }
            model.typecheckPredicate(machine, event, guard);
        }
        for (String action : actions) {
            if (!event.actions.contains(action)) {
                throw new IllegalArgumentException(id + " action is not the Rodin assignment: " + action);
            }
            model.typecheckAssignment(machine, event, action);
        }
        if (!refines.isBlank() && !refines.equals(event.refines)) {
            throw new IllegalArgumentException(id + " refines " + refines + " but the event refines " + event.refines);
        }
    }

    private static final class Model {
        final Map<String, Component> components;

        Model(Map<String, Component> components) {
            this.components = components;
        }

        void typecheck() {
            for (Component component : components.values()) {
                if (component instanceof Context context) {
                    typecheck(context);
                }
            }
            for (Component component : components.values()) {
                if (component instanceof Machine machine) {
                    typecheck(machine);
                }
            }
        }

        Component component(String name) {
            Component found = components.get(name);
            if (found == null) {
                throw new IllegalArgumentException("no Rodin component " + name);
            }
            return found;
        }

        void typecheckPredicate(Machine machine, Event event, String text) {
            Scope scope = scope(machine, event);
            Expr expr = predicate(text);
            if (scope.type(expr) != Kind.PREDICATE) {
                throw new IllegalArgumentException(text + " is not a predicate");
            }
        }

        void typecheckAssignment(Machine machine, Event event, String text) {
            Scope scope = scope(machine, event);
            scope.typeAssignment(assignment(text), machine.variables);
        }

        private void typecheck(Context context) {
            Scope scope = new Scope(context.name);
            for (String set : context.sets) {
                scope.declare(set, Kind.SET, set);
            }
            for (String constant : context.constants) {
                scope.declareUntyped(constant);
            }
            scope.prelude();
            List<Expr> axioms = new ArrayList<>();
            for (Formula axiom : context.axioms) {
                axioms.add(predicate(axiom.text));
            }
            for (Expr axiom : axioms) {
                scope.absorbPartition(axiom);
                scope.absorbMembership(axiom, context.constants);
                scope.absorbSubset(axiom, context.constants);
                scope.absorbFunction(axiom, context.constants);
            }
            for (String constant : context.constants) {
                if (!scope.typed(constant)) {
                    throw new IllegalArgumentException(context.name + " does not type constant " + constant);
                }
            }
            for (int i = 0; i < axioms.size(); i++) {
                if (scope.type(axioms.get(i)) != Kind.PREDICATE) {
                    throw new IllegalArgumentException(context.axioms.get(i).text + " is not a predicate");
                }
            }
            context.scope = scope;
        }

        private void typecheck(Machine machine) {
            Scope scope = new Scope(machine.name);
            for (String seen : machine.sees) {
                Component component = component(seen);
                if (!(component instanceof Context context)) {
                    throw new IllegalArgumentException(machine.name + " sees " + seen + ", which is not a context");
                }
                scope.importFrom(context.scope);
            }
            if (machine.refines != null && !(component(machine.refines) instanceof Machine)) {
                throw new IllegalArgumentException(machine.name + " refines " + machine.refines + ", which is not a machine");
            }
            for (String variable : machine.variables) {
                scope.declareUntyped(variable);
            }
            scope.prelude();
            List<Expr> invariants = new ArrayList<>();
            for (Formula invariant : machine.invariants) {
                invariants.add(predicate(invariant.text));
            }
            for (Expr invariant : invariants) {
                scope.absorbMembership(invariant, machine.variables);
            }
            for (String variable : machine.variables) {
                if (!scope.typed(variable)) {
                    throw new IllegalArgumentException(machine.name + " does not type variable " + variable);
                }
            }
            for (int i = 0; i < invariants.size(); i++) {
                if (scope.type(invariants.get(i)) != Kind.PREDICATE) {
                    throw new IllegalArgumentException(machine.invariants.get(i).text + " is not a predicate");
                }
            }
            for (Event event : machine.events) {
                typecheck(machine, scope, event);
            }
            if (machine.refines != null) {
                checkRefinement(machine, (Machine) component(machine.refines));
            }
        }

        private void typecheck(Machine machine, Scope outer, Event event) {
            Scope scope = outer.copy(machine.name + "." + event.label);
            for (String parameter : event.parameters) {
                if (outer.known(parameter)) {
                    throw new IllegalArgumentException(event.label + " redeclares " + parameter);
                }
                scope.declareUntyped(parameter);
            }
            List<Expr> guards = new ArrayList<>();
            for (String guard : event.guards) {
                guards.add(predicate(guard));
            }
            for (Expr guard : guards) {
                scope.absorbMembership(guard, event.parameters);
            }
            for (String parameter : event.parameters) {
                if (!scope.typed(parameter)) {
                    throw new IllegalArgumentException(event.label + " does not type parameter " + parameter);
                }
            }
            for (int i = 0; i < guards.size(); i++) {
                if (scope.type(guards.get(i)) != Kind.PREDICATE) {
                    throw new IllegalArgumentException(event.guards.get(i) + " is not a predicate");
                }
            }
            Set<String> assigned = new LinkedHashSet<>();
            for (String action : event.actions) {
                Assignment parsed = assignment(action);
                scope.typeAssignment(parsed, machine.variables);
                assigned.add(parsed.target);
            }
            if (event.label.equals("INITIALISATION") && !assigned.containsAll(machine.variables)) {
                throw new IllegalArgumentException(machine.name + " INITIALISATION does not assign every variable");
            }
        }

        private static void checkRefinement(Machine concrete, Machine abstraction) {
            for (Event event : concrete.events) {
                if (event.refines == null) {
                    continue;
                }
                Event abstractionEvent = abstraction.events.stream()
                        .filter(candidate -> candidate.label.equals(event.refines))
                        .findFirst()
                        .orElse(null);
                if (abstractionEvent == null) {
                    throw new IllegalArgumentException(concrete.name + "." + event.label + " refines missing " + event.refines);
                }
                if (!event.parameters.containsAll(abstractionEvent.parameters)) {
                    throw new IllegalArgumentException(event.label
                            + " drops an abstract parameter and gives no witness");
                }
            }
        }

        private Scope scope(Machine machine, Event event) {
            Scope scope = new Scope(machine.name + "." + event.label);
            for (String seen : machine.sees) {
                scope.importFrom(((Context) component(seen)).scope);
            }
            for (String variable : machine.variables) {
                scope.declareUntyped(variable);
            }
            scope.prelude();
            for (Formula invariant : machine.invariants) {
                scope.absorbMembership(predicate(invariant.text), machine.variables);
            }
            for (String parameter : event.parameters) {
                scope.declareUntyped(parameter);
            }
            for (String guard : event.guards) {
                scope.absorbMembership(predicate(guard), event.parameters);
            }
            return scope;
        }
    }

    private enum Kind {
        PREDICATE, SET, ELEMENT, FUNCTION, PAIR
    }

    private static final class Scope {
        final String where;
        final Map<String, Binding> bindings = new LinkedHashMap<>();

        Scope(String where) {
            this.where = where;
        }

        void prelude() {
            if (!bindings.containsKey("BOOL")) {
                declare("BOOL", Kind.SET, "BOOL");
                declare("TRUE", Kind.ELEMENT, "BOOL");
                declare("FALSE", Kind.ELEMENT, "BOOL");
            }
        }

        void declare(String name, Kind kind, String carrier) {
            declare(name, new Binding(kind, carrier, null, null));
        }

        void declareFunction(String name, String domainLeft, String domainRight, String range) {
            declare(name, new Binding(Kind.FUNCTION, range, domainLeft, domainRight));
        }

        private void declare(String name, Binding binding) {
            Binding previous = bindings.put(name, binding);
            if (previous != null && !previous.equals(binding)) {
                throw new IllegalArgumentException(where + " types " + name + " two ways");
            }
        }

        void declareUntyped(String name) {
            if (bindings.containsKey(name)) {
                throw new IllegalArgumentException(where + " redeclares " + name);
            }
            bindings.put(name, null);
        }

        boolean known(String name) {
            return bindings.containsKey(name);
        }

        boolean typed(String name) {
            return bindings.get(name) != null;
        }

        void importFrom(Scope other) {
            for (var entry : other.bindings.entrySet()) {
                if (entry.getValue() != null) {
                    declare(entry.getKey(), entry.getValue());
                }
            }
        }

        Scope copy(String where) {
            Scope copy = new Scope(where);
            copy.bindings.putAll(bindings);
            return copy;
        }

        void absorbPartition(Expr expr) {
            if (!(expr instanceof Call call) || !call.name.equals("partition")) {
                return;
            }
            if (call.args.isEmpty() || !(call.args.get(0) instanceof Ident ident) || type(ident) != Kind.SET) {
                throw new IllegalArgumentException(where + " partition does not name a set");
            }
            String carrier = ident.name;
            Set<String> seen = new LinkedHashSet<>();
            for (int i = 1; i < call.args.size(); i++) {
                if (!(call.args.get(i) instanceof SetExt ext)) {
                    throw new IllegalArgumentException(where + " partition cell is not a set extension");
                }
                for (Expr member : ext.members) {
                    if (!(member instanceof Ident constant)) {
                        throw new IllegalArgumentException(where + " partition cell is not a constant");
                    }
                    if (!seen.add(constant.name)) {
                        throw new IllegalArgumentException(where + " partition repeats " + constant.name);
                    }
                    Binding binding = bindings.get(constant.name);
                    if (binding == null) {
                        declare(constant.name, Kind.ELEMENT, carrier);
                    } else if (binding.kind != Kind.ELEMENT || !binding.carrier.equals(carrier)) {
                        throw new IllegalArgumentException(where + " partition retypes " + constant.name);
                    }
                }
            }
        }

        void absorbMembership(Expr expr, List<String> holders) {
            if (expr instanceof Rel rel && rel.op == Op.IN && rel.left instanceof Ident ident
                    && rel.right instanceof Ident set && holders.contains(ident.name)) {
                Binding right = bindings.get(set.name);
                if (right != null && right.kind == Kind.SET && !typed(ident.name)) {
                    declare(ident.name, Kind.ELEMENT, right.carrier);
                }
            }
        }

        void absorbSubset(Expr expr, List<String> holders) {
            if (expr instanceof Subset subset && subset.left instanceof Ident ident
                    && subset.right instanceof Ident set && holders.contains(ident.name)) {
                Binding right = bindings.get(set.name);
                if (right != null && right.kind == Kind.SET && !typed(ident.name)) {
                    declare(ident.name, Kind.SET, right.carrier);
                }
            }
        }

        void absorbFunction(Expr expr, List<String> holders) {
            if (!(expr instanceof Rel rel) || rel.op != Op.IN || !(rel.left instanceof Ident ident)
                    || !holders.contains(ident.name) || typed(ident.name)) {
                return;
            }
            if (!(rel.right instanceof Arrow arrow) || !(arrow.left instanceof Product product)
                    || !(product.left instanceof Ident domainLeft)
                    || !(product.right instanceof Ident domainRight)
                    || !(arrow.right instanceof Ident range)) {
                return;
            }
            Binding left = bindings.get(domainLeft.name);
            Binding right = bindings.get(domainRight.name);
            Binding result = bindings.get(range.name);
            if (left == null || right == null || result == null
                    || left.kind != Kind.SET || right.kind != Kind.SET || result.kind != Kind.SET) {
                return;
            }
            declareFunction(ident.name, left.carrier, right.carrier, result.carrier);
        }

        Kind type(Expr expr) {
            if (expr instanceof Ident ident) {
                if (!bindings.containsKey(ident.name)) {
                    throw new IllegalArgumentException(where + " uses undeclared " + ident.name);
                }
                Binding binding = bindings.get(ident.name);
                if (binding == null) {
                    throw new IllegalArgumentException(where + " uses untyped " + ident.name);
                }
                return binding.kind;
            }
            if (expr instanceof SetExt ext) {
                String carrier = null;
                for (Expr member : ext.members) {
                    if (type(member) != Kind.ELEMENT) {
                        throw new IllegalArgumentException(where + " set extension holds a non-element in " + expr);
                    }
                    String memberCarrier = bindings.get(((Ident) member).name).carrier;
                    if (carrier == null) {
                        carrier = memberCarrier;
                    } else if (!carrier.equals(memberCarrier)) {
                        throw new IllegalArgumentException(where + " mixes carriers in " + expr);
                    }
                }
                if (carrier == null) {
                    throw new IllegalArgumentException(where + " has an empty set extension");
                }
                return Kind.SET;
            }
            if (expr instanceof Call call) {
                Binding function = bindings.get(call.name);
                if (function != null && function.kind == Kind.FUNCTION) {
                    if (call.args.size() != 1 || !(call.args.get(0) instanceof Maplet maplet)) {
                        throw new IllegalArgumentException(where + " applies " + call.name + " to a non-maplet");
                    }
                    if (type(maplet.left) != Kind.ELEMENT || type(maplet.right) != Kind.ELEMENT) {
                        throw new IllegalArgumentException(where + " applies " + call.name + " to a non-element");
                    }
                    if (!carrierOf(maplet.left).equals(function.domainLeft)
                            || !carrierOf(maplet.right).equals(function.domainRight)) {
                        throw new IllegalArgumentException(where + " applies " + call.name + " outside its domain");
                    }
                    return Kind.ELEMENT;
                }
                if (!call.name.equals("partition")) {
                    throw new IllegalArgumentException(where + " has unknown operator " + call.name);
                }
                absorbPartition(call);
                type(call.args.get(0));
                for (int i = 1; i < call.args.size(); i++) {
                    if (type(call.args.get(i)) != Kind.SET) {
                        throw new IllegalArgumentException(where + " partition cell is not a set");
                    }
                }
                return Kind.PREDICATE;
            }
            if (expr instanceof Maplet maplet) {
                if (type(maplet.left) != Kind.ELEMENT || type(maplet.right) != Kind.ELEMENT) {
                    throw new IllegalArgumentException(where + " maplet is not a pair of elements");
                }
                return Kind.PAIR;
            }
            if (expr instanceof Product product) {
                if (type(product.left) != Kind.SET || type(product.right) != Kind.SET) {
                    throw new IllegalArgumentException(where + " product is not a pair of sets");
                }
                return Kind.SET;
            }
            if (expr instanceof Arrow arrow) {
                if (type(arrow.left) != Kind.SET || type(arrow.right) != Kind.SET) {
                    throw new IllegalArgumentException(where + " function arrow is not between sets");
                }
                return Kind.SET;
            }
            if (expr instanceof Inter inter) {
                if (type(inter.left) != Kind.SET || type(inter.right) != Kind.SET
                        || !setName(inter.left).equals(setName(inter.right))) {
                    throw new IllegalArgumentException(where + " intersects differently typed sets");
                }
                return Kind.SET;
            }
            if (expr instanceof Empty) {
                return Kind.SET;
            }
            if (expr instanceof Subset subset) {
                if (type(subset.left) != Kind.SET || type(subset.right) != Kind.SET
                        || !setName(subset.left).equals(setName(subset.right))) {
                    throw new IllegalArgumentException(where + " subset mixes carriers");
                }
                return Kind.PREDICATE;
            }
            if (expr instanceof Rel rel) {
                if (rel.op == Op.IN && rel.left instanceof Ident ident && functionTyped(ident.name)
                        && rel.right instanceof Arrow arrow && functionMatches(ident.name, arrow)) {
                    type(arrow);
                    return Kind.PREDICATE;
                }
                Kind left = type(rel.left);
                Kind right = type(rel.right);
                if (rel.op == Op.EQ && left == right && left != Kind.PREDICATE && left != Kind.PAIR) {
                    if (left == Kind.ELEMENT) {
                        String leftCarrier = carrierOf(rel.left);
                        String rightCarrier = carrierOf(rel.right);
                        if (!leftCarrier.equals(rightCarrier)) {
                            throw new IllegalArgumentException(where + " equates " + leftCarrier + " with " + rightCarrier);
                        }
                    }
                    return Kind.PREDICATE;
                }
                if (rel.op == Op.IN && left == Kind.ELEMENT && right == Kind.SET
                        && carrierOf(rel.left).equals(setName(rel.right))) {
                    return Kind.PREDICATE;
                }
                throw new IllegalArgumentException(where + " ill-typed " + expr);
            }
            if (expr instanceof Iff iff) {
                if (type(iff.left) != Kind.PREDICATE || type(iff.right) != Kind.PREDICATE) {
                    throw new IllegalArgumentException(where + " ⇔ joins non-predicates");
                }
                return Kind.PREDICATE;
            }
            throw new IllegalArgumentException(where + " cannot type " + expr);
        }

        void typeAssignment(Assignment assignment, List<String> variables) {
            if (!variables.contains(assignment.target)) {
                throw new IllegalArgumentException(where + " assigns " + assignment.target + ", which is not a variable of this machine");
            }
            Binding target = bindings.get(assignment.target);
            if (target == null || target.kind != Kind.ELEMENT) {
                throw new IllegalArgumentException(where + " assigns untyped " + assignment.target);
            }
            Kind right = type(assignment.value);
            if (assignment.member) {
                if (right != Kind.SET || !target.carrier.equals(setName(assignment.value))) {
                    throw new IllegalArgumentException(where + " ill-typed " + assignment);
                }
                return;
            }
            if (right != Kind.ELEMENT || !target.carrier.equals(carrierOf(assignment.value))) {
                throw new IllegalArgumentException(where + " ill-typed " + assignment);
            }
        }

        private boolean functionTyped(String name) {
            Binding binding = bindings.get(name);
            return binding != null && binding.kind == Kind.FUNCTION;
        }

        private boolean functionMatches(String name, Arrow arrow) {
            Binding function = bindings.get(name);
            if (!(arrow.left instanceof Product product)
                    || !(product.left instanceof Ident domainLeft)
                    || !(product.right instanceof Ident domainRight)
                    || !(arrow.right instanceof Ident range)) {
                return false;
            }
            Binding left = bindings.get(domainLeft.name);
            Binding right = bindings.get(domainRight.name);
            Binding result = bindings.get(range.name);
            return left != null && right != null && result != null
                    && left.carrier.equals(function.domainLeft)
                    && right.carrier.equals(function.domainRight)
                    && result.carrier.equals(function.carrier);
        }

        private String carrierOf(Expr expr) {
            if (expr instanceof Ident ident) {
                return bindings.get(ident.name).carrier;
            }
            if (expr instanceof Call call && functionTyped(call.name)) {
                return bindings.get(call.name).carrier;
            }
            throw new IllegalArgumentException(where + " has no carrier for " + expr);
        }

        private String setName(Expr expr) {
            if (expr instanceof Ident ident && bindings.get(ident.name).kind == Kind.SET) {
                return bindings.get(ident.name).carrier;
            }
            if (expr instanceof SetExt ext) {
                return bindings.get(((Ident) ext.members.get(0)).name).carrier;
            }
            if (expr instanceof Inter inter) {
                return setName(inter.left);
            }
            throw new IllegalArgumentException(where + " is not a set " + expr);
        }
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int at;

        Parser(String text) {
            this.tokens = lex(text);
        }

        Expr parsePredicate() {
            Expr left = parseRelation();
            while (peek(Tok.IFF)) {
                at++;
                left = new Iff(left, parseRelation());
            }
            return left;
        }

        Assignment parseAssignment() {
            Token target = expect(Tok.IDENT, "variable");
            if (peek(Tok.BECOMES)) {
                at++;
                return new Assignment(target.text, parseExpr(), false);
            }
            if (peek(Tok.BEQ)) {
                at++;
                return new Assignment(target.text, parseExpr(), true);
            }
            throw new IllegalArgumentException("expected ≔ or :∈ in " + target.text);
        }

        void end() {
            if (tokens.get(at).kind != Tok.END) {
                throw new IllegalArgumentException("trailing Event-B text " + tokens.get(at).text);
            }
        }

        private Expr parseRelation() {
            Expr left = parseExpr();
            if (peek(Tok.SUB)) {
                at++;
                return new Subset(left, parseExpr());
            }
            if (peek(Tok.EQ) || peek(Tok.IN)) {
                Op op = tokens.get(at).kind == Tok.EQ ? Op.EQ : Op.IN;
                at++;
                return new Rel(left, op, parseExpr());
            }
            return left;
        }

        private Expr parseExpr() {
            Expr left = parseInter();
            if (peek(Tok.TO)) {
                at++;
                return new Arrow(left, parseInter());
            }
            return left;
        }

        private Expr parseInter() {
            Expr left = parseProduct();
            while (peek(Tok.CAP)) {
                at++;
                left = new Inter(left, parseProduct());
            }
            return left;
        }

        private Expr parseProduct() {
            Expr left = parseMaplet();
            while (peek(Tok.TIMES)) {
                at++;
                left = new Product(left, parseMaplet());
            }
            return left;
        }

        private Expr parseMaplet() {
            Expr left = parsePrimary();
            while (peek(Tok.MAPSTO)) {
                at++;
                left = new Maplet(left, parsePrimary());
            }
            return left;
        }

        private Expr parsePrimary() {
            if (peek(Tok.EMPTY)) {
                at++;
                return new Empty();
            }
            if (peek(Tok.LBRACE)) {
                at++;
                List<Expr> members = new ArrayList<>();
                members.add(parseExpr());
                while (peek(Tok.COMMA)) {
                    at++;
                    members.add(parseExpr());
                }
                expect(Tok.RBRACE, "}");
                return new SetExt(members);
            }
            if (peek(Tok.LPAREN)) {
                at++;
                Expr inner = parsePredicate();
                expect(Tok.RPAREN, ")");
                return inner;
            }
            Token ident = expect(Tok.IDENT, "identifier");
            if (!peek(Tok.LPAREN)) {
                return new Ident(ident.text);
            }
            at++;
            List<Expr> args = new ArrayList<>();
            if (!peek(Tok.RPAREN)) {
                args.add(parseExpr());
                while (peek(Tok.COMMA)) {
                    at++;
                    args.add(parseExpr());
                }
            }
            expect(Tok.RPAREN, ")");
            return new Call(ident.text, args);
        }

        private boolean peek(Tok kind) {
            return tokens.get(at).kind == kind;
        }

        private Token expect(Tok kind, String name) {
            Token token = tokens.get(at);
            if (token.kind != kind) {
                throw new IllegalArgumentException("expected " + name + " but found " + token.text);
            }
            at++;
            return token;
        }
    }

    private static List<Token> lex(String text) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == ':' && i + 1 < text.length() && text.charAt(i + 1) == '\u2208') {
                tokens.add(new Token(Tok.BEQ, ":\u2208"));
                i += 2;
                continue;
            }
            if (c == '\u2208') {
                tokens.add(new Token(Tok.IN, "\u2208"));
                i++;
                continue;
            }
            if (c == '\u2254') {
                tokens.add(new Token(Tok.BECOMES, "\u2254"));
                i++;
                continue;
            }
            if (c == '\u21D4') {
                tokens.add(new Token(Tok.IFF, "\u21D4"));
                i++;
                continue;
            }
            if (c == '\u2286') {
                tokens.add(new Token(Tok.SUB, "\u2286"));
                i++;
                continue;
            }
            if (c == '\u2229') {
                tokens.add(new Token(Tok.CAP, "\u2229"));
                i++;
                continue;
            }
            if (c == '\u2205') {
                tokens.add(new Token(Tok.EMPTY, "\u2205"));
                i++;
                continue;
            }
            if (c == '\u00D7') {
                tokens.add(new Token(Tok.TIMES, "\u00D7"));
                i++;
                continue;
            }
            if (c == '\u2192') {
                tokens.add(new Token(Tok.TO, "\u2192"));
                i++;
                continue;
            }
            if (c == '\u21A6') {
                tokens.add(new Token(Tok.MAPSTO, "\u21A6"));
                i++;
                continue;
            }
            Tok punct = switch (c) {
                case '=' -> Tok.EQ;
                case '(' -> Tok.LPAREN;
                case ')' -> Tok.RPAREN;
                case '{' -> Tok.LBRACE;
                case '}' -> Tok.RBRACE;
                case ',' -> Tok.COMMA;
                default -> null;
            };
            if (punct != null) {
                tokens.add(new Token(punct, String.valueOf(c)));
                i++;
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                i++;
                while (i < text.length() && (Character.isLetterOrDigit(text.charAt(i)) || text.charAt(i) == '_')) {
                    i++;
                }
                tokens.add(new Token(Tok.IDENT, text.substring(start, i)));
                continue;
            }
            throw new IllegalArgumentException("not Event-B text at '" + c + "' in " + text);
        }
        tokens.add(new Token(Tok.END, ""));
        return tokens;
    }

    private static List<Element> children(Element element) {
        List<Element> elements = new ArrayList<>();
        NodeList nodes = element.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (node instanceof Element child) {
                elements.add(child);
            }
        }
        return elements;
    }

    private static String required(Element element, String attribute, String where) {
        String value = element.getAttribute(attribute);
        if (value.isBlank()) {
            throw new IllegalArgumentException(where + " " + element.getTagName() + " lacks " + attribute);
        }
        return value;
    }

    private static void requireDistinct(String where, List<String> names) {
        Set<String> seen = new LinkedHashSet<>();
        for (String name : names) {
            if (!seen.add(name)) {
                throw new IllegalArgumentException(where + " repeats " + name);
            }
        }
    }

    private static String stem(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? fileName : fileName.substring(0, dot);
    }

    private static String one(String body, String predicate) {
        List<String> values = all(body, predicate);
        return values.isEmpty() ? "" : values.get(0);
    }

    private static List<String> all(String body, String predicate) {
        List<String> values = new ArrayList<>();
        String token = predicate + " ";
        int from = 0;
        while (from < body.length()) {
            int at = body.indexOf(token, from);
            if (at < 0) {
                return values;
            }
            Matcher literal = LITERAL.matcher(body.substring(at + token.length()));
            if (!literal.find()) {
                throw new IllegalArgumentException(predicate + " has no literal");
            }
            values.add(literal.group(1));
            from = at + token.length() + literal.end();
        }
        return values;
    }

    private enum Tok {
        IDENT, IN, EQ, BEQ, BECOMES, IFF, SUB, CAP, EMPTY, TIMES, TO, MAPSTO,
        LPAREN, RPAREN, LBRACE, RBRACE, COMMA, END
    }

    private enum Op {
        EQ, IN
    }

    private sealed interface Expr permits Ident, SetExt, Call, Rel, Iff, Subset, Inter, Empty, Product, Arrow, Maplet {
    }

    private record Ident(String name) implements Expr {
        @Override public String toString() {
            return name;
        }
    }

    private record SetExt(List<Expr> members) implements Expr {
        @Override public String toString() {
            return members.toString();
        }
    }

    private record Call(String name, List<Expr> args) implements Expr {
        @Override public String toString() {
            return name + args;
        }
    }

    private record Rel(Expr left, Op op, Expr right) implements Expr {
        @Override public String toString() {
            return left + (op == Op.EQ ? "=" : "\u2208") + right;
        }
    }

    private record Iff(Expr left, Expr right) implements Expr {
        @Override public String toString() {
            return left + "\u21D4" + right;
        }
    }

    private record Subset(Expr left, Expr right) implements Expr {
        @Override public String toString() {
            return left + "\u2286" + right;
        }
    }

    private record Inter(Expr left, Expr right) implements Expr {
        @Override public String toString() {
            return left + "\u2229" + right;
        }
    }

    private record Empty() implements Expr {
        @Override public String toString() {
            return "\u2205";
        }
    }

    private record Product(Expr left, Expr right) implements Expr {
        @Override public String toString() {
            return left + "\u00D7" + right;
        }
    }

    private record Arrow(Expr left, Expr right) implements Expr {
        @Override public String toString() {
            return left + "\u2192" + right;
        }
    }

    private record Maplet(Expr left, Expr right) implements Expr {
        @Override public String toString() {
            return left + "\u21A6" + right;
        }
    }

    private record Assignment(String target, Expr value, boolean member) {
        @Override public String toString() {
            return target + (member ? ":\u2208" : " \u2254 ") + value;
        }
    }

    private record Token(Tok kind, String text) {
    }

    private record Binding(Kind kind, String carrier, String domainLeft, String domainRight) {
    }

    private record Formula(String label, String text) {
    }

    private record Source(String name, byte[] bytes) {
    }

    private sealed interface Component permits Context, Machine {
    }

    private static final class Context implements Component {
        final String name;
        final List<String> sets = new ArrayList<>();
        final List<String> constants = new ArrayList<>();
        final List<Formula> axioms = new ArrayList<>();
        Scope scope;

        Context(String name) {
            this.name = name;
        }
    }

    private static final class Machine implements Component {
        final String name;
        final List<String> sees = new ArrayList<>();
        String refines;
        final List<String> variables = new ArrayList<>();
        final List<Formula> invariants = new ArrayList<>();
        final List<Event> events = new ArrayList<>();

        Machine(String name) {
            this.name = name;
        }
    }

    private static final class Event {
        final String label;
        String refines;
        final List<String> parameters = new ArrayList<>();
        final List<String> guards = new ArrayList<>();
        final List<String> actions = new ArrayList<>();

        Event(String label) {
            this.label = label;
        }
    }
}
