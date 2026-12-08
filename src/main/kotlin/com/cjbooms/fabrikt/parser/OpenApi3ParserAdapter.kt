package com.cjbooms.fabrikt.parser

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.reprezen.jsonoverlay.JsonLoader
import com.reprezen.jsonoverlay.MapOverlay
import com.reprezen.jsonoverlay.Overlay
import com.reprezen.jsonoverlay.Reference
import com.reprezen.jsonoverlay.ReferenceManager
import com.reprezen.jsonoverlay.ReferenceRegistry
import com.reprezen.kaizen.oasparser.model3.OpenApi3
import com.reprezen.kaizen.oasparser.model3.Operation
import com.reprezen.kaizen.oasparser.model3.Path
import com.reprezen.kaizen.oasparser.ovl3.OpenApi3Impl
import com.reprezen.kaizen.oasparser.ovl3.OperationImpl
import java.net.MalformedURLException
import java.net.URI
import java.net.URISyntaxException
import java.net.URL
import java.util.logging.Logger

internal object OpenApi3ParserAdapter {
    fun parse(
        input: JsonNode,
        baseUrl: URL,
        jsonLoader: JsonLoader?,
    ): OpenApi3 {
        val manager = FragmentReferenceManager(baseUrl, input, jsonLoader ?: JsonLoader())
        val model = OpenApi3Impl.factory.create(input, null, manager) as OpenApi3Impl
        model._setCreatingRef(manager.docReference)
        return model
    }

    private class FragmentReferenceManager(
        baseUrl: URL,
        document: JsonNode?,
        private val loader: JsonLoader,
        registry: ReferenceRegistry? = null,
    ) : ReferenceManager(baseUrl, document, loader) {
        private val sharedRegistry = registry ?: super.getRegistry()

        override fun getRegistry(): ReferenceRegistry = sharedRegistry

        override fun getManagerFor(url: URL): ReferenceManager {
            val documentUrl =
                try {
                    URI(url.toExternalForm().substringBefore('#')).normalize().toURL()
                } catch (_: URISyntaxException) {
                    return super.getManagerFor(url)
                } catch (_: MalformedURLException) {
                    return super.getManagerFor(url)
                }
            return sharedRegistry.getManager(documentUrl)
                ?: FragmentReferenceManager(documentUrl, null, loader, sharedRegistry).also {
                    sharedRegistry.registerManager(documentUrl, it)
                }
        }

        override fun getReference(ref: String): Reference {
            val reference = super.getReference(ref)
            val fragment = ref.substringAfter('#', "")
            if ('%' !in fragment) return reference
            val pointer = decodeJsonPointerFragment(fragment) ?: return reference
            val normalizedRef = reference.normalizedRef ?: return reference
            // JsonOverlay passes the raw URL fragment to Jackson's JSON Pointer resolver.
            return Reference(reference.refString, pointer, normalizedRef, reference.manager)
        }
    }

    fun parseQueryOperations(path: Path): Map<String, Operation> {
        val pathOverlay = Overlay.of(path)
        val query = pathOverlay.parsedJson?.get("query")
        return when {
            query == null -> emptyMap()
            !query.isObject || !query.path("responses").isObject || query.path("responses").isEmpty -> {
                Logger.getGlobal().warning(
                    "Ignoring malformed QUERY ${path.pathString}; provide an Operation Object with non-empty responses.",
                )
                emptyMap()
            }
            else -> {
                // Parse QUERY as a document fragment so inline schemas retain their original JSON pointers.
                val manager =
                    pathOverlay.root
                        ._getCreatingRef()
                        .manager
                        .getManagerFor(URL(pathOverlay.jsonReference.substringBefore('#')))
                val queryPath = JsonNodeFactory.instance.objectNode().set<JsonNode>("query", query)
                val operations =
                    MapOverlay
                        .getFactory(OperationImpl.factory, "query")
                        .create(queryPath, null, manager)
                operations._setCreatingRef(
                    manager.getReference("${pathOverlay.jsonReference.substringBefore('#')}#${pathOverlay.pathFromRoot}"),
                )
                Overlay.get(operations)
            }
        }
    }
}
