#!/usr/bin/env python3
"""Translate Camille text into a Rodin project save.

One ``.camille`` file is one component and opens with ``context`` or
``machine``. The grammar is the Rodin TextEditor grammar: a label is
``@label`` followed by a formula, and a comment attaches to the preceding
element. The XML this writes is a generated save. It is not the source.
"""

from __future__ import annotations

import sys
import xml.sax.saxutils
from pathlib import Path

KEYWORDS = {
    "context", "machine", "sets", "constants", "axioms", "variables",
    "invariants", "events", "event", "sees", "refines", "any", "where",
    "then", "end", "theorem", "extends", "variant", "with", "ordinary",
    "convergent", "anticipated",
}


def esc(text: str) -> str:
    return xml.sax.saxutils.escape(text, {'"': "&quot;"})


def tokenize(text: str, name: str) -> list[tuple]:
    tokens: list[tuple] = []
    i = 0
    n = len(text)
    while i < n:
        start = i
        while i < n and text[i] in " \t\r\n":
            i += 1
        if i >= n:
            break
        if text.startswith("/*", i):
            end = text.find("*/", i + 2)
            if end < 0:
                raise SystemExit(f"{name}: unclosed comment")
            body = " ".join(text[i + 2:end].split())
            if body:
                tokens.append(("comment", body))
            i = end + 2
        elif text.startswith("//", i):
            end = text.find("\n", i + 2)
            if end < 0:
                end = n
            body = text[i + 2:end].strip()
            if body:
                tokens.append(("comment", body))
            i = end
        elif text[i] == "@":
            j = i + 1
            while j < n and (text[j].isalnum() or text[j] == "_"):
                j += 1
            if j == i + 1:
                raise SystemExit(f"{name}: empty label")
            label = text[i + 1:j]
            while j < n and text[j] in " \t":
                j += 1
            k = j
            while k < n and text[k] != "\n" and not text.startswith("/*", k) and not text.startswith("//", k):
                k += 1
            formula = text[j:k].strip()
            if not formula:
                raise SystemExit(f"{name}: @{label} has no formula")
            tokens.append(("labeled", label, formula))
            i = k
        elif text[i].isalnum() or text[i] == "_":
            j = i + 1
            while j < n and (text[j].isalnum() or text[j] == "_"):
                j += 1
            tokens.append(("word", text[i:j]))
            i = j
        else:
            raise SystemExit(f"{name}: unexpected {text[i:i + 20]!r}")
        if i <= start:
            raise SystemExit(f"{name}: parser did not advance")
    return tokens


class Parser:
    def __init__(self, tokens: list[tuple], name: str):
        self.tokens = tokens
        self.name = name
        self.i = 0

    def peek(self) -> tuple | None:
        return self.tokens[self.i] if self.i < len(self.tokens) else None

    def fail(self, message: str) -> None:
        raise SystemExit(f"{self.name}: {message}")

    def comments(self) -> str:
        parts: list[str] = []
        while self.peek() and self.peek()[0] == "comment":
            parts.append(self.tokens[self.i][1])
            self.i += 1
        return "\n".join(parts)

    def word(self) -> str:
        self.comments()
        token = self.peek()
        if token is None or token[0] != "word":
            self.fail(f"expected a word, found {token}")
        self.i += 1
        return token[1]


def join(left: str, right: str) -> str:
    if left and right:
        return left + "\n" + right
    return left or right


class Component:
    def __init__(self, kind: str, name: str):
        self.kind = kind
        self.name = name
        self.comment = ""
        self.refines = ""
        self.sees: list[str] = []
        self.sets: list[tuple[str, str]] = []
        self.constants: list[tuple[str, str]] = []
        self.axioms: list[tuple[str, str, str, bool]] = []
        self.variables: list[tuple[str, str]] = []
        self.invariants: list[tuple[str, str, str, bool]] = []
        self.events: list[Event] = []


class Event:
    def __init__(self, label: str):
        self.label = label
        self.comment = ""
        self.refines = ""
        self.parameters: list[str] = []
        self.guards: list[tuple[str, str, str]] = []
        self.actions: list[tuple[str, str, str]] = []


