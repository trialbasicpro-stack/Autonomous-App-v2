package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.SwarmAiPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Autonomous 2.0", appName)
    }

    @Test
    fun `parseFetchedModelsJson classifies free vs paid models accurately`() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "meta-llama/llama-3.3-70b-instruct:free",
                  "name": "Llama 3.3 70B (Free)",
                  "pricing": {"prompt": "0", "completion": "0"}
                },
                {
                  "id": "anthropic/claude-3.7-sonnet",
                  "name": "Claude 3.7 Sonnet",
                  "pricing": {"prompt": "0.000003", "completion": "0.000015"}
                },
                {
                  "id": "openai/gpt-4o-mini",
                  "name": "GPT-4o mini"
                }
              ]
            }
        """.trimIndent()

        val planner = SwarmAiPlanner()
        val parsed = planner.parseFetchedModelsJson(sampleJson, "https://openrouter.ai/api/v1")

        assertEquals(3, parsed.size)
        val llama = parsed.first { it.id == "meta-llama/llama-3.3-70b-instruct:free" }
        val claude = parsed.first { it.id == "anthropic/claude-3.7-sonnet" }
        val gpt = parsed.first { it.id == "openai/gpt-4o-mini" }

        assertTrue(llama.isFree)
        assertEquals("FREE", llama.pricingLabel)
        assertFalse(claude.isFree)
        assertTrue(claude.pricingLabel.startsWith("PAID"))
        assertFalse(gpt.isFree)
        assertEquals("PAID", gpt.pricingLabel)
    }
}
