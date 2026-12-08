package examples.discriminatedOneOf.models

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = ShipmentInboundDraft.Serializer::class)
public sealed interface ShipmentInboundDraft : ShipmentInbound, ActiveInboundShipment {
  public object Serializer : JsonContentPolymorphicSerializer<ShipmentInboundDraft>(ShipmentInboundDraft::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<ShipmentInboundDraft> = when (val discriminator = element.jsonObject["region"]?.jsonPrimitive?.contentOrNull) {
      "eu" -> ShipmentInboundDraftEu.serializer()
      else -> throw SerializationException("Unknown region: " + discriminator)
    }
  }
}
