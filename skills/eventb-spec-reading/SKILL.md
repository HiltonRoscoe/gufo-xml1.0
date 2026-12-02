---
name: eventb-spec-reading
description: >
  Formalize a behavioral sentence of a pinned specification as Event-B:
  Camille text plus an eventb-coverage row. Read the edition, not only the
  OWL definition. A machine may use a class from another ontology when the
  closure document imports it, and must not contradict a class it names. Use
  when the user asks to formalize specification behavior in Event-B, to
  continue an Event-B development, or whether a modeled concept can be
  refined. Do not use it to add an OWL class, to choose an import, or to
  triage a reasoner failure.
metadata:
  short-description: "Read a spec clause into Event-B"
---

# Read a specification into Event-B

`skills/ontologize-spec/SKILL.md` classifies the language. This skill states what an event changes, or in which state it may occur. The ontologies stay as they are. The pinned edition under `references/` is the sentence. The closure document is the vocabulary the machine may name.

A transition may sit on a class that is not a `gufo:EventType`. The machine does not reclassify that class.

Two readings of the same clause, against the same Turtle, produce the same closure document, the same sentence split, the same table class, and the same `ebcov:status`. The questions below are the whole procedure. A later section does not offer a second status.

## When to use it

Use this skill when someone asks to formalize a specification's behavior in Event-B, to continue an Event-B development, or whether a modeled concept can be refined.

Leave these to the other skills:

- Adding a class, choosing an import, or writing a coverage rationale for a state-independent sentence: `skills/ontologize-spec/SKILL.md`.
- A reasoner, SHACL, or competency-question failure: `skills/ontology-inconsistency-triage/SKILL.md`.

## What this skill does not change

- Do not edit `ontology/`, `cq/`, or `cov:status`. A before/after sentence is not a new class and not a new `gufo:EventType`.
- Do not add an `owl:imports` so that a machine can name a class. A class outside the closure document's import closure makes the sentence `recorded`.
- Do not import `https://hiltonroscoe.com/ns/gufo/eventb-coverage#` from a reasoned module. The registry stays under `eventb/`, beside `ontology/` and `cq/`.
- Do not add a translator, a second translator, a shared Event-B theory, an ontology-to-Rodin generator, or a behavior module. The translator is `com.hiltonroscoe.gufo.harness.eventb.CamilleToRodin` in `com.hiltonroscoe.gufo:gufo-harness-eventb`. Do not copy it into this repository, and do not widen it so that a formula will fit. A formula that class rejects is `recorded`, and the rationale is that rejection.
- Do not make the Rodin job a required check, and do not edit `gufo-ci`.
- Do not commit verbatim specification text. A rationale is an original sentence that names the clause.
- Do not commit a Rodin save: `.buc`, `.bum`, `.bpr`, `.bps`, `.bpo`, `.bcm`, `.bcc`.

## Closure document

The closure document is one `owl:Ontology`. Choose it before accepting any carrier. Do not choose the document that makes a desired class reachable.

1. Find the coverage leaf in `ontology/coverage.ttl` whose `cov:clauseNumber` is this clause. When that leaf has `cov:addressedBy`, the addressed term decides the document.
2. The document is the `owl:Ontology` under `ontology/` that declares that term: the file where the term is typed `owl:Class`, `owl:ObjectProperty`, `owl:DatatypeProperty`, or `owl:NamedIndividual`. Skip `*-abox.ttl`, `alignment*.ttl`, `references.ttl`, `clauses.ttl`, `coverage.ttl`, `glossary.ttl`, `smoke-test.ttl`, `cq/`, and `eventb/`.
3. When the addressed term is declared only in an ontology this repository imports, the document is the file in this repository that reaches that ontology by `owl:imports` and that no other such file imports. When no file in this repository reaches it, or more than one file reaches it and none imports the others, the sentence is `recorded` and the rationale lists those document IRIs.
4. When the leaf has no `cov:addressedBy`, collect the classes in documents of the kind in step 2 whose `cov:clauseNumber` equals this clause. One declaring document: that document. Several classes in one document: that document. Several documents, and exactly one of the classes is a `gufo:EventType`: that class's document. Otherwise the sentence is `recorded` and the rationale lists every document IRI. A missing leaf uses this same fallback.
5. Two files declaring the same term: the sentence is `recorded` and the rationale names both files.

