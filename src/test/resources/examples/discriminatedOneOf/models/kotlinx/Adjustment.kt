package examples.discriminatedOneOf.models

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = Adjustment.Serializer::class)
public sealed interface Adjustment {
  public object Serializer : JsonContentPolymorphicSerializer<Adjustment>(Adjustment::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<Adjustment> = when (val discriminator = element.jsonObject["state"]?.jsonPrimitive?.contentOrNull) {
      "open" -> AdjustmentOpen.serializer()
      "closed" -> AdjustmentClosed.serializer()
      else -> throw SerializationException("Unknown state: " + discriminator)
    }
  }
}
