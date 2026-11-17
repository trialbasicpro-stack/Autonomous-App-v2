package com.example.data

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun savePreferences_authenticatedOwner_persistsModelAndHideArrows() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = AgentRepository(firestore)

        val saveResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.savePreferences(
                userId = uid,
                selectedModel = "gemini-3.5-flash-lite",
                hideArrows = true,
                autoExecuteSensitive = false
            )
        }
        assertTrue(saveResult.isSuccess)

        val prefs = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observePreferences(uid).first { it != null }
        }
        assertNotNull(prefs)
        assertEquals("gemini-3.5-flash-lite", prefs?.selectedModel)
        assertEquals(true, prefs?.hideArrows)
    }

    @Test
    fun recordRun_authenticatedOwner_appearsInUserRuns() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = AgentRepository(firestore)

        val runIdResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.recordRun(
                userId = uid,
                goal = "Scroll down on Settings",
                modelUsed = "gemini-3.8-flash",
                status = "DONE",
                stepsSummary = "Scrolled feed smoothly"
            )
        }
        assertTrue(runIdResult.isSuccess)

        val runs = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeRuns(uid).first { list -> list.any { it.id == runIdResult.getOrThrow() } }
        }
        assertTrue(runs.any { it.goal == "Scroll down on Settings" })
    }

    @Test
    fun observePreferences_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = AgentRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.savePreferences(
                userId = aliceUid,
                selectedModel = "gemini-3.8-flash",
                hideArrows = false,
                autoExecuteSensitive = false
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        var captured: Exception? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observePreferences(aliceUid).first()
            }
        } catch (e: Exception) {
            captured = e
        }
        val fsEx = captured?.unwrapFirestoreException()
        assertNotNull("Expected FirebaseFirestoreException, got $captured", fsEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    @Test
    fun observeRuns_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repository = AgentRepository(firestore)

        var captured: Exception? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeRuns("alice_unauth").first()
            }
        } catch (e: Exception) {
            captured = e
        }
        val fsEx = captured?.unwrapFirestoreException()
        assertNotNull("Expected FirebaseFirestoreException, got $captured", fsEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    private companion object {
        const val ALICE_EMAIL = "alice_swarm@test.com"
        const val BOB_EMAIL = "bob_swarm@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}
