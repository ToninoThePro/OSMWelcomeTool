package com.antoninofaro.welcometool.domain

import com.antoninofaro.welcometool.data.model.CountWrapper
import com.antoninofaro.welcometool.data.model.OsmUser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class UserAnalyzerTest {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private fun createMockUser(accountCreated: String, totalEdits: Int): OsmUser = OsmUser(
        id = 1L,
        displayName = "Test User",
        accountCreated = accountCreated,
        description = null,
        img = null,
        roles = null,
        changesets = CountWrapper(totalEdits),
        traces = null
    )

    @Test
    fun `isReturning should be true when there is a recent gap greater than 365 days`() {
        val now = dateFormat.parse("2024-01-01T00:00:00Z")!!.time
        val accountCreated = "2020-01-01T00:00:00Z"
        val user = createMockUser(accountCreated, 100)

        // Changesets with a gap of >365 days between edit 1 (2023-12-20) and edit 2 (2022-01-01)
        val recentChangeset = com.antoninofaro.welcometool.data.model.OsmChangeset(
            id = 2L,
            createdAt = "2023-12-20T00:00:00Z",
            closedAt = "2023-12-20T01:00:00Z",
            open = false,
            user = "Test User",
            uid = 1L,
            minLat = 0.0, minLon = 0.0, maxLat = 0.0, maxLon = 0.0,
            numChanges = 10, commentsCount = 0, tags = emptyMap()
        )
        val oldChangeset = com.antoninofaro.welcometool.data.model.OsmChangeset(
            id = 1L,
            createdAt = "2022-01-01T00:00:00Z",
            closedAt = "2022-01-01T01:00:00Z",
            open = false,
            user = "Test User",
            uid = 1L,
            minLat = 0.0, minLon = 0.0, maxLat = 0.0, maxLon = 0.0,
            numChanges = 10, commentsCount = 0, tags = emptyMap()
        )

        val analysis = UserAnalyzer.analyze(
            user,
            listOf(recentChangeset, oldChangeset),
            recentChangeset,
            now = now
        )

        assertEquals(true, analysis.isReturning)
    }

    @Test
    fun `isPowerUser should take precedence over isNewcomer when account age is young but edits exceed 1000`() {
        val now = dateFormat.parse("2024-01-01T00:00:00Z")!!.time
        val accountCreated = "2023-12-01T00:00:00Z" // 30 days old (<60 days)
        val user = createMockUser(accountCreated, 1500)

        val analysis = UserAnalyzer.analyze(user, emptyList(), null, now = now)

        assertEquals(true, analysis.isPowerUser)
        assertEquals(false, analysis.isNewcomer)
    }

    @Test
    fun `isWelcomed should be respected when passed to analyze`() {
        val user = createMockUser("2024-01-01T00:00:00Z", 0)
        val analysis = UserAnalyzer.analyze(user, emptyList(), null, isWelcomed = true)
        assertEquals(true, analysis.isWelcomed)

        val analysisNotWelcomed = UserAnalyzer.analyze(user, emptyList(), null, isWelcomed = false)
        assertEquals(false, analysisNotWelcomed.isWelcomed)
    }
}
