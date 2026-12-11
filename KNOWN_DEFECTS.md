# Known defects of p2pp-core

Defects of the parser-to-pretty-printer that are known, understood at least in part, and not fixed yet. Each entry says what is verified
and what is not, and points to what reproduces it. Fixed defects are moved to [`FIXED_DEFECTS.md`](./FIXED_DEFECTS.md) once their
status is `DONE`.

---

### P2PP-D-17 — Removing the last item of a list separated by its prelude and closed by its own postlude leaves the separator  ·  `TODO`

**Symptom.** In a list whose separator is the prelude of its items and whose last item has a postlude of its own (`"("`, `", "`, `""`,
`")"`), removing the last item leaves its separator: `m(a, b, c)` without `c` gives `m(a, b, )`; with an addition at the start or in
the middle in the same update, `(d, a, b, )`. In formod: the arguments of a B function call, the extension of a set `{a, b, }`, the
parameters of an operation.

**Verified.** 2026-12-11, by the second review of P2PP-D-16, on a copy of the Mini language whose method parameters are declared as
`childrenContents("(", ", ", params, "", ")", ...)`: probes Q13, Q18, Q22 and the edit-matrix group `remove-param/last` fail, before
and after the fix of P2PP-D-16. No B test edits those lists.

**How to reproduce.** Not in the repository yet: the Mini language has no list of this shape (adding one to p2pp-test would).

**Hypothesis.** The removal branch of the last item (`ChildrenContents`, `wasLast`, postlude for last item different from the
postlude) removes only the fragment of the item, and the postlude of the new last item, while the separator is the prelude of the
removed item.

### P2PP-D-18 — Removing the first item while a child is added before it or moved to the front leaves a leading separator  ·  `TODO`

**Symptom.** In a list whose first item has a prelude of its own (Mini parameters: `""` for the first, `", "` for the others),
removing the first item in the same update as an insertion before it or a move to the front gives `m(, d : int, b ...)` or
`m(, c : boolb : string, d : int)`.

**Verified.** 2026-12-11, by the second review of P2PP-D-16: probes Q21 and Q23 on the Mini language, before and after the fix of
P2PP-D-16.

**How to reproduce.** Mini scenarios (to be added to p2pp-test): parameters `a, b, c`, remove `a` and add `d` at index 0; or move `c`
to index 0 and remove `a`.

**Hypothesis.** The removal branch of the first item removes the prelude of the new first node, which is a new or moved node whose
prelude is not the separator.

### P2PP-D-19 — In a node with two lists of the same type, removing the last item of the first list removes what follows it  ·  `TODO`

**Symptom (traced, not run).** `BNormalOperationNode` builds the return values then the parameters of an operation, both `BExpression`:
the parsed children of the first list include those of the second. Removing `r2` from `r1, r2 <-- op(p)` is not seen as removing the
last item, and the general branch removes from the prelude `,` through the postlude ` <-- `: `r1op(p)`. Symmetrically, removing the
first parameter when there are return values removes `(`: `op, p2)`. Same shape in `BRefinedOperationNode` and
`BAssignSubstitutionNode`.

**Verified.** By reading only (second review of P2PP-D-16, 2026-12-11): `lastParsedNodes` holds every parsed child of the parent node
whose type is the type of the list, so "first" and "last" are computed over both lists.

**How to reproduce.** To write: a B operation with two return values, remove the last one (formod `b-ta-test`).
