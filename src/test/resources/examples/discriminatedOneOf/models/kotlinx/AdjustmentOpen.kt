package examples.discriminatedOneOf.models

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = AdjustmentOpen.Serializer::class)
public sealed interface AdjustmentOpen : Adjustment {
  public object Serializer : JsonContentPolymorphicSerializer<AdjustmentOpen>(AdjustmentOpen::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<AdjustmentOpen> = when (val discriminator = element.jsonObject["category"]?.jsonPrimitive?.contentOrNull) {
      "manual", "other" -> AdjustmentStandardOpen.serializer()
      "correction" -> AdjustmentCorrectionOpen.serializer()
      else -> throw SerializationException("Unknown category: " + discriminator)
    }
  }
}
