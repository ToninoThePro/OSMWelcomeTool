package com.antoninofaro.welcometool.utils

import com.antoninofaro.welcometool.data.model.OsmChangeset

/** Fake data for the debug notification previews, kept out of the screens. */
object DebugNotificationSamples {

    fun changesets(): List<OsmChangeset> = (1..5).map { i ->
        OsmChangeset(
            id = 900_000L + i,
            createdAt = "2026-01-01T00:00:00Z",
            user = "mapper$i",
            uid = i.toLong(),
            tags = mapOf("comment" to "Anteprima debug $i")
        )
    }

    fun users(areaName: String): List<Triple<Long, String, String>> = listOf(Triple(1L, "nuovo_mappatore", areaName))
}
