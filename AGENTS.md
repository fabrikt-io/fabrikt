# Fabrikt — Agent Instructions

Fabrikt fabricates Kotlin code from OpenAPI 3 specifications. Kotlin, JVM 17, Gradle wrapper.
## Documentation policy

- Default: write no prose documentation for a feature. Generated code, golden files and the CLI option description document it. A new option, a bug fix or a small improvement needs no new page, no README paragraph and no `docs/` entry.
- Add prose only for what generated code cannot show: runtime wiring the user must write, a conflict between options, version caveats, or known limitations (link the regression fixture). A new option never justifies a new guide or README prose. Explain in "Solution" why the generated code is not enough.
- `README.md`: High-level overview, coordinates, quick start, CLI options table, and navigation links. Never add feature deep-dives or option explanations. Write the explanation in the option's enum or `@Parameter` description, then regenerate the table (see Commands). The README diff must contain only the intended change.
- `docs/features/`: Deep-dive guides for complex runtime capabilities (authentication, multipart, composition & polymorphism, controllers). Extend an existing guide before you create one, and add a README row only for a new guide. Keep option syntax concise; do not duplicate CLI option descriptions.
- `docs/examples.md`: Categorized index of living golden examples in `src/test/resources/examples/`. Whenever adding, renaming, or removing an example directory, you must update `docs/examples.md`.
- Golden files (`src/test/resources/examples/`): The authoritative source of truth for generated code output.

## First-time setup

- The full build needs a JDK 17 installation. The root project targets Java 17 via `sourceCompatibility`/`targetCompatibility`, and the `playground` subproject declares `kotlin { jvmToolchain(17) }`; without JDK 17 Gradle fails with `Cannot find a Java installation ... matching: {languageVersion=17}`. Install JDK 17 and make it discoverable (e.g. `sdk install java 17.0.20-tem`).
- `CLAUDE.md` is a small pointer file; `AGENTS.md` is the single source of truth. On Windows, if symlinks are checked out as plain text, read `AGENTS.md` directly and treat `.claude/skills` as equivalent to `.agents/skills`.

## Commands

- Build: `./gradlew clean build`
- Test: `./gradlew test`
- Single test class: `./gradlew :test --tests "com.cjbooms.fabrikt.generators.ModelGeneratorTest"`
- Regenerate README CLI usage: `./gradlew printCodeGenUsage`
- After changing any `@Parameter` description in `CodeGenArgs.kt`, run `printCodeGenUsage` and replace the entire README CLI usage section with its fresh output. Never hand-edit individual table rows. Verify the diff contains only the intended change.
- Every CLI option that affects generated code must also be reachable from the playground. When adding or renaming a `@Parameter` in `CodeGenArgs.kt`, add it to `GenerationSettings.kt` (field, request parsing, query-param output), pass it through in `GenerateCodeSynchronized.kt`, and add a control in `SpecForm.kt`. `CliArgsReachableFromPlaygroundTest` in `playground/` enforces this and fails on any gap. Options that only make sense for a local CLI run (file paths, remote fetching) are listed there with a reason. Run `./gradlew :playground:test` after the change.

## Layout

- `src/main/kotlin/com/cjbooms/fabrikt/cli` — entry point and CLI args
- `.../generators` — model/controller/client generators, `PropertyUtils.kt`
- `.../model` — `KotlinTypeInfo.kt`, `PropertyInfo.kt`, annotation metadata
- `.../util` — `KaizenParserExtensions.kt`, `ModelNameRegistry.kt`
- `src/test/resources/examples/` — golden files, one directory per scenario
- `end2end-tests/` — sample projects whose generated code the build compiles and tests at runtime. See "Where a test goes".

## Generated output stability (the #1 rule)

Generated code is consumed directly by a large Kotlin community; changing what existing specs generate breaks downstream builds. Output stability > internal elegance:
- Default to NOT changing generated output. Prefer fixes that leave existing examples byte-identical.
- Justify any example diff in the PR: why the new output is more correct and worth the downstream impact.
- Never let a change alter output for unrelated specs — review the full example diff, not just your target case.

**Generated type changes:** When changing a generated Kotlin type or its resolution, check the downstream effects on validation annotations, serialization/deserialization, defaults, nullability and collection elements. Check compatibility against the generated Kotlin type, not just the OpenAPI primitive type. Add targeted regression cases combining the changed behavior with relevant constraints or metadata. Add an `end2end-tests/` test only when the golden file cannot show the runtime behaviour. See "Where a test goes".

## Golden-file tests