The closure is that document plus every document named by its `owl:imports`, followed transitively. Follow only `owl:imports`. An alignment triple (`markup:alignsWith`) is not an import. A citation (`cit:citedEdition`, `cit:modeledBy`, `cit:modeledEdition`) is not an import. A comment in `ontologize-spec` is not the closure. The gate's file list is not the closure: the gate unions files this document does not import.

A class whose declaring document lies outside that closure is not a carrier. The sentence whose after-state is that class is Not imported, status `recorded`, and the rationale names the ontology IRI that was not imported.

These closures are fixed by the declaring file. Use them when the clause addresses a class in that file:

- `xml1:FatalError` and `xml1:Parse` are declared in `https://hiltonroscoe.com/ns/gufo/xml#` (`ontology/foundational.ttl`). That document imports gUFO and markup. It does not import `https://hiltonroscoe.com/ns/gufo/xml#physical`. A class declared only in `xml#physical` is not a carrier for a sentence whose addressed term is declared on the spine.
- A class declared in `https://hiltonroscoe.com/ns/gufo/xml#physical` uses that document. It imports `https://hiltonroscoe.com/ns/gufo/xml#logical` and gUFO. `xml#logical` imports `https://hiltonroscoe.com/ns/gufo/xml#documents`, which imports `https://hiltonroscoe.com/ns/gufo/xml#`. Spine classes are carriers for a physical sentence because that chain imports them. The spine is not the closure document of a physical sentence.
- `https://hiltonroscoe.com/ns/gufo/sgml#parsing-events` imports `sgml#document-instance`, `sgml#declarative-core`, `sgml#concrete-syntax`, `sgml#`, gUFO, and `http://purl.org/co`. It does not import `sgml#normative-social`. A class declared only in `sgml#normative-social` is not a carrier for a sentence whose document is `sgml#parsing-events`.
- `https://hiltonroscoe.com/ns/gufo/sgml#normative-social` imports `sgml#document-instance`, `sgml#declarative-core`, `sgml#concrete-syntax`, `sgml#`, markup, gUFO, and `http://purl.org/co`. It does not import `sgml#parsing-events`. A class declared only in `sgml#parsing-events` is not a carrier for a sentence whose document is `sgml#normative-social`.
- `https://hiltonroscoe.com/ns/gufo/xquery#language` imports gUFO, markup, `https://hiltonroscoe.com/ns/gufo/xdm#`, and `https://hiltonroscoe.com/ns/gufo/xpath31#`. It does not import the spine `https://hiltonroscoe.com/ns/gufo/xquery#`. A constructor's node is `xdm:Node`. A query result is `xdm:Sequence`. A caught error is `xpath31:DynamicError`. Those are carriers for a sentence whose document is `#language`. `markup:alignsWith` from a query to `xml1:Element` does not make `xml1:Element` a carrier. XML, Namespaces, XPath 1.0, and the formal semantics of 14 December 2010 are citations. Functions and Operators, serialization, and a schema ontology are not imported.

A machine uses a carrier by its IRI. `ebcov:subject` is that IRI. The machine does not redeclare the class in the specification namespace, and it does not restate the imported subclass, disjointness, cardinality, or inherence.

A set of constants is the OWL enumeration when those constants are the same individuals as an `owl:oneOf`, or a closed `owl:AllDifferent`, already in the closure. Copy every individual and no other. The row's subject is that class. A set is machine state when no class in the closure has those individuals. The row has no subject, and the rationale says `carrier: none`. A phase partition whose constants are not OWL individuals is machine state. The XQuery feature modes are the enumeration, because the language module already lists them.

## Same sentence

Two passages are the same sentence when all five of these are the same:

