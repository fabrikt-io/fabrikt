package examples.tagGrouping

import examples.tagGrouping.client.OwnerClient
import examples.tagGrouping.client.PetClient
import examples.tagGrouping.client.VehicleClient

public class TagGroupingExampleClient(
  public val pet: PetClient,
  public val owner: OwnerClient,
  public val vehicle: VehicleClient,
)
