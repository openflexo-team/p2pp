# Backlog of p2pp-core

Features and evolutions of the parser-to-pretty-printer. Identifiers `P2PP-F-<n>` are never reused; defects are in `KNOWN_DEFECTS.md`.

## Pretty-print

### P2PP-F-1 — Re-indent a portion of a parsed text  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#17](https://github.com/openflexo-team/p2pp/issues/17)

**Problem.** A text edited by hand (an FML file in the FML editor) ends up with an indentation that no longer follows its structure, and
nothing in p2pp could restore it without reformatting the whole text and losing comments and layout.

**Approach.** `Reindenter` (see the README, "Re-indentation"). The depth of each token is the nesting of `Indent` contents around it;
characters are classified as token, separator, comment or layout, the rest being text no node describes. What re-indentation needs of the
lexical syntax is a `LexicalSyntax` (comments, pairs of delimiters of alignment, string literals and their escape), given by the root
node (`P2PPNode.getLexicalSyntax()`, `LexicalSyntax.C_STYLE` by default: `//`, `/* */`, `( )`, `[ ]`, `"`, `'`, `\`) or passed to the
`Reindenter`; FML uses the default. Braces are not delimiters of alignment in C style (a block brace is followed by a line break);
a language wanting them adds them (`withAlignmentDelimiters("{", "}")`). Only the leading whitespace of rows is rewritten:
- a row starting with a token gets its depth; when the specification declares no line break before that token (a statement written over
  several rows), it is aligned on the text after a `(` or `[` opened on an earlier row of the statement and still open, or else
  indented one level more (a bracket ending its row aligns nothing). The alignment is the indentation of the row of the bracket, then
  spaces, so that it holds whatever the width of a tab;
- a row starting a comment takes the deepest depth between the tokens around it (empty lists included), or is aligned as above inside an
  open bracket;
- a row inside a block comment moves with the row the comment began on (relative indentation kept, blank rows included);
- a row starting inside a multi-row token, or with text no node describes, is left as it is; a blank row is emptied.

Decided with the user: multi-row tokens untouched, blank rows emptied, continuation rows one level more (option 1 of three: also
considered, keeping the offset of the source, or the depth of the statement); then, asked while trying it in the application, the
arguments of `with ShapeRole(…)` / `with DropScheme(…)` aligned on the first one.

**FML editor (openflexo-ui).** "Re-indent" in the context menu of the FML editor and Cmd/Ctrl+I: the rows of the selection, or the whole
text when nothing is selected, with tabs (the unit of the normalized FML, not the 3 spaces the editor emulates), in one undoable edit. The
text is parsed into a unit of its own, the model is not touched; a text that does not parse is left as it is (error feedback).

**Acceptance criteria.**
- `TestMiniReindent` (p2pp-test, Mini corpus): only leading whitespace changes; the result parses to the same model and is a fixed
  point; canonical texts and normalized pretty-prints are fixed points; scrambled canonical texts come back; a portion changes no row
  outside it and gives the rows inside what the whole text gives them; comments, block comments of commented-out code, annotations,
  continuation rows, free layout.
- `TestFMLReindent` (fml-parser, the 32 `FMLParsingExamples`): the same oracles; normalized pretty-prints are fixed points, which checks
  that the FML nodes declare every line break they write (all 32 since CORE-D-57 and CORE-D-58 were fixed: their normalized text parses again).
  `TestFMLReindentCases`: `else` on its own row, a wrapped statement, an annotation before `model`.
- `TestRowsToReindent` (fml-technologyadapter-ui): the rows of a selection.

**Limits.**
- A row the specification does not declare as a line break is a continuation: a `{` written alone on its row (Allman style) would be
  indented one level more. Not met in the FML corpus.
- A comment is recognized by its syntax only outside the tokens the tree knows: in text no node describes, a `/*` inside a string could
  be taken for a comment.
- In FML, an expression is one token: a call written over several rows (`b(x,⏎y)`) is a token spanning several rows, whose following
  rows are left as they are (pinned by `TestFMLReindentCases`). The arguments of a role or a behaviour (`with ShapeRole(a=…,⏎b=…)`) are
  separate tokens and are aligned.
- The editor action was compiled (javac and ECJ) but not run in the application.

### P2PP-F-2 — Keep the parsed text of a value while it does not change  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#18](https://github.com/openflexo-team/p2pp/issues/18)

**Problem.** A `DynamicContents` replaces its fragment with the value of its supplier at each pretty-print: it cannot know whether the value
changed. When the value is a normalized form of the text (an expression, a qualified name, a literal), an untouched source is rewritten
(`1+2` becomes `1 + 2` in FML, CORE-D-33 of openflexo-core).

**Approach.** `dynamicContents(...).keepingParsedTextWhileUnchanged()`: the contents keeps its parsed fragment as long as its value equals
a reference value, captured by `P2PPNode.captureReferenceValues()` (recursively over the contents and the children), which the language
calls once the model built from the source is complete and before any edit. A value that changes is written; changed back, the parsed text
is kept again. Without a captured value the contents behaves as before. Decided with the user: the reference is captured after the model is
built (the FML parser prepares the pretty-print before resolving references, too early). Captured once, not again when a referenced unit
completes later: a later capture could take an edit for the parsed text.

`derivedWith(supplier)`: the text the preserving pretty-print writes when it is not the normalized value (a value made of parts that
keep their own text, the binding of FML written through its nodes). It is also written by a contents written in its normalized form
inside the preserving pretty-print (an object created by a model change): `P2PPNode.getTextualRepresentation` marks its context
(`PrettyPrintContext.isPreservingParsedText()`), and `derive()` passes the mark on. The normalized pretty-print of a whole text, and the
comparison with the reference value, use the normalized value.

**Acceptance.** `TestKeepParsedTextWhileUnchanged` (p2pp-test); the FML invariants of openflexo-core (CORE-D-33).

### P2PP-F-3 — Update a list of children as a whole  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#24](https://github.com/openflexo-team/p2pp/issues/24)

**Problem.** `ChildrenContents.updatePrettyPrint()` updates a parsed list by positional patches on the original text: the replacements
and insertions of a first loop over the children of the model, then the removals of a second loop, with no common plan, and a case per
situation (six cases of insertion, four branches of removal: adding, removing or moving at the start, the middle or the end, separator
in the prelude or the postlude, prelude for first and postlude for last item of their own or not, one row per item or not). The file
grew from 466 to 774 lines between 2026-10-23 and 2026-12-11, one branch per fix. The defects found by combining two edits in one
update (P2PP-D-15 to P2PP-D-21) are all of this family; two first versions of fixes regressed (caught by review). Structural causes:
- insertions and removals are planned separately, so edits combined in one update interact;
- `DerivedRawSource` accepts overlapping modifications with a log warning and brings deleted text back, so a wrong position gives wrong
  text instead of a failure;
- the first and last items are computed over all the children of the node that have the type of the list, not over the list
  (P2PP-D-19);
- the test benches apply one edit per update, and the Mini language has no list delimited and separated by the prelude of its items (the
  shape of the B lists).

**Approach (decided with the user 2026-12-13).** Refactor the update of a list only, not the rest of p2pp, in three steps:
1. A safety net first, before changing the code: the shapes of list Mini lacks; a generator of updates combining two edits (add, remove,
   move, at every position); an overlap of modifications made a test failure; a measure of the cases wrong today.
2. The update of a list as a whole: the list occupies one zone of the text, cut into segments (start, item, gap, item, ..., end), each
   gap holding the exact text between two items (separator, comments, blank rows, indentation); the zone is rebuilt in the order of the
   model, a kept item keeping its own text, a gap reused when its two items stay neighbours, a new item generated with the separator and
   the indentation of the list; one modification for the whole zone; no modification when the list does not change; the parsed children
   attached to their own list. The policy of form becomes a pure function, testable on its own.
3. Validation on the safety net and on the existing benches (p2pp-test, FML of openflexo-core, formod), closing P2PP-D-18 to P2PP-D-21
   by construction.

**Decisions (2026-12-13).**
- A comment on the rows just above an item or at the end of its row belongs to the item: moved with it, removed with it. A comment
  separated from the item by a blank row belongs to the position and stays.
- A gap may hold only layout, comments and exactly one separator declared by the list (the start and end segments: the prelude for first
  and postlude for last item); it is checked at each parse with the `LexicalSyntax` of the language, never assumed.
- Failures: in the tests (strict mode, a system property set by the test tasks), an overlap of modifications or a gap holding a
  significant character throws. In the application, an overlap still produces the text with a warning naming the modifications, and a
  list whose gaps do not check is written in its normalized form with a warning: the editor never breaks, the meaning is never altered.
- Mini gets the two missing shapes, B-like: the initial values of a field `field x : int = {a, b, c};` (prelude for first ` = {`,
  separator `, `, postlude for last `}`, nothing written when empty) and the results of a method `method r1, r2 <- m(a : int);` (results
  and parameters are both `Param`: two lists of the same type in one node).
- The new matrix combines two edits (add, remove, move) on the same list, at the first, middle and last position, on every list shape of
  the corpus, grouped by pair of edits (`remove-param/last+add-param/first`).

**Acceptance.** No case of the safety net wrong; the existing suites green (p2pp-test, fml-parser, fml-cli-test, flexo-foundation-test,
formod `b-ta-test`); an untouched list rewritten byte for byte; P2PP-D-18 to P2PP-D-21 fixed.

**Decisions for step 2 (2026-12-13).**
- A list whose items are not contiguous (an FML concept prints its properties, behaviours, nested concepts and invariants as four
  lists, which a source may interleave; a B component its clauses and items) keeps the current positional code, with a warning in
  strict mode listing it; the zone update applies to contiguous lists. Measure how many lists are not contiguous in the FML and B
  sources before deciding whether one zone per run of consecutive items is worth it.
- Two deliveries: first the attachment of the parsed children to their own list (P2PP-D-19), measured, reviewed and committed; then the
  zone update.
- A list with no parsed item that gets some keeps the current code (P2PP-D-13).

**Delivery 1 done (2026-12-13): P2PP-D-19.** Each list attaches its own parsed children. Measure of Mini: single edits 14 -> 0 wrong
of 1121, pairs 95 -> 42 of 2085; the 42 left are all P2PP-D-18 (a separator left in front after the original first item is removed
with another edit). Found by the review: P2PP-D-24.

**Delivery 2 done (2026-12-13): the update of a list as one zone.** `ListZone` (segments, gap check with the `LexicalSyntax`, rebuild)
and `ChildrenContents.updateAsZone`. A contiguous list with parsed items: unchanged order, each item replaced by its own text; no item
left, the zone removed; otherwise the zone rebuilt in the order of the model, as one modification. Measure of Mini: 0 of 1121 single
edits and 0 of 2085 pairs wrong. Fixed: P2PP-D-18, P2PP-D-20, P2PP-D-21, P2PP-D-23, P2PP-D-24. Comments: a line comment or a block comment
of one row at the end of the row of an item, and the comment rows of that kind right above an item (not the first one), belong to the
item; one separated from the item by a blank row stays at its position.

**Known limits, decided with the user (2026-12-13) after two reviews.** Applying the comment rule further made the boundary of the zone
regress (an overlap on FML imports, a lost value, lost comments), so:
- the comment rows above the FIRST item of a list stay at their position (the zone starts at the item's indentation), as before;
- a list whose zone holds a block comment over several rows keeps the positional code, as before.
Both are covered by the scenarios of `comments.p2pt` marked `P2PP-F-3 known limit`, which expect the former behaviour.

**Not contiguous lists** (positional code, warning in strict mode): some lists of `VirtualModelNode` and `FlexoConceptNode` in the FML
suites (a property written after a behaviour), none in B.

**Resolution (2026-12-13).** Done with the user's agreement: a parsed list is updated as one zone when it is contiguous, as one
positional update otherwise; the safety net (Mini matrices of single edits and pairs, strict mode in the FML and B suites) is in place
and green. Accepted as they are: the three limits above (comments above the first item, block comments over several rows, lists that
are not contiguous), each one keeping the former behaviour. Left apart: P2PP-D-22 (the reindenter). A further step on the lists that
are not contiguous would be a new entry.

**Step 1 done (2026-12-13).**
- Mini: the initial values of a field (`field x : int = {a, b};`) and the results of a method (`method r, s <- m(a : int);`), with
  their edit commands (`add value`, `add result`), two corpus sources (`delimited-lists.mini`, `delimited-lists-on-rows.mini`) and the
  single edits of these lists in the matrix.
- `TestMiniPairMatrix`: two edits of the same list in one update, on the five lists (concepts, members, parameters, results, values).
- `DerivedRawSource.checkNoModificationsOverlapping()` was empty: it now detects overlaps, which throw in strict mode (`p2pp.strict`,
  set by the test task of p2pp-test) and are a named warning otherwise.
- `TestMiniMatrixMeasure` writes the measure into `p2pp-test/build/matrix-measure.txt`.
- The checker no longer counts as lost a comment taken by a removal in a case of several edits; the canonical layout of Mini accepts
  initial values on one row (`= {a, b}`).

**Measure of step 1.**
- Mini: 14 of 1121 single edits and 95 of 2085 pairs give a wrong text (all of them `parse-back`: the text means another model or does
  not parse). Every one is P2PP-D-19 (two lists of the same type in a node: 14 + 66) or P2PP-D-18 (removing the first item with another
  edit: 29). No failure on concepts and members, nor for P2PP-D-17 (fixed). P2PP-D-20 does not show on Mini; P2PP-D-21 is not covered
  (Mini has no list separated by the postlude of its items with a postlude of its own for the last one, the shape of the parameters of
  an FML behaviour).
- No overlap of modifications in Mini, nor in the suites of FML (fml-parser, fml-cli-test, flexo-foundation-test) and B (`b-ta-test`)
  run in strict mode: the wrong texts come from wrong positions, not from modifications covering each other.
- Found on the way: P2PP-D-22, the re-indentation of a delimited list written on several rows; P2PP-D-23 (by the review), a removal
  that loses the end-of-row comment of the item before it.
- Not done in step 1 (decided for step 2): the check of the gaps, which needs the segments of a list.

**Review of step 1 (2026-12-13).** The overlap rule is right (overlaps throw in strict mode, insertions at the edges of a removal and
several insertions at one position give the right text) and strict mode cannot throw in the applications. Left for step 2:
- the comment invariant of `EditCaseChecker` is switched off for any case with a removal, so a removal that loses the comment of a
  kept item passes (P2PP-D-23): with the segments of a list, check that only the comments owned by the removed items go;
- the known defects are tolerated by group: a new failure inside a listed group stays hidden; per-case expectations would not;
- strict mode, set first by the test task of p2pp-test only, is set since 2026-12-13 for every test task of openflexo-core and formod
  too (a `subprojects` block of their root `build.gradle`); their suites pass in strict mode, with no overlap: fml-parser 428,
  fml-cli-test 183, flexo-foundation-test 784, flexo-ontology 1, fml-lsp 2, b-ta-test 217, b-ta-ui 19, formod-module 17, formod-test 32
  (formod-rc has no test, formod-app only UI tests).
