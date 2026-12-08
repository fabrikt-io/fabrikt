# Polymorphism, Composition, and Model Features

## Polymorphism and Discriminators

Discriminated `oneOf` is the recommended way to model polymorphism in OpenAPI 3. Fabrikt generates a Kotlin `sealed interface` for any `oneOf` that declares a discriminator property, mapping each subtype to an implementing class without requiring extra CLI options. See [`discriminatedOneOf`](../../src/test/resources/examples/discriminatedOneOf/) for the canonical pattern and [`polymorphicModels`](../../src/test/resources/examples/polymorphicModels/) for legacy `allOf` discriminator hierarchies.

A `oneOf` without its own discriminator that references a single named member of an existing discriminated hierarchy uses that member's type when it is a concrete leaf or the generated parent of its descendants. Other unions sharing a discriminated `allOf` ancestor retain that ancestor type. A singleton referencing an intermediate schema or a strict subset can therefore accept registered sibling types outside the declared alternatives; the generated Kotlin type does not enforce that narrower boundary. A `oneOf` with its own discriminator retains its precise generated interface.

For Jackson 2 and 3, a direct reference in a model property, request body, response body, or parameter to an intermediate `allOf` schema without its own discriminator uses a sealed `<Name>Contract` interface when that schema has descendants. The interface represents the intermediate and its compatible descendants, including in collection values. A named intermediate with its own `additionalProperties: false` keeps its concrete type; flags on flattened inline `allOf` fragments do not change this rule. The contract is emitted only when referenced and is independent of the unannotated `<Name>Composite` interface from `SHARED_COMPOSITION_CONTRACTS`. Adding a descendant can therefore change an existing property or operation signature from the concrete class to its contract. A `oneOf: [Intermediate]` keeps the ancestor representation; kotlinx.serialization keeps its existing concrete types. See [`singletonHierarchyUnion`](../../src/test/resources/examples/singletonHierarchyUnion/models/) for the generated `<Name>Contract` pattern.

In legacy `allOf` hierarchies, a parent schema defines the discriminator property and mappings, child schemas inherit that discriminator by merging the parent with custom properties via `allOf`, and union schemas reference the child schemas via `oneOf`. Fabrikt detects this hierarchy and generates a parent class (sealed, or `open` when the parent is itself a registered discriminator subtype) with subclass implementations inheriting the discriminator. See [`polymorphicModels`](../../src/test/resources/examples/polymorphicModels/models/) for complete generated code.

A discriminated parent whose `oneOf` lists schemas that extend it through `allOf` generates as that parent class, so, like any `allOf` hierarchy, it also accepts descendants that the `oneOf` omits. When the variants cannot form one hierarchy, Fabrikt generates the parent without polymorphism and logs a warning.

## Undeclared Object Properties (Additional Properties)

`--additional-properties UNLESS_EXPLICITLY_DISABLED` applies the OpenAPI and JSON Schema default for absent `additionalProperties` to every serialization library. Explicit typed declarations and `false` retain their behavior. The default, `ONLY_WHEN_REQUESTED`, preserves existing generated output. See living fixtures in [`additionalProperties`](../../src/test/resources/examples/additionalProperties/).

Jackson 2 and 3 capture undeclared properties in a `MutableMap<String, Any?>` through `@JsonAnyGetter` and `@JsonAnySetter`. kotlinx.serialization captures them in a `@Transient MutableMap<String, JsonElement>` through a generated `AdditionalPropertiesSerializer` in the `models.utils` package, supporting JSON only.

### Additional Properties Maps in `allOf` Hierarchies

Below a parent with a discriminator, children share the parent's additional properties map. Fabrikt follows the author's intent rather than strict `allOf` semantics from JSON Schema.

| Shape | Parent declares | Child declares | Jackson | kotlinx.serialization | Strict JSON Schema |
|---|---|---|---|---|---|
| Plain `allOf` | any | any | Unchanged | Unchanged | Same |
| Discriminated parent | `true` | nothing or `true` | Child shares parent's map (`copy()` keeps extras) | Child overrides abstract parent map with generated `Serializer` | Same |
| Discriminated parent | `true` | `false` | Inherited any-setter disabled (`@JsonAnySetter(enabled = false)`) | Plain serializer without helper; unknown keys fail | Also rejects the parent's keys: `additionalProperties` ignores other `allOf` members |
| Discriminated parent | `true` | `{type: string}` | Child shares parent's `Any?` map | Child shares parent's `JsonElement` map | Extras must be strings |
| Discriminated parent | `{type: string}` | `{type: integer}` or `true`, on any descendant | Map widens to `Any?` for the whole hierarchy | Map widens to `JsonElement` for the whole hierarchy | Both rules apply |
| Discriminated parent | `{type: string}` | nothing | Child shares the typed map | Child shares the `JsonElement` map | Same |
| `allOf` intermediate without a discriminator | any | any | Intermediate and leaf share root map | Intermediate and leaf share root map | Same |
| Discriminated parent | nothing, `ONLY_WHEN_REQUESTED` | `true` | Child owns its map | Child owns its map | Same |
| Discriminated parent | nothing, `UNLESS_EXPLICITLY_DISABLED` | nothing or `true` | Parent owns map, child shares it | Parent owns abstract map, child shares it | Same |

To override additional-properties handling globally across all generated models, register an `AdditionalPropertiesSerializer.Strategy` in your `SerializersModule` via `AdditionalPropertiesSerializer.module(customStrategy)`. Non-JSON formats fall back directly to declared property serialization without capturing extra keys.

