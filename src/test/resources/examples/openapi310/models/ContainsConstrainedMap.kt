package examples.openapi310.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import kotlin.String
import kotlin.collections.Map

public data class ContainsConstrainedMap(
  @param:JsonProperty("labels")
  @get:JsonProperty("labels")
  @get:NotNull
  @get:Size(
    min = 1,
    max = 64,
  )
  public val labels:
      Map<@Pattern(regexp = "[\\s\\S]*(?:^[a-z][a-z0-9-]*\\z)[\\s\\S]*") @Size(max = 63) String, String?>,
)
