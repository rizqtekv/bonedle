package app.bonedle.feature.play

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.bonedle.engine.model.Board
import app.bonedle.engine.model.Placement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardGeometryAndDragTest {
    private val board = Board.rectangle(2, 3)
    private val geometry = BoardGeometry(board, cell = 100f, padding = 10f)

    @Test
    fun geometryMapsCellsBoundsAndPointLookups() {
        assertEquals(320f, geometry.size.width, 0.01f)
        assertEquals(220f, geometry.size.height, 0.01f)
        assertEquals(Rect(110f, 10f, 210f, 110f), geometry.cellRect(1))
        assertEquals(Rect(10f, 10f, 210f, 110f), geometry.placementRect(Placement(0, 1, 2, 5)))
        assertEquals(4, geometry.cellAt(Offset(150f, 150f)))
        assertEquals(-1, geometry.cellAt(Offset(5f, 5f)))
        assertTrue(geometry.contains(Offset(100f, 100f)))
        assertFalse(geometry.contains(Offset(400f, 100f)))
    }

    @Test
    fun snapHonorsOverlapThresholdAndOrientation() {
        // Exact align on cells (0, 1) horizontally.
        assertEquals(Placement(0, 1, 3, 6), geometry.snap(Offset(10f, 10f), horizontal = true, lead = 3, trail = 6))
        // Slight shift still > 60% overlap -> snaps.
        assertEquals(Placement(0, 1, 3, 6), geometry.snap(Offset(25f, 20f), horizontal = true, lead = 3, trail = 6))
        // Vertical placement on cells (0, 3).
        assertEquals(Placement(0, 3, 1, 4), geometry.snap(Offset(10f, 10f), horizontal = false, lead = 1, trail = 4))
        // Too far off vertically -> below 60% overlap -> null.
        assertNull(geometry.snap(Offset(10f, 55f), horizontal = true, lead = 3, trail = 6))
        // Off-board -> null.
        assertNull(geometry.snap(Offset(250f, 10f), horizontal = true, lead = 3, trail = 6))
    }

    @Test
    fun dragStateTracksActiveGhostTargetAndOverBoard() {
        val drag = DragState()
        assertFalse(drag.active)
        assertNull(drag.target)
        assertFalse(drag.overBoard)

        drag.boardOrigin = Offset(20f, 40f)
        drag.geometry = geometry
        drag.start(trayIndex = 2, fromBoard = false, horizontal = true, lead = 4, trail = 5, pointer = Offset(80f, 100f), grab = Offset(50f, 50f))
        assertTrue(drag.active)
        assertTrue(drag.overBoard)
        // ghostOnBoard = (80,100) - (50,50) - (20,40) = (10,10) -> snaps cleanly to (0, 1).
        assertEquals(Placement(0, 1, 4, 5), drag.target)

        drag.pointer = Offset(600f, 600f)
        assertFalse(drag.overBoard)
        assertNull(drag.target)

        drag.end()
        assertFalse(drag.active)
        assertNull(drag.target)
    }
}
