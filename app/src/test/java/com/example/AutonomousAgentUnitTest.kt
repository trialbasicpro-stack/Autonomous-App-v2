package com.example

import com.example.model.AiProviderMode
import com.example.model.AppThemeOption
import com.example.model.GeminiModelOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `first open defaults to light theme and claude theme resolves`() {
        assertEquals(AppThemeOption.LIGHT, AppThemeOption.fromId(""))
        assertEquals(AppThemeOption.LIGHT, AppThemeOption.fromId("unknown"))
        assertEquals(AppThemeOption.CLAUDE_LIGHT, AppThemeOption.fromId("CLAUDE_LIGHT"))
        assertEquals(AppThemeOption.DARK, AppThemeOption.fromId("DARK"))
    }

    @Test
    fun `gemini models include both free and paid tiers`() {
        val freeModels = GeminiModelOption.entries.filter { it.isFree }
        val paidModels = GeminiModelOption.entries.filter { !it.isFree }
        assertTrue(freeModels.isNotEmpty())
        assertTrue(paidModels.isNotEmpty())
        assertTrue(freeModels.all { it.tierLabel == "FREE" })
        assertTrue(paidModels.all { it.tierLabel == "PAID" })
        assertEquals(AiProviderMode.CUSTOM_API, AiProviderMode.fromId("CUSTOM_API"))
    }
}

