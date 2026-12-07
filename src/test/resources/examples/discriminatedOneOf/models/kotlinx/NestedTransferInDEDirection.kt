package examples.discriminatedOneOf.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class NestedTransferInDEDirection(
  public val `value`: String,
) {
  @SerialName("in")
  IN("in"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInDEDirection> =
        entries.associateBy(NestedTransferInDEDirection::value)

    public fun fromValue(`value`: String): NestedTransferInDEDirection? = mapping[value]
  }
}