- **Event.** The class in the closure that types the occurrence. A passage that names no event matches only a passage that names no event. The Rodin label is not the event. Two event classes are two sentences.
- **Carrier.** The class the changing value belongs to. That IRI is `ebcov:subject`. Both absent is a match.
- **Enabling condition.** The state the edition requires before the event may occur. Both empty is a match.
- **After-state.** The value or phase the edition says holds after the event. Both empty is a match. For a formalized row, the after-values are the members named by `ebcov:action`: a nondeterministic `:∈ {a, b}` names `a` and `b`, and `≔ a` names `a`.
- **Claim.** For a Transition, the claim is that enabling condition together with that after-state. For a Classification, the claim is the relationship and the other IRI: `subclass`, `disjoint`, `cardinality`, `inherence`, `enumeration`, or `functional`, plus the parent, the disjoint class, or the property. For a Shape, the claim is `order` or `cycle` plus the part classes in the edition's order. For Undetermined, the claim is `unresolved`. For Not imported, the claim is `not-imported` plus the ontology IRI. For a conflict, the claim is `conflict` plus the bullet number. A different relationship on the same carrier is a different sentence.

The clause number is not one of the five. One clause can hold two sentences. Two clauses can restate one sentence. A cross-reference that adds no enabling condition, no after-state, and no claim of its own is the sentence it cites.

An existing `ebcov:EventBCoverage` row under `eventb/` is that sentence when its prefix names the same event, carrier, class, and claim. A formalized row with no prefix is that sentence when its subject is the carrier and its guards and actions, compared with whitespace removed, state the same enabling condition and after-state. A refused row with no prefix is that sentence when the clause number matches, the subject matches, the status is the one this passage would receive, and exactly one such row exists. Point at the row. Repeat `ebcov:clauseNumber` on it when this clause number is absent. Do not write a second row and do not write a second machine.

When more than one existing row matches, do not pick one. Status `recorded`. The rationale lists the matching row IRIs.

Every new rationale starts with this prefix, then the sentence: `event: <IRI or none>; carrier: <IRI or none>; class: <table class>; claim: <claim>.`

## Procedure

1. **Pin the clause.** Read the clause in the edition under `references/`. The coverage leaf's `cov:clauseNumber` is the way in. The `skos:definition` is not the sentence. Record the clause number.

2. **Choose the closure document** by the section above. Split the clause into passages at every change of event, carrier, or answer to the questions in the next step. Classify each passage. A section receives no single class.

3. **Fold each error code, then classify what remains.** An error code is not a passage and not a row.

   - The edition uses the code to disable an event, or to enable it only in some states: add that condition to the event passage's enabling condition. The code's class is not `ebcov:subject`.
   - The edition uses the code only to name the value a computation produces: the code is its own passage. Classify it with the questions below.
   - The edition uses the code both to name a value and to disable or enable an event: the disablement wins. Add the condition to the event passage. Do not write a second passage for the value. The functional property stays as it is.

   Ask these questions of each remaining passage, in order, and stop at the first that applies. "One abstract machine per existing `gufo:EventType`" is not a class.

   | Order | Class | When it applies | Status |
   |---|---|---|---|
   | 1 | Already discharged | The five-part identity matches one existing row | No new row. Point at that row |
   | 1 | Already discharged | The five-part identity matches more than one row | `recorded`, listing the row IRIs |
   | 2 | Undetermined | The edition names no single after-state: it gives two or more and does not choose, or it says the choice is implementation-defined or implementation-dependent | `recorded`. The claim is `unresolved` |
   | 3 | Not imported | The after-state, or the value the event produces, is a class outside the closure | `recorded`. The claim is `not-imported` plus the ontology IRI |
   | 4 | Shape | Every individual the passage orders is present together before and after, and the passage names no value the step produces, consumes, or replaces. A cycle among co-existing individuals is this case. A content particle, a clause list, an import graph | `left-in-owl`. The rationale says the shape is not a phase |
   | 5 | Classification | True of the individuals with no before and no after: subclass, disjointness, cardinality, inherence, a closed enumeration, a functional link whose value is part of the individual. A value-only error code whose class is in the closure is this row | `left-in-owl`. A value-only code's rationale says the code names a value computation |
   | 6 | Transition | Distinguishes the state before an event from the state after it, or enables an event only in some states | The one status in the next paragraph, unless the conflict check matches |
   | 7 | Undetermined | None of the above | `recorded`. The claim is `unresolved` |

   A Transition's status is decided only after the Already discharged question has failed. A `machine` row has this event class when its prefix names that class, when its rationale contains that class's IRI, or when it is the single row whose `ebcov:rodinElement` equals the class's local name. Several rows match that test: do not pick among them. Status `recorded`, and the rationale lists the row IRIs. Otherwise:

   - No `machine` row has this event class: status `machine`. New directory.
   - A `machine` row has this event class, and this after-state is one of that row's after-values: status `refinement`. Same directory. The concrete event refines that abstract event. `ebcov:refines` is that event's label.
   - A `machine` row has this event class, and this after-state is not among that row's after-values: status `machine`. New directory. Do not refine the old machine to force the new after-state into it.

   An error code has no development, no class, and no row of its own. A value-only code is a passage, and the questions give its status.

