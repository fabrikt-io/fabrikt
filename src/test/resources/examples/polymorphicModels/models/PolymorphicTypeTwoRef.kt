package examples.polymorphicModels.models

import com.fasterxml.jackson.`annotation`.JsonAnyGetter
import com.fasterxml.jackson.`annotation`.JsonAnySetter
import com.fasterxml.jackson.`annotation`.JsonAutoDetect
import com.fasterxml.jackson.`annotation`.JsonCreator
import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.Int
import kotlin.String
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableMap

@JsonAutoDetect(
  getterVisibility = JsonAutoDetect.Visibility.NONE,
  fieldVisibility = JsonAutoDetect.Visibility.NONE,
)
public data class PolymorphicTypeTwoRef(
  @param:JsonProperty("first_name")
  @get:JsonProperty("first_name")
  @get:NotNull
  override val firstName: String,
  @param:JsonProperty("last_name")
  @get:JsonProperty("last_name")
  @get:NotNull
  override val lastName: String,
  @param:JsonProperty("pets")
  @get:JsonProperty("pets")
  @get:NotNull
  override val pets: List<Pet>,
  @param:JsonProperty("some_integer_propery")
  @get:JsonProperty("some_integer_propery")
  public val someIntegerPropery: Int? = null,
  @param:JsonProperty("child_two_age")
  @get:JsonProperty("child_two_age")
  public val childTwoAge: Int? = null,
  @get:JsonProperty("generation")
  @get:NotNull
  @param:JsonProperty("generation")
  override val generation: String = "polymorphic_type_two",
  public val properties: MutableMap<String, String?> = mutableMapOf(),
) : PolymorphicSuperType(generation = generation, firstName = firstName, lastName = lastName, pets = pets),
    PolymorphicType {
  @JsonCreator(mode = JsonCreator.Mode.PROPERTIES)
  private constructor(
    @JsonProperty("first_name") firstName: String,
    @JsonProperty("last_name") lastName: String,
    @JsonProperty("pets") pets: List<Pet>,
    @JsonProperty("some_integer_propery") someIntegerPropery: Int? = null,
    @JsonProperty("child_two_age") childTwoAge: Int? = null,
    @JsonProperty("generation") generation: String = "polymorphic_type_two",
  ) : this(firstName, lastName, pets, someIntegerPropery, childTwoAge, generation, mutableMapOf())

  @JsonAnyGetter
  public fun `get`(): Map<String, String?> = properties

  @JsonAnySetter
  public fun `set`(name: String, `value`: String?) {
    properties[name] = value
  }
}
