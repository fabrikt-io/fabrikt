package examples.allOfParentOrder.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class SiblingTypedChildMode(
  @JsonValue
  public val `value`: String,
) {
  DIRECT("direct"),
  BULK("bulk"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, SiblingTypedChildMode> =
        entries.associateBy(SiblingTypedChildMode::value)

    public fun fromValue(`value`: String): SiblingTypedChildMode? = mapping[value]
  }
}
