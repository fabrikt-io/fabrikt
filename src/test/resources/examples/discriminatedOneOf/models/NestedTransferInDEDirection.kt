package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class NestedTransferInDEDirection(
  @JsonValue
  public val `value`: String,
) {
  IN("in"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferInDEDirection> =
        entries.associateBy(NestedTransferInDEDirection::value)

    public fun fromValue(`value`: String): NestedTransferInDEDirection? = mapping[value]
  }
}