Tests compare generated code against `src/test/resources/examples/`; never edit those files by hand. When an output change is justified (or for mass changes like a ktlint upgrade):
1. Set `SHOULD_OVERWRITE_EXAMPLES = true` in `GeneratedCodeAsserter.kt`
2. Run tests — they rewrite the example files
3. Review the diff; it must contain ONLY the intended change
4. Set the flag back to `false` and re-run to confirm green
5. Commit the updated examples with your change

`OverWriteProtectionTest` fails the build if the flag is left `true`. The flag is a deliberate-regeneration tool, not a way to silence unexpected failures — investigate unexpected diffs before regenerating.

## Best-effort generation

The goal is always generating code that compiles, not rejecting imperfect input. When input — a schema, a spec, or a preprocessing step applied to either — is malformed, contradictory, incomplete, or unparseable, degrade safely and log a warning; never fail generation for that alone. Reserve throwing (`ParameterException`) for genuine same-invocation conflicts with no safe resolution — e.g. two schemas that would collide on the same generated name — not for "the input didn't give me enough information."

A warning reports a guess Fabrikt made about the input. It must say what was assumed and how to override it. A valid, unambiguous spec whose Kotlin representation is broader than declared is not a guess: document that limitation in the relevant `docs/features/` guide and release notes, linking to the regression test fixture, rather than appending paragraphs to `README.md`. Derive every warning where the decision is made; a diagnostic that needs a document-wide pre-pass or a second copy of a resolution rule belongs in documentation.

## Working in the codegen pipeline

Read ARCHITECTURE.md first — it maps symptoms (wrong type, missing model, missing annotations, wrong sealed interface) to the owning file. Key rules:
- Type resolution happens BEFORE generation: fix "wrong type" in `KotlinTypeInfo.from()` or `KaizenParserExtensions.safeName()`/`safeType()`; fix "missing model" in `ModelGenerator`.
- Reuse the existing `is*()` predicates in `KaizenParserExtensions.kt` (e.g. `isOneOfSuperInterface*()`) — never duplicate detection logic.
- Inline oneOf schemas get their names from `ModelNameRegistry.preRegisterInlineSchema()` / `getBySchema()`.

## Parser/generator boundary

**Purpose:** insulate code generation from the OpenAPI parser implementation, so the parser can be migrated or swapped without generation code changing. Everything below exists to serve that one goal.

**The rule:** a parser-representation type (`com.cjbooms.fabrikt.parser.*` schema/document types — today `GeneratorSchemaDocument`, `GeneratorSchema`, `GeneratorObjectSchema`, `GeneratorBooleanSchema`, `SourceSchema`, `GeneratorSchemaTypeClassifier`, `GeneratorSchemaTypeClassification`; illustrative, not exhaustive) may exist in exactly one place: as a private/internal, never-exposed backing field on a facade class. Today that's `OpenApiModel.kt` (`OpenApiSchema`, `OpenApi3Document`, `OpenApiOperation`, etc.) — if the facade is ever renamed or split across files, this section describes the facade layer, not that literal file; update the name, not the principle. Every other file in `model/`, `generators/`, and `util/` depends only on the facade's public members and MUST NEVER accept, hold, return, or pattern-match a parser-representation type itself, even where it's `internal` (a one-way visibility violation, not just a layering one). Calling a parser entry point (`OpenApiDocumentParser.parse()`) outside the facade is fine only when the caller either chains straight into `.asOpenApi3Document()` (every production construction of a document does this — `SourceApi.kt`, `RelativeSchemaHandler.kt`, `ModelGenerator.generate()`) or is test code exercising lower-level parsing/classification logic directly and deliberately bypassing the facade (`YamlUtils.parseOpenApi`'s only callers are tests; production code has none). Constructing a facade with the default callback while a real one was available and dropped is the exact bug fixed here: `RelativeSchemaHandler` and `ModelGenerator.generate()` both used to do this, silently disabling uninhabitable-schema classification for externally-referenced documents. `OpenApiInputCleaner.cleanEmptyTypes()` is a `JsonNode` transform, not a schema-representation type, and may be called anywhere.

**Precedent, not new:** every facade class already holds a Kaizen type this way (`internal val kaizen: Schema`) — `.kaizen` is read only inside the facade's own `equals()`/`hashCode()` overrides, never from `generators/` despite `internal` visibility technically allowing it. A future step backing the facade with a native parser type (e.g. `GeneratorSchema`) the same way is the intended migration path, not a violation.

