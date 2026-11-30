package dev.lofrancolabs.oxtopus.domain

import dev.lofrancolabs.oxtopus.model.IconKey

object TripIconResolver {

    private val mountainKeywords = setOf(
        "ski", "snow", "alps", "dolomites", "mountain", "mountains", "montagna",
        "hike", "hiking", "trek", "trekking", "camp", "camping", "chalet",
        "forest", "woods", "peak", "glacier"
    )

    private val sunKeywords = setOf(
        "beach", "sea", "mare", "playa", "ocean", "island", "coast", "surf",
        "summer", "boat", "sail", "sailing", "yacht", "cruise", "lake", "pool",
        "ibiza", "mallorca", "sardinia", "amalfi", "sicily", "greece", "bali",
        "hawaii", "cancun", "maldives"
    )

    private val carKeywords = setOf(
        "road", "roadtrip", "drive", "driving", "car", "van", "camper",
        "motor", "route", "highway"
    )

    private val utensilsKeywords = setOf(
        "dinner", "lunch", "brunch", "breakfast", "food", "pizza", "sushi",
        "tapas", "bbq", "restaurant", "bistro", "eat", "feast"
    )

    private val coffeeKeywords = setOf(
        "coffee", "cafe", "bar", "pub", "drinks", "wine", "beer", "party",
        "birthday", "wedding", "stag", "hen", "bachelor", "bachelorette", "cocktails"
    )

    private val homeKeywords = setOf(
        "home", "house", "villa", "airbnb", "hotel", "hostel", "cabin",
        "cottage", "flat", "apartment", "roommates"
    )

    fun resolveFromName(tripName: String): IconKey {
        val normalized = tripName.lowercase()
        val tokens = normalized
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }
            .toSet()

        if (tokens.isEmpty()) return IconKey.PLANE

        return when {
            tokens.any { it in mountainKeywords } -> IconKey.MOUNTAIN
            tokens.any { it in homeKeywords } -> IconKey.HOME
            tokens.any { it in sunKeywords } -> IconKey.SUN
            tokens.any { it in carKeywords } || normalized.contains("road trip") -> IconKey.CAR
            tokens.any { it in utensilsKeywords } -> IconKey.UTENSILS
            tokens.any { it in coffeeKeywords } -> IconKey.COFFEE
            else -> IconKey.PLANE
        }
    }
}