4. **Name the participants from that closure.** For each carrier, the class is declared in the closure document or in a document it imports. `ebcov:subject` is that class's IRI. Machine state, by the enumeration test above, has no subject.

5. **Run the conflict check** on a Transition before writing Camille. On a match, status `recorded`, the prefix class is `Conflict`, and the claim is `conflict` plus the bullet number. Continue with the next passage. Do not edit the ontology. Do not write Camille for that passage. A Classification or a Shape does not reach this check.

6. **Write one development** for a Transition that passed the check. A directory `eventb/<name>/` of Camille text: one context, one abstract machine, one concrete machine that refines it. The file opens with `context` or `machine`, and its stem is the component name. A context does not `EXTENDS` another context. A machine may `sees` a context already in the development when `CamilleToRodin` accepts that. The abstract event is the transition whose status is `machine`. A `refinement` adds a concrete machine in the directory that already holds that abstract event. The concrete events strengthen guards or add a flag. The gluing invariant is the link the proof discharges. This family's translator rejects `variant`, so a new transition is its own abstract event, not an event added beside a discharged one.

7. **Register the passage.** One `ebcov:EventBCoverage` individual per sentence that has a row. The registry imports `https://hiltonroscoe.com/ns/gufo/eventb-coverage#` and does not import the closure document. That vocabulary is the ontology in HiltonRoscoe/gufo-eventb-coverage. Do not copy it into this repository, and do not invent a status. Individuals use this specification's prefix. Give clause number, the status from the table, subject or its absence, component, element, and, for a formalized row, each guard and action in the same spelling as the Camille text. The rationale starts with the prefix. A guard that came from an error code is an `ebcov:guard` on the event's row. The code's class is not `ebcov:subject`.

8. **Check locally.** Translate the new directory with `com.hiltonroscoe.gufo.harness.eventb.CamilleToRodin`. Do not add that class, `CamilleProject`, or `EventBText` to this repository. The reasoned Turtle must not name `https://hiltonroscoe.com/ns/gufo/eventb-coverage#`. The Rodin job on the pull request is the proof.

`ebcov:status` is one of:

| Status | When |
|---|---|
| `context` | A shallow carrier set or axiom. `rodinComponent` and `rodinElement` required |
| `machine` | An abstract-machine event, variable, or invariant. Both required |
| `refinement` | A concrete event or gluing invariant. Both required |
| `recorded` | Behavioral, and not in this development: undetermined, not imported, a conflict, a translator rejection, or several matching rows. `rationale` required |
| `left-in-owl` | State-independent: Classification or Shape. The OWL module keeps it. `rationale` required |

## Conflict check

A Transition contradicts the ontology when any of these is true. Each is a stop. Status `recorded`. The prefix class is `Conflict`, and the claim is `conflict` plus the bullet number.

