# gUFO-XML 1.0

An OWL 2 DL model of the XML 1.0 language. The domain is the recommendation: documents, elements, entities, constraints, and the grammar. A concrete document is an individual of those classes. This ontology is not a document validator.

## Edition

W3C Recommendation XML 1.0 (Fifth Edition), 26 November 2008.
Pinned copies: `references/REC-xml-20081126.xml`, `references/REC-xml-20081126.html`, `references/xml-V10-5e-errata.html`.

`ontology/references.ttl` records the XML and HTML pins: a SHA-256 digest, a repository-relative cache path, and, for the HTML, the dated TR URL whose bytes match that pin. The XML pin is the evaluation copy. Sections 1 through 6 in `ontology/clauses.ttl` locate the corresponding `div1` with `element()`. The recommendation text stays in `references/`. Ontology wording stays original, and the release stays CC BY 4.0.

The in-force text is that recommendation, including the 7 February 2013 repair of two RFC links. Erratum S01 (substantive, 2013-01-09) and erratum E01 (editorial, 2009-09-16) are individuals with `xml1:inForce false`. S01 is not applied to the grammar. Names beginning with the letters x-m-l stay reserved, and the processing-instruction target `xml` stays forbidden.

Namespace: `https://hiltonroscoe.com/ns/gufo/xml#`. Turtle prefix: `xml1`.

## SGML

Core modules import gUFO only. They do not import `https://hiltonroscoe.com/ns/gufo/sgml#`, and no XML class is a subclass of an SGML class. An XML document is not an SGML document.

ISO 8879, WebSGML, and Clark's comparison note are individuals of `xml1:ReferencedDocument`. Appendix C is `xml1:SgmlDesignClaim`, a non-normative design claim, not a subclass axiom.

`ontology/alignment-sgml.ttl` is the only file that imports both ontologies. It asserts `markup:alignsWith` and nothing that would copy SGML constraints onto XML instances.

## Gate

The gate is `com.hiltonroscoe.gufo:gufo-harness` 0.1.0-SNAPSHOT. Install the sibling `gufo-coverage` repository, then `gufo-harness`, before `.\mvnw.cmd test`. This repository does not vendor gUFO. Coverage terms are `https://hiltonroscoe.com/ns/gufo/coverage#` (`cov`). Clause and coverage individuals stay in this namespace. The spine declares `cov:clauseNumber` and does not import the coverage vocabulary.

OWL 2 DL profile, HermiT consistency and coherence, gUFO SHACL, competency questions, and a coverage entry for every leaf in `ontology/clauses.ttl`. `SourceTraceGateTest` checks each cache digest and that each `element()` or `xpath()` locator returns one element of the evaluation copy. A missing cache is reported and is not a digest failure. The check does not run the reasoner, and it does not copy section text. Determinism of content models (`3.2.1-det`) is recorded: the content-model tree is encoded, and follow-set uniqueness is a regular-language property OWL 2 DL and SHACL do not decide. Element-parent cycles and entity-reference cycles are SHACL shapes. The no-recursion constraint (`WFC-norecursion`) is `shacl-encoded` by `xml1:EntityReferenceAcyclicity`. Section 2.1 stays encoded as `xml1:Document`; proper nesting has no leaf of its own.

```
.\mvnw.cmd test
```

or `ci\gate.ps1`. On PowerShell, quote a comma-separated `-Dtest` value.

Definitions in the Turtle are original wording. `xml1:specQuote` is declared and unused.

## Inconsistency handling

When the gate fails, the `ontology-inconsistency-triage` skill classifies the inconsistency: Class 1 (modeling error, self-fixed), Class 2 (spec ambiguity — investigated via spec text, errata/corrigenda, and internet discussions, then stopped with options), or Class 3 (other non-self-fixable — stopped with options). Only Class 1 continues unaided.

## Repository structure

