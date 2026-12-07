package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class NestedTransferInNLDirection(
  @JsonValue
  public val `value`: String,
) {
  IN("in"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInNLDirection> =
        entries.associateBy(NestedTransferInNLDirection::value)

    public fun fromValue(`value`: String): NestedTransferInNLDirection? = mapping[value]
  }
}
