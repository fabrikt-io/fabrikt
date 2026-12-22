package com.cjbooms.fabrikt.generators.client

import com.beust.jcommander.ParameterException
import com.cjbooms.fabrikt.configurations.Packages
import com.cjbooms.fabrikt.model.ClientType
import com.cjbooms.fabrikt.model.ClientType.Companion.SIMPLE_CLIENT_SUFFIX
import com.cjbooms.fabrikt.util.NormalisedString.toKotlinParameterName
import com.cjbooms.fabrikt.util.NormalisedString.toModelClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.NameAllocator
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.joinToCode

internal fun generateAggregateClient(
    packages: Packages,
    clients: Collection<ClientType>,
    apiTitle: String?,
    explicitName: String?,
): ClientType? {
    val firstClient = clients.firstOrNull() ?: return null
    val className = explicitName ?: defaultClientName(apiTitle)
    if (!className.matches(Regex("[\\p{L}_][\\p{L}\\p{N}_]*")) || className.all { it == '_' }) {
        throw ParameterException("--aggregate-client-name must be a simple Kotlin class name.")
    }

    val sharedParameters =
        firstClient.spec.primaryConstructor
            ?.parameters
            .orEmpty()
    val constructor = FunSpec.constructorBuilder().addParameters(sharedParameters)
    val builder = TypeSpec.classBuilder(className)
    val propertyNames =
        NameAllocator().apply {
            sharedParameters.forEach { newName(it.name) }
        }
    val sharedArguments = sharedParameters.map { CodeBlock.of("%N", it) }.joinToCode(", ")

    clients.forEach { client ->
        val suggestion = client.className.simpleName.removeSuffix(SIMPLE_CLIENT_SUFFIX)
        val name = propertyNames.newName(suggestion.ifEmpty { "api" }.toKotlinParameterName())
        val property = PropertySpec.builder(name, client.className)
        if (client.spec.kind == TypeSpec.Kind.INTERFACE) {
            constructor.addParameter(name, client.className)
            property.initializer("%N", name)
        } else {
            property.delegate("lazy { %T(%L) }", client.className, sharedArguments)
        }
        builder.addProperty(property.build())
    }
    return ClientType(builder.primaryConstructor(constructor.build()).build(), packages.base, destinationPackage = packages.base)
}

private fun defaultClientName(apiTitle: String?): String {
    val title = apiTitle.orEmpty().toModelClassName().removeSuffix(SIMPLE_CLIENT_SUFFIX)
    val prefix = if (title.firstOrNull()?.isLetter() == true) "" else "Api"
    return prefix + title + SIMPLE_CLIENT_SUFFIX
}
