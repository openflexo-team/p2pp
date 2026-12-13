# Mini, the fixture language of the p2pp tests, and the harness it validates

The module has two parts:

- `src/main` (`org.openflexo.p2pp.testing`): the **harness**, reusable by any pretty-printer built on p2pp. Scenarios (`.p2pt`), the edit
  matrix and the known defects, all on texts: it knows neither p2pp nor a language. A language supplies a `PrettyPrintTarget`.
- `src/test`: **Mini**, a fixture language that is the first `PrettyPrintTarget` (`MiniTarget`), and the tests of p2pp-core. Running them
  validates the harness.

Below: Mini first, then the harness (scenarios, edit matrix, known defects), then how to run it on another language.

Mini is a tiny language written for the tests of p2pp: each of its constructs exercises one kind of pretty-printable contents.
Its parser, model and nodes are in `src/test/java/org/openflexo/p2pp/mini/`; the sample sources are in `src/test/resources/mini/`.

```
unit U {
	abstract concept A extends B {
		field x : int;
		method m(a : int, b : string);
	}
	concept C {
	}
}
```

## Concrete syntax (EBNF)

```
unit      ::= "unit" ID "{" concept* "}"                 -- end of source right after
concept   ::= annotation* [ "abstract" ] "concept" ID [ "extends" ID ] "{" member* "}"
annotation ::= "@" ID                                      -- on a row of its own, before the concept
member    ::= field | method
field     ::= ( "field" | "const" ) ID [ ":" ID ] [ "=" "{" ID { "," ID } "}" ] ";"
method    ::= "method" [ param { "," param } "<-" ] ID "(" [ param { "," param } ] ")" ";"
param     ::= ID [ ":" ID ]

ID          ::= (letter | "_") (letter | digit | "_")*   -- not a keyword
keywords    ::= unit abstract concept extends field const method
punctuation ::= { } ( ) : ; , @ = <-
ignored     ::= whitespace, "// ...", "/* ... */" (a block comment may span several rows)
```

A keyword cannot be a name: `fieldish` and `concepts` are valid, `concept concept {` is refused. An unterminated comment, an unknown
character or text after the unit is a syntax error, located by line and column.

## Abstract syntax (the model, `MiniModel`)

```
Unit     (name, concepts : Concept*)
Concept  (name, isAbstract : bool, parentName : String?, annotations : Annotation*, members : Member*)
Annotation (name)
Member   = Field | Method
Field    (name, isConst : bool, type : TypeRef?, values : Value*)
Method   (name, results : Param*, params : Param*)
Param    (name : String, type : String?)
TypeRef  (name)
```

Two asymmetries are deliberate: the type of a field is an object (`TypeRef`) while the type of a parameter is a plain string, and the
parent of a concept is a name, not a reference. They exercise the single-child contents on one side and the dynamic contents on the other.

## Contents of the pretty-print (`MiniNodes`)

| Construct | Contents | Declared separators |
|---|---|---|
| annotations of a concept | children, not indented by the list, one per row: the first contents of a concept, written before its header (the node starts where its first annotation does) | `⏎` after each |
| `unit`, `concept`, `field`, `method`, `extends`, `abstract`, `{ } ( ) : ;` | static | `unit␣`, `␣{⏎`, `␣:␣`, `⏎}`... |
| names (unit, concept, member, parameter, parent, parameter type) | dynamic | none |
| `abstract` | conditional (`isAbstract`) | `␣` after |
| `extends` + parent name | conditional holding a sequence of two contents (`parentName != null`) | `␣extends␣` |
| `const` / `field` | conditional with an `ELSE` (`isConst`): each branch only knows its token when it was the parsed one | none |
| `:` and the type of a field | conditional (`type != null`) holding a static contents and a single child (`TypeRef`) | `␣:␣` |
| type of a parameter | dynamic with its prelude `␣:␣`, whose value can be `null` | `␣:␣` |
| keyword and name of a method | a sequential block built directly (`appendBlock()`) | none |
| concepts of a unit, members of a concept | children, indented | `⏎` after each |
| parameters of a method | children, not indented | `, ` between items |
| initial values of a field (`= {a, b}`) | children, delimited by a prelude for the first item and a postlude for the last one, separated by the prelude of the others; nothing written when empty (the shape of the B sets) | ` = {` before the first, `, ` before the others, `}` after the last |
| results of a method (`r, s <- m(...)`) | children of the same type (`Param`) as the parameters, in the same node (the shape of the return values and parameters of a B operation); nothing written when empty | `, ` before the others, ` <- ` after the last |