```
references/                     Fifth Edition XML, HTML, and the errata page
extracted/                      Extracted text (gitignored; SpecExtractor regenerates it)
ontology/
  smoke-test.ttl                Phase 0 smoke test
  foundational.ttl              Phase 1 spine, and foundational-abox.ttl
  documents.ttl                 Phase 2, and documents-abox.ttl
  logical.ttl                   Phase 3, and logical-abox.ttl
  physical.ttl                  Phase 4, and physical-abox.ttl
  conformance.ttl               Phase 5, and conformance-abox.ttl
  appendices.ttl                Phase 6, and appendices-abox.ttl
  alignment-sgml.ttl            alignsWith only, and alignment-sgml-abox.ttl
  references.ttl                Fifth Edition XML and HTML source copies
  clauses.ttl                   Leaf manifest, with section locators
  coverage.ttl                  Coverage registry
cq/                             One competency-question catalog per phase, plus alignment
tests/shacl/xml-shapes.ttl      Element-parent acyclicity and particle positions
tests/shacl/xml-cycle-shapes.ttl Entity-reference acyclicity
docs/clause-map.md              Clause-to-phase map
eventb/fatal-error-coverage.ttl which sentences the fatal-error machine formalizes
eventb/fatal-error/             Camille text for the fatal-error stop
eventb/entity-treatment-coverage.ttl which sentences the entity-treatment machine formalizes
eventb/entity-treatment/        Camille text for the treatment-table substitution
eventb/end-of-line-coverage.ttl which sentences the end-of-line machine formalizes
eventb/end-of-line/             Camille text for line-boundary normalization
eventb/attribute-normalization-coverage.ttl which sentences attribute-value normalization formalizes
eventb/attribute-normalization/ Camille text for attribute-value normalization
eventb/conditional-section-coverage.ttl which sentences conditional sections formalize
eventb/conditional-section/     Camille text for include and ignore
eventb/attribute-default-coverage.ttl which sentences attribute-default supply formalizes
eventb/attribute-default/       Camille text for reporting a declared default
eventb/declaration-cutoff-coverage.ttl which sentences the unread-entity cutoff formalizes
eventb/declaration-cutoff/      Camille text for the clause 5.1 cutoff
eventb/external-entity-notice-coverage.ttl which sentences the included-if-validating notice formalizes
eventb/external-entity-notice/  Camille text for that notice
eventb/included-in-literal-coverage.ttl which sentences literal inclusion formalizes
eventb/included-in-literal/     Camille text for quotes kept as data
eventb/notify-coverage.ttl      which sentences the unparsed-entity notice formalizes
eventb/notify/                  Camille text for that notice
eventb/bypassed-coverage.ttl    which sentences an entity-value bypass formalizes
eventb/bypassed/                Camille text for a reference left as it appeared
eventb/parameter-entity-coverage.ttl which sentences parameter-entity enlargement formalizes
eventb/parameter-entity/        Camille text for the leading and trailing space
eventb/processing-instruction-coverage.ttl which sentences processing-instruction delivery formalizes
eventb/processing-instruction/  Camille text for passing an instruction
eventb/character-passing-coverage.ttl which sentences non-markup character delivery formalizes
eventb/character-passing/       Camille text for passing those characters
eventb/whitespace-report-coverage.ttl which sentences the element-content white-space notice formalizes
eventb/whitespace-report/       Camille text for that notice
eventb/replacement-text-coverage.ttl which sentences replacement-text construction formalizes
eventb/replacement-text/        Camille text for internal and external replacement text
eventb/predefined-entity-coverage.ttl which sentences predefined-entity recognition formalizes
eventb/predefined-entity/       Camille text for recognition with or without a declaration
eventb/notation-notice-coverage.ttl which sentences the notation notice formalizes
eventb/notation-notice/         Camille text for the name and external identifiers
eventb/encoding-acceptance-coverage.ttl which sentences the UTF-8 and UTF-16 read formalizes
eventb/encoding-acceptance/     Camille text for that read
eventb/validating-read-coverage.ttl which sentences the validating read formalizes
eventb/validating-read/         Camille text for reading the DTD and external parsed entities
eventb/attribute-list-merge-coverage.ttl which sentences attribute-list merging formalizes
eventb/attribute-list-merge/    Camille text for merging lists of one element type
eventb/attribute-binding-coverage.ttl which sentences the first attribute definition formalizes
eventb/attribute-binding/       Camille text for keeping that definition
eventb/entity-binding-coverage.ttl which sentences the first entity declaration formalizes
eventb/entity-binding/          Camille text for keeping that declaration
eventb/remaining-coverage.ttl   shapes and undetermined sentences left out of the machines
skills/ontology-inconsistency-triage/   Inconsistency triage skill

`eventb/` is not imported by the spine. The gate file list does not load it. The Event-B coverage vocabulary is `https://hiltonroscoe.com/ns/gufo/eventb-coverage#`, artifact `com.hiltonroscoe.gufo:gufo-eventb-coverage`. Registries under `eventb/` import that IRI. This repository does not carry a copy.
ci/gate.ps1                     Gate runner
src/main/java/com/hiltonroscoe/gufo/xml/     SpecExtractor
src/test/java/com/hiltonroscoe/gufo/xml/     Phase, alignment, pin, source-trace, and integration tests
pom.xml, mvnw, mvnw.cmd         Maven build
```

The machines name XML classes. They do not refine the SGML machines on `gufo-sgml` main (`de203268`). The spine does not import `https://hiltonroscoe.com/ns/gufo/sgml#`, and `markup:alignsWith` is not an import, so an SGML class is not a carrier. An XML document stays disjoint from an SGML document.

## CI

GitHub Actions runs the same gate on every pull request and push to `main` (`gate / gate` is the required check). Local: `.\ci\gate.ps1` — identical to what CI runs. `ci\upstream.lock` pins this repository's upstreams; `ci\sync-deps.ps1` syncs local siblings to the pins.