def parse(text: str, name: str) -> Component:
    parser = Parser(tokenize(text, name), name)
    kind = parser.word()
    if kind not in ("context", "machine"):
        parser.fail(f"expected context or machine, found {kind}")
    component_name = parser.word()
    if component_name in KEYWORDS:
        parser.fail(f"{component_name} is a keyword")
    component = Component(kind, component_name)
    component.comment = parser.comments()
    while True:
        token = parser.peek()
        if token is None:
            parser.fail("component is missing end")
        if token[0] == "comment":
            component.comment = join(component.comment, parser.comments())
            continue
        if token[0] != "word":
            parser.fail(f"unexpected {token}")
        word = token[1]
        if word == "end":
            parser.i += 1
            break
        parser.i += 1
        if word == "extends":
            parser.fail("context extension is not a refinement and is not emitted")
        elif word == "refines":
            component.refines = parser.word()
            component.comment = join(component.comment, parser.comments())
        elif word == "sees":
            component.sees.extend(read_identifiers(parser))
        elif word == "sets":
            component.sets.extend(read_names(parser))
        elif word == "constants":
            component.constants.extend(read_names(parser))
        elif word == "axioms":
            component.axioms.extend(read_predicates(parser))
        elif word == "variables":
            component.variables.extend(read_names(parser))
        elif word == "invariants":
            component.invariants.extend(read_predicates(parser))
        elif word == "events":
            component.events.extend(read_events(parser))
            break
        elif word in ("variant", "with", "ordinary", "convergent", "anticipated"):
            parser.fail(f"{word} is outside this Camille subset")
        else:
            parser.fail(f"unexpected {word}")
    trailing = parser.comments()
    if trailing:
        component.comment = join(component.comment, trailing)
    if parser.peek() is not None:
        parser.fail(f"trailing {parser.peek()}")
    return component


def read_identifiers(parser: Parser) -> list[str]:
    return [identifier for identifier, _comment in read_names(parser)]


def read_names(parser: Parser) -> list[tuple[str, str]]:
    found: list[tuple[str, str]] = []
    while True:
        comment = parser.comments()
        if comment:
            if not found:
                parser.fail("a comment is not attached to a name")
            identifier, previous = found[-1]
            found[-1] = (identifier, join(previous, comment))
            continue
        token = parser.peek()
        if token is None or token[0] != "word" or token[1] in KEYWORDS:
            break
        parser.i += 1
        found.append((token[1], ""))
    return found


def read_predicates(parser: Parser) -> list[tuple[str, str, str, bool]]:
    found: list[tuple[str, str, str, bool]] = []
    while True:
        comment = parser.comments()
        if comment:
            if not found:
                parser.fail("a comment is not attached to a predicate")
            label, formula, previous, theorem = found[-1]
            found[-1] = (label, formula, join(previous, comment), theorem)
            continue
        token = parser.peek()
        theorem = False
        if token and token[0] == "word" and token[1] == "theorem":
            theorem = True
            parser.i += 1
            token = parser.peek()
        if token is None or token[0] != "labeled":
            break
        parser.i += 1
        found.append((token[1], token[2], "", theorem))
    return found


def read_events(parser: Parser) -> list[Event]:
    events: list[Event] = []
    while True:
        comment = parser.comments()
        if comment:
            if not events:
                parser.fail("a comment is not attached to an event")
            events[-1].comment = join(events[-1].comment, comment)
            continue
        token = parser.peek()
        if token is None:
            parser.fail("events are missing end")
        if token[0] != "word":
            parser.fail(f"unexpected {token}")
        if token[1] == "end":
            parser.i += 1
            break
        if token[1] != "event":
            parser.fail(f"expected event, found {token[1]}")
        parser.i += 1
        event = Event(parser.word())
        event.comment = parser.comments()
        while True:
            clause = parser.peek()
            if clause is None or clause[0] != "word":
                parser.fail(f"event {event.label} is missing end")
            if clause[1] == "end":
                parser.i += 1
                break
            parser.i += 1
            if clause[1] == "refines":
                event.refines = parser.word()
                event.comment = join(event.comment, parser.comments())
            elif clause[1] == "any":
                event.parameters.extend(read_identifiers(parser))
            elif clause[1] == "where":
                for label, formula, note, _theorem in read_predicates(parser):
                    event.guards.append((label, formula, note))
            elif clause[1] == "then":
                for label, formula, note, _theorem in read_predicates(parser):
                    event.actions.append((label, formula, note))
            else:
                parser.fail(f"unexpected {clause[1]} in event {event.label}")
        events.append(event)
    return events


def attr(comment: str) -> str:
    if not comment:
        return ""
    return f' org.eventb.core.comment="{esc(comment)}"'


def element_name(event: str, label: str) -> str:
    if event == "INITIALISATION":
        return label
    return f"{event}_{label}"


def render(component: Component) -> str:
    if component.kind == "context":
        return render_context(component)
    return render_machine(component)


