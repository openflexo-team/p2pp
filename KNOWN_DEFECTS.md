# Known defects of p2pp-core

Defects of the parser-to-pretty-printer that are known, understood at least in part, and not fixed yet. Each entry says what is verified
and what is not, and points to what reproduces it. Fixed defects are moved to [`FIXED_DEFECTS.md`](./FIXED_DEFECTS.md) once their
status is `DONE`.

---

### P2PP-D-22 — Re-indenting a delimited list written on several rows misplaces its rows  ·  `TODO`

**GitHub:** [openflexo-team/p2pp#25](https://github.com/openflexo-team/p2pp/issues/25)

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
