package examples.tagGrouping

import examples.tagGrouping.client.OwnerClient
import examples.tagGrouping.client.PetClient
import examples.tagGrouping.client.VehicleClient
import io.ktor.client.HttpClient

public class TagGroupingExampleClient(
  httpClient: HttpClient,
) {
  public val pet: PetClient by lazy { PetClient(httpClient) }

  public val owner: OwnerClient by lazy { OwnerClient(httpClient) }

  public val vehicle: VehicleClient by lazy { VehicleClient(httpClient) }
}