def render_context(component: Component) -> str:
    lines = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        "<org.eventb.core.contextFile",
        '    version="3"',
        '    org.eventb.core.configuration="org.eventb.core.fwd"' + attr(component.comment),
        f'    alt="{esc(component.name)}">',
    ]
    for identifier, comment in component.sets:
        lines.append(
            "  <org.eventb.core.carrierSet"
            f' name="{esc(identifier)}" org.eventb.core.identifier="{esc(identifier)}"'
            + attr(comment) + "/>"
        )
    for identifier, comment in component.constants:
        lines.append(
            "  <org.eventb.core.constant"
            f' name="{esc(identifier)}" org.eventb.core.identifier="{esc(identifier)}"'
            + attr(comment) + "/>"
        )
    for label, formula, comment, theorem in component.axioms:
        lines.append(
            "  <org.eventb.core.axiom"
            f' name="{esc(label)}" org.eventb.core.label="{esc(label)}"'
            f' org.eventb.core.predicate="{esc(formula)}"'
            f' org.eventb.core.theorem="{"true" if theorem else "false"}"'
            + attr(comment) + "/>"
        )
    lines.append("</org.eventb.core.contextFile>")
    return "\n".join(lines) + "\n"


def render_machine(component: Component) -> str:
    lines = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        "<org.eventb.core.machineFile",
        '    version="5"',
        '    org.eventb.core.configuration="org.eventb.core.fwd"' + attr(component.comment),
        f'    alt="{esc(component.name)}">',
    ]
    if component.refines:
        lines.append(
            "  <org.eventb.core.refinesMachine"
            f' name="refines_{esc(component.refines)}"'
            f' org.eventb.core.target="{esc(component.refines)}"/>'
        )
    for seen in component.sees:
        lines.append(
            "  <org.eventb.core.seesContext"
            f' name="sees_{esc(seen)}" org.eventb.core.target="{esc(seen)}"/>'
        )
    for identifier, comment in component.variables:
        lines.append(
            "  <org.eventb.core.variable"
            f' name="{esc(identifier)}" org.eventb.core.identifier="{esc(identifier)}"'
            + attr(comment) + "/>"
        )
    for label, formula, comment, theorem in component.invariants:
        lines.append(
            "  <org.eventb.core.invariant"
            f' name="{esc(label)}" org.eventb.core.label="{esc(label)}"'
            f' org.eventb.core.predicate="{esc(formula)}"'
            f' org.eventb.core.theorem="{"true" if theorem else "false"}"'
            + attr(comment) + "/>"
        )
    for event in component.events:
        lines.append(
            "  <org.eventb.core.event"
            f' name="{esc(event.label)}"'
            ' org.eventb.core.convergence="0"'
            ' org.eventb.core.extended="false"'
            f' org.eventb.core.label="{esc(event.label)}"'
            + attr(event.comment) + ">"
        )
        if event.refines:
            lines.append(
                "    <org.eventb.core.refinesEvent"
                f' name="{esc(event.label)}_refines"'
                f' org.eventb.core.target="{esc(event.refines)}"/>'
            )
        for parameter in event.parameters:
            lines.append(
                "    <org.eventb.core.parameter"
                f' name="{esc(element_name(event.label, parameter))}"'
                f' org.eventb.core.identifier="{esc(parameter)}"/>'
            )
        for label, formula, comment in event.guards:
            lines.append(
                "    <org.eventb.core.guard"
                f' name="{esc(element_name(event.label, label))}"'
                f' org.eventb.core.label="{esc(label)}"'
                f' org.eventb.core.predicate="{esc(formula)}"'
                ' org.eventb.core.theorem="false"'
                + attr(comment) + "/>"
            )
        for label, formula, comment in event.actions:
            lines.append(
                "    <org.eventb.core.action"
                f' name="{esc(element_name(event.label, label))}"'
                f' org.eventb.core.assignment="{esc(formula)}"'
                f' org.eventb.core.label="{esc(label)}"'
                + attr(comment) + "/>"
            )
        lines.append("  </org.eventb.core.event>")
    lines.append("</org.eventb.core.machineFile>")
    return "\n".join(lines) + "\n"


def translate_tree(source: Path, dest: Path) -> None:
    dest.mkdir(parents=True, exist_ok=True)
    files = sorted(source.glob("*.camille"))
    if not files:
        raise SystemExit(f"{source} has no Camille files")
    for path in files:
        component = parse(path.read_text(encoding="utf-8"), path.name)
        if path.stem != component.name:
            raise SystemExit(f"{path.name} declares {component.name}")
        extension = ".buc" if component.kind == "context" else ".bum"
        (dest / f"{component.name}{extension}").write_text(render(component), encoding="utf-8")


def main() -> None:
    if len(sys.argv) != 3:
        raise SystemExit("usage: camille_to_rodin.py SOURCE_DIR DEST_DIR")
    translate_tree(Path(sys.argv[1]), Path(sys.argv[2]))


if __name__ == "__main__":
    main()
