package examples.discriminatedOneOf.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class NestedTransferInNLCountry(
  public val `value`: String,
) {
  @SerialName("NL")
  NL("NL"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInNLCountry> =
        entries.associateBy(NestedTransferInNLCountry::value)

    public fun fromValue(`value`: String): NestedTransferInNLCountry? = mapping[value]
  }
}
