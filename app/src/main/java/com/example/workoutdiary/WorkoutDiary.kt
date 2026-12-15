package com.example.workoutdiary

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlin.math.round

data class WorkoutEntry(
    val id: Int,
    var date: String,
    var exercise: String,
    var sets: Int,
    var reps: Int,
    var weight: Double = 0.0,
    var note: String = ""
) {
    val totalReps: Int
        get() = sets * reps

    val volume: Double
        get() = weight * sets * reps
}

data class LoadStats(
    val entriesCount: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolume: Double
)

data class ExerciseStat(
    val exercise: String,
    val workouts: Int,
    val totalSets: Int,
    val totalReps: Int,
    val totalVolume: Double
)

class WorkoutDiary(private val storageFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "workout_diary.json"))

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    val entries: MutableList<WorkoutEntry> = load().toMutableList()

    private fun load(): List<WorkoutEntry> {
        if (!storageFile.exists()) return emptyList()
        return try {
            val type = object : TypeToken<List<WorkoutEntry>>() {}.type
            gson.fromJson<List<WorkoutEntry>>(storageFile.readText(Charsets.UTF_8), type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save() {
        storageFile.parentFile?.mkdirs()
        storageFile.writeText(gson.toJson(entries), Charsets.UTF_8)
    }

    fun normalizeDate(dateStr: String): String {
        return try {
            LocalDate.parse(dateStr.trim(), dateFormatter).format(dateFormatter)
        } catch (e: DateTimeParseException) {
            throw IllegalArgumentException("Формат даты должен быть ГГГГ-ММ-ДД.")
        }
    }

    private fun nextId(): Int = (entries.maxOfOrNull { it.id } ?: 0) + 1

    fun addEntry(
        exercise: String,
        sets: Int,
        reps: Int,
        weight: Double = 0.0,
        date: String? = null,
        note: String = ""
    ): WorkoutEntry {
        val cleanExercise = exercise.trim()
        require(cleanExercise.isNotEmpty()) { "Название упражнения не может быть пустым." }
        require(sets > 0 && reps > 0) { "Количество подходов и повторений должно быть больше нуля." }
        require(weight >= 0) { "Вес не может быть отрицательным." }

        val normalizedDate = if (date.isNullOrBlank()) {
            LocalDate.now().format(dateFormatter)
        } else {
            normalizeDate(date)
        }

        val entry = WorkoutEntry(
            id = nextId(),
            date = normalizedDate,
            exercise = cleanExercise,
            sets = sets,
            reps = reps,
            weight = weight,
            note = note.trim()
        )
        entries.add(entry)
        save()
        return entry
    }

    fun editEntry(
        entryId: Int,
        exercise: String? = null,
        sets: Int? = null,
        reps: Int? = null,
        weight: Double? = null,
        date: String? = null,
        note: String? = null
    ): WorkoutEntry? {
        val entry = entries.find { it.id == entryId } ?: return null

        if (exercise != null) {
            val cleanEx = exercise.trim()
            require(cleanEx.isNotEmpty()) { "Название упражнения не может быть пустым." }
            entry.exercise = cleanEx
        }
        if (sets != null) {
            require(sets > 0) { "Количество подходов должно быть больше нуля." }
            entry.sets = sets
        }
        if (reps != null) {
            require(reps > 0) { "Количество повторений должно быть больше нуля." }
            entry.reps = reps
        }
        if (weight != null) {
            require(weight >= 0) { "Вес не может быть отрицательным." }
            entry.weight = weight
        }
        if (!date.isNullOrBlank()) {
            entry.date = normalizeDate(date)
        }
        if (note != null) {
            entry.note = note.trim()
        }

        save()
        return entry
    }

    fun deleteEntry(entryId: Int): Boolean {
        val removed = entries.removeAll { it.id == entryId }
        if (removed) save()
        return removed
    }

    fun filterEntries(
        exercise: String? = null,
        exactDate: String? = null,
        dateFrom: String? = null,
        dateTo: String? = null
    ): List<WorkoutEntry> {
        val query = exercise?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val normExact = exactDate?.takeIf { it.isNotBlank() }?.let { normalizeDate(it) }
        val normFrom = dateFrom?.takeIf { it.isNotBlank() }?.let { normalizeDate(it) }
        val normTo = dateTo?.takeIf { it.isNotBlank() }?.let { normalizeDate(it) }

        return entries.filter { entry ->
            val matchEx = query == null || entry.exercise.lowercase().contains(query)
            val matchExact = normExact == null || entry.date == normExact
            val matchFrom = normFrom == null || entry.date >= normFrom
            val matchTo = normTo == null || entry.date <= normTo
            matchEx && matchExact && matchFrom && matchTo
        }
    }

    fun calculateLoad(items: List<WorkoutEntry> = entries): LoadStats {
        val rawVolume = items.sumOf { it.volume }
        return LoadStats(
            entriesCount = items.size,
            totalSets = items.sumOf { it.sets },
            totalReps = items.sumOf { it.totalReps },
            totalVolume = round(rawVolume * 100.0) / 100.0
        )
    }

    fun exerciseStatistics(): List<ExerciseStat> {
        return entries
            .groupBy { it.exercise }
            .map { (name, list) ->
                val rawVolume = list.sumOf { it.volume }
                ExerciseStat(
                    exercise = name,
                    workouts = list.size,
                    totalSets = list.sumOf { it.sets },
                    totalReps = list.sumOf { it.totalReps },
                    totalVolume = round(rawVolume * 100.0) / 100.0
                )
            }
            .sortedByDescending { it.totalVolume }
    }

    fun exportCsvString(items: List<WorkoutEntry> = entries): String {
        val sb = StringBuilder()
        sb.append("\uFEFF") // UTF-8 BOM для корректного открытия в Excel
        sb.append("id,date,exercise,sets,reps,weight,total_reps,volume_kg,note\n")
        for (e in items) {
            val safeEx = "\"${e.exercise.replace("\"", "\"\"")}\""
            val safeNote = "\"${e.note.replace("\"", "\"\"")}\""
            sb.append("${e.id},${e.date},$safeEx,${e.sets},${e.reps},${e.weight},${e.totalReps},${e.volume},$safeNote\n")
        }
        return sb.toString()
    }
}
