package examples.discriminatedOneOf.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class NestedTransferInNLDirection(
  public val `value`: String,
) {
  @SerialName("in")
  IN("in"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInNLDirection> =
        entries.associateBy(NestedTransferInNLDirection::value)

    public fun fromValue(`value`: String): NestedTransferInNLDirection? = mapping[value]
  }
}
