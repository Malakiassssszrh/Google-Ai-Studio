package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.StudentBimesterOverview
import com.example.model.StudentTaskSubmission
import com.example.ui.components.BadgeTone
import com.example.ui.components.PortalBadge
import com.example.ui.theme.LocalPortalColors

@Composable
fun AdminPanelScreen(
    students: List<StudentBimesterOverview>,
    syncedStudentNames: Set<String>,
    isCloudSyncActive: Boolean,
    isSyncingClass: Boolean,
    lastSyncedAtLabel: String?,
    searchQuery: String,
    selectedStudentName: String?,
    selectedStudentTasks: List<StudentTaskSubmission>,
    onSearchChange: (String) -> Unit,
    onRefreshCloudSync: () -> Unit,
    onExportCsv: () -> Unit,
    onViewStudentTasks: (String) -> Unit,
    onDismissStudentTasks: () -> Unit
) {
    val extended = LocalPortalColors.current
    val filtered = if (searchQuery.isBlank()) {
        students
    } else {
        val term = searchQuery.trim().lowercase()
        students.filter { it.nome.lowercase().contains(term) }
    }

    if (selectedStudentName != null) {
        StudentTasksModal(
            studentName = selectedStudentName,
            tasks = selectedStudentTasks,
            onDismiss = onDismissStudentTasks
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.admin_panel_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.admin_panel_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isCloudSyncActive) {
                                val timePart = lastSyncedAtLabel?.let { " · $it" }.orEmpty()
                                "☁️ Sincronia em nuvem ativa$timePart"
                            } else {
                                "⚠️ ${stringResource(R.string.admin_local_notice)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCloudSyncActive) extended.success else extended.warning,
                            modifier = Modifier.weight(1f)
                        )
                        if (isCloudSyncActive) {
                            IconButton(
                                onClick = onRefreshCloudSync,
                                enabled = !isSyncingClass,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_refresh_sync_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Atualizar dados da turma",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text(stringResource(R.string.admin_search_hint)) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_search_input")
                        )

                        OutlinedButton(
                            onClick = onExportCsv,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("admin_export_csv_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.admin_export_csv))
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.nome }) { student ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isSyncedInCloud = student.nome in syncedStudentNames
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "👨‍🎓 ${student.nome}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (isSyncedInCloud) {
                                PortalBadge(text = "Nuvem", tone = BadgeTone.SUCCESS)
                            }
                        }
                        OutlinedButton(
                            onClick = { onViewStudentTasks(student.nome) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("admin_view_tasks_${student.nome}")
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver Respostas", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        student.bimestersStarted.forEachIndexed { idx, started ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}º Bim",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.textMuted
                                )
                                PortalBadge(
                                    text = if (started) "Iniciou ✅" else "Não",
                                    tone = if (started) BadgeTone.SUCCESS else BadgeTone.DANGER
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentTasksModal(
    studentName: String,
    tasks: List<StudentTaskSubmission>,
    onDismiss: () -> Unit
) {
    val extended = LocalPortalColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Caderno de Tarefas · $studentName",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Fechar respostas")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(12.dp))

                if (tasks.isEmpty()) {
                    Text(
                        text = "Nenhuma tarefa enviada por $studentName até o momento.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(tasks) { task ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = extended.inputBackground,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PortalBadge(text = task.disciplinaNome, tone = BadgeTone.PRIMARY)
                                    Text(
                                        text = task.resposta,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
