package examples.primitiveTypes.models

import java.math.BigDecimal
import java.net.URI
import java.util.UUID
import kotlin.Boolean
import kotlin.ByteArray
import kotlin.Double
import kotlin.Float
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.collections.List
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class Content(
  @SerialName("integer")
  public val integer: Int? = null,
  @SerialName("integer32")
  public val integer32: Int? = null,
  @SerialName("integer64")
  public val integer64: Long? = null,
  @SerialName("boolean")
  public val boolean: Boolean? = null,
  @SerialName("string")
  public val string: String? = null,
  @Contextual
  @SerialName("stringUuid")
  public val stringUuid: UUID? = null,
  @Contextual
  @SerialName("stringUri")
  public val stringUri: URI? = null,
  @SerialName("stringDate")
  public val stringDate: LocalDate? = null,
  @SerialName("stringDateTime")
  public val stringDateTime: Instant? = null,
  @Contextual
  @SerialName("number")
  public val number: BigDecimal? = null,
  @SerialName("numberFloat")
  public val numberFloat: Float? = null,
  @SerialName("numberDouble")
  public val numberDouble: Double? = null,
  @Contextual
  @SerialName("byte")
  public val byte: ByteArray? = null,
  @Contextual
  @SerialName("binary")
  public val binary: ByteArray? = null,
  @SerialName("arrayOfString")
  public val arrayOfString: List<String>? = null,
  @SerialName("arrayOfUuid")
  public val arrayOfUuid: List<@Contextual UUID>? = null,
)
