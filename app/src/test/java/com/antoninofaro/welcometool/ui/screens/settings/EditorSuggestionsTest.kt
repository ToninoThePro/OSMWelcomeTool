package com.antoninofaro.welcometool.ui.screens.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EditorSuggestionsTest {

    @Test
    fun `extracts full and base editor name from created_by tag`() {
        val tags = listOf(
            """{"created_by":"StreetComplete 45.1","comment":"x"}""",
            """{"created_by":"JOSM/1.5 (18000 it)","comment":"y"}"""
        )

        val result = buildEditorSuggestions(tags)

        assertThat(result).contains("StreetComplete 45.1")
        assertThat(result).contains("StreetComplete")
        assertThat(result).contains("JOSM/1.5 (18000 it)")
        assertThat(result).contains("JOSM")
    }

    @Test
    fun `duplicates collapse and fallback editors always present`() {
        val tags = listOf(
            """{"created_by":"JOSM"}""",
            """{"created_by":"JOSM"}""",
            """{"comment":"no created_by here"}"""
        )

        val result = buildEditorSuggestions(tags)

        assertThat(result.count { it == "JOSM" }).isEqualTo(1)
        assertThat(result).contains("StreetComplete")
        assertThat(result).isInOrder()
    }
}
