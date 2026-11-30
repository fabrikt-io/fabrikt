package examples.anyOfOneOfAllOf.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import kotlin.String

public data class ExplicitPropsWithOneOfFirstOneB(
  @param:JsonProperty("id")
  @get:JsonProperty("id")
  @get:NotNull
  public val id: String,
  @param:JsonProperty("first_property")
  @get:JsonProperty("first_property")
  public val firstProperty: String? = null,
) : ExplicitPropsWithOneOf
