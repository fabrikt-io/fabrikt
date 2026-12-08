package examples.discriminatedOneOf.models

import com.fasterxml.jackson.`annotation`.JsonValue
import kotlin.String
import kotlin.collections.Map

public enum class NestedTransferOutDirection(
  @JsonValue
  public val `value`: String,
) {
  OUT("out"),
  ;

  override fun toString(): String = value

  public companion object {
    private val mapping: Map<String, NestedTransferOutDirection> =
        entries.associateBy(NestedTransferOutDirection::value)

    public fun fromValue(`value`: String): NestedTransferOutDirection? = mapping[value]
  }
}
