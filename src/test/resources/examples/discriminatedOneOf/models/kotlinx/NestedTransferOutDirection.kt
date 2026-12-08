package examples.discriminatedOneOf.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class NestedTransferOutDirection(
  public val `value`: String,
) {
  @SerialName("out")
  OUT("out"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferOutDirection> =
        entries.associateBy(NestedTransferOutDirection::value)

    public fun fromValue(`value`: String): NestedTransferOutDirection? = mapping[value]
  }
}
