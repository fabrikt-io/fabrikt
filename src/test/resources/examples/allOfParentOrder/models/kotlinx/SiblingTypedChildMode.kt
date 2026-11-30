package examples.allOfParentOrder.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class SiblingTypedChildMode(
  public val `value`: String,
) {
  @SerialName("direct")
  DIRECT("direct"),
  @SerialName("bulk")
  BULK("bulk"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, SiblingTypedChildMode> =
        entries.associateBy(SiblingTypedChildMode::value)

    public fun fromValue(`value`: String): SiblingTypedChildMode? = mapping[value]
  }
}
