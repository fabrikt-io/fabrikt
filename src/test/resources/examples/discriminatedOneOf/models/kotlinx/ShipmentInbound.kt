package examples.discriminatedOneOf.models

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = ShipmentInbound.Serializer::class)
public sealed interface ShipmentInbound : Shipment {
  public object Serializer : JsonContentPolymorphicSerializer<ShipmentInbound>(ShipmentInbound::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<ShipmentInbound> = when (val discriminator = element.jsonObject["stage"]?.jsonPrimitive?.contentOrNull) {
      "draft" -> ShipmentInboundDraft.serializer()
      "scheduled" -> ShipmentInboundScheduled.serializer()
      else -> throw SerializationException("Unknown stage: " + discriminator)
    }
  }
}
