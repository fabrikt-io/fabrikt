package examples.stringConstraints.models

import com.fasterxml.jackson.`annotation`.JsonProperty
import examples.stringConstraints.FooId
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import kotlin.String
import kotlin.collections.List

public data class Bar(
  @param:JsonProperty("foo_id")
  @get:JsonProperty("foo_id")
  @get:NotNull
  public val fooId: FooId,
  @param:JsonProperty("foo_ids")
  @get:JsonProperty("foo_ids")
  @get:NotNull
  @get:Size(
    min = 1,
    max = 3,
  )
  public val fooIds: List<FooId>,
  @param:JsonProperty("reference")
  @get:JsonProperty("reference")
  @get:NotNull
  @get:Pattern(regexp = "[\\s\\S]*(?:^[A-Z0-9-]+\\z)[\\s\\S]*")
  @get:Size(
    min = 1,
    max = 16,
  )
  public val reference: String,
  @param:JsonProperty("created_at")
  @get:JsonProperty("created_at")
  public val createdAt: OffsetDateTime? = null,
  @param:JsonProperty("publication_time")
  @get:JsonProperty("publication_time")
  @get:NotNull
  public val publicationTime:
      LocalTime = LocalTime.parse("12:30:00+02:00", DateTimeFormatter.ISO_TIME),
)
