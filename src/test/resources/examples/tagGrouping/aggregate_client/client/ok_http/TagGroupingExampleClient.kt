package examples.tagGrouping

import examples.tagGrouping.client.OwnerClient
import examples.tagGrouping.client.PetClient
import examples.tagGrouping.client.VehicleClient
import kotlin.String
import okhttp3.OkHttpClient
import tools.jackson.databind.json.JsonMapper

public class TagGroupingExampleClient(
  objectMapper: JsonMapper,
  baseUrl: String,
  okHttpClient: OkHttpClient,
) {
  public val pet: PetClient by lazy { PetClient(objectMapper, baseUrl, okHttpClient) }

  public val owner: OwnerClient by lazy { OwnerClient(objectMapper, baseUrl, okHttpClient) }

  public val vehicle: VehicleClient by lazy { VehicleClient(objectMapper, baseUrl, okHttpClient) }
}