These separators are the ones a node declares for the normalized pretty-print. The derived pretty-print looks for them in the parsed text,
as declared, then with other spaces around them; a separator that is only whitespace and is not found is the whitespace that actually
surrounds the contents (even none), so a source in another layout is kept as it is.

## Conventions of the sample sources

A file whose first row is `// p2pp-known-defect: P2PP-D-n` is a source that p2pp does not reproduce yet: `TestMiniCorpus` then fails like
any other test (see below for the tolerant run).

## Scenarios (`src/test/resources/scenarios/*.p2pt`)

A scenario gives a source, edits applied to its model, and the text the derived pretty-print must then be. Run by `TestMiniScenarios`
(one test per scenario), through `ScenarioRunner`.

```
# a comment, outside a block
=== add a field at the end of the members
known-defect: P2PP-D-9           (optional)
--- source
unit U {
	concept A {
		field x : int;
	}
}
--- edit
add field A y : string
--- expect
unit U {
	concept A {
		field x : int;
		field y : string;
	}
}
--- expect-normalized                (optional)
```

A scenario can have several **steps**, applied to the SAME document one after the other: an `--- edit` block that comes after an `--- expect`
one starts the next step, with its own `--- expect` (and `--- expect-normalized`). The first step may have no edit. The derived text must be the
expected one after each step, as a test that edits a model and prints it several times (`steps.p2pt`). Texts are compared without their final
line separators and as `PrettyPrintTarget.sameText()` says.

A block ends at the next `---` or `===` row; its trailing blank rows and final line separator are not part of it. Edits are applied in
order, to the model only, then the document is pretty-printed once. They are written with names as they are at that moment (after
`rename A to Z`, the concept is `Z`).

| Edit | Effect |
|---|---|
| `rename PATH to NAME` | rename the unit, a concept, a member or a parameter |
| `set abstract CONCEPT true\|false`, `set parent CONCEPT NAME\|none` | the two conditions of a concept |
| `set type PATH TYPE\|none` | the type of a field or of a parameter (a field without type gets a new one) |
| `replace type PATH TYPE`, `set const PATH true\|false` | a field gets a NEW type object; `const` or `field` |
| `add concept NAME [abstract] [extends P] [at N]` | add a concept to the unit |
| `add field CONCEPT NAME : TYPE [at N]`, `add method CONCEPT NAME ( [p : T, ...] ) [at N]` | add a member |
| `add param PATH NAME : TYPE [at N]` | add a parameter to a method |
| `add result PATH NAME [at N]` | add a result to a method (written before its name) |
| `add value PATH NAME [at N]` | add an initial value to a field |
| `add annotation CONCEPT NAME [at N]`, `remove annotation CONCEPT NAME` | annotations of a concept |
| `remove PATH`, `move PATH to N` | remove, or reorder inside its list |

A PATH is `unit`, `A` (a concept), `A.x` (a member), `A.m.p` (a parameter or a result) or `A.x.v` (a value). Indexes start at 0; without
`at`, the element goes last.

Besides the expected text, each scenario checks that the derived text parses back to the edited model, and that it is stable (parsed and
pretty-printed again, it does not change). `known-defect: P2PP-D-n[, P2PP-D-m]` marks a scenario that p2pp does not pass yet, with the
ideal result as `expect`: the scenario fails like any other until the defect is fixed. An edit that cannot be
applied (unknown path...) is an error of the scenario, never an expected failure.

## The edit matrix (`TestMiniEditMatrix`)

Where scenarios say what a result must be, the matrix needs no expected text. For every source of the corpus (except those marked with a
known defect) `EditGenerator` produces every atomic edit of its model, as the commands of the scenarios:

- rename each object, to a shorter and a longer name; flip each condition; change each type;
- add an object at every index of every list (concepts of the unit, members of a concept, parameters and results of a method, values of
  a field);
- remove each object; move each object to every other index.

Each case is checked by `EditCaseChecker` against invariants that hold whatever the edit: the derived text parses back to the edited model;
it is stable (parsed and pretty-printed again it does not change); no comment is lost (except by a removal, which may take the comments
of the item it removes: they belong to it); for a source laid out
canonically, the derived text still is (one tab per level of braces, single spaces, no trailing space); and the edit followed by its inverse
gives the pretty-print of the untouched source back, also on a document that was pretty-printed in between.

Cases are run by group, one test per kind of edit and position (`add-member/first`, `remove-param/only`, `move-concept/middle`...): the
message says how many cases of the group fail, and the first ones with the commands to reproduce them (paste them in a `.p2pt` scenario
to keep one). The groups that show a known defect are listed in `src/test/resources/matrix-known-defects.txt`.

