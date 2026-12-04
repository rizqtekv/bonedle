package app.bonedle.domain

import app.bonedle.data.game.GameId
import app.bonedle.data.game.GameSource
import app.bonedle.engine.model.Difficulty
import app.bonedle.navigation.TutorialSource

/** Outcome of validating untrusted entry-point input against a strict schema. */
sealed interface ValidationResult<out T> {
    data class Valid<T>(val value: T) : ValidationResult<T>

    data class Invalid(val reason: String) : ValidationResult<Nothing>
}

/** Validated navigation arguments for opening the Play screen. */
data class ValidatedPlayArgs(
    val gameId: GameId?,
    val difficulty: Difficulty,
    val sourceCode: String,
)

/**
 * Explicit input validation schemas for all external and persisted entry points:
 * App Link URIs, Play Install Referrer strings, navigation route parameters, and stored saves.
 */
object InputValidator {
    const val MAX_URI_LENGTH = 512
    const val MAX_PATH_LENGTH = 128
    const val MAX_REFERRER_LENGTH = 512
    const val MAX_QUERY_PARAMS = 16
    const val MAX_GAME_KEY_LENGTH = 64
    const val MAX_SAVED_PAYLOAD_LENGTH = 16_384

    private val ALLOWED_PLAY_SOURCES = setOf(
        GameSource.HOME.code,
        GameSource.LINK.code,
        GameSource.ARCHIVE.code,
        TutorialSource.ONBOARDING,
        TutorialSource.HOW_TO,
    )

    /** Validates an external App Link URL before passing it to [Links.parse]. */
    fun validateAppLinkUri(rawUri: String?): ValidationResult<BoardLink> {
        if (rawUri.isNullOrBlank()) return ValidationResult.Invalid("empty_uri")
        if (rawUri.length > MAX_URI_LENGTH) return ValidationResult.Invalid("uri_too_long")
        if (hasControlOrWhitespace(rawUri)) return ValidationResult.Invalid("unsafe_uri_chars")
        val afterScheme = when {
            rawUri.startsWith("https://") -> rawUri.removePrefix("https://")
            rawUri.startsWith("http://") -> rawUri.removePrefix("http://")
            else -> return ValidationResult.Invalid("unsupported_scheme")
        }
        val authority = afterScheme.substringBefore('/')
        if (authority.isEmpty() || '@' in authority) return ValidationResult.Invalid("invalid_authority")
        val query = rawUri.substringAfter('?', missingDelimiterValue = "").substringBefore('#')
        if (query.isNotEmpty() && query.count { it == '&' } + 1 > MAX_QUERY_PARAMS) {
            return ValidationResult.Invalid("too_many_query_params")
        }
        val parsed = Links.parse(rawUri) ?: return ValidationResult.Invalid("malformed_board_link")
        return ValidationResult.Valid(parsed)
    }

    /** Validates a Play Install Referrer string before extracting a challenge board. */
    fun validateInstallReferrer(rawReferrer: String?): ValidationResult<BoardLink> {
        if (rawReferrer.isNullOrBlank()) return ValidationResult.Invalid("empty_referrer")
        if (rawReferrer.length > MAX_REFERRER_LENGTH) return ValidationResult.Invalid("referrer_too_long")
        if (hasControlOrWhitespace(rawReferrer)) return ValidationResult.Invalid("unsafe_referrer_chars")
        val path = Referrer.boardPath(rawReferrer) ?: return ValidationResult.Invalid("non_bonedle_referrer")
        if (path.length > MAX_PATH_LENGTH || hasControlOrWhitespace(path)) {
            return ValidationResult.Invalid("invalid_referrer_path")
        }
        val parsed = Links.parsePath(path) ?: return ValidationResult.Invalid("malformed_referrer_board")
        return ValidationResult.Valid(parsed)
    }

    /** Validates navigation arguments entering the Play screen. */
    fun validatePlayArgs(gameKey: String?, difficultyCode: String, sourceCode: String): ValidationResult<ValidatedPlayArgs> {
        val difficulty = Difficulty.fromCode(difficultyCode)
            ?: return ValidationResult.Invalid("unknown_difficulty")
        if (sourceCode !in ALLOWED_PLAY_SOURCES) {
            return ValidationResult.Invalid("unknown_source")
        }
        val parsedId = if (gameKey == null) {
            null
        } else {
            if (gameKey.isBlank() || gameKey.length > MAX_GAME_KEY_LENGTH || hasControlOrWhitespace(gameKey)) {
                return ValidationResult.Invalid("invalid_game_key")
            }
            GameId.parse(gameKey) ?: return ValidationResult.Invalid("malformed_game_key")
        }
        return ValidationResult.Valid(ValidatedPlayArgs(parsedId, difficulty, sourceCode))
    }

    /** Validates navigation arguments entering the Solved screen. */
    fun validateSolvedArgs(gameKey: String): ValidationResult<GameId> {
        if (gameKey.isBlank() || gameKey.length > MAX_GAME_KEY_LENGTH || hasControlOrWhitespace(gameKey)) {
            return ValidationResult.Invalid("invalid_game_key")
        }
        val id = GameId.parse(gameKey) ?: return ValidationResult.Invalid("malformed_game_key")
        if (id is GameId.Tutorial) return ValidationResult.Invalid("tutorial_not_solvable_route")
        return ValidationResult.Valid(id)
    }

    /** Guards persisted codec strings against empty or oversized payloads before decoding. */
    fun validateSavedGamePayload(puzzleText: String, boardText: String): Boolean =
        puzzleText.isNotBlank() &&
            boardText.isNotBlank() &&
            puzzleText.length <= MAX_SAVED_PAYLOAD_LENGTH &&
            boardText.length <= MAX_SAVED_PAYLOAD_LENGTH

    private fun hasControlOrWhitespace(value: String): Boolean =
        value.any { it <= ' ' || it == '\u007f' }
}
