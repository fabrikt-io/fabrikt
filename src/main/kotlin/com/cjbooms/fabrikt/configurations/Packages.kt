package com.cjbooms.fabrikt.configurations

import com.cjbooms.fabrikt.model.Destinations.clientPackage
import com.cjbooms.fabrikt.model.Destinations.controllersPackage
import com.cjbooms.fabrikt.model.Destinations.modelsPackage

class Packages(
    val base: String,
    val sharedClientPackage: String? = null,
) {
    val models: String = modelsPackage(base)
    val client: String = clientPackage(base)
    val clientCommon: String = sharedClientPackage ?: client
    val controllers: String = controllersPackage(base)
}
