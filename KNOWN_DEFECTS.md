# Known defects of p2pp-core

Defects of the parser-to-pretty-printer that are known, understood at least in part, and not fixed yet. Each entry says what is verified
and what is not, and points to what reproduces it. Fixed defects are moved to [`FIXED_DEFECTS.md`](./FIXED_DEFECTS.md) once their
status is `DONE`.

---

### P2PP-D-18 — Removing the first item while a child is added before it or moved to the front leaves a leading separator  ·  `TODO`

**GitHub:** [openflexo-team/p2pp#20](https://github.com/openflexo-team/p2pp/issues/20)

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

**GitHub:** [openflexo-team/p2pp#21](https://github.com/openflexo-team/p2pp/issues/21)

**Symptom.** `BNormalOperationNode` builds the return values then the parameters of an operation, both `BExpression`:
the parsed children of the first list include those of the second. Removing `r2` from `r1, r2 <-- op(p)` is not seen as removing the
last item, and the general branch removes from the prelude `,` through the postlude ` <-- `: `r1op(p)`. Symmetrically, removing the
first parameter when there are return values removes `(`: `op, p2)`. Same shape in `BRefinedOperationNode`,
`BAssignSubstitutionNode` and `BFunctionExpressionNode` (whose identifier is a `BExpression` child too: removing the first argument of
`f(a, b, c)` gives `f, b, c)`, and replacing the only argument of `f(a)` gives `f()(z)`).

**Verified.** By reading (second review of P2PP-D-16), then by a run of the review of P2PP-D-17 (2026-12-11, probes B05, B05b, B07,
B09 on formod): `lastParsedNodes` holds every parsed child of the parent node
whose type is the type of the list, so "first" and "last" are computed over both lists.

**How to reproduce.** To write: a B operation with two return values, remove the last one (formod `b-ta-test`).

### P2PP-D-20 — Replacing every item of a delimited list writes the new items after a second opening  ·  `TODO`

**GitHub:** [openflexo-team/p2pp#22](https://github.com/openflexo-team/p2pp/issues/22)

**Symptom.** In a list whose first item has a prelude of its own and whose last item has a postlude of its own (`" = {"`, `", "`, `""`,
`"}"`), removing every parsed item and adding new ones in the same update gives `COLORS = {} = {x}` for `{red, green}` replaced by
`{x}` (before P2PP-D-17: `{, } = {x}`). On a variant of Mini with parameters `"(", ", ", "", ")"`: `m()(d : int, e : int;`.

**Verified.** 2026-12-11, by the review of P2PP-D-17 (probe B17 on formod, scenario "all parameters removed, two added" on the Mini
variant), before and after the fix of P2PP-D-17.

**How to reproduce.** In formod `b-ta-test`: parse `SETS COLORS = {red, green}`, remove both values, add `x`, print.

**Hypothesis.** With no parsed item left, the delimiters are kept as written (the prelude for first item and the postlude for last
item of the removed items) while the new items are written with their own delimiters, as for a list that had none.

### P2PP-D-21 — Removing the last item while another is moved to the front misplaces the separator  ·  `TODO`

**GitHub:** [openflexo-team/p2pp#23](https://github.com/openflexo-team/p2pp/issues/23)

**Symptom.** In a list separated by the postlude of its items (shaped like the parameters of an FML behaviour: `""`, `""`, `", "`,
`""`), moving an item to the front and removing the last one in the same update gives `m(b : stringa : int, )`.

**Verified.** 2026-12-11, by the review of P2PP-D-17 (probe P03 on a variant of Mini), before and after the fix of P2PP-D-17. Not run
on FML itself.

**How to reproduce.** On a list of that shape: items `a, b, c`, move `b` to index 0 and remove `c`.

**Hypothesis.** The parsed slots are filled in the order of the model (Case 5), while the separators stay those of the slots; the
removal of the last item then removes the postlude of the node that is now last in the model, which is not the one written in the
last slot.
