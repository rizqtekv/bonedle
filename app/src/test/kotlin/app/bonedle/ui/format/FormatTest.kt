package app.bonedle.ui.format

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.R
import app.bonedle.engine.daily.CalendarDate
import app.bonedle.engine.model.Difficulty
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class FormatTest {
    @Test
    fun formatDurationFormatsMinutesAndHoursDeterministically() {
        assertEquals("0:00", formatDuration(-500))
        assertEquals("0:05", formatDuration(5_900))
        assertEquals("2:14", formatDuration(134_000))
        assertEquals("1:02:03", formatDuration((3600 + 120 + 3) * 1000L))
    }

    @Test
    fun difficultyLabelsAndDateFormattersReturnNonBlankStrings() {
        assertEquals(R.string.difficulty_easy, difficultyLabel(Difficulty.EASY))
        assertEquals(R.string.difficulty_expert, difficultyLabel(Difficulty.EXPERT))

        val date = CalendarDate(2026, 10, 12)
        val long = formatDate(date, "EEEEMMMMd", Locale.US)
        assertTrue(long.contains("October"))
        assertTrue(formatLongDate(date).isNotBlank())
        assertTrue(formatShortDate(date).isNotBlank())

        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(formatTimeOfDay(context, 9 * 60, Locale.US).contains("9"))
    }
}
