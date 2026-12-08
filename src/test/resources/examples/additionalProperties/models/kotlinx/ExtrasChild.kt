package examples.additionalProperties.models

import examples.additionalProperties.models.utils.AdditionalPropertiesSerializer
import jakarta.validation.constraints.NotNull
import kotlin.OptIn
import kotlin.String
import kotlin.collections.MutableMap
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonElement

@SerialName("child")
@OptIn(ExperimentalSerializationApi::class)
@KeepGeneratedSerializer
@Serializable(with = ExtrasChild.Serializer::class)
public data class ExtrasChild(
  @SerialName("properties")
  @get:NotNull
  public val properties: String,
  @SerialName("propertiesExtra")
  @get:NotNull
  public val propertiesExtra: String,
  @Transient
  override val propertiesExtraExtra: MutableMap<String, JsonElement> = mutableMapOf(),
) : ExtrasParent() {
  public object Serializer : KSerializer<ExtrasChild> by AdditionalPropertiesSerializer(ExtrasChild.generatedSerializer(), ExtrasChild::propertiesExtraExtra, "kind")
}
