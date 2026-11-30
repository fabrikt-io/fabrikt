package examples.allOfParentOrder.models

import kotlin.String
import kotlin.collections.Map
import kotlinx.serialization.SerialName

public enum class SiblingExplicitChildMode(
  public val `value`: String,
) {
  @SerialName("direct")
  DIRECT("direct"),
  @SerialName("bulk")
  BULK("bulk"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, SiblingExplicitChildMode> =
        entries.associateBy(SiblingExplicitChildMode::value)

    public fun fromValue(`value`: String): SiblingExplicitChildMode? = mapping[value]
  }
}
