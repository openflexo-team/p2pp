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

**Reproduced in p2pp (2026-12-13, P2PP-F-3 step 1).** The matrix of pairs of edits of Mini (`TestMiniPairMatrix`) shows it on the
parameters of methods and the initial values of fields: 29 cases of the groups combining the removal of the first item with an
addition, a move or another removal (listed in `p2pp-test/src/test/resources/pair-matrix-known-defects.txt`).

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

**Reproduced in p2pp (2026-12-13, P2PP-F-3 step 1).** Mini has a node with two lists of the same type: the results and the parameters
of a method (`method r, s <- m(a : int);`). The matrices show it: adding a first result writes it among the parameters
(`m(a : int, b : stringgen <- )`), adding a first parameter to a method with results writes it among the results
(`u <- gen : intn()`), removing the last result takes ` <- ` (`rm(a : int)`). 14 cases of the matrix of single edits and 66 of the
matrix of pairs (`matrix-known-defects.txt`, `pair-matrix-known-defects.txt` of `p2pp-test`).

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

### P2PP-D-22 — Re-indenting a delimited list written on several rows misplaces its rows  ·  `TODO`

**Symptom.** In Mini, the initial values of a field written on several rows, with a comment above the first one:

```
		field c : int = {
			// the first one
			red,
			green, // the second one
			blue
		};
```

are re-indented with the comment at two tabs, the values at three and the closing `};` at three, where the source has two: the
comment and the value it precedes are no longer aligned, and the closing brace is not at the depth of the field.

**Verified.** 2026-12-13 (P2PP-F-3 step 1): `TestMiniReindent.theResultOfAnyTextIsCanonical` on the corpus file
`delimited-lists-on-rows.mini` (`row 8 has 3 tabs, 2 expected`). The list is not indented by its node (`Indentation.DoNotIndent`); the
depth of the rows inside its braces is not given by any `Indent` contents.

A second cause shows once these rows are put right by hand (review of step 1 of P2PP-F-3): the results of a method written on two rows
(`method r, // first result` then `s <- m(a : int);`) get three tabs on their second row, two expected. The tolerance of the test
(`KNOWN_REINDENT_DEFECTS` of `TestMiniReindent`) covers the whole file, both causes, and never reports a fix.

**How to reproduce.** `./gradlew :p2pp-test:test --tests '*TestMiniReindent'`.

**To decide.** The layout a re-indentation should give to a delimited list written on several rows, and to a list of a header (the
results of a method) continued on the next row (one level more than the row that
opens it, the closing delimiter at the depth of that row?), and whether the braces of such a list are an alignment pair of the
`LexicalSyntax` of Mini.

### P2PP-D-23 — Removing an item loses the end-of-row comment of the item before it  ·  `TODO`

**Symptom.** In a list written on several rows, removing the last item loses the comment written at the end of the row of the item
before it, which stays. In `delimited-lists-on-rows.mini` (p2pp-test):

```
			green, // the second one
			blue
```

`remove A.c.blue` gives `green` without `// the second one`; `remove A.c.red` then `remove A.c.blue` loses it too and leaves a row of
three tabs. Likewise `remove A.m.s` loses `// first result`, which is at the end of the row of `r`.

**Verified.** 2026-12-13, by the review of step 1 of P2PP-F-3 (probe on the corpus of Mini, scratchpad): 2 of 2 fail. A second probe
over the 929 cases of several edits with a removal found 141 lost comments; each one is lost by the removal alone too. The matrices do
not see it: their checker does not look at comments when a case removes something, since a removal may take the comments of what it
removes (decided 2026-12-13: a comment above an item or at the end of its row belongs to that item) and the checker, which only sees
texts, cannot tell whose comment is lost.

**How to reproduce.** In a scenario of p2pp-test, on `delimited-lists-on-rows.mini`: `remove A.c.blue`, then look for
`// the second one` in the derived text.

**Hypothesis.** The removal of the last item takes the separator that precedes it, here `,` and the rest of the row of `green`,
comment included (the range from the end of `green` to the end of `blue`).
