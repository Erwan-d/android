package com.example.todolist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

        // 1. Initialisation de la base de données
        val db = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java, "tasks-db"
        ).build()
        val taskDao = db.taskDao()

        enableEdgeToEdge()
        setContent {
            ToDoListTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // 2. Appel de notre écran principal
                    TodoScreen(taskDao, Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun TodoScreen(taskDao: TaskDao, modifier: Modifier = Modifier) {
    val tasks by taskDao.getAllTasks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    // --- NOUVEAU : État pour le filtre ---
    var filterState by remember { mutableStateOf("Toutes") }
    val options = listOf("Toutes", "En cours", "Terminées")

    // --- NOUVEAU : Logique de filtrage ---
    val filteredTasks = when (filterState) {
        "En cours" -> tasks.filter { !it.isCompleted }
        "Terminées" -> tasks.filter { it.isCompleted }
        else -> tasks
    }

    Column(modifier = modifier.padding(16.dp)) {
        Text("Ma To-Do List", style = MaterialTheme.typography.headlineMedium)

        // Formulaire
        TextField(value = title, onValueChange = { title = it }, label = { Text("Titre") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        TextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                if (title.isNotBlank()) {
                    scope.launch {
                        taskDao.insertTask(Task(title = title, description = description))
                        title = ""; description = ""
                    }
                }
            },
            modifier = Modifier.align(Alignment.End).padding(vertical = 8.dp)
        ) { Text("Ajouter") }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))

        // --- SECTION FILTRES ---
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            options.forEach { text ->
                FilterChip(
                    selected = (filterState == text),
                    onClick = { filterState = text },
                    label = { Text(text) }
                )
            }
        }

        // --- LISTE FILTRÉE ---
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filteredTasks) { task ->
                TaskItem(
                    task = task,
                    onToggle = { isChecked ->
                        scope.launch { taskDao.updateTask(task.copy(isCompleted = isChecked)) }
                    },
                    onDelete = {
                        scope.launch { taskDao.deleteTask(task) }
                    }
                )
            }
        }
    }
}

@Composable
fun TaskItem(task: Task, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = task.isCompleted, onCheckedChange = onToggle)
            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                Text(text = task.title, style = MaterialTheme.typography.titleMedium)
                if (task.description.isNotBlank()) {
                    Text(text = task.description, style = MaterialTheme.typography.bodySmall)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}