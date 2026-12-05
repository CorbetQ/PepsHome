package fr.pepshome.app

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PlanningTest {
    private val paris = ZoneId.of("Europe/Paris")
    @Test fun springGapRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            inspectionInstant(LocalDate.parse("2026-03-29"), LocalTime.parse("02:30"), paris)
        }
    }
    @Test fun overlapUsesFirstOccurrence() {
        assertEquals(Instant.parse("2026-10-25T00:30:00Z"),
            inspectionInstant(LocalDate.parse("2026-10-25"), LocalTime.parse("02:30"), paris))
    }
}
