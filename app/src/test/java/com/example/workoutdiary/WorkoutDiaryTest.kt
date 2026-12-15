package com.example.workoutdiary

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WorkoutDiaryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testWorkoutDiaryFullWorkflow() {
        val storageFile = tempFolder.newFile("test_diary.json")
        storageFile.delete()

        val diary = WorkoutDiary(storageFile)

        diary.addEntry("Жим лёжа", sets = 3, reps = 10, weight = 50.0, date = "2026-12-01", note = "Разминка/база")
        diary.addEntry("Жим лёжа", sets = 4, reps = 8, weight = 60.0, date = "2026-12-03")
        diary.addEntry("Отжимания", sets = 3, reps = 15, weight = 0.0, date = "2026-12-04")

        assertEquals(3, diary.entries.size)

        val byEx = diary.filterEntries(exercise = "жим")
        assertEquals(2, byEx.size)

        val byRange = diary.filterEntries(dateFrom = "2026-12-02", dateTo = "2026-12-04")
        assertEquals(2, byRange.size)

        val load = diary.calculateLoad(diary.entries)
        assertEquals(10, load.totalSets)
        assertEquals(107, load.totalReps)
        assertEquals(3420.0, load.totalVolume, 0.01)

        val updated = diary.editEntry(1, reps = 12)
        assertNotNull(updated)
        assertEquals(12, updated?.reps)

        assertTrue(diary.deleteEntry(3))
        assertEquals(2, diary.entries.size)

        val reloaded = WorkoutDiary(storageFile)
        assertEquals(2, reloaded.entries.size)
    }
}
