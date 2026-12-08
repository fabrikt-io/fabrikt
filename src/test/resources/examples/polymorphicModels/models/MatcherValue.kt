package examples.polymorphicModels.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import com.fasterxml.jackson.`annotation`.JsonSubTypes
import com.fasterxml.jackson.`annotation`.JsonTypeInfo
import jakarta.validation.constraints.NotNull
import java.util.Arrays
import java.util.Objects
import kotlin.Any
import kotlin.Boolean
import kotlin.Int
import kotlin.String

@JsonTypeInfo(
  use = JsonTypeInfo.Id.NAME,
  include = JsonTypeInfo.As.EXISTING_PROPERTY,
  property = "type",
  visible = true,
)
@JsonSubTypes(JsonSubTypes.Type(value = MatcherValueString::class, name = "string"),JsonSubTypes.Type(value = MatcherValueNumber::class, name = "number"),JsonSubTypes.Type(value = MatcherValue::class, name = "MatcherValue"))
public open class MatcherValue(
  @param:JsonProperty("type")
  @get:JsonProperty("type")
  @get:NotNull
  public open val type: String = "MatcherValue",
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other == null || this::class != other::class) return false
    other as MatcherValue
    return Objects.deepEquals(this.type, other.type)
  }

  override fun hashCode(): Int = Arrays.deepHashCode(arrayOf<Any?>(this.type))

  override fun toString(): String = "MatcherValue(" + "type=" + this.type + ")"
}
