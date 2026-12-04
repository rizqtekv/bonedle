package app.bonedle.ui

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.R
import app.bonedle.billing.PlusOffer
import app.bonedle.billing.PlusState
import app.bonedle.data.game.BoardStatus
import app.bonedle.data.game.GameId
import app.bonedle.data.settings.Settings
import app.bonedle.engine.daily.DailySchedule
import app.bonedle.engine.game.Game
import app.bonedle.engine.model.Difficulty
import app.bonedle.feature.archive.ArchiveEntry
import app.bonedle.feature.archive.ArchiveScreen
import app.bonedle.feature.archive.ArchiveUiState
import app.bonedle.feature.home.DailyRow
import app.bonedle.feature.home.HomeActions
import app.bonedle.feature.home.HomeScreen
import app.bonedle.feature.home.HomeUiState
import app.bonedle.feature.play.PlayIntent
import app.bonedle.feature.play.PlayScreen
import app.bonedle.feature.play.PlayUiState
import app.bonedle.feature.play.Pose
import app.bonedle.feature.plus.PlusActions
import app.bonedle.feature.plus.PlusScreen
import app.bonedle.feature.plus.PlusUiState
import app.bonedle.feature.settings.SettingsActions
import app.bonedle.feature.settings.SettingsScreen
import app.bonedle.ui.theme.BonedleTheme
import app.bonedle.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h852dp-xxhdpi")
class UiInteractionsTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun homeScreenDispatchesDailyUnlimitedAndSettingsActions() {
        var openedDaily: GameId.Daily? = null
        var selectedDifficulty: Difficulty? = null
        var playedUnlimited = false
        var openedSettings = false
        val today = DailySchedule.dateOf(5)
        val state = HomeUiState(
            loading = false,
            today = today,
            number = 5,
            dailies = Difficulty.DAILY.map { DailyRow(GameId.Daily(5, it), BoardStatus.New) },
            streak = 4,
            unlimitedDifficulty = Difficulty.MEDIUM,
        )
        compose.setContent {
            BonedleTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                HomeScreen(
                    state = state,
                    actions = HomeActions(
                        openDaily = { id, _ -> openedDaily = id },
                        playUnlimited = { _, _ -> playedUnlimited = true },
                        selectUnlimited = { selectedDifficulty = it },
                        openSettings = { openedSettings = true },
                        howToPlay = {},
                        onTab = {},
                    ),
                )
            }
        }
        compose.onNodeWithText(context.getString(R.string.difficulty_hard)).performScrollTo().performClick()
        assertEquals(Difficulty.HARD, selectedDifficulty)

        compose.onNodeWithText(context.getString(R.string.home_play_unlimited)).performScrollTo().performClick()
        assertTrue(playedUnlimited)

        compose.onNodeWithContentDescription(context.getString(R.string.nav_settings)).performClick()
        assertTrue(openedSettings)

        compose.onNodeWithContentDescription(
            context.getString(
                R.string.home_row_description,
                context.getString(R.string.difficulty_easy),
                context.getString(R.string.home_play),
            ),
        ).performScrollTo().performClick()
        assertEquals(GameId.Daily(5, Difficulty.EASY), openedDaily)
    }

    @Test
    fun archiveScreenDispatchesOpenAndLockedPlusActions() {
        var lockedClicked = false
        var openedBoard: GameId.Daily? = null
        val entryOpen = ArchiveEntry(15, DailySchedule.dateOf(15), listOf(GameId.Daily(15, Difficulty.EASY) to BoardStatus.New), locked = false)
        val entryLocked = ArchiveEntry(1, DailySchedule.dateOf(1), listOf(GameId.Daily(1, Difficulty.MEDIUM) to BoardStatus.New), locked = true)

        compose.setContent {
            BonedleTheme(mode = ThemeMode.LIGHT, reducedMotion = true) {
                ArchiveScreen(
                    state = ArchiveUiState(entries = listOf(entryOpen, entryLocked), loading = false),
                    onOpen = { id, _ -> openedBoard = id },
                    onTab = {},
                    onLocked = { lockedClicked = true },
                )
            }
        }
        val easyDesc = "${context.getString(R.string.difficulty_easy)}, " +
            context.getString(R.string.archive_chip_description, context.getString(R.string.difficulty_easy), context.getString(R.string.status_new))
        compose.onNodeWithContentDescription(easyDesc).performClick()
        assertEquals(GameId.Daily(15, Difficulty.EASY), openedBoard)

        val lockedDesc = "${context.getString(R.string.difficulty_medium)}, ${context.getString(R.string.archive_locked_description)}"
        compose.onNodeWithContentDescription(lockedDesc).performClick()
        assertTrue(lockedClicked)
    }

    @Test
    fun plusScreenTriggersBuyAndRestore() {
        var bought = false
        var restored = false
        compose.setContent {
            BonedleTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                PlusScreen(
                    state = PlusUiState(PlusState(offer = PlusOffer("$3.99", 3_990_000L, "USD", null))),
                    actions = PlusActions(buy = { bought = true }, restore = { restored = true }, close = {}),
                )
            }
        }
        compose.onNodeWithText(context.getString(R.string.plus_buy, "$3.99")).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.plus_restore)).performScrollTo().performClick()
        assertTrue(bought)
        assertTrue(restored)
    }

    @Test
    fun settingsScreenTogglesStrictModeAndTheme() {
        var strictValue: Boolean? = null
        var pickedTheme: ThemeMode? = null
        compose.setContent {
            BonedleTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                SettingsScreen(
                    settings = Settings(),
                    actions = SettingsActions(
                        setTheme = { pickedTheme = it },
                        setSound = {},
                        setHaptics = {},
                        setHideTimer = {},
                        setStrict = { strictValue = it },
                        howToPlay = {},
                        credits = {},
                        back = {},
                    ),
                )
            }
        }
        compose.onNodeWithText(context.getString(R.string.settings_theme_light)).performScrollTo().performClick()
        assertEquals(ThemeMode.LIGHT, pickedTheme)
        compose.onNodeWithText(context.getString(R.string.settings_strict)).performScrollTo().performClick()
        assertEquals(true, strictValue)
    }

    @Test
    fun playScreenToolbarAndRestartConfirmationDispatchIntents() {
        val puzzle = DailySchedule.puzzle(1, Difficulty.EASY)
        val game = Game.start(puzzle)
        val base = PlayUiState(
            loading = false,
            id = GameId.Daily(1, Difficulty.EASY),
            game = game,
            poses = game.tray.indices.associateWith { Pose(0, game.tray[it].low, game.tray[it].high) },
            confirmRestart = false,
        )
        val intents = mutableListOf<PlayIntent>()
        compose.setContent {
            BonedleTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                PlayScreen(state = base, onIntent = { intents += it }, onBack = {}, onSolved = {})
            }
        }
        compose.onNodeWithText(context.getString(R.string.toolbar_hint)).performClick()
        assertTrue(PlayIntent.Hint in intents)
    }

    @Test
    fun playScreenRestartDialogDispatchesConfirmRestart() {
        val puzzle = DailySchedule.puzzle(1, Difficulty.EASY)
        val game = Game.start(puzzle)
        val state = PlayUiState(
            loading = false,
            id = GameId.Daily(1, Difficulty.EASY),
            game = game,
            poses = game.tray.indices.associateWith { Pose(0, game.tray[it].low, game.tray[it].high) },
            confirmRestart = true,
        )
        val intents = mutableListOf<PlayIntent>()
        compose.setContent {
            BonedleTheme(mode = ThemeMode.DARK, reducedMotion = true) {
                PlayScreen(state = state, onIntent = { intents += it }, onBack = {}, onSolved = {})
            }
        }
        compose.onNode(hasText(context.getString(R.string.restart_confirm)) and isEnabled()).performClick()
        assertTrue(PlayIntent.ConfirmRestart in intents)
    }
}