## Shared Composition Contracts

Enable `--http-model-opts SHARED_COMPOSITION_CONTRACTS` to generate shared Kotlin interfaces for compatible models that explicitly include a named object through `allOf`. This exposes common fields without forcing deep inheritance hierarchies. See [`sharedCompositionContracts`](../../src/test/resources/examples/sharedCompositionContracts/models/) and [`sharedCompositionUnions`](../../src/test/resources/examples/sharedCompositionUnions/models/) for living examples.

## Request and Response Directional Models

By default, Fabrikt generates one model set and treats `readOnly` and `writeOnly` properties as optional. Directional model generation is opt-in:

* `--http-model-opts EXCLUDE_READ_ONLY` excludes `readOnly` properties for a request-model generation pass.
* `--http-model-opts EXCLUDE_WRITE_ONLY` excludes `writeOnly` properties for a response-model generation pass.
* `--http-model-opts REQUEST_RESPONSE_MODELS` generates both model sets in one invocation, appending `Request` and `Response` to model names. See [`directionalModels`](../../src/test/resources/examples/directionalModels/).

In each directional model set, retained properties follow their declared requiredness and nullability. Filtering applies to properties of every type, including nested models and compositions. Selecting both exclusion options excludes both categories; explicit exclusion options also apply to both sets when combined with `REQUEST_RESPONSE_MODELS`.

For separate generation passes, use `--http-model-suffix Request` and `--http-model-suffix Response` to distinguish the model sets. With `REQUEST_RESPONSE_MODELS`, a custom suffix precedes the direction suffix, for example `PetDtoRequest` and `PetDtoResponse`. Both sets include enums and models without directional properties, keeping all generated references within their respective set. A model whose properties are all excluded becomes an empty Kotlin object.

When `REQUEST_RESPONSE_MODELS` is enabled, all supported clients and controllers use request models for incoming parameters and request bodies, and response models for returned bodies. Array and map element types follow the same direction. For targets that support multipart, requests omit excluded properties and use request models for structured parts. Existing multipart limitations remain unchanged: Micronaut controllers reject multipart parameters, while Ktor clients and controllers do not generate multipart part parameters. A type referenced by a parameter remains available even if its declaring property is excluded from a model. This option works with `HTTP_MODELS`, `CLIENT`, and `CONTROLLERS`; generating clients or controllers also generates both model sets.

## Bean Validation

When a validated library is selected, `@Valid` is placed on the container's type argument for collection properties and controller parameters, e.g. `List<@Valid ChildDefinition>` and `Map<String, @Valid ChildDefinition?>`, rather than on the container itself (`List<ChildDefinition>`). Hibernate Validator 9.1 deprecates legacy container-level placement. See [`validationAnnotations`](../../src/test/resources/examples/validationAnnotations/).

Nested containers keep `@Valid` on the innermost element only (e.g. `List<List<@Valid ChildDefinition>>`), and containers with a non-cascadable element such as `List<String>` carry no `@Valid`.

Kotlin only writes type-argument annotations into bytecode when compiled with `-Xemit-jvm-type-annotations`. Enable that compiler flag in consumer projects so Hibernate Validator can detect cascading `@Valid` annotations at runtime.

String array elements also receive `@Pattern` and `@Size` for their `pattern`, `minLength`, and `maxLength` constraints, including in sets and nested lists. A `propertyNames` schema adds the same annotations to the map key type, e.g. `Map<@Pattern(...) String, String?>`. These annotations require the same compiler flag. Collection `minItems` and `maxItems` remain constraints on the collection itself.

## Schema Modeling Best Practices

### Components vs. Inline Schemas

Fabrikt generates models for inline objects in operation parameters, non-multipart request bodies, and responses, including supported `allOf` object shapes. Other inline schema shapes fall back to generic types. Define complex reusable schemas under `components/schemas` in the OpenAPI specification. See [`inLinedObject`](../../src/test/resources/examples/inLinedObject/), [`inlineResponseObject`](../../src/test/resources/examples/inlineResponseObject/), and [`unsupportedInlinedDefinitions`](../../src/test/resources/examples/unsupportedInlinedDefinitions/).

### OpenAPI 3.0 Reference Metadata

OpenAPI 3.0 ignores sibling fields beside a direct `$ref`. Wrap a referenced enum in a single-element `allOf` to assign a property-specific `default` or `description`. Fabrikt retains the referenced enum type and generates an enum constant initializer for matching default values. See [`aggregatedEnum`](../../src/test/resources/examples/aggregatedEnum/) for wrapped enum defaults, and [`singleAllOf`](../../src/test/resources/examples/singleAllOf/) for single-element `allOf` object wrapping.

### OpenAPI 3.1 Type Arrays

A required property with `type: [string, 'null']` generates a nullable `String?` property. When a schema declares multiple non-null types, Fabrikt logs a warning and generates `Any` with Jackson or `JsonElement` with kotlinx.serialization rather than a union model. Use a supported `oneOf` schema when concrete polymorphic Kotlin models are required. See [`openapi310`](../../src/test/resources/examples/openapi310/) and [`mixedTypeUnion`](../../src/test/resources/examples/mixedTypeUnion/).

## See Also

* [Client Authentication](client-authentication.md)
* [Multipart Clients](multipart-clients.md)
* [Controller Features](controllers.md)
* [Living Examples Index](../examples.md)
* [Main README](../../README.md)
