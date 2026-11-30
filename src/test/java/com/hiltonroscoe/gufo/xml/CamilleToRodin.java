package com.hiltonroscoe.gufo.xml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Translates Camille text, the Rodin TextEditor grammar, into a Rodin project
 * save. One {@code .camille} file is one component and opens with
 * {@code context} or {@code machine}. A label is {@code @label} followed by a
 * formula, and a comment attaches to the preceding element. The XML this
 * writes is a generated save. It is not the source.
 */
final class CamilleToRodin {

    private static final Set<String> KEYWORDS = Set.of(
            "context", "machine", "sets", "constants", "axioms", "variables",
            "invariants", "events", "event", "sees", "refines", "any", "where",
            "then", "end", "theorem", "extends", "variant", "with", "ordinary",
            "convergent", "anticipated");

    private CamilleToRodin() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("usage: CamilleToRodin SOURCE_DIR DEST_DIR");
            System.exit(2);
        }
        try {
            translate(Path.of(args[0]), Path.of(args[1]));
        } catch (IllegalArgumentException failure) {
            System.err.println(failure.getMessage());
            System.exit(1);
        }
    }

    static void translate(Path source, Path dest) throws IOException {
        Files.createDirectories(dest);
        List<Path> files;
        try (var paths = Files.list(source)) {
            files = paths.filter(path -> path.getFileName().toString().endsWith(".camille"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        }
        if (files.isEmpty()) {
            throw new IllegalArgumentException(source + " has no Camille files");
        }
        for (Path path : files) {
            String fileName = path.getFileName().toString();
            Component component = parse(Files.readString(path, StandardCharsets.UTF_8), fileName);
            String stem = fileName.substring(0, fileName.length() - ".camille".length());
            if (!stem.equals(component.name)) {
                throw new IllegalArgumentException(fileName + " declares " + component.name);
            }
            String extension = "context".equals(component.kind) ? ".buc" : ".bum";
            Files.writeString(dest.resolve(component.name + extension), render(component), StandardCharsets.UTF_8);
        }
    }

    private static String esc(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static List<Token> tokenize(String text, String name) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        int n = text.length();
        while (i < n) {
            int start = i;
            while (i < n && isSpace(text.charAt(i))) {
                i++;
            }
            if (i >= n) {
                break;
            }
            if (text.startsWith("/*", i)) {
                int end = text.indexOf("*/", i + 2);
                if (end < 0) {
                    throw new IllegalArgumentException(name + ": unclosed comment");
                }
                String body = collapse(text.substring(i + 2, end));
                if (!body.isEmpty()) {
                    tokens.add(Token.comment(body));
                }
                i = end + 2;
            } else if (text.startsWith("//", i)) {
                int end = text.indexOf('\n', i + 2);
                if (end < 0) {
                    end = n;
                }
                String body = text.substring(i + 2, end).strip();
                if (!body.isEmpty()) {
                    tokens.add(Token.comment(body));
                }
                i = end;
            } else if (text.charAt(i) == '@') {
                int j = i + 1;
                while (j < n && isWordChar(text.charAt(j))) {
                    j++;
                }
                if (j == i + 1) {
                    throw new IllegalArgumentException(name + ": empty label");
                }
                String label = text.substring(i + 1, j);
                while (j < n && (text.charAt(j) == ' ' || text.charAt(j) == '\t')) {
                    j++;
                }
                int k = j;
                while (k < n && text.charAt(k) != '\n'
                        && !text.startsWith("/*", k) && !text.startsWith("//", k)) {
                    k++;
                }
                String formula = text.substring(j, k).strip();
                if (formula.isEmpty()) {
                    throw new IllegalArgumentException(name + ": @" + label + " has no formula");
                }
                tokens.add(Token.labeled(label, formula));
                i = k;
            } else if (isWordStart(text.charAt(i))) {
                int j = i + 1;
                while (j < n && isWordChar(text.charAt(j))) {
                    j++;
                }
                tokens.add(Token.word(text.substring(i, j)));
                i = j;
            } else {
                int end = Math.min(n, i + 20);
                throw new IllegalArgumentException(name + ": unexpected " + text.substring(i, end));
            }
            if (i <= start) {
                throw new IllegalArgumentException(name + ": parser did not advance");
            }
        }
        return tokens;
    }

    private static boolean isSpace(char c) {
        return c == ' ' || c == '\t' || c == '\r' || c == '\n';
    }

    private static boolean isWordStart(char c) {
        return c == '_' || Character.isLetterOrDigit(c);
    }

    private static boolean isWordChar(char c) {
        return isWordStart(c);
    }

    private static String collapse(String text) {
        return text.strip().replaceAll("\\s+", " ");
    }

    private static Component parse(String text, String name) {
        Parser parser = new Parser(tokenize(text, name), name);
        String kind = parser.word();
        if (!kind.equals("context") && !kind.equals("machine")) {
            parser.fail("expected context or machine, found " + kind);
        }
        String componentName = parser.word();
        if (KEYWORDS.contains(componentName)) {
            parser.fail(componentName + " is a keyword");
        }
        Component component = new Component(kind, componentName);
        component.comment = parser.comments();
        while (true) {
            Token token = parser.peek();
            if (token == null) {
                parser.fail("component is missing end");
            }
            if (token.is("comment")) {
                component.comment = join(component.comment, parser.comments());
                continue;
            }
            if (!token.is("word")) {
                parser.fail("unexpected " + token);
            }
            String word = token.a;
            if (word.equals("end")) {
                parser.advance();
                break;
            }
            parser.advance();
            if (word.equals("extends")) {
                parser.fail("context extension is not a refinement and is not emitted");
            } else if (word.equals("refines")) {
                component.refines = parser.word();
                component.comment = join(component.comment, parser.comments());
            } else if (word.equals("sees")) {
                component.sees.addAll(readIdentifiers(parser));
            } else if (word.equals("sets")) {
                component.sets.addAll(readNames(parser));
            } else if (word.equals("constants")) {
                component.constants.addAll(readNames(parser));
            } else if (word.equals("axioms")) {
                component.axioms.addAll(readPredicates(parser));
            } else if (word.equals("variables")) {
                component.variables.addAll(readNames(parser));
            } else if (word.equals("invariants")) {
                component.invariants.addAll(readPredicates(parser));
            } else if (word.equals("events")) {
                component.events.addAll(readEvents(parser));
                break;
            } else if (word.equals("variant") || word.equals("with") || word.equals("ordinary")
                    || word.equals("convergent") || word.equals("anticipated")) {
                parser.fail(word + " is outside this Camille subset");
            } else {
                parser.fail("unexpected " + word);
            }
        }
        String trailing = parser.comments();
        if (!trailing.isEmpty()) {
            component.comment = join(component.comment, trailing);
        }
        if (parser.peek() != null) {
            parser.fail("trailing " + parser.peek());
        }
        return component;
    }

    private static List<String> readIdentifiers(Parser parser) {
        return readNames(parser).stream().map(Named::name).toList();
    }

    private static List<Named> readNames(Parser parser) {
        List<Named> found = new ArrayList<>();
        while (true) {
            String comment = parser.comments();
            if (!comment.isEmpty()) {
                if (found.isEmpty()) {
                    parser.fail("a comment is not attached to a name");
                }
                Named previous = found.remove(found.size() - 1);
                found.add(new Named(previous.name, join(previous.comment, comment)));
                continue;
            }
            Token token = parser.peek();
            if (token == null || !token.is("word") || KEYWORDS.contains(token.a)) {
                break;
            }
            parser.advance();
            found.add(new Named(token.a, ""));
        }
        return found;
    }

    private static List<Predicate> readPredicates(Parser parser) {
        List<Predicate> found = new ArrayList<>();
        while (true) {
            String comment = parser.comments();
            if (!comment.isEmpty()) {
                if (found.isEmpty()) {
                    parser.fail("a comment is not attached to a predicate");
                }
                Predicate previous = found.remove(found.size() - 1);
                found.add(new Predicate(previous.label, previous.formula,
                        join(previous.comment, comment), previous.theorem));
                continue;
            }
            Token token = parser.peek();
            boolean theorem = false;
            if (token != null && token.is("word") && token.a.equals("theorem")) {
                theorem = true;
                parser.advance();
                token = parser.peek();
            }
            if (token == null || !token.is("labeled")) {
                break;
            }
            parser.advance();
            found.add(new Predicate(token.a, token.b, "", theorem));
        }
        return found;
    }

    private static List<Event> readEvents(Parser parser) {
        List<Event> events = new ArrayList<>();
        while (true) {
            String comment = parser.comments();
            if (!comment.isEmpty()) {
                if (events.isEmpty()) {
                    parser.fail("a comment is not attached to an event");
                }
                events.get(events.size() - 1).comment = join(events.get(events.size() - 1).comment, comment);
                continue;
            }
            Token token = parser.peek();
            if (token == null) {
                parser.fail("events are missing end");
            }
            if (!token.is("word")) {
                parser.fail("unexpected " + token);
            }
            if (token.a.equals("end")) {
                parser.advance();
                break;
            }
            if (!token.a.equals("event")) {
                parser.fail("expected event, found " + token.a);
            }
            parser.advance();
            Event event = new Event(parser.word());
            event.comment = parser.comments();
            while (true) {
                Token clause = parser.peek();
                if (clause == null || !clause.is("word")) {
                    parser.fail("event " + event.label + " is missing end");
                }
                if (clause.a.equals("end")) {
                    parser.advance();
                    break;
                }
                parser.advance();
                if (clause.a.equals("refines")) {
                    event.refines = parser.word();
                    event.comment = join(event.comment, parser.comments());
                } else if (clause.a.equals("any")) {
                    event.parameters.addAll(readIdentifiers(parser));
                } else if (clause.a.equals("where")) {
                    for (Predicate predicate : readPredicates(parser)) {
                        event.guards.add(new Formula(predicate.label, predicate.formula, predicate.comment));
                    }
                } else if (clause.a.equals("then")) {
                    for (Predicate predicate : readPredicates(parser)) {
                        event.actions.add(new Formula(predicate.label, predicate.formula, predicate.comment));
                    }
                } else {
                    parser.fail("unexpected " + clause.a + " in event " + event.label);
                }
            }
            events.add(event);
        }
        return events;
    }

    private static String join(String left, String right) {
        if (!left.isEmpty() && !right.isEmpty()) {
            return left + "\n" + right;
        }
        return left.isEmpty() ? right : left;
    }

    private static String attr(String comment) {
        if (comment.isEmpty()) {
            return "";
        }
        return " org.eventb.core.comment=\"" + esc(comment) + "\"";
    }

    private static String elementName(String event, String label) {
        if (event.equals("INITIALISATION")) {
            return label;
        }
        return event + "_" + label;
    }

    private static String render(Component component) {
        if (component.kind.equals("context")) {
            return renderContext(component);
        }
        return renderMachine(component);
    }

    private static String renderContext(Component component) {
        StringBuilder out = new StringBuilder();
        out.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        out.append("<org.eventb.core.contextFile\n");
        out.append("    version=\"3\"\n");
        out.append("    org.eventb.core.configuration=\"org.eventb.core.fwd\"").append(attr(component.comment)).append('\n');
        out.append("    alt=\"").append(esc(component.name)).append("\">\n");
        for (Named set : component.sets) {
            out.append("  <org.eventb.core.carrierSet")
                    .append(" name=\"").append(esc(set.name)).append("\"")
                    .append(" org.eventb.core.identifier=\"").append(esc(set.name)).append("\"")
                    .append(attr(set.comment)).append("/>\n");
        }
        for (Named constant : component.constants) {
            out.append("  <org.eventb.core.constant")
                    .append(" name=\"").append(esc(constant.name)).append("\"")
                    .append(" org.eventb.core.identifier=\"").append(esc(constant.name)).append("\"")
                    .append(attr(constant.comment)).append("/>\n");
        }
        for (Predicate axiom : component.axioms) {
            out.append("  <org.eventb.core.axiom")
                    .append(" name=\"").append(esc(axiom.label)).append("\"")
                    .append(" org.eventb.core.label=\"").append(esc(axiom.label)).append("\"")
                    .append(" org.eventb.core.predicate=\"").append(esc(axiom.formula)).append("\"")
                    .append(" org.eventb.core.theorem=\"").append(axiom.theorem ? "true" : "false").append("\"")
                    .append(attr(axiom.comment)).append("/>\n");
        }
        out.append("</org.eventb.core.contextFile>\n");
        return out.toString();
    }

    private static String renderMachine(Component component) {
        StringBuilder out = new StringBuilder();
        out.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        out.append("<org.eventb.core.machineFile\n");
        out.append("    version=\"5\"\n");
        out.append("    org.eventb.core.configuration=\"org.eventb.core.fwd\"").append(attr(component.comment)).append('\n');
        out.append("    alt=\"").append(esc(component.name)).append("\">\n");
        if (!component.refines.isEmpty()) {
            out.append("  <org.eventb.core.refinesMachine")
                    .append(" name=\"refines_").append(esc(component.refines)).append("\"")
                    .append(" org.eventb.core.target=\"").append(esc(component.refines)).append("\"/>\n");
        }
        for (String seen : component.sees) {
            out.append("  <org.eventb.core.seesContext")
                    .append(" name=\"sees_").append(esc(seen)).append("\"")
                    .append(" org.eventb.core.target=\"").append(esc(seen)).append("\"/>\n");
        }
        for (Named variable : component.variables) {
            out.append("  <org.eventb.core.variable")
                    .append(" name=\"").append(esc(variable.name)).append("\"")
                    .append(" org.eventb.core.identifier=\"").append(esc(variable.name)).append("\"")
                    .append(attr(variable.comment)).append("/>\n");
        }
        for (Predicate invariant : component.invariants) {
            out.append("  <org.eventb.core.invariant")
                    .append(" name=\"").append(esc(invariant.label)).append("\"")
                    .append(" org.eventb.core.label=\"").append(esc(invariant.label)).append("\"")
                    .append(" org.eventb.core.predicate=\"").append(esc(invariant.formula)).append("\"")
                    .append(" org.eventb.core.theorem=\"").append(invariant.theorem ? "true" : "false").append("\"")
                    .append(attr(invariant.comment)).append("/>\n");
        }
        for (Event event : component.events) {
            out.append("  <org.eventb.core.event")
                    .append(" name=\"").append(esc(event.label)).append("\"")
                    .append(" org.eventb.core.convergence=\"0\"")
                    .append(" org.eventb.core.extended=\"false\"")
                    .append(" org.eventb.core.label=\"").append(esc(event.label)).append("\"")
                    .append(attr(event.comment)).append(">\n");
            if (!event.refines.isEmpty()) {
                out.append("    <org.eventb.core.refinesEvent")
                        .append(" name=\"").append(esc(event.label)).append("_refines\"")
                        .append(" org.eventb.core.target=\"").append(esc(event.refines)).append("\"/>\n");
            }
            for (String parameter : event.parameters) {
                String element = elementName(event.label, parameter);
                out.append("    <org.eventb.core.parameter")
                        .append(" name=\"").append(esc(element)).append("\"")
                        .append(" org.eventb.core.identifier=\"").append(esc(parameter)).append("\"/>\n");
            }
            for (Formula guard : event.guards) {
                String element = elementName(event.label, guard.label);
                out.append("    <org.eventb.core.guard")
                        .append(" name=\"").append(esc(element)).append("\"")
                        .append(" org.eventb.core.label=\"").append(esc(guard.label)).append("\"")
                        .append(" org.eventb.core.predicate=\"").append(esc(guard.formula)).append("\"")
                        .append(" org.eventb.core.theorem=\"false\"")
                        .append(attr(guard.comment)).append("/>\n");
            }
            for (Formula action : event.actions) {
                String element = elementName(event.label, action.label);
                out.append("    <org.eventb.core.action")
                        .append(" name=\"").append(esc(element)).append("\"")
                        .append(" org.eventb.core.assignment=\"").append(esc(action.formula)).append("\"")
                        .append(" org.eventb.core.label=\"").append(esc(action.label)).append("\"")
                        .append(attr(action.comment)).append("/>\n");
            }
            out.append("  </org.eventb.core.event>\n");
        }
        out.append("</org.eventb.core.machineFile>\n");
        return out.toString();
    }

    private record Token(String kind, String a, String b) {
        static Token comment(String body) {
            return new Token("comment", body, "");
        }

        static Token word(String word) {
            return new Token("word", word, "");
        }

        static Token labeled(String label, String formula) {
            return new Token("labeled", label, formula);
        }

        boolean is(String expected) {
            return kind.equals(expected);
        }

        @Override
        public String toString() {
            if (b.isEmpty()) {
                return "(" + kind + ", " + a + ")";
            }
            return "(" + kind + ", " + a + ", " + b + ")";
        }
    }

    private static final class Parser {
        private final List<Token> tokens;
        private final String name;
        private int index;

        Parser(List<Token> tokens, String name) {
            this.tokens = tokens;
            this.name = name;
        }

        Token peek() {
            return index < tokens.size() ? tokens.get(index) : null;
        }

        void advance() {
            index++;
        }

        void fail(String message) {
            throw new IllegalArgumentException(name + ": " + message);
        }

        String comments() {
            List<String> parts = new ArrayList<>();
            while (peek() != null && peek().is("comment")) {
                parts.add(tokens.get(index).a);
                index++;
            }
            return String.join("\n", parts);
        }

        String word() {
            comments();
            Token token = peek();
            if (token == null || !token.is("word")) {
                fail("expected a word, found " + token);
            }
            index++;
            return token.a;
        }
    }

    private static final class Component {
        final String kind;
        final String name;
        String comment = "";
        String refines = "";
        final List<String> sees = new ArrayList<>();
        final List<Named> sets = new ArrayList<>();
        final List<Named> constants = new ArrayList<>();
        final List<Predicate> axioms = new ArrayList<>();
        final List<Named> variables = new ArrayList<>();
        final List<Predicate> invariants = new ArrayList<>();
        final List<Event> events = new ArrayList<>();

        Component(String kind, String name) {
            this.kind = kind;
            this.name = name;
        }
    }

    private record Named(String name, String comment) {
    }

    private record Predicate(String label, String formula, String comment, boolean theorem) {
    }

    private record Formula(String label, String formula, String comment) {
    }

    private static final class Event {
        final String label;
        String comment = "";
        String refines = "";
        final List<String> parameters = new ArrayList<>();
        final List<Formula> guards = new ArrayList<>();
        final List<Formula> actions = new ArrayList<>();

        Event(String label) {
            this.label = label;
        }
    }
}
