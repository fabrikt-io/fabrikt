package examples.allOfParentOrder.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class SiblingExplicitChildMode(
  @JsonValue
  public val `value`: String,
) {
  DIRECT("direct"),
  BULK("bulk"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, SiblingExplicitChildMode> =
        entries.associateBy(SiblingExplicitChildMode::value)

    public fun fromValue(`value`: String): SiblingExplicitChildMode? = mapping[value]
  }
}
