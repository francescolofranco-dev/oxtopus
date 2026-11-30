package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.IconKey

object TripIconResolver {

    @Suppress("UNUSED_PARAMETER")
    fun resolveFromName(tripName: String): IconKey = IconKey.PLANE
}
