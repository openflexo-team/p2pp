# p2pp-core — Fixed defects

Defects of p2pp-core that are fixed: entries moved from [`KNOWN_DEFECTS.md`](./KNOWN_DEFECTS.md) once their status is `DONE`,
with what was verified, the cause and the fix. Identifiers are those of `KNOWN_DEFECTS.md`, never reused.

P2PP-D-1 to P2PP-D-13 were deleted from `KNOWN_DEFECTS.md` when fixed (2026-11-11 and 2026-11-12), before this file existed: each
entry is its last version found in the history of that file, followed by the fix (the commit that removed it, the release changelog).
P2PP-D-14 never had an entry: it is written from the changelog and its commit.

---

### P2PP-D-1 — Inserting a child in front of an indented node  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#3](https://github.com/openflexo-team/p2pp/issues/3)

**Symptom.** When a child that was not parsed is added to the FIRST contents of a node - typically an annotation added programmatically
to an FML declaration that already sits at some indentation - the indentation of the node ends up in front of the inserted child, and the
node itself restarts at column 0:

```
	/** Neither convention nor annotation nor parent: no component at all. */
	@UI(compact="WithoutAnyComponentCompact.fib")
public concept WithoutAnyComponent {
```

Only the layout is damaged: the result is still valid FML, parses back, and declares what was added. Observed on a `FlexoConcept` inside a
`VirtualModel` (2026-09); reproduced by `TestCreateFIBComponent.test6DeclaringAVariantChangesOnlyTheAnnotation` in
`openflexo-ui/fml-gina-extension`, which tolerates this one difference until it is fixed.

**Mechanism - verified in the code.**

1. `FlexoConceptNode.definePrettyPrint()` (`openflexo-core/fml-parser`) declares the metadata as its FIRST contents:
   `childrenContents("", () -> getModelObject().getMetaData(), LINE_SEPARATOR, Indentation.DoNotIndent, FMLMetaData.class, "MetaData")` -
   an empty prelude, a line separator as postlude, no indentation.
2. `ChildrenContents.updatePrettyPrint()` inserts a child that was not parsed at `getInsertionPoint()`, as
   `prelude + child + postlude`. With no parsed sibling, `ChildrenContents.getInsertionPoint()` falls back to
   `PrettyPrintableContents.getInsertionPoint()`, which - there being no previous contents - returns `P2PPNode.getDefaultInsertionPoint()`,
   initialised to `getStartPosition()` (`P2PPNode`, around line 259).
3. That start position is where the first fragment of the node begins, which does not include the whitespace indenting it - as the output
   above shows. The child, followed by its line separator, is therefore inserted between the indentation and the first token of the node,
   and nothing emits the indentation again in front of the node.
4. `ChildrenContents.handlePreludeAndPoslude()` computes an indentation prelude only when the context indentation is not
   `Indentation.DoNotIndent`, which the metadata contents is.

A child parsed from the source is not affected: its fragments, whitespace included, come from the original text.

**Scope - not checked node by node.** The FML nodes that print metadata before their header are the candidates (`getMetaData()` in
`openflexo-core/fml-parser/.../fmlnodes`): `FlexoConceptNode`, `VirtualModelNode`, `FlexoBehaviourNode`, `ActionSchemeNode`,
`DeletionSchemeNode`, `FlexoEnumNode`, `FlexoEventNode`. Only `FlexoConceptNode` has been observed. The defect can only show when the node
is indented: a top-level `VirtualModel` is not.

**Direction for a fix - not attempted.** When a child is inserted at the start position of a node, the inserted text should be followed by
the indentation of the line it is inserted on - or the insertion point should be the start of that line rather than the start of the node's
first fragment. Either belongs here, in `ChildrenContents` or `P2PPNode.getDefaultInsertionPoint()`, rather than in each FML node.

**Fixed (2026-11-12, commit `e1d5663`, "MEDIUM / Fixed last known defect").**

Release changelog: Fixed: an annotation or another child written before an indented declaration no longer pushes the declaration to column 0 (P2PP-D-1)

### P2PP-D-2 — A RawSource built from an empty text throws  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#4](https://github.com/openflexo-team/p2pp/issues/4)

**Symptom.** `new RawSource(new StringReader(""))` throws `IndexOutOfBoundsException: Index -1 out of bounds for length 0`.

**Verified.** The constructor computes the end position from `rows.get(rows.size() - 1)`, and `rows` is empty. Reproduced by
`TestRawSourceEdgeCases.emptySourceIsSupported` (currently `@Ignore`d). Not checked: whether a parser can hand an empty file to p2pp.