**Ask, don't inspect:** when a generation decision needs information only a newer/native parser can supply (e.g. classifying an OpenAPI 3.1 boolean `false` schema as uninhabitable), expose that decision as a query or property on the facade class itself (`OpenApiSchema.isUninhabitable`, backed by the callback described above). Generation code asks the facade a question and gets back a plain value; it never inspects parser internals itself to answer the question. A parser-side refactor that preserves this is welcome; one that requires generation code to import a parser-internal type to answer its own question is the regression.

**Before merging** any PR touching schema classification or property discovery, run: `grep -rn "^import com\.cjbooms\.fabrikt\.parser\." src/main/kotlin/com/cjbooms/fabrikt/{model,generators,util}/ | grep -v OpenApiModel.kt` — every hit MUST resolve to a production call chained into `.asOpenApi3Document()`, to `OpenApiInputCleaner`, or to `YamlUtils.parseOpenApi` (whose only callers are tests bypassing the facade on purpose — check `grep -rln "YamlUtils\.parseOpenApi\b" src/main/kotlin` stays empty). Anything else is the regression this section exists to prevent, the same class of mistake as adding a second parallel generator (#678's seam, reopened). For `OpenApiModel.kt` itself, a parser-representation-type import is fine only if it backs a private/internal constructor property that never surfaces on a public member — grep can't verify that distinction, so read the declaration.

## Markdown style

README.md and other Markdown docs predate a line-wrapping convention and are mostly hard-wrapped mid-sentence. Soft-wrap prose: never break a line mid-sentence; a sentence (or several) stays on one line until it ends. Do not rewrap existing paragraphs as a side effect of other edits — rewrapping is a dedicated chore. Same rule for PR descriptions, commit messages, GitHub issue bodies, and GitHub comments.

## Writing style

Keep PR descriptions, comments, and issue updates brief and easily digestible by human reviewers. Write in ASD-STE100 Issue 9 Simplified Technical English. Apply these rules:

- Use the active voice. Write "The generator emits X", not "X is emitted".
- Write one instruction per sentence. Keep procedural sentences to 20 words or fewer and descriptive sentences to 25 words or fewer.
- Write one topic per paragraph, with the topic sentence first and 6 sentences or fewer.
- Use one word for one meaning. Use option, class and schema names exactly as they appear in code.
- Use short, plain words: "use", not "utilize".
- Cut every sentence that restates the one before it.

When answering a reviewer, put the answer in the first sentence. Never claim a review comment is resolved until you verify the diff.

## Test style

JUnit 5 + AssertJ. Generator tests parameterize over example directory names (`Stream<String>` in `ModelGeneratorTest.kt`) and assert with `assertThatGenerated(...).isEqualTo(...)` / `areContainedInGenerated(...)`.

### Where a test goes

Decide by what the test proves, before you write it:

| The test proves | Put it in | How |
|---|---|---|
| The shape of generated source | Root `src/test` with a golden file under `src/test/resources/examples/` | `assertThatGenerated(...)` |
| An isolated edge case where a golden file adds no value | Root `src/test`, as a string assertion | `contains(...)` on generated code |
| A new CLI option changes output | A variant folder in the nearest fixture (convention 4 below) | `assertThatGenerated(...)` |
| Library behaviour the golden file cannot show (for example a Jackson or kotlinx round-trip, or the HTTP wire format) | An existing `end2end-tests/` module that generates the same target | Call the generated client or models directly |

Root generator tests never compile code in memory (`K2JVMCompiler`), load classes (`URLClassLoader`, `loadClass`), use reflection (`getMethod`, `invoke`) or start servers (`HttpServer`). Older tests such as `CodeGenTest` and `ExternalPolymorphicModelsTest` pre-date this rule. Do not copy them or extend them. For generated source, one golden variant replaces a string assertion.

An end2end test is the exception, not the default. A new option or a new annotation does not need one when the golden file shows the output. A bug fix needs one when the golden file looks right but the runtime result is wrong. Never add one only to show the output compiles. Test each target and serialization library where the behaviour differs, and reuse an existing test that already covers it. In one sentence of "Solution", say what the golden file could not show.

Do not add an `end2end-tests/` module. Each module costs a Gradle project, a build step and CI time. Extend the nearest module that generates the same target and serialization library. Reuse a `generate...` task that already produces the output. Otherwise add one that writes to its own output directory and package, and register that directory in `srcDirs`. `end2end-tests/okhttp` and `end2end-tests/okhttp-jackson3` show the pattern. Add a module only when no module covers the target, serialization library or runtime dependency set. Then ask first and explain why in "Solution".

An end2end task reads an existing golden `api.yaml` from `src/test/resources/examples/`. Never copy a golden spec or its schemas into a module-local `openapi/` file. If the fixture lacks the shape you need, extend the fixture (convention 1). Some existing modules keep module-local specs that pre-date this rule. Do not copy them or extend them. Use a new module-local spec only for a scenario that no fixture can hold, and state why in "Solution".

### Follow convention: reuse existing fixtures

Fabrikt tests follow a golden-file convention: generator tests compare output against committed example models under `src/test/resources/examples/`. These examples serve as living documentation. Follow conventions, and where possible reuse or extend existing fixtures rather than creating new example directories. The latter may be warranted if contributing a new OpenApi pattern, that does not easily fit with an existing fixture.

**Search before writing a spec:** Search YAML specs in `src/test/resources/examples/` for relevant keywords (schema keywords like `discriminator`, option names, or schema definitions). Identify the nearest existing fixtures before adding new schemas.

Follow these conventions when adding or updating tests:

1. **Adjust or extend the nearest existing fixture.** Add only the schemas that differ, or update existing schemas to exercise the behavior. Reference existing schemas with `$ref` instead of redefining them. Existing golden files must stay byte-identical unless changing them is the intended bug fix.
2. **String-assertion tests.** Use only for isolated generator logic or edge cases where golden files provide no value (for example, uninhabitable schemas). See "Where a test goes" for what root tests must not do.
3. **New parameterized example directory.** Use only for a new OpenAPI pattern that does not fit an existing fixture, or a new generator. A new CLI option never justifies a new directory: use a variant folder (convention 4). Never copy an existing `api.yaml` or duplicate shapes that existing fixtures already cover. Put all permutations of one scenario in one `api.yaml`.
4. **Variant-specific output goes in a sub-folder named after the lowercase option constant.** Model-only variants use `models/<variant>/` (e.g. `models/kotlinx/`, `models/micronaut_serdeable/`). Variants that also cover clients or controllers use `<variant>/` at the fixture root with the same top-level folders as the default layout (`models/`, `client/`, `controllers/`). Inside `client/` and `controllers/`, name each target folder after its lowercase `ClientCodeGenTargetType` or `ControllerCodeGenTargetType` constant (e.g. `fileComment/add_generated_annotation/client/ok_http/`). Every variant folder holds the full set of expected files for that variant. Older folders such as `models/instant/` pre-date this rule; name new variants as described here.

When adding a new example directory, add at most one, explain why in the "Solution" section, and ask first.

Keep fixture specs minimal. Declare only the schemas the behavior needs, and never copy unrelated properties from a reporter's spec. Client and controller tests also assert the models in their own example directories, so check which tests read a directory before you edit it.

## GitHub hygiene

- Creating issues: use the templates in `.github/ISSUE_TEMPLATE/`; bug reports require a minimal spec fragment and fabrikt version.
- Reproduce generation bugs with the smallest spec fragment, added to or adjusted in the nearest existing fixture (see Follow convention: reuse existing fixtures).
- PRs: `./gradlew build` must pass; commit updated golden files alongside code changes.
- PR descriptions: use the headings of `.github/PULL_REQUEST_TEMPLATE.md` (`## Problem`, `## Solution`) and add no others. Keep prose under 150 words total and follow Writing style. State what behaviour changes, any non-obvious constraint or trade-off, and why any new golden files were necessary. Do not list changed files, added tests, test counts, CI results or commit structure, and do not narrate the session or a roadmap. One sentence of failing-before, passing-after evidence is enough.

## Boundaries

- Always: run `./gradlew build` before declaring done; review the full golden-file diff before committing regenerated examples; verify internal markdown links when documentation is modified.
- Comments: prefer a readable function/variable name over a comment; write one only when no name can carry the intent (e.g. a non-obvious external contract, a constraint that would otherwise silently regress). When a comment is necessary, keep it terse and describe current functionality — never narrate history, prior attempts, or why an old approach was rejected. This applies to KDoc, inline comments, and test comments alike.
- Ask first: changes that alter output for existing specs, add a new example directory, add an `end2end-tests/` module, add dependencies, change `.github/workflows/`, or touch `playground/` build config. Permitted without asking: an end2end test and its `generate...` task in an existing `end2end-tests/` module, when the end2end exception above applies. In a headless session, take the leaner option and say so in "Solution". That never waives a runtime test the exception requires.
- Never: commit with `SHOULD_OVERWRITE_EXAMPLES = true`; hand-edit files under `src/test/resources/examples/`; flip the overwrite flag to silence an unexpected failure; commit secrets or signing keys.
