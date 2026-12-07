package examples.discriminatedOneOf.models

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonContentPolymorphicSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = NestedTransfer.Serializer::class)
public sealed interface NestedTransfer {
  public object Serializer : JsonContentPolymorphicSerializer<NestedTransfer>(NestedTransfer::class) {
    override fun selectDeserializer(element: JsonElement): DeserializationStrategy<NestedTransfer> = when (val discriminator = element.jsonObject["direction"]?.jsonPrimitive?.contentOrNull) {
      "in" -> NestedTransferIn.serializer()
      "out" -> NestedTransferOut.serializer()
      else -> throw SerializationException("Unknown direction: " + discriminator)
    }
  }
}
