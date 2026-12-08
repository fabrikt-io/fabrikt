package examples.discriminatedOneOf.models

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = NestedTransferIn.Serializer::class)
public sealed interface NestedTransferIn : NestedTransfer {
  public object Serializer : JsonContentPolymorphicSerializer<NestedTransferIn>(NestedTransferIn::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<NestedTransferIn> = when (val discriminator = element.jsonObject["country"]?.jsonPrimitive?.contentOrNull) {
      "DE" -> NestedTransferInDE.serializer()
      "NL" -> NestedTransferInNL.serializer()
      else -> throw SerializationException("Unknown country: " + discriminator)
    }
  }
}
