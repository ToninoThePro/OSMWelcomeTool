package com.antoninofaro.welcometool.utils

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NetworkStatsTest {

    @Test
    fun `counting is grouped per host`() {
        NetworkStats.record("api.openstreetmap.org")
        NetworkStats.record("api.openstreetmap.org")
        NetworkStats.record("osmcha.org")

        assertThat(NetworkStats.requests.value).containsExactly(
            "api.openstreetmap.org",
            2,
            "osmcha.org",
            1
        )
    }
}