## The matrix of pairs of edits (`TestMiniPairMatrix`, P2PP-F-3)

An editor often changes a list twice before the next pretty-print (an import of a resource and of its element, a removal and an
addition). `EditGenerator.generatePairs` combines two edits of the same list applied in one update, on every list of every source:
a first edit among adding at the first, middle and last position, removing the first, middle and last item, moving the first to the end,
the last to the front and a middle one to the front; then a second edit of the same kinds on the list as the first one left it. The
cases are checked against the same invariants (no inverse), grouped by list and pair (`pair-param/remove-first+add-first`); the groups
that show a known defect are listed in `src/test/resources/pair-matrix-known-defects.txt`.

`TestMiniMatrixMeasure` never fails: it checks every case of both matrices and writes in `build/matrix-measure.txt` how many fail, by
list, by invariant and by group, with an example of each failing group and the list of the failing cases.

## Overlapping modifications

The derived text is the source with modifications (insertions, removals, replacements) at positions of the source. Two modifications
that overlap (one starting strictly before the end of the previous one, an insertion at the start or the end of a removal being fine)
give a wrong text: deleted text comes back, or a text is written twice. `DerivedRawSource` detects them: in the tests (the system
property `p2pp.strict`, set by the test task of this module) it throws; in the applications it writes a warning naming the modifications.

## Known defects in the results

A test that shows a known defect of p2pp-core (`../KNOWN_DEFECTS.md`) FAILS, like any other: the goal is to fix the defects.
The `known-defect` marks of scenarios and corpus files only say which defect a test is about.

To get a green build while the defects are open, tolerate them:

```bash
./gradlew :p2pp-test:test -Dp2pp.tolerateKnownDefects=true
```

Those tests then wait for the fix: they are skipped, or, for a marked scenario or corpus file, they expect the failure (and fail when it
is gone, asking to remove the mark). Each of them is recorded, and the end of the `test` task prints which defects the run waits for:

```
Known p2pp defects waited for by this run (KNOWN_DEFECTS.md): 10 defects, 31 defect/test pairs
  P2PP-D-6   1 test(s)
  ...
```

A test that cannot run at all until a fix (it would crash, or has no sensible result to expect) starts with
`KnownDefects.skipIfTolerated("P2PP-D-n")`. The details are in `KnownDefects` (test sources) and the `test` configuration of `build.gradle`.

## Running the harness on another language (B, FML...)

What a language has to provide, and what the harness gives back:

| The language provides | The harness runs |
|---|---|
| a `PrettyPrintTarget`: `parse(source)` giving a `Document` (`dump()` of the model, `derived()`, `normalized()`, `apply(command)`); optionally `comments(text)` and `layoutViolation(text)` | the invariants (parse-back, stable, comments, layout, undo) |
| a language of edit commands (`apply`), the same in scenarios and in the matrix | the scenarios (`ScenarioFile`, `ScenarioRunner`) |
| an `EditGenerator`: the `EditCase`s (edit, inverse, kind, position) of each source of its corpus | the matrix (`EditMatrix.group`, `EditMatrix.run`) |
| sources (a corpus) and scenarios as resource files; the list of its known defects | the known-defect handling (`KnownDefects`, the tolerant run, the summary) |

`TestMiniScenarios` and `TestMiniEditMatrix` are the model of the two test classes a language writes. A language that has no edit language
yet can start with the first row only: the invariants on the untouched sources (`derived()` is the source, `normalized()` is stable).

To have the summary of the known defects and the `-Dp2pp.tolerateKnownDefects=true` switch in the Gradle test task of the language, copy the
`tasks.withType(Test)` block of `p2pp-test/build.gradle` (to be moved into the build plugin if several languages use it).

Not done yet, to consume this module from another repository: a helper `p2ppTest()` in `OpenFlexoConvention` of `openflexo-buildplugin`
(a change of the plugin, to publish before the repositories that use it are built), then the dependency in the test module of the language.

## B, the second language

`formod/b-ta-test` runs the harness on B (the test classes `TestBPrettyPrintInvariants` and `TestBEditMatrix`, the target `BTarget`, the edit
language `BEdits` and its generator `BEditGenerator`). Its known-defect table is `b-matrix-known-defects.txt`. It found no defect of its
own so far: the groups that fail are the ones P2PP-D-8 and D-10 already explain, here with the visible separators of B (`;` and `,`).
