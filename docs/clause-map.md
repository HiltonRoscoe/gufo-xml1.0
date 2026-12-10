# Clause-to-phase map

XML 1.0 (Fifth Edition), W3C Recommendation 26 November 2008.
Pinned copies: `references/REC-xml-20081126.html`, `references/REC-xml-20081126.xml`.
Errata page: `references/xml-V10-5e-errata.html`.

`ontology/references.ttl` records the digest and cache path of the XML and HTML pins. Sections 1 through 6 in `ontology/clauses.ttl` use `element()` against the XML pin. The section text is not copied into the ontology.

The HTML at the this-version URI carries an in-place editorial note dated 7 February 2013: broken links to RFC 4646 and RFC 4647 were replaced. That note does not change the grammar.

## What is in force

- The normative grammar and constraints are the Fifth Edition text.
- Erratum S01 (2013-01-09, substantive) proposes to narrow the `xml` name reservation. The errata page says a substantive correction is not normative until a Call for Review approves it. S01 is an erratum individual. It does not replace the Fifth Edition reservation rule.
- Erratum E01 (2009-09-16, editorial) suggests a note on Unicode normalization. It is an erratum individual. It does not add a well-formedness constraint.

## How this ontology refers to SGML

Decided before any axiom. The core modules do not import `https://hiltonroscoe.com/ns/gufo/sgml#`.

| Construct | Relation | Where it is written |
|---|---|---|
| Document, element, attribute, entity, notation, content model, document type, markup declaration, DTD, parse, conformance | Related, different identity. New IRI in `https://hiltonroscoe.com/ns/gufo/xml#`. No subclass of the SGML class. | Core modules. `markup:alignsWith` only in `ontology/alignment-sgml.ttl` |
| ISO 8879, WebSGML (TC2), Clark's comparison note | Citation. Individuals of `xml1:ReferencedDocument`. | `ontology/conformance.ttl` and `ontology/appendices.ttl` |
| Appendix C "should also be a conforming SGML document" | Citation of a non-normative design claim. Not a subclass axiom. | `xml1:SgmlDesignClaim` |
| gUFO | Import | Every core module |

An XML document is not inferred to be an SGML document. Omitted tags, the SGML declaration, CONCUR, and rank are not inferred.

Generic candidates (document, element, attribute, entity, content model, document type, declaration, parse, conformance) stay in this namespace until a markup-generic ontology exists. They are marked on each class.

## Phases

| Phase | Module | Leaves |
|---|---|---|
| P0 | `ontology/smoke-test.ttl` | Gate smoke. Not a spec clause. |
| P1 | `ontology/foundational.ttl` | 1.0, 1.1, 1.2 |
| P2 | `ontology/documents.ttl` | Section 2, productions whose home is section 2, well-formedness and validity constraints whose home is section 2 |
| P3 | `ontology/logical.ttl` | Section 3, its productions and constraints, and the determinism limit `3.2.1-det` |
| P4 | `ontology/physical.ttl` | Section 4, its productions and constraints, including the processor-treatment table |
| P5 | `ontology/conformance.ttl` | 5.1, 5.2, 6, A.1, A.2, B, productions 84–89, ERR-S01, ERR-E01 |
| P6 | `ontology/appendices.ttl` | C, D, E, F.0, F.1, F.2, G, H, I, J |
| Alignment | `ontology/alignment-sgml.ttl` | Not a spec phase. Imports both ontologies. |

The leaf enumeration with phase, parent, and normativity is `ontology/clauses.ttl`. Coverage is `ontology/coverage.ttl`.

## Leaf rules

- A numbered section with no child section is a leaf.
- The opening of a section that has children is its own leaf (`1.0`, `2.0`, `3.0`, `3.2.0`, `3.3.0`, `4.0`, `4.2.0`, `4.3.0`, `4.4.0`, `F.0`) because that opening states normative definitions or the treatment table.
- Each grammar production is a leaf (`NT-1`, `NT-4a`, …). There is no production 33–38 or 79 in this edition. `ExternalDef` occurs only inside an XML comment in the source and is not a production.
- Each well-formedness constraint and validity constraint is a leaf (`WFC-…`, `VC-…`).
- `3.2.1-det` is the determinism sentence in section 3.2.1. The content-model tree is encoded. Follow-set uniqueness is a regular-language property that OWL 2 DL and SHACL do not decide, so that leaf is `recorded` with that rationale.
- Appendices D, E, G, H, and I, and section 1.1, are `recorded` with a rationale that names what they are. They are not normative productions.
- Appendix B productions are encoded. The Fifth Edition text says they are no longer used to decide name characters.

## Type / token

Element types and document types use the powertype pattern: `gufo:categorizes`, OWL punning, and both facets asserted on each specific type. Closed keyword sets (standalone, occurrence, declared attribute kind, default kind) are enumerations. gUFO 1.0.0 has no UFO-C categories. The recommendation, errata, and referenced documents specialize `gufo:Object`.
