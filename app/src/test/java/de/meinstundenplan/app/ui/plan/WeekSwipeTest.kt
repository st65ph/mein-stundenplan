package de.meinstundenplan.app.ui.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeekSwipeTest {
    @Test fun swipesSwitchWeeksWhenAllDaysFit() {
        assertEquals(WeekSwipeDirection.NEXT, weekSwipeDirection(-100f, 5f, 72f, 0, 0))
        assertEquals(WeekSwipeDirection.PREVIOUS, weekSwipeDirection(100f, 5f, 72f, 0, 0))
    }
    @Test fun horizontalGridScrollTakesPriorityUntilEdge() {
        assertNull(weekSwipeDirection(-100f, 0f, 72f, 0, 300))
        assertNull(weekSwipeDirection(100f, 0f, 72f, 300, 300))
        assertNull(weekSwipeDirection(-100f, 0f, 72f, 150, 300))
        assertEquals(WeekSwipeDirection.NEXT, weekSwipeDirection(-100f, 0f, 72f, 300, 300))
        assertEquals(WeekSwipeDirection.PREVIOUS, weekSwipeDirection(100f, 0f, 72f, 0, 300))
    }
    @Test fun ignoresTapsSmallDragsAndPredominantlyVerticalSwipes() {
        assertNull(weekSwipeDirection(10f, 1f, 72f, 0, 0))
        assertNull(weekSwipeDirection(90f, 100f, 72f, 0, 0))
    }
}
