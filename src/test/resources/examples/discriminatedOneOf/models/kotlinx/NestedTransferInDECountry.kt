package examples.discriminatedOneOf.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class NestedTransferInDECountry(
  public val `value`: String,
) {
  @SerialName("DE")
  DE("DE"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInDECountry> =
        entries.associateBy(NestedTransferInDECountry::value)

    public fun fromValue(`value`: String): NestedTransferInDECountry? = mapping[value]
  }
}
