package examples.additionalProperties.models

import kotlin.String
import kotlin.collections.MutableMap
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonElement

@JsonClassDiscriminator("kind")
@ExperimentalSerializationApi
@Serializable
public sealed class ExtrasParent() {
  public abstract val propertiesExtraExtra: MutableMap<String, JsonElement>
}
