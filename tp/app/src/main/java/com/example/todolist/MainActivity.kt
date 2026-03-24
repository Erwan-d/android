package com.example.todolist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.room.Room
import com.example.todolist.data.AppDatabase
import com.example.todolist.data.Task
import com.example.todolist.data.TaskDao
import com.example.todolist.ui.theme.ToDoListTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "tasks-db")
            .fallbackToDestructiveMigration()
            .build()
        val taskDao = db.taskDao()

        enableEdgeToEdge()
        setContent {
            ToDoListTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    TodoScreen(taskDao, Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(taskDao: TaskDao, modifier: Modifier = Modifier) {
    val tasks by taskDao.getAllTasks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    // États du formulaire
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf("Date") }
    var editingTask by remember { mutableStateOf<Task?>(null) }


    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()

    // filtrage et tri
    val displayTasks = tasks
        .filter { it.title.contains(searchQuery, ignoreCase = true) }
        .let { list ->
            when (sortOrder) {
                "Titre" -> list.sortedBy { it.title.lowercase() }
                "Date" -> list.sortedBy { it.dueDate }
                "Statut" -> list.sortedBy { it.isCompleted }
                else -> list.sortedByDescending { it.id }
            }
        }

    // calendrier
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selectedDate = datePickerState.selectedDateMillis
                    if (selectedDate != null) {
                        // On formate en AAAA/MM/JJ pour un tri parfait
                        val sdf = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.getDefault())
                        dueDate = sdf.format(java.util.Date(selectedDate))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = if (editingTask == null) "🚀 Nouvelle tâche" else "📝 Modifier la tâche",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(8.dp))

        // Champ Titre
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Titre") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(8.dp))

        // --- CHAMP DATE
        OutlinedTextField(
            value = dueDate,
            onValueChange = { },
            label = { Text("Date d'échéance") },
            modifier = Modifier.fillMaxWidth(),
            readOnly = true, // L'utilisateur ne peut pas taper au clavier
            placeholder = { Text("Cliquer sur l'icône ->") },
            trailingIcon = {
                // Utilisation de EditCalendar (Solution 1)
                IconButton(onClick = { showDatePicker = true }) {
                    Icon(
                        imageVector = Icons.Default.EditCalendar,
                        contentDescription = "Ouvrir le calendrier"
                    )
                }
            }
        )

        Button(
            onClick = {
                if (title.isNotBlank()) {
                    scope.launch {
                        if (editingTask == null) {
                            taskDao.insertTask(Task(title = title, description = "", dueDate = dueDate))
                        } else {
                            taskDao.updateTask(editingTask!!.copy(title = title, dueDate = dueDate))
                            editingTask = null
                        }
                        title = ""; dueDate = ""
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        ) {
            Text(if (editingTask == null) "Ajouter la tâche" else "Sauvegarder les modifs")
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        // Barre de recherche
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Rechercher...") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            shape = MaterialTheme.shapes.medium,
            singleLine = true
        )

        // Boutons de tri
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tri:", style = MaterialTheme.typography.bodyMedium)
            listOf("Date", "Titre", "Statut").forEach { option ->
                FilterChip(
                    selected = (sortOrder == option),
                    onClick = { sortOrder = option },
                    label = { Text(option) }
                )
            }
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(displayTasks, key = { it.id }) { task ->
                TaskItem(
                    task = task,
                    onToggle = { isChecked ->
                        scope.launch { taskDao.updateTask(task.copy(isCompleted = isChecked)) }
                    },
                    onDelete = {
                        scope.launch { taskDao.deleteTask(task) }
                    },
                    onEdit = {
                        editingTask = task
                        title = task.title
                        dueDate = task.dueDate
                    }
                )
            }
        }
    }
}

@Composable
fun TaskItem(task: Task, onToggle: (Boolean) -> Unit, onDelete: () -> Unit, onEdit: () -> Unit) {

    val cardColor = if (task.isCompleted) Color(0xFFE8F5E9) else Color(0xFFE3F2FD)
    val borderColor = if (task.isCompleted) Color(0xFF4CAF50) else Color(0xFF2196F3)

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = task.isCompleted, onCheckedChange = onToggle)

            Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.isCompleted) Color.Gray else Color.Unspecified
                )
                if (task.dueDate.isNotBlank()) {
                    Text(text = "📅 ${task.dueDate}", style = MaterialTheme.typography.bodySmall)
                }
            }

            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Éditer", tint = Color.DarkGray)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = Color(0xFFD32F2F))
            }
        }
    }
}