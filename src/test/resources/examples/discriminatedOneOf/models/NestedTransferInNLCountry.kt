package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class NestedTransferInNLCountry(
  @JsonValue
  public val `value`: String,
) {
  NL("NL"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInNLCountry> =
        entries.associateBy(NestedTransferInNLCountry::value)

    public fun fromValue(`value`: String): NestedTransferInNLCountry? = mapping[value]
  }
}
