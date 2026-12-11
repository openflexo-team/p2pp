# Known defects of p2pp-core

Defects of the parser-to-pretty-printer that are known, understood at least in part, and not fixed yet. Each entry says what is verified
and what is not, and points to what reproduces it. Fixed defects are moved to [`FIXED_DEFECTS.md`](./FIXED_DEFECTS.md) once their
status is `DONE`.

---

### P2PP-D-16 — Children added at the end of a list in the same update as a removal or a move of its parsed children are misplaced  ·  `TODO`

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

**How to reproduce.** `KnownDefectsListTailInsertionTest` (openflexo-core, fml-parser), run with `OPENFLEXO_KNOWN_DEFECTS=1`:
```
OPENFLEXO_KNOWN_DEFECTS=1 ./gradlew :fml-parser:cleanTest :fml-parser:test --tests '*KnownDefectsListTailInsertion*'
```

**To decide.** Gather the new children after the last surviving slot (`parsedInModelOrder`) rather than after the last parsed node,
taking over the postlude for last item of a removed last child; and the case of a move. The Mini language of p2pp-test has no list
whose last postlude differs from its separator: such a list would let p2pp-test reproduce these cases itself.
