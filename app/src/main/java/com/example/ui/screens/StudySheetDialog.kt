package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.LessonUnit
import com.example.model.PortalConstants
import com.example.model.SubjectContent
import com.example.ui.components.BadgeTone
import com.example.ui.components.PortalBadge
import com.example.ui.theme.LocalPortalColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudySheetDialog(
    subject: SubjectContent,
    completedUnitIds: Set<String>,
    quizMasteryKeys: Set<String>,
    taskDrafts: Map<String, String>,
    taskSaveStatus: Map<String, String>,
    readingFontOffset: Int,
    isSpeaking: Boolean,
    isTtsAvailable: Boolean,
    onDismiss: () -> Unit,
    onIncreaseFont: () -> Unit,
    onDecreaseFont: () -> Unit,
    onResetFont: () -> Unit,
    onToggleSpeech: () -> Unit,
    onAnswerQuiz: (unitId: String, questionIdx: Int, chosenIdx: Int, correctIdx: Int) -> Boolean,
    onUpdateTaskDraft: (unitId: String, text: String) -> Unit,
    onToggleUnitComplete: (unitId: String, completed: Boolean) -> Unit
) {
    val extended = LocalPortalColors.current
    val descriptor = PortalConstants.DISCIPLINAS.find { it.slug == subject.slug }
    val headerIcon = descriptor?.emoji?.takeIf { it.isNotBlank() } ?: "📖"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(8.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$headerIcon ${subject.nome} · ${subject.bimestre}º Bimestre",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("study_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Fechar estudo")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Accessibility Toolbar
                Surface(
                    color = extended.inputBackground,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "FONTE:",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.textMuted
                            )
                            OutlinedButton(
                                onClick = onDecreaseFont,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("A-") }
                            OutlinedButton(
                                onClick = onResetFont,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("A") }
                            OutlinedButton(
                                onClick = onIncreaseFont,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("A+") }
                        }

                        if (isTtsAvailable) {
                            Button(
                                onClick = onToggleSpeech,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    contentColor = if (isSpeaking) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                ),
                                border = if (isSpeaking) null else BorderStroke(1.dp, extended.outlineStrong),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("study_tts_button")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(if (isSpeaking) R.string.study_stop else R.string.study_listen),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    items(subject.unidades.size, key = { subject.unidades[it].id }) { index ->
                        val unit = subject.unidades[index]
                        val taskKey = "${subject.slug}|${unit.id}"
                        LessonUnitCard(
                            unit = unit,
                            unitIndex = index + 1,
                            totalUnits = subject.unidades.size,
                            subjectSlug = subject.slug,
                            isCompleted = unit.id in completedUnitIds,
                            quizMasteryKeys = quizMasteryKeys,
                            savedTaskText = taskDrafts[taskKey] ?: "",
                            taskStatusText = taskSaveStatus[taskKey],
                            readingFontOffset = readingFontOffset,
                            onAnswerQuiz = { qIdx, chosen, correct ->
                                onAnswerQuiz(unit.id, qIdx, chosen, correct)
                            },
                            onTaskChange = { text -> onUpdateTaskDraft(unit.id, text) },
                            onToggleComplete = { completed -> onToggleUnitComplete(unit.id, completed) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonUnitCard(
    unit: LessonUnit,
    unitIndex: Int,
    totalUnits: Int,
    subjectSlug: String,
    isCompleted: Boolean,
    quizMasteryKeys: Set<String>,
    savedTaskText: String,
    taskStatusText: String?,
    readingFontOffset: Int,
    onAnswerQuiz: (Int, Int, Int) -> Boolean,
    onTaskChange: (String) -> Unit,
    onToggleComplete: (Boolean) -> Unit
) {
    val extended = LocalPortalColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val fontSizeSp = (16f + readingFontOffset * 1.3f).sp
    val lineHeightSp = (26f + readingFontOffset * 1.8f).sp

    val wrongChoicesMap = remember(unit.id) { mutableStateMapOf<Int, Int?>() }
    var localTaskText by remember(unit.id, savedTaskText) {
        mutableStateOf(savedTaskText)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extended.surfaceElevated,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PortalBadge(text = "Unidade $unitIndex de $totalUnits", tone = BadgeTone.PRIMARY)
                PortalBadge(
                    text = if (isCompleted) "✅ Lição Concluída" else "⏳ Pendente",
                    tone = if (isCompleted) BadgeTone.SUCCESS else BadgeTone.WARNING
                )
            }

            Text(
                text = unit.titulo,
                style = MaterialTheme.typography.headlineSmall
            )

            // Didactic Reading Container with left accent bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extended.inputBackground, RoundedCornerShape(14.dp))
                    .drawBehind {
                        drawRect(
                            color = primaryColor,
                            topLeft = Offset.Zero,
                            size = Size(4.dp.toPx(), size.height)
                        )
                    }
                    .padding(16.dp)
            ) {
                Text(
                    text = unit.conteudo,
                    fontSize = fontSizeSp,
                    lineHeight = lineHeightSp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Quiz Section
            if (unit.perguntas.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val countLabel = if (unit.perguntas.size == 1) "1 questão" else "${unit.perguntas.size} questões"
                    Text(
                        text = "📝 Questionário de Fixação ($countLabel)",
                        style = MaterialTheme.typography.titleMedium
                    )

                    unit.perguntas.forEachIndexed { qIdx, question ->
                        val masteryKey = "$subjectSlug|${unit.id}|$qIdx"
                        val isMastered = masteryKey in quizMasteryKeys
                        val wrongIndex = wrongChoicesMap[qIdx]

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PortalBadge(text = "Q${qIdx + 1}", tone = BadgeTone.PRIMARY)
                                    Text(
                                        text = question.pergunta,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                question.opcoes.forEachIndexed { oIdx, optionText ->
                                    val isCorrectOption = oIdx == question.correta
                                    val isHighlightedCorrect = isMastered && isCorrectOption
                                    val isHighlightedWrong = !isMastered && wrongIndex == oIdx

                                    val optBg = when {
                                        isHighlightedCorrect -> extended.successContainer
                                        isHighlightedWrong -> extended.dangerContainer
                                        else -> extended.inputBackground
                                    }
                                    val optBorder = when {
                                        isHighlightedCorrect -> extended.success
                                        isHighlightedWrong -> extended.danger
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                    val optTextColor = when {
                                        isHighlightedCorrect -> extended.success
                                        isHighlightedWrong -> extended.danger
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }

                                    Surface(
                                        onClick = {
                                            if (!isMastered) {
                                                val ok = onAnswerQuiz(qIdx, oIdx, question.correta)
                                                if (ok) {
                                                    wrongChoicesMap.remove(qIdx)
                                                } else {
                                                    wrongChoicesMap[qIdx] = oIdx
                                                }
                                            }
                                        },
                                        enabled = !isMastered,
                                        shape = RoundedCornerShape(10.dp),
                                        color = optBg,
                                        border = BorderStroke(1.5.dp, optBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("quiz_opt_${unit.id}_${qIdx}_$oIdx")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${'A' + oIdx})",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isHighlightedCorrect || isHighlightedWrong) optTextColor else extended.textMuted
                                            )
                                            Text(
                                                text = optionText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isHighlightedCorrect) FontWeight.Bold else FontWeight.Normal,
                                                color = optTextColor
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(
                                    visible = isMastered || wrongIndex != null,
                                    enter = fadeIn(tween(150)),
                                    exit = fadeOut(tween(120))
                                ) {
                                    val fbBg = if (isMastered) extended.successContainer else extended.dangerContainer
                                    val fbBorder = if (isMastered) extended.successBorder else extended.dangerBorder
                                    val fbColor = if (isMastered) extended.success else extended.danger
                                    val fbMsg = if (isMastered) {
                                        "🎉 Resposta correta! Excelente raciocínio!"
                                    } else {
                                        "❌ Alternativa incorreta. Leia novamente a lição acima e tente outra opção!"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = fbBg,
                                        border = BorderStroke(1.dp, fbBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = fbMsg,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = fbColor,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Task Notebook (Caderno de Tarefas)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extended.warningContainer,
                border = BorderStroke(1.5.dp, extended.warningBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "✏️ Caderno de Tarefas:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = unit.tarefa.enunciado,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = localTaskText,
                        onValueChange = { next ->
                            localTaskText = next
                            onTaskChange(next)
                        },
                        placeholder = { Text("Digite aqui a sua resposta ou resumo explicativo...") },
                        minLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                            .testTag("task_input_${unit.id}")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${localTaskText.length} caracteres digitados",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textMuted
                        )
                        val statusDisplay = taskStatusText ?: if (localTaskText.trim().isNotEmpty()) {
                            "Rascunho salvo ✅"
                        } else {
                            "Aguardando sua resposta"
                        }
                        Text(
                            text = statusDisplay,
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.success
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Completion Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isCompleted,
                        onCheckedChange = { onToggleComplete(it) },
                        modifier = Modifier.testTag("complete_chk_${unit.id}")
                    )
                    Text(
                        text = if (isCompleted) "Lição finalizada com êxito!" else "Confirmar leitura e marcar como concluída",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onToggleComplete(!isCompleted) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCompleted) MaterialTheme.colorScheme.surface else extended.success,
                        contentColor = if (isCompleted) MaterialTheme.colorScheme.onSurface else androidx.compose.ui.graphics.Color.White
                    ),
                    border = if (isCompleted) BorderStroke(1.dp, extended.outlineStrong) else null,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("complete_btn_${unit.id}")
                ) {
                    Text(if (isCompleted) "Desmarcar" else "Concluir 🎯")
                }
            }
        }
    }
}
