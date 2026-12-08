package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class NestedTransferInDECountry(
  @JsonValue
  public val `value`: String,
) {
  DE("DE"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInDECountry> =
        entries.associateBy(NestedTransferInDECountry::value)

    public fun fromValue(`value`: String): NestedTransferInDECountry? = mapping[value]
  }
}
