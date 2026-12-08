package examples.discriminatedOneOf.models

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = Shipment.Serializer::class)
public sealed interface Shipment {
  public object Serializer : JsonContentPolymorphicSerializer<Shipment>(Shipment::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<Shipment> = when (val discriminator = element.jsonObject["direction"]?.jsonPrimitive?.contentOrNull) {
      "inbound" -> ShipmentInbound.serializer()
      "outbound" -> ShipmentOutbound.serializer()
      else -> throw SerializationException("Unknown direction: " + discriminator)
    }
  }
}
