package examples.mapExamples.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.Valid
import kotlin.Any
import kotlin.String
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class MapHolder(
  @param:JsonProperty("wild_card")
  @get:JsonProperty("wild_card")
  public val wildCard: Map<String, Any?>? = null,
  @param:JsonProperty("string_map")
  @get:JsonProperty("string_map")
  public val stringMap: Map<String, String?>? = null,
  @param:JsonProperty("typed_object_map")
  @get:JsonProperty("typed_object_map")
  public val typedObjectMap: Map<String, @Valid TypedObjectMapValue?>? = null,
  @param:JsonProperty("typed_object_map_with_enum_value")
  @get:JsonProperty("typed_object_map_with_enum_value")
  public val typedObjectMapWithEnumValue:
      Map<String, @Valid TypedObjectMapWithEnumValueValue?>? = null,
  @param:JsonProperty("object_map")
  @get:JsonProperty("object_map")
  public val objectMap: Map<String, Map<String, Any?>?>? = null,
  @param:JsonProperty("inlined_string_map")
  @get:JsonProperty("inlined_string_map")
  public val inlinedStringMap: Map<String, String?>? = null,
  @param:JsonProperty("inlined_object_map")
  @get:JsonProperty("inlined_object_map")
  public val inlinedObjectMap: Map<String, Map<String, Any?>?>? = null,
  @param:JsonProperty("inlined_unknown_map")
  @get:JsonProperty("inlined_unknown_map")
  public val inlinedUnknownMap: Map<String, Any?>? = null,
  @param:JsonProperty("inlined_typed_object_map")
  @get:JsonProperty("inlined_typed_object_map")
  public val inlinedTypedObjectMap: Map<String, @Valid InlinedTypedObjectMapValue?>? = null,
  @param:JsonProperty("complex_object_with_untyped_map")
  @get:JsonProperty("complex_object_with_untyped_map")
  @get:Valid
  public val complexObjectWithUntypedMap: ComplexObjectWithUntypedMap? = null,
  @param:JsonProperty("complex_object_with_typed_map")
  @get:JsonProperty("complex_object_with_typed_map")
  @get:Valid
  public val complexObjectWithTypedMap: ComplexObjectWithTypedMap? = null,
  @param:JsonProperty("inlined_complex_object_with_untyped_map")
  @get:JsonProperty("inlined_complex_object_with_untyped_map")
  @get:Valid
  public val inlinedComplexObjectWithUntypedMap:
      MapHolderInlinedComplexObjectWithUntypedMap? = null,
  @param:JsonProperty("inlined_complex_object_with_typed_map")
  @get:JsonProperty("inlined_complex_object_with_typed_map")
  @get:Valid
  public val inlinedComplexObjectWithTypedMap: MapHolderInlinedComplexObjectWithTypedMap? = null,
  @param:JsonProperty("contains_polymorphic_map_reference")
  @get:JsonProperty("contains_polymorphic_map_reference")
  @get:Valid
  public val containsPolymorphicMapReference: ContainsReferenceToPolymorphicMap? = null,
  public val properties: MutableMap<String, Map<String, ExternalObjectFour?>?> = mutableMapOf(),
) {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(
    @JsonProperty("wild_card") wildCard: Map<String, Any?>? = null,
    @JsonProperty("string_map") stringMap: Map<String, String?>? = null,
    @JsonProperty("typed_object_map") typedObjectMap: Map<String, @Valid TypedObjectMapValue?>? = null,
    @JsonProperty("typed_object_map_with_enum_value") typedObjectMapWithEnumValue: Map<String, @Valid TypedObjectMapWithEnumValueValue?>? = null,
    @JsonProperty("object_map") objectMap: Map<String, Map<String, Any?>?>? = null,
    @JsonProperty("inlined_string_map") inlinedStringMap: Map<String, String?>? = null,
    @JsonProperty("inlined_object_map") inlinedObjectMap: Map<String, Map<String, Any?>?>? = null,
    @JsonProperty("inlined_unknown_map") inlinedUnknownMap: Map<String, Any?>? = null,
    @JsonProperty("inlined_typed_object_map") inlinedTypedObjectMap: Map<String, @Valid InlinedTypedObjectMapValue?>? = null,
    @JsonProperty("complex_object_with_untyped_map") complexObjectWithUntypedMap: ComplexObjectWithUntypedMap? = null,
    @JsonProperty("complex_object_with_typed_map") complexObjectWithTypedMap: ComplexObjectWithTypedMap? = null,
    @JsonProperty("inlined_complex_object_with_untyped_map") inlinedComplexObjectWithUntypedMap: MapHolderInlinedComplexObjectWithUntypedMap? = null,
    @JsonProperty("inlined_complex_object_with_typed_map") inlinedComplexObjectWithTypedMap: MapHolderInlinedComplexObjectWithTypedMap? = null,
    @JsonProperty("contains_polymorphic_map_reference") containsPolymorphicMapReference: ContainsReferenceToPolymorphicMap? = null,
  ) : this(wildCard, stringMap, typedObjectMap, typedObjectMapWithEnumValue, objectMap, inlinedStringMap, inlinedObjectMap, inlinedUnknownMap, inlinedTypedObjectMap, complexObjectWithUntypedMap, complexObjectWithTypedMap, inlinedComplexObjectWithUntypedMap, inlinedComplexObjectWithTypedMap, containsPolymorphicMapReference, mutableMapOf())

  @JsonAnyGetter
  public fun `get`(): Map<String, Map<String, ExternalObjectFour?>?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: Map<String, ExternalObjectFour?>?) {
    properties[name] = value
  }
}
