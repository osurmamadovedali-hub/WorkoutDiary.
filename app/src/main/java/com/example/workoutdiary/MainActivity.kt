package com.example.workoutdiary

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    WorkoutDiaryApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDiaryApp() {
    val context = LocalContext.current
    val diary = remember { WorkoutDiary(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var editingEntry by remember { mutableStateOf<WorkoutEntry?>(null) }

    // Фильтры
    var filterExercise by remember { mutableStateOf("") }
    var filterFrom by remember { mutableStateOf("") }
    var filterTo by remember { mutableStateOf("") }
    var filterError by remember { mutableStateOf<String?>(null) }

    val filteredEntries = remember(refreshTrigger, filterExercise, filterFrom, filterTo) {
        try {
            filterError = null
            diary.filterEntries(
                exercise = filterExercise.ifBlank { null },
                dateFrom = filterFrom.ifBlank { null },
                dateTo = filterTo.ifBlank { null }
            )
        } catch (e: Exception) {
            filterError = e.message
            diary.entries.toList()
        }
    }

    val loadStats = remember(filteredEntries) { diary.calculateLoad(filteredEntries) }
    val exerciseStats = remember(refreshTrigger) { diary.exerciseStatistics() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Дневник тренировок", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        val csvData = diary.exportCsvString(filteredEntries)
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "workout_diary_export.csv")
                            putExtra(Intent.EXTRA_TEXT, csvData)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Экспорт CSV"))
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Экспорт в CSV")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.List, contentDescription = null) },
                    label = { Text("Записи") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        editingEntry = null
                        selectedTab = 1
                    },
                    icon = { Icon(Icons.Default.AddCircle, contentDescription = null) },
                    label = { Text("Добавить") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                    label = { Text("Статистика") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (selectedTab) {
                0 -> EntriesTab(
                    entries = filteredEntries,
                    stats = loadStats,
                    filterExercise = filterExercise,
                    onFilterExerciseChange = { filterExercise = it },
                    filterFrom = filterFrom,
                    onFilterFromChange = { filterFrom = it },
                    filterTo = filterTo,
                    onFilterToChange = { filterTo = it },
                    filterError = filterError,
                    onResetFilters = {
                        filterExercise = ""
                        filterFrom = ""
                        filterTo = ""
                    },
                    onEdit = { entry ->
                        editingEntry = entry
                        selectedTab = 1
                    },
                    onDelete = { id ->
                        diary.deleteEntry(id)
                        refreshTrigger++
                    }
                )
                1 -> EntryFormTab(
                    editingEntry = editingEntry,
                    onSave = { id, date, ex, sets, reps, weight, note ->
                        if (id == null) {
                            diary.addEntry(ex, sets, reps, weight, date, note)
                        } else {
                            diary.editEntry(id, ex, sets, reps, weight, date, note)
                        }
                        editingEntry = null
                        refreshTrigger++
                        selectedTab = 0
                    },
                    onCancel = {
                        editingEntry = null
                        selectedTab = 0
                    }
                )
                2 -> StatisticsTab(
                    totalStats = diary.calculateLoad(diary.entries),
                    exerciseStats = exerciseStats
                )
            }
        }
    }
}

@Composable
fun EntriesTab(
    entries: List<WorkoutEntry>,
    stats: LoadStats,
    filterExercise: String,
    onFilterExerciseChange: (String) -> Unit,
    filterFrom: String,
    onFilterFromChange: (String) -> Unit,
    filterTo: String,
    onFilterToChange: (String) -> Unit,
    filterError: String?,
    onResetFilters: () -> Unit,
    onEdit: (WorkoutEntry) -> Unit,
    onDelete: (Int) -> Unit
) {
    var showFilters by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        // Карточка суммарной нагрузки
        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Нагрузка по выборке", fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showFilters = !showFilters }) {
                        Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showFilters) "Скрыть фильтр" else "Фильтр")
                    }
                }
                Text("Записей: ${stats.entriesCount} | Подходов: ${stats.totalSets}")
                Text(
                    "Повторений: ${stats.totalReps} | Тоннаж: ${stats.totalVolume} кг",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (showFilters) {
            Card(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = filterExercise,
                        onValueChange = onFilterExerciseChange,
                        label = { Text("Поиск по упражнению") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filterFrom,
                            onValueChange = onFilterFromChange,
                            label = { Text("От (ГГГГ-ММ-ДД)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = filterTo,
                            onValueChange = onFilterToChange,
                            label = { Text("До (ГГГГ-ММ-ДД)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    filterError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = onResetFilters, modifier = Modifier.align(Alignment.End)) {
                        Text("Сбросить фильтр")
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Записей пока нет. Нажмите «Добавить» внизу.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(entries.reversed(), key = { it.id }) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "#${item.id} • ${item.date} • ${item.exercise}",
                                    fontWeight = FontWeight.Bold
                                )
                                val weightText = if (item.weight > 0) "${item.weight} кг (тоннаж: ${item.volume} кг)" else "без веса"
                                Text("${item.sets} подх. × ${item.reps} повт. (${item.totalReps}) | $weightText")
                                if (item.note.isNotEmpty()) {
                                    Text(
                                        "Заметка: ${item.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onEdit(item) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Редактировать")
                            }
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Удалить")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EntryFormTab(
    editingEntry: WorkoutEntry?,
    onSave: (id: Int?, date: String, exercise: String, sets: Int, reps: Int, weight: Double, note: String) -> Unit,
    onCancel: () -> Unit
) {
    val today = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) }

    var date by remember(editingEntry) { mutableStateOf(editingEntry?.date ?: today) }
    var exercise by remember(editingEntry) { mutableStateOf(editingEntry?.exercise ?: "") }
    var sets by remember(editingEntry) { mutableStateOf(editingEntry?.sets?.toString() ?: "") }
    var reps by remember(editingEntry) { mutableStateOf(editingEntry?.reps?.toString() ?: "") }
    var weight by remember(editingEntry) { mutableStateOf(editingEntry?.weight?.toString() ?: "") }
    var note by remember(editingEntry) { mutableStateOf(editingEntry?.note ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (editingEntry == null) "Новая тренировка" else "Редактирование #${editingEntry.id}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text("Дата (ГГГГ-ММ-ДД)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = exercise,
            onValueChange = { exercise = it },
            label = { Text("Упражнение (напр. Жим лёжа)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = sets,
                onValueChange = { sets = it },
                label = { Text("Подходы") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = reps,
                onValueChange = { reps = it },
                label = { Text("Повторения") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = weight,
                onValueChange = { weight = it },
                label = { Text("Вес, кг") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Заметка (необязательно)") },
            modifier = Modifier.fillMaxWidth()
        )

        errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (editingEntry != null) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text("Отмена")
                }
            }
            Button(
                onClick = {
                    try {
                        val s = sets.trim().toIntOrNull() ?: 0
                        val r = reps.trim().toIntOrNull() ?: 0
                        val w = weight.trim().replace(",", ".").toDoubleOrNull() ?: 0.0
                        onSave(editingEntry?.id, date, exercise, s, r, w, note)
                        errorMessage = null
                    } catch (e: Exception) {
                        errorMessage = e.message
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (editingEntry == null) "Сохранить запись" else "Обновить")
            }
        }
    }
}

@Composable
fun StatisticsTab(totalStats: LoadStats, exerciseStats: List<ExerciseStat>) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Общая статистика", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Card(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Всего записей: ${totalStats.entriesCount}")
                Text("Всего подходов: ${totalStats.totalSets}")
                Text("Всего повторений: ${totalStats.totalReps}")
                Text("Суммарный тоннаж: ${totalStats.totalVolume} кг", fontWeight = FontWeight.Bold)
            }
        }

        Text(
            "По упражнениям",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        )

        if (exerciseStats.isEmpty()) {
            Text("Данных пока нет.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(exerciseStats) { stat ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(stat.exercise, fontWeight = FontWeight.Bold)
                            Text(
                                "Записей: ${stat.workouts} | Подходов: ${stat.totalSets} | " +
                                    "Повторений: ${stat.totalReps} | Тоннаж: ${stat.totalVolume} кг"
                            )
                        }
                    }
                }
            }
        }
    }
}