1. A carrier set merges two classes the closure keeps disjoint, or splits one class into two carriers. The caught error of a try stays the dynamic-error class the ontology names. A type error is not a second carrier beside it.
2. The machine identifies a constructor with the node it builds, a declaration with the context component it sets, or a query text with the run. The phase may change. The individuals stay distinct. The node may be a class from the closure. For a sentence whose document is `https://hiltonroscoe.com/ns/gufo/xquery#language`, that class is `xdm:Node`, and the constructor class stays disjoint from it.
3. The machine redeclares an imported class in the specification namespace. A class outside the closure is Not imported, decided before this check, and is not this bullet.
4. The machine turns a functional property into a before/after inside OWL. The property stays a functional link. "The value is absent until the event" is the machine variable of the Transition, and that variable is not a second class.
5. A constant copies an OWL enumeration and adds, drops, or renames a member. Copy the individuals only when a guard needs them. Leave them the source.

A passage that restates subclass, disjointness, cardinality, or inherence is Classification, status `left-in-owl`. It is not a conflict. A shallow context carries the individuals a guard quantifies over, and nothing else.

An edition that does not resolve the after-state is Undetermined, status `recorded`, decided by the Undetermined question. Do not ask the ontology skill to decide it.

## Still not formalized

- An error code. Disablement is a guard on the event's row. A code that also names a value is that same guard. A value-only code is a passage: `left-in-owl` when its class is in the closure, `recorded` when the Not imported question matches.
- Part order and cycles of co-existing individuals. They are Shape, status `left-in-owl`. A step that produces, consumes, or replaces a value is a Transition, including the next stage of a pipeline.
- An implementation-defined or implementation-dependent choice, and any other passage with no single after-state. Status `recorded`.
- A result whose class lies outside the closure document's `owl:imports` closure. Status `recorded`.
- The XQuery Update Facility, until some ontology has named a pending-update event and the closure document imports that ontology. This skill does not add that class and does not add that import. Until then the sentence is Not imported, status `recorded`.

## Examples

These are examples of the check. They are not the only developments, and they are not instructions to recreate the machines.

- **Analysis before run.** The closure document is `https://hiltonroscoe.com/ns/gufo/xquery#language`. `xquery31:QueryAnalysis` and `xquery31:QueryRun` are two events, so two sentences. Disjointness is Classification, `left-in-owl`. The ordering of the two events is a Transition. The result carrier is `xdm:Sequence`. `hasQueryResult` stays the functional link. Sequence structure is `recorded` when this repository's translator rejects the formula.
- **Try/catch.** The class is a `gufo:AbstractIndividualType`. The edition enables the catch only after a listed dynamic error, so that passage is a Transition and the machine does not reclassify the class. First-match among catch clauses orders parts that co-exist, so it is Shape, `left-in-owl`.
- **A setter.** A second declaration of the same setter is a static error, and the declaration initializes a context component. The error code is a guard on the analysis event, with no row of its own. The declaration and the component stay distinct individuals. Identifying them is conflict 2, status `recorded`.
- **A constructor.** A construction step that replaces a value is a Transition. The list of steps as parts of one constructor, with no value replaced, is Shape. The built node is `xdm:Node`. The machine uses that IRI. A serialization parameter is Not imported, status `recorded`, because serialization is not imported.
- **FLWOR, and any other ordered pipeline.** The clause list is Shape, `left-in-owl`, because the clauses co-exist as parts of one expression. Each stage that takes a tuple stream and produces a different stream is a Transition. Give the section both rows. A content particle, an import graph, and a cycle of co-existing individuals stay Shape. A phase is a Transition when the edition enables a later event only after an earlier one, and a Shape when it only lists co-existing parts.
- **Fatal error.** The closure document is `https://hiltonroscoe.com/ns/gufo/xml#`, because `xml1:FatalError` is declared there. A class declared only in `xml#physical` is not a carrier. Delivery enabled only while the phase is normal is a Transition on `xml1:Parse`. The fatal-error class stays a situation type. The machine does not add a delivery class.
- **Entity treatment.** The closure document is `https://hiltonroscoe.com/ns/gufo/xml#physical`. Spine classes are carriers because that document's import chain includes the spine. The treatment table is the OWL enumeration, Classification, `left-in-owl`. The machine sees the cells a guard needs and adds no member. Recursion of co-existing references is Shape, `left-in-owl`. Substituting replacement text is a Transition.