**Fixed (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `RawSource`: an empty source is one empty row instead of throwing.

Release changelog: Fixed: the pretty-print keeps the final line separator of a source, and the node of a whole source covers it (P2PP-D-5); an empty source is accepted (P2PP-D-2)

### P2PP-D-3 — `RawSourcePosition.getLengthTo()` fails towards an earlier position  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#5](https://github.com/openflexo-team/p2pp/issues/5)

**Symptom.** `getLengthTo(other)` with `other` before the receiver throws `ArrayIndexOutOfBoundsException` (decrement before start).

**Verified.** The loop decrements `current` in both branches, so when `other` is before `this` it moves away from `this` until it leaves
the source. Forward lengths are correct. Reproduced by `TestRawSourceEdgeCases.lengthToAPositionBefore` (`@Ignore`d). No caller in the
workspace uses it (only a commented-out line in `DerivedRawSource`), so the cheapest fix may be to remove it.

**Fixed (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `RawSource.getLengthTo()` works towards an earlier position, by offsets.

### P2PP-D-4 — `DefaultPrettyPrintContext.indent()` loses a trailing line separator  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#6](https://github.com/openflexo-team/p2pp/issues/6)

**Symptom.** With `Indentation.Indent`, `indent("a\n")` returns `"\ta"`, not `"\ta\n"`.

**Verified.** The text is split with `BufferedReader.readLine()`, which gives one row for `"a\n"`, and the separator is only re-emitted
between rows. Reproduced by `TestDefaultPrettyPrintContext.trailingLineSeparatorIsKept` (`@Ignore`d). Not checked: whether a real
caller passes a text ending with a separator to an indenting context (`getNormalizedTextualRepresentation`, `SequentialContents`,
`ConditionalContents`). Related, current behaviour pinned by `blankRowsInTheMiddleAreDropped`: blank rows other than the first vanish.

**Closed as intended behaviour (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `DefaultPrettyPrintContext.indent()` still drops a final line separator: the FML and B nodes append their own, and keeping it doubled them in 18 FML pretty-print tests. Documented, and pinned by a test.

### P2PP-D-5 — The final newline of a source is lost by the derived pretty-print  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#7](https://github.com/openflexo-team/p2pp/issues/7)

**Symptom.** A source ending with a line separator is reproduced without it: `"unit U {\n}\n"` comes back as `"unit U {\n}"`, with no model
change at all.

**Verified.** `RawSource` reads the text with `readLine()`, so `"a\n"` and `"a"` both give ONE row and the same end position; the final
separator is not part of any fragment, and a node covering the whole source (the compilation unit) cannot print it. Reproduced by
`TestMiniNormalizedPrettyPrint.untouchedSourceKeepsItsFinalNewline` (`@Ignore`d). Not checked: whether FML and B writers add the
separator themselves when saving.

**Fixed (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `RawSource`: a text ending with a line separator has an empty last row, so that the final separator belongs to the source and to the fragment of a node covering it, and the derived pretty-print no longer drops it; `getRawText()` is unchanged.

Release changelog: Fixed: the pretty-print keeps the final line separator of a source, and the node of a whole source covers it (P2PP-D-5); an empty source is accepted (P2PP-D-2)

### P2PP-D-6 — A source whose layout is not the canonical one is reformatted without any model change  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#8](https://github.com/openflexo-team/p2pp/issues/8)

**Symptom.** With nothing modified, the derived pretty-print is not the parsed text when a separator differs from the one the node
declares. With nodes declaring `staticContents(" ", "{", LINE_SEPARATOR)` and `staticContents(" ", ":", " ")`, the source
`unit U{ ... field x:int; ... concept C{}}` comes back as `unit U {`, `field x : int;` and `concept C {` followed by a line separator.

**Mechanism - read in the code, not traced.** `StaticContents.updatePrettyPrint()` (and `DynamicContents`) re-inject the canonical prelude
or postlude whenever `getPreludeFragment()` / `getPostludeFragment()` find no EXACT match of it around the parsed token. The postlude has no
"already separated by whitespace" exception (the prelude has one, added for inline blocks). The B nodes work around it by overriding
`staticContents()` / `dynamicContents()` with `whitespaceBefore()` / `whitespaceAfter()`; the Mini fixture nodes do not. Reproduced by
`TestMiniNormalizedPrettyPrint.untouchedSourceWithFreeLayoutIsReproduced` (`@Ignore`d). A source in the canonical layout, or with another
indentation, blank rows and comments, IS reproduced exactly (tests of the same class, green).

**Open question for the owner.** Is "no change, same text" meant to hold for any layout, or only for the layout the nodes declare? If
the former, the fix belongs in p2pp-core (a whitespace-only separator already materialized in the source counts as found), and the B
override can go.

**Fixed (2026-11-12, commit `af3231a`, "MEDIUM / Fixed known defects").**

Release changelog: Fixed: a source laid out differently from the canonical layout is no longer reformatted by the preserving pretty-print when nothing changed (P2PP-D-6)

### P2PP-D-7 — Removing a conditional contents leaves a stray separator  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#9](https://github.com/openflexo-team/p2pp/issues/9)

**Symptom.** Removing `extends B` from `concept A extends B {` gives `concept A  {` (two spaces). Same on the other end: `abstract concept C  {`
after the `abstract` condition goes false on a concept whose parent is removed too.

**Verified in the code.** `PrettyPrintableContents.getExtendedFragment()` (and `getExtendedFragmentNoRecomputation()`) builds the fragment
with its prelude, then overwrites it with `getFragment().union(getPostludeFragment())` instead of `returned.union(...)`: when a contents
has both a prelude and a postlude, the prelude is dropped from the fragment `ConditionalContents` removes. Reproduced by the scenarios
`remove the parent` and `flip both conditions at once` of `conditional.p2pt`, `remove the type of a field` of `optional.p2pt`, and by the group `set-parent/-` of the edit matrix.

**Fixed (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `PrettyPrintableContents.getExtendedFragment()` extended the fragment with the postlude but overwrote the prelude it had just added; it now accumulates both.

Release changelog: Fixed: removing a conditional part, or the first or the last item of a list, no longer leaves a stray space or separator (P2PP-D-7, P2PP-D-11)

### P2PP-D-8 — A child added before the first parsed sibling is inserted after the last one  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#10](https://github.com/openflexo-team/p2pp/issues/10)

**Symptom.** A child added at index 0 of a list that has parsed children is written after the last of them: concepts `Z, A, B` come out
as `A, B, Z`. In a comma-separated list the text is not even valid: adding `z : bool` first to `m(a : int, b : string)` gives
`m(a : int, b : stringz : bool)`.

**Mechanism - read in the code.** `ChildrenContents.updatePrettyPrint()` starts with both insertion points at `getInsertionPoint()`, the end
of the LAST parsed node, and only moves them when it meets a parsed child: a new child met before any parsed one lands there. No
separator is added after an inserted first item either. A child inserted in the middle or at the end is placed correctly. Reproduced by
`add a concept at the start of a unit`, `add a field at the start of the members` and `add a parameter at the start of a method`
(`add.p2pt`), and by the groups `add-concept/first`, `add-member/first` and `add-param/first` of the edit matrix, and, on B (`formod/b-ta-test`), by the groups `add-set/first`, `add-constant/first` and `add-variable/first` of `TestBEditMatrix`.

**Fixed (2026-11-12, commit `af3231a`, "MEDIUM / Fixed known defects").**

Release changelog: Fixed: a child added before the first one of a list is written first, reordering the children of a node is taken into account, and children added to or removed from a nested node keep the indentation of the source (P2PP-D-8, P2PP-D-9, P2PP-D-10)

### P2PP-D-9 — Only one level of indentation is known inside a nested node  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#11](https://github.com/openflexo-team/p2pp/issues/11)

**Symptom.** In a parsed source, the members of a concept (depth 2) are indented with ONE tab when added, and removing one leaves the
rest of its indentation:

```
	concept A {
		field x : int;
	field y : string;        <- added: one tab instead of two
```

Removing the first member of three leaves `\t\t\tfield y` (three tabs) in front of the next one; removing the last leaves `\t\t}`.
Children at depth 1 (the concepts of a unit) are fine, and so is the normalized pretty-print of a whole tree.

**Mechanism - read in the code.** `DefaultPrettyPrintContext.derive()` builds a context that holds an `Indentation` and nothing else, and
`getResultingIndentation()` is a single tab: the text inserted into a parsed node is indented one level, whatever the depth of the node;
and `handlePreludeAndPoslude()` looks for that single tab before a child, so a removal takes one tab out of two. Related to P2PP-D-1
(same family: the indentation of the line an insertion lands on is not taken from the source). Reproduced by most scenarios of `add.p2pt`
that add a member and by `remove.p2pt` (members, methods), and by the groups `add-member/*` and `remove-member/*` of the edit matrix.

**Fixed (2026-11-12, commit `af3231a`, "MEDIUM / Fixed known defects").**

Release changelog: Fixed: a child added before the first one of a list is written first, reordering the children of a node is taken into account, and children added to or removed from a nested node keep the indentation of the source (P2PP-D-8, P2PP-D-9, P2PP-D-10)

### P2PP-D-10 — Reordering the children of a node is ignored  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#12](https://github.com/openflexo-team/p2pp/issues/12)

**Symptom.** After `move A.z to 0` on the members `x, y, z`, the derived text still reads `x, y, z`: it no longer matches the model, and
does not parse back to it. Same for parameters and concepts (groups `move-*/*` of the edit matrix, and `move-set/*`, `move-constant/*`, `move-variable/*` of `TestBEditMatrix` on B).

**Mechanism - read in the code.** `ChildrenContents.updatePrettyPrint()` replaces each parsed child by its own text, in place (`Case 5`):
nothing compares the order of the model with the order of the parsed nodes. Reproduced by `move.p2pt`.

**Fixed (2026-11-12, commit `af3231a`, "MEDIUM / Fixed known defects").**

Release changelog: Fixed: a child added before the first one of a list is written first, reordering the children of a node is taken into account, and children added to or removed from a nested node keep the indentation of the source (P2PP-D-8, P2PP-D-9, P2PP-D-10)

### P2PP-D-11 — Removing the first or the last item of a list leaves its separator when the matching `...ForFirstItem` / `...ForLastItem` is empty  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#13](https://github.com/openflexo-team/p2pp/issues/13)

**Symptom.** Two mirror cases, both leaving a separator that no item uses any more:

- Removing `a` from `m(a : int, b : string, c : bool)` gives `m(, b : string, c : bool)` (Mini). The separator `", "` is the prelude of the
  items after the first; the first item declares `""` as `preludeForFirstItem`.
- Removing the last set of `SETS GGG; Hhh; kkk = {LLL}` gives `SETS GGG; Hhh; ` followed by `END`, which does not parse (B). The separator
  `";"` is the postlude of each item; the last one declares `""` as `postludeForLastItem`.

**Mechanism - read in the code.** In the removal, `wasFirst` tests `StringUtils.isNotEmpty(preludeForFirstItem)` to decide to remove the
prelude of the new first node, and `wasLast` tests `StringUtils.isNotEmpty(postludeForLastItem)` to decide to remove the postlude of the new
last node; the insertion and the normalized pretty-print test `!= null`. With `""` the separator is left. Reproduced by
`remove the first parameter` (`remove.p2pt`) and the group `remove-param/first` of the Mini edit matrix, and, on the B component of
`formod/b-ta-test`, by the groups `remove-set/last`, `remove-constant/last` and `remove-variable/last` of `TestBEditMatrix`.

**Fixed (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `ChildrenContents`: removing the first (last) item of a list is decided on the first (last) prelude (postlude) differing from the regular one, not on it being non empty, so that "a, b" and "a; b;" lose the separator they leave behind; null prelude / postlude fragments are guarded.

Release changelog: Fixed: removing a conditional part, or the first or the last item of a list, no longer leaves a stray space or separator (P2PP-D-7, P2PP-D-11)

### P2PP-D-12 — A dynamic contents whose value is null writes "null" in the derived pretty-print  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#14](https://github.com/openflexo-team/p2pp/issues/14)

**Symptom.** A `DynamicContents` whose supplier returns `null` (a parameter without type, a name not set) is written as the text `null`
when the node has been parsed: the untouched source `method m(a, b : int)` comes back as `method m(anull, b : int)`, which is another
model. The normalized pretty-print is right (it treats `null` as empty).

**Mechanism - read in the code.** `DynamicContents.updatePrettyPrint()` tests `StringUtils.isNotEmpty(replacedString)` to add the prelude and
postlude, but then passes `replacedString` itself, `null`, to `DerivedRawSource.replace()`, whose `StringReplacement` appends it with
`StringBuffer.append((String) null)`: `"null"`. An empty string is fine. Reproduced by the corpus file `optional-params.mini`, the scenarios
`remove the type of a parameter in the middle` and `remove the type of the only parameter` (`optional.p2pt`), and the group `set-type/-` of the
edit matrix. Open question for the owner: is a `null` supplier a legitimate answer (then it must mean "empty"), or must suppliers return
`""`?

**Fixed (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `DynamicContents`: a null value is an empty one, not "null".

Release changelog: Fixed: a value that is `null` is no longer written as "null", and a child added where there was none is written at its place (P2PP-D-12, P2PP-D-13)

### P2PP-D-13 — A child added where there was none is inserted at the end of the node  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#15](https://github.com/openflexo-team/p2pp/issues/15)

**Symptom.** Giving a type to a field that had none, `field x;` -> `field x : int;`, gives `field x : ;int`: the `:` is written at its place and
the type after the `;`. Same for `replace type` on an untyped field.

**Mechanism - read in the code.** `ChildContents.updatePrettyPrint()` inserts a child that was not parsed at
`getParentNode().getDefaultInsertionPoint()`, the end of the last contents of the node that has a parsed fragment (here the `;`), and not at the
insertion point of the contents themselves (`getInsertionPoint()`, which follows the previous contents, as `StaticContents` does for the `:`).
Reproduced by `give a type to an untyped field` (`optional.p2pt`) and the groups `set-type/-` and `replace-type/-` of the edit matrix.

**Fixed (2026-11-11, commit `a4d1277`, "MEDIUM / Fixed seven p2pp-core defects shown by the edit matrix").** `ChildContents`: a child added where there was none is inserted at the insertion point of its contents, not at the end of the node.

Release changelog: Fixed: a value that is `null` is no longer written as "null", and a child added where there was none is written at its place (P2PP-D-12, P2PP-D-13)

### P2PP-D-14 — Adding or removing the last child of a list corrupts a source whose closing delimiter is on the same row  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#16](https://github.com/openflexo-team/p2pp/issues/16)

No entry was written for this defect: it was found and fixed in the same commit.

**Fixed (2026-11-12, commit `e1d5663`, "MEDIUM / Fixed last known defect").** `ChildrenContents`, with Mini scenarios (`annotations.p2pt`).

Release changelog: Fixed: adding or removing the last child of a list no longer corrupts a source whose closing delimiter is on the same row, nor reads the final line separator of the file as a separator of the child (P2PP-D-14)

### P2PP-D-15 — Several children added after the last parsed one come out in reverse order, around the postlude of the list  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#1](https://github.com/openflexo-team/p2pp/issues/1)

**Symptom.** In a list whose last item has a postlude of its own (`postludeForLastItem`), adding two children or more after the last
parsed one prints them in reverse order and misplaces the separators. In FML, where the imports of a unit are separated by a line
separator and followed by a blank row, adding two Java imports to `String, VirtualModel` gave
`import ...VirtualModel;import java.lang.Boolean;` + blank row + `import java.lang.Integer;`, with no blank row left before the next
group. Seen in the running application with `New > Element import` (CORE-F-32), which adds the import of the resource and the one of
the element at once. One child added at a time is placed correctly.

**Cause.** `ChildrenContents.updatePrettyPrint()` inserted each new child on its own: a child that is not the last of the list went
after the postlude of the last parsed child (Case 4: the postlude for last item, here `"\n\n"`, ended up before it), and the last one
went before that postlude (Case 3), right after the last parsed child, with no separator since its predecessor was not parsed. The code
was already so when p2pp became a repository of its own (2026-10-23): not a regression of the fixes of 2026-11-12.

**Fixed (2026-12-11).** When the list has a postlude for its last item and the last parsed child is still there, the new children that
follow it are gathered, each one after the ordinary postlude (the separator), and inserted at once between that child and the postlude
for last item, which stays at the end. Only when every child after it is new: parsed children reordered after it (a move) keep the
general case. A single child added there gets the same text as before.

**Tests.** `TestImportsAddedToParsedUnit` (openflexo-core, fml-parser): two Java imports, one Java import, two element imports, two
and one behaviour parameters, two enum values added to a parsed unit; the cases with two children fail without the fix. The cases the
fix leaves to the general code (a removal or a move in the same update) are P2PP-D-16. The scenario `add two parameters at the end of a method` (`add.p2pt`) covers the new path for a
list whose last postlude is empty, where the defect did not show. Regressions run: p2pp-test (edit matrix included), fml-parser,
fml-cli-test, flexo-foundation-test, formod `b-ta-test` (`TestBEditMatrix`).

Release changelog: Fixed: several items added at once at the end of a list (imports of an FML unit) come out in their order, each on its own row (P2PP-D-15)

### P2PP-D-16 — Children added at the end of a list in the same update as a removal or a move of its parsed children are misplaced  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#2](https://github.com/openflexo-team/p2pp/issues/2)

**Symptom.** In a parsed list whose last item has a postlude of its own, the children added after the last one come out in reverse
order, or glued to the next element, when the same update also removes the last parsed child or moves parsed children:
- Java imports `String, VirtualModel`, `VirtualModel` removed and `Integer`, `Boolean` added:
  `import java.lang.String;import java.lang.Boolean;` + `import java.lang.Integer;` + blank row;
- behaviour parameters `(String a, String z)`, `z` removed and `b`, `c` added: `(String aString c, String b, )`, which does not parse;
- `String` moved after `VirtualModel` and `Integer` added: `import java.lang.Integer;model M {`.

**Verified.** 2026-12-11, with the fix of P2PP-D-15 and without it (the three cases failed before it too): P2PP-D-15 applies only when
the last parsed child is still the last parsed slot and only new children follow it; these cases go through the general code (Case 3
and Case 4 of `ChildrenContents.updatePrettyPrint()`). Found by the review of P2PP-D-15. No edit of the user interface is known to
produce them yet (`New > Element import` only adds).

**Cause.** `ChildrenContents.updatePrettyPrint()` took the gathered insertion of P2PP-D-15 only when the physically last parsed child
survived and only new children followed it; otherwise the new children went through Case 3 / Case 4, one by one, around the postlude
for last item.

**Fixed (2026-12-11).** The new children gathered are those after the last parsed child in the order of the model (always new ones;
a move no longer disables it). They are inserted at the end of the fragment of the last slot that stays, each one after the separator:
a point no deletion covers (a deletion that overlaps an insertion brings the deleted text back in `DerivedRawSource`, which was the
cause of a regression in a first version of this fix: `d : intc : bool`). When the last parsed child is removed in the same update and
the list has a postlude for last item of its own, its removal takes its prelude too (the indentation of its row, a `", "`) and the
separator that followed the last slot, and keeps its postlude for last item, which ends the list after the new children. A removal
with nothing added keeps the former code.

**Tests.** `TestImportsAddedToParsedUnit` (openflexo-core, fml-parser, 17 cases: imports, element imports, behaviour parameters, enum
values; additions after a removal of the last or the two last children, after a move, with or without indentation), which fails
without the fix; scenarios `tail.p2pt` (p2pp-test: parameters and concepts, additions with removals and moves). Two reviews: the second
found no regression against the version before the fix on 23 scenarios run on three shapes of list. Regressions run: p2pp-test 315,
fml-parser 426, fml-cli-test 183, flexo-foundation-test 784, formod `b-ta-test` 212.

The defects of the same code found by the reviews and not fixed are P2PP-D-17, P2PP-D-18 and P2PP-D-19.

Release changelog: Fixed: items added at the end of a list in the same edit as a removal or a move of its items are written at their place (P2PP-D-16)

### P2PP-D-17 — Removing the last item of a list separated by its prelude and closed by its own postlude leaves the separator  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#19](https://github.com/openflexo-team/p2pp/issues/19)

**Symptom.** In a list whose separator is the prelude of its items and whose last item has a postlude of its own (`"("`, `", "`, `""`,
`")"`), removing the last item leaves its separator: `m(a, b, c)` without `c` gives `m(a, b, )`; with an addition at the start or in
the middle in the same update, `(d, a, b, )`. In formod: the arguments of a B function call, the extension of a set `{a, b, }`, the
parameters of an operation.

**Verified.** 2026-12-11, by the second review of P2PP-D-16, on a copy of the Mini language whose method parameters are declared as
`childrenContents("(", ", ", params, "", ")", ...)`: probes Q13, Q18, Q22 and the edit-matrix group `remove-param/last` fail, before
and after the fix of P2PP-D-16. No B test edits those lists.

**Cause.** The removal of the last item, in a list whose last item has a postlude of its own, removed only the fragment of the item
and the postlude of the new last item. In a list separated by the prelude of its items, the separator is the prelude of the removed
item, which stayed.

**Fixed (2026-12-11).** That removal starts at the prelude of the removed item when this prelude is the separator of the list or only
the indentation of its row (`ChildrenContents.isSeparatorOrIndentation`), never at the prelude of a first item (`"("`, which a child of
a node with two lists of the same type may have, P2PP-D-19: without that guard `f(a)` with `a` replaced by `z` gave `f)(z)` instead of
the former `f()(z)`). In the lists separated by a postlude, the prelude of the last item is its indentation: removing the last value
of an indented FML enum or the last operation of a B machine no longer leaves the indentation of its row (`\t\tB\t\t\n` before).
A comment between the separator and the removed item goes with it, as for the removal of a middle item.

**Tests.** `TestBListItemRemoval` (formod `b-ta-test`: last, middle, first, two last values of an enumerated set, last replaced), which
fails without the fix; `lastEnumValueRemoved` and `lastParameterRemoved` in `TestImportsAddedToParsedUnit` (openflexo-core,
fml-parser). The Mini language of p2pp-test has no list of this shape. Review: on a variant of Mini with such a list, 15 of 16 probes
pass (4 before), and the edit-matrix group `remove-param/last` passes.

Release changelog: Fixed: removing the last item of a delimited list (the values of a B set, the arguments of a call) no longer leaves its separator, nor the indentation of the last row of an indented list (P2PP-D-17)

### P2PP-D-18 — Removing the first item while a child is added before it or moved to the front leaves a leading separator  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#20](https://github.com/openflexo-team/p2pp/issues/20)

**Symptom.** In a list whose first item has a prelude of its own (Mini parameters: `""` for the first, `", "` for the others),
removing the first item in the same update as an insertion before it or a move to the front gives `m(, d : int, b ...)` or
`m(, c : boolb : string, d : int)`.

**Verified.** 2026-12-11, by the second review of P2PP-D-16: probes Q21 and Q23 on the Mini language, before and after the fix of
P2PP-D-16.

**Reproduced in p2pp (2026-12-13, P2PP-F-3 step 1).** The matrix of pairs of edits of Mini (`TestMiniPairMatrix`) shows it on the
parameters of methods and the initial values of fields: 29 cases of the groups combining the removal of the first item with an
addition, a move or another removal (listed in `p2pp-test/src/test/resources/pair-matrix-known-defects.txt`).

**Cause.** The removal of the first item removed the prelude of the new first node, which may be a new or a moved node whose prelude is
not the separator; the items added in front were placed after it.

**Fixed (2026-12-13, P2PP-F-3 step 2, delivery 2).** A contiguous list is updated as one zone (`ListZone`): the start of the zone (what
opens the list) stays in front of the new first item, and the separators between items come from the gaps of the list.

**Tests.** Scenario `first parameter removed and one added in front` (`tail.p2pt`), which fails without the change; the matrix of pairs
of Mini: the 42 cases of 17 groups wrong after delivery 1, none after.

Release changelog: Fixed: removing the first item of a list in the same edit as an addition in front of it or a move no longer leaves a separator in front (P2PP-D-18)

### P2PP-D-19 — In a node with two lists of the same type, removing the last item of the first list removes what follows it  ·  `DONE`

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

**Cause.** `ChildrenContents` took as its parsed children every child of the parent node whose object has the type of the list
(`TypeUtils.isOfType`): two lists of the same type in one node shared their children. The first and the last items, and the insertion
point, were then those of the other list.

**Fixed (2026-12-13, P2PP-F-3 step 2, delivery 1).** When the pretty-print is prepared, the model being the parsed one, a list takes as
its parsed children the direct children of the parent node whose object it holds, in the order of the source
(`ChildrenContents.attachParsedNodes`); the value computed at construction, kept for a list never prepared (under a condition false when
parsed), is filtered the same way.

**Tests.** `TestBTwoListsOfOneType` (formod `b-ta-test`: last return value removed, first parameter removed, only parameter replaced,
first argument of a call removed, only argument replaced), which fails 5 of 5 without the fix; the matrices of Mini (results and
parameters of a method): 14 of 1121 single edits and 66 of 2085 pairs wrong before, none after. Review: the moment of the attachment is
the same as before in FML, B and Mini, and nothing prepares a node again after an edit.

Release changelog: Fixed: in a node holding two lists of the same type (the return values and the parameters of a B operation, a function and its arguments), an edit of one list no longer damages the other (P2PP-D-19)

### P2PP-D-20 — Replacing every item of a delimited list writes the new items after a second opening  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#22](https://github.com/openflexo-team/p2pp/issues/22)

**Symptom.** In a list whose first item has a prelude of its own and whose last item has a postlude of its own (`" = {"`, `", "`, `""`,
`"}"`), removing every parsed item and adding new ones in the same update gives `COLORS = {} = {x}` for `{red, green}` replaced by
`{x}` (before P2PP-D-17: `{, } = {x}`). On a variant of Mini with parameters `"(", ", ", "", ")"`: `m()(d : int, e : int;`.

**Verified.** 2026-12-11, by the review of P2PP-D-17 (probe B17 on formod, scenario "all parameters removed, two added" on the Mini
variant), before and after the fix of P2PP-D-17.

**Cause.** With no parsed item left, the delimiters of the removed items stayed as written while the new items were written with their own.

**Fixed (2026-12-13, P2PP-F-3 step 2, delivery 2).** The zone keeps its start and its end (the delimiters) around the new items.

**Tests.** Scenario `every value replaced` (`tail.p2pt`), which fails without the change; the probe B17 of the review on formod.

Release changelog: Fixed: replacing every item of a delimited list (the values of a B set) writes them between its delimiters once (P2PP-D-20)

### P2PP-D-21 — Removing the last item while another is moved to the front misplaces the separator  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#23](https://github.com/openflexo-team/p2pp/issues/23)

**Symptom.** In a list separated by the postlude of its items (shaped like the parameters of an FML behaviour: `""`, `""`, `", "`,
`""`), moving an item to the front and removing the last one in the same update gives `m(b : stringa : int, )`.

**Verified.** 2026-12-11, by the review of P2PP-D-17 (probe P03 on a variant of Mini), before and after the fix of P2PP-D-17. Not run
on FML itself.

**Cause.** The parsed slots were filled in the order of the model while their separators stayed those of the slots; the removal of the last
item removed the postlude of the node last in the model, not the one written in the last slot.

**Fixed (2026-12-13, P2PP-F-3 step 2, delivery 2).** In the zone, the gaps between items are chosen for the items that become
neighbours, whatever the slots.

**Tests.** `parameterMovedToFrontLastRemoved` (`TestImportsAddedToParsedUnit`, openflexo-core fml-parser: the shape of the parameters of
an FML behaviour), which fails without the change.

Release changelog: Fixed: removing the last item of a list while another is moved to the front keeps the separators between the items (P2PP-D-21)

### P2PP-D-22 — Re-indenting a delimited list written on several rows misplaces its rows  ·  `DONE`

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

**Decided with the user (2026-12-13).** A row continuing a statement and starting with the closing of a delimiter opened on an earlier
row of the statement goes back to the indentation of that row, for `)` and `]` as for `}`. The continuation rule of the reindenter (one
level more) stays: the canonical layout of Mini used by the test did not know rows continuing a statement, and was the side to change.

**Cause.** Three, of which one in the test. The reindenter gave a continuation row one level more even when it closes the brace that
opened it (`};`), and gave a comment row the depth of the tokens around it, not that of the continuation row it precedes. The oracle of
the test (`MiniLayout`) counted only braces, so the continued header of a method (`s <- m(a : int);`) was reported at the wrong depth.

**Fixed (2026-12-13).** `LexicalSyntax` has block delimiters besides alignment delimiters (`{ }` in C style). In the `Reindenter`, a
continuation row starting with the closing of an alignment or block delimiter opened on an earlier row of the statement gets the
indentation of the row of its opening, unless that row is itself left as it is; a comment row before a continuation row is indented
like it, or one level more than a closing row (as what it closes). `MiniLayout` gives the rows continuing a statement one level more
than its first row, and a row closing initial values, a parenthesis or a bracket opened in the statement the level of that row. Once
the corpus file became canonical, the matrices checked the layout of the edits of its lists, and showed that the zone update
(P2PP-F-3) put what continues a statement after a list (` <- m(...)`), moved to a new row behind an end-of-row comment, at the depth of
the row of the list: it now gets one level more (the indentation unit of the language), a closing delimiter (in the zone or right
after it, as the `)` of the parameters) keeping the depth of that row.

**Tests.** `TestMiniReindent.theResultOfAnyTextIsCanonical`, without tolerance; `aClosingRowGoesBackToTheRowOfItsOpening` (new); the
Mini matrices on `delimited-lists-on-rows.mini`, now canonical (14 cases of moved or removed results, before the zone change);
`aCommentBeforeAClosingRowIsIndentedLikeWhatItCloses` and `aClosingParenthesisAfterAnEditedListIsAtTheRowOfItsOpening`, from the
review of the fix (the second one was a regression of its first version).

**Left as it is.** A row moved behind an end-of-row comment by the zone update is not aligned on an open bracket (the reindenter
aligns it). A `{` of initial values alone on its row (`field c : int =` then `{`) is text that no node describes: its row and the rows
closing it keep a continuation indentation, as before.

Release changelog: Fixed: re-indenting puts a closing `}`, `)` or `]` back at the depth of the row that opened it, and a comment at the depth of the row it precedes (P2PP-D-22)

### P2PP-D-23 — Removing an item loses the end-of-row comment of the item before it  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#26](https://github.com/openflexo-team/p2pp/issues/26)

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

**Cause.** The removal of the last item took the range from the end of the item before to its own end, the comment at the end of the
row of the item before included.

**Fixed (2026-12-13, P2PP-F-3 step 2, delivery 2).** In the zone, a comment at the end of the row of an item belongs to that item and
stays with it.

**Tests.** Scenario `last value removed: the end-of-row comment of the value before stays` (`tail.p2pt`), which fails without the
change; `lastOperationRemoved` (formod `TestBTwoListsOfOneType`).

Release changelog: Fixed: removing the last item of a list keeps the end-of-row comment of the item before (P2PP-D-23)

### P2PP-D-24 — Removing the first item of a list separated by `,` leaves the space after it  ·  `DONE`

**GitHub:** [openflexo-team/p2pp#27](https://github.com/openflexo-team/p2pp/issues/27)

**Symptom.** In a B list whose separator is declared `","` and written `", "` in the source, removing the first item leaves the space
that followed the separator: `r1, r2 <-- op(p1)` without `r1` gives `\t r2 <-- op(p1)`; `x, y := 1, 2` without `x` gives `op =  y := ...`,
without `1` on the right side `:=  2`.

**Verified.** 2026-12-13, by the review of the fix of P2PP-D-19 (probe on formod `b-ta-test`, scratchpad: 3 of 8 cases fail), before and
after that fix. The matrices of Mini and the B tests do not see it: their separators are written exactly as declared (`", "`).

**Cause.** The removal of the first item removed the separator of the next item as declared (`","`), not the space the source writes
after it.

**Fixed (2026-12-13, P2PP-F-3 step 2, delivery 2).** In the zone, the gap between two items is taken whole, as the source writes it.

**Tests.** `firstReturnValueRemoved` and `firstItemsOfAnAssignmentRemoved` (formod `TestBTwoListsOfOneType`), which fail without the change.

Release changelog: Fixed: removing the first item of a B list separated by "," no longer leaves the space after it (P2PP-D-24)
