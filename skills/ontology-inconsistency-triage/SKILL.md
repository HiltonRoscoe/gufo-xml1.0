---
name: ontology-inconsistency-triage
description: Triage inconsistencies that surface while engineering an ontology grounded in a written specification (ISO, W3C, OASIS, RFC, etc., e.g. ISO 8879 SGML). Use this skill whenever a reasoner reports the ontology inconsistent or incoherent (unsatisfiable classes), SHACL validation fails, a competency question returns an unexpected answer, or a set of axioms contradicts the source specification — even if the user only says "the reasoner found a problem", "HermiT says inconsistent", "this class is unsatisfiable", "SHACL failed", or "validation broke". The skill classifies the inconsistency as a self-fixable modeling error versus a specification ambiguity or other non-self-fixable cause, investigates spec ambiguity via errata and internet discussions (RAG), self-fixes only modeling errors, and stops with a structured summary and options for everything else. Do not use it for general ontology authoring, schema design, or when no inconsistency has actually been detected.
---

# Ontology Inconsistency Triage

A skill for deciding what to do when an ontology grounded in a specification fails validation.

## Why triage matters

An inconsistency has different possible root causes, and the right response depends on the cause. A *modeling error* is yours to fix quietly. A *specification ambiguity* is an interpretation decision that belongs to the human author, not to you. Silently guessing an interpretation bakes your assumption into the ontology and quietly mis-models the language — and because the reasoner then reports "consistent", the mistake becomes invisible. Stopping and presenting options keeps that interpretive authority where it belongs and leaves an auditable trail. This is why the only path that continues without asking is a confirmed modeling error.

## What counts as an inconsistency

Any of these during validation triggers this skill:

- Reasoner: the ontology is inconsistent; incoherent (one or more named classes unsatisfiable); or reports an unexpected subsumption/equivalence.
- SHACL: a validation report with violations (including the foundational ontology's own SHACL shapes, e.g. gUFO shapes).
- Competency question (CQ): returns an answer other than the expected one, or no answer.
- Cross-check: an axiom or A-box fact contradicts the source specification's stated semantics.

## The three classes

Classify every inconsistency into exactly one.

**Class 1 — Modeling error (self-fixable).** The specification is clear; you modeled it wrongly. Examples: an axiom typo, a wrong gUFO/UFO category, an unintended disjointness that nukes a class, a wrong domain/range, a punning mistake, a cardinality or quantifier error, a typo in an IRI, an import that didn't resolve. You fix these unaided, re-run the gate, and continue.

**Class 2 — Specification ambiguity (investigate, then stop).** The specification itself is unclear, underspecified, or admits multiple defensible readings, so resolving the inconsistency requires choosing an interpretation of the spec. You investigate (see below) to confirm the ambiguity and gather context, then stop and present options. You never auto-apply an interpretation.

**Class 3 — Other non-self-fixable (stop).** Anything that is not a modeling error and not pure spec ambiguity, but still blocks you without a human decision. Examples: an OWL 2 DL expressiveness limit (ordered/regex content models, sequence), a tractability/decidability conflict, a tooling bug, conflicting requirements, or a case with several defensible interpretations where the choice is a matter of authorial intent. Stop and present options.

The governing rule: **every case that is not Class 1 stops.** Only Class 1 continues unaided.

## Procedure

1. **Detect and localize.** Capture the exact failure: the reasoner/SHACL/CQ output, the offending axioms or classes, and the minimal repro. Do not gloss over the error message — read it.

2. **First-pass self-check for Class 1.** Re-read the offending axioms. Ask: is the specification unambiguous here, and did I simply encode it wrongly? Check the usual suspects: disjointness axioms that make a subclass unsatisfiable, wrong foundational category, missing/extra quantifier, domain/range that clashes with a restriction, punning done incorrectly, an unresolved or mistyped import. If it is clearly a modeling error, go to step 5 (fix).

3. **Investigate for Class 2 if it is not clearly Class 1.** Resolving the inconsistency must not require you to guess a spec interpretation. Investigate in this order, and keep citations:
   - The source specification text itself (the relevant clauses/annexes). Re-read the exact wording and any definitions it cross-references.
   - Official errata, corrigenda, and technical corrigenda for the spec. For ISO 8879 these are vendored locally — consult them before searching online: `extracted/ISO+8879+Cor1-1996.txt` (Technical Corrigendum 1: Annex J, Extended Naming Rules) and `extracted/ISO+8879+Cor2-1999.txt` (Technical Corrigendum 2: Annex K, Web SGML Adaptations, plus global terminology changes).
   - Internet discussions (RAG): web search and fetch the spec's mailing-list archives, community forums, Stack Overflow, W3C/OASIS archives, and reputable secondary explanations. For SGML specifically, the canonical community sources are Robin Cover's Cover Pages (the definitive SGML/XML community archive), Balisage conference proceedings, and the comp.text.sgml Usenet archives. Look for whether others hit the same ambiguity and whether any resolution is documented.
   The goal is to determine whether the spec is genuinely ambiguous and to surface any known resolution — not to pick the resolution yourself.

4. **Classify.** Re-decide after investigation:
   - If the investigation shows the spec was actually clear and you had missed it, reclassify as **Class 1** and fix it.
   - If the spec is genuinely ambiguous, it is **Class 2**.
   - Otherwise it is **Class 3**.
   When unsure between Class 1 and Class 2, default to stopping. Guessing an interpretation is the failure mode this skill exists to prevent.

5. **Act.**
   - **Class 1:** fix the axioms, re-run the full gate (reasoner + SHACL + CQs), and continue. Briefly record what was wrong and what you changed so the fix is auditable.
   - **Class 2 or Class 3:** stop. Do not mark the phase/gate passing. Produce the stop summary below and ask the user to choose. Do not apply any specification interpretation, even one found in errata, without explicit approval — a documented resolution becomes *one of the options*, not the action.

## Stop summary (use this exact template)

Fill every section. Omit nothing; if a section is empty, say why.

```
# Inconsistency report

## What failed
<which check, which phase/module, which axioms/classes>

## Evidence
<reasoner/SHACL/CQ output verbatim or quoted; offending axioms; minimal repro>

## Classification
<Class 1 | Class 2 | Class 3> — and one-line justification

## Investigation
- Spec text: <clause/annex references and what they say>
- Errata/corrigenda: <what was found, with citation, or "none found">
- Internet discussions (RAG): <sources consulted, what they say, with links>

## Options
1. <option> — <tradeoff>
2. <option> — <tradeoff>
3. <option> — <tradeoff>

## Recommendation
<one option, with why>
```

## Guardrails

- Never silently apply a specification interpretation. Interpretation is a human-authority decision.
- Never mark a phase or gate as passing while a non-Class-1 inconsistency is open.
- Always cite sources for any ambiguity determination (spec clauses, errata, discussion links). An unsupported "the spec is ambiguous" is not a determination.
- A found erratum or documented resolution does not auto-apply; it is offered as an option.
- Stopping is not failure — it is the correct outcome when the next step requires a decision that is not yours to make.

## Worked examples (illustrative)

**Class 1.** HermiT reports `sgml:MixedContent` unsatisfiable. You find it is declared `rdfs:subClassOf` of two classes made `owl:disjointWith` by mistake in the previous phase. The spec is clear that mixed content is a content-model form; the disjointness was your error. Fix the disjointness, re-run the gate, continue.

**Class 2.** A CQ expects a clear answer about whether a parameter entity used in a declaration can itself be defined later in the DTD, but the spec wording is read two ways in practice and a mailing-list thread shows implementers disagreeing. Investigate spec + errata + the thread; confirm ambiguity; stop and present options (e.g. "model as forward-reference-permitted", "model as prohibited", "leave unconstrained and annotate").

**Class 3.** You need to represent an ordered content-model group but OWL 2 DL has no sequence constructor, so the model is either lossy or requires reified sequence positions. This is an expressiveness limit needing an authorial tradeoff. Stop and present the representation options with their fidelity/tractability tradeoffs.
