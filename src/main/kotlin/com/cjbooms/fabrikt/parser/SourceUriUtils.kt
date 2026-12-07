package com.cjbooms.fabrikt.parser

import java.net.URI
import java.net.URISyntaxException

internal fun String.resolveAgainst(baseUri: URI): URI? {
    if (isEmpty()) return baseUri
    return runCatching { baseUri.resolve(URI(this)).normalize().toAsciiUri() }.getOrNull()
}

internal fun URI.withoutFragment(): URI = rawFragment?.let { URI(toString().substringBeforeLast('#')) } ?: this

internal fun URI.withFragment(fragment: String): URI {
    val encodedFragment = URI(null, null, null, fragment).rawFragment
    return URI("${withoutFragment()}#$encodedFragment").toAsciiUri()
}

internal fun URI.toAsciiUri(): URI = URI(toASCIIString())

internal fun decodeJsonPointerFragment(fragment: String): String? {
    val pointer =
        try {
            if ('%' in fragment) URI("#$fragment").fragment else fragment
        } catch (_: URISyntaxException) {
            return null
        }
    return pointer.takeIf { it.startsWith('/') }
}

internal fun String.withDecodedJsonPointerFragment(): String {
    val fragment = substringAfter('#', "")
    if ('%' !in fragment) return this
    val pointer = decodeJsonPointerFragment(fragment) ?: return this
    return "${substringBefore('#')}#$pointer"
}
