package app.bonedle.domain

import app.bonedle.data.game.GameId
import app.bonedle.engine.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputValidationTest {
    private val base = "https://${Links.SITE}"

    @Test
    fun appLinkValidatorAcceptsValidLinksAndRejectsUnsafeInputs() {
        val valid = InputValidator.validateAppLinkUri("$base/d/14/medium?t=120&h=1")
        assertTrue(valid is ValidationResult.Valid)
        val link = (valid as ValidationResult.Valid).value
        assertEquals(GameId.Daily(14, Difficulty.MEDIUM), link.id)
        assertEquals(Challenge(120_000, 1), link.challenge)

        val invalidCases = listOf(
            null,
            "",
            "   ",
            "$base/d/1/easy?" + "a=1&".repeat(20),
            "$base/d/1/easy/" + "x".repeat(InputValidator.MAX_URI_LENGTH),
            "$base/d/1/easy\n",
            "$base/d/1/easy\u0000",
            "https://attacker@${Links.HOST}${Links.PATH}/d/1/easy",
            "javascript:alert(1)",
            "https://evil.example.com/d/1/easy",
            "$base/d/0/easy",
        )
        for (raw in invalidCases) {
            assertTrue("expected invalid for $raw", InputValidator.validateAppLinkUri(raw) is ValidationResult.Invalid)
        }
    }

    @Test
    fun installReferrerValidatorRejectsMalformedAndOversizedPayloads() {
        val valid = InputValidator.validateInstallReferrer(Referrer.forPath("u/z/hard?t=90&h=0"))
        assertTrue(valid is ValidationResult.Valid)
        val link = (valid as ValidationResult.Valid).value
        assertEquals(GameId.Unlimited(35L, Difficulty.HARD), link.id)
        assertEquals(Challenge(90_000, 0), link.challenge)

        val invalidCases = listOf(
            null,
            "",
            "utm_source=google-play&utm_medium=organic",
            "utm_source=bonedle&utm_content=" + "a".repeat(InputValidator.MAX_REFERRER_LENGTH),
            "utm_source=bonedle&utm_content=d/1/easy\r\n",
            "utm_source=bonedle&utm_content=" + "d/1/easy/" + "x".repeat(InputValidator.MAX_PATH_LENGTH),
            "utm_source=bonedle&utm_content=invalid/path",
        )
        for (raw in invalidCases) {
            assertTrue("expected invalid for $raw", InputValidator.validateInstallReferrer(raw) is ValidationResult.Invalid)
        }
    }

    @Test
    fun playAndSolvedRouteValidatorsEnforceAllowlistsAndBounds() {
        val unlimited = InputValidator.validatePlayArgs(null, "expert", "home")
        assertTrue(unlimited is ValidationResult.Valid)
        assertEquals(Difficulty.EXPERT, (unlimited as ValidationResult.Valid).value.difficulty)

        val daily = InputValidator.validatePlayArgs("d:12:medium", "medium", "archive")
        assertTrue(daily is ValidationResult.Valid)
        assertEquals(GameId.Daily(12, Difficulty.MEDIUM), (daily as ValidationResult.Valid).value.gameId)

        assertTrue(InputValidator.validatePlayArgs("d:12:medium", "mythic", "home") is ValidationResult.Invalid)
        assertTrue(InputValidator.validatePlayArgs("d:12:medium", "medium", "external_injected") is ValidationResult.Invalid)
        assertTrue(InputValidator.validatePlayArgs("bad_key", "medium", "home") is ValidationResult.Invalid)
        assertTrue(InputValidator.validatePlayArgs("u:" + "9".repeat(70) + ":easy", "easy", "home") is ValidationResult.Invalid)

        val solved = InputValidator.validateSolvedArgs("d:7:hard")
        assertTrue(solved is ValidationResult.Valid)
        assertTrue(InputValidator.validateSolvedArgs("t:0:easy") is ValidationResult.Invalid)
        assertTrue(InputValidator.validateSolvedArgs("") is ValidationResult.Invalid)
        assertTrue(InputValidator.validateSolvedArgs("d:7:hard\n") is ValidationResult.Invalid)
    }

    @Test
    fun savedGamePayloadValidatorChecksBlankAndMaxLength() {
        assertTrue(InputValidator.validateSavedGamePayload("puzzle", "board"))
        assertFalse(InputValidator.validateSavedGamePayload("", "board"))
        assertFalse(InputValidator.validateSavedGamePayload("puzzle", "   "))
        assertFalse(InputValidator.validateSavedGamePayload("x".repeat(InputValidator.MAX_SAVED_PAYLOAD_LENGTH + 1), "board"))
    }
}
