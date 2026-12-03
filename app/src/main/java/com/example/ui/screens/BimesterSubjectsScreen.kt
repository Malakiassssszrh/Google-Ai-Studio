package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.PortalConstants
import com.example.model.SubjectContent
import com.example.model.SubjectDescriptor
import com.example.ui.components.BadgeTone
import com.example.ui.components.PortalBadge
import com.example.ui.components.SubjectIconBox
import com.example.ui.theme.LocalPortalColors

@Composable
fun BimesterSubjectsScreen(
    bimester: Int,
    subjectsContent: Map<String, SubjectContent>,
    completedUnits: Map<Pair<String, Int>, Set<String>>,
    isLoading: Boolean,
    onSubjectClick: (String) -> Unit
) {
    if (isLoading && subjectsContent.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Carregando disciplinas do ${bimester}º Bimestre...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalPortalColors.current.textMuted
                )
            }
        }
        return
    }

    var totalUnits = 0
    var completedCount = 0
    PortalConstants.DISCIPLINAS.forEach { disc ->
        val content = subjectsContent[disc.slug]
        val units = content?.unidades.orEmpty()
        totalUnits += units.size
        val doneIds = completedUnits[disc.slug to bimester].orEmpty()
        completedCount += units.count { it.id in doneIds }
    }
    val progressFraction = if (totalUnits > 0) completedCount.toFloat() / totalUnits.toFloat() else 0f
    val percentage = (progressFraction * 100f).toInt()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 270.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            GlobalBimesterProgressCard(
                bimester = bimester,
                percentage = percentage,
                progressFraction = progressFraction,
                completedCount = completedCount,
                totalUnits = totalUnits
            )
        }

        items(PortalConstants.DISCIPLINAS, key = { it.slug }) { disc ->
            val content = subjectsContent[disc.slug]
            val units = content?.unidades.orEmpty()
            val doneIds = completedUnits[disc.slug to bimester].orEmpty()
            val doneInSubject = units.count { it.id in doneIds }
            SubjectGridCard(
                descriptor = disc,
                totalUnits = units.size,
                completedUnits = doneInSubject,
                isProvisional = content?.isProvisional ?: false,
                onClick = { onSubjectClick(disc.slug) }
            )
        }
    }
}

@Composable
private fun GlobalBimesterProgressCard(
    bimester: Int,
    percentage: Int,
    progressFraction: Float,
    completedCount: Int,
    totalUnits: Int
) {
    val extended = LocalPortalColors.current
    val animatedFraction by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320),
        label = "bimesterProgress"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PROGRESSO DO ${bimester}º BIMESTRE",
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.textMuted
                    )
                    Text(
                        text = "$percentage% Concluído",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$completedCount/$totalUnits lições",
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.textMuted
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(extended.inputBackground)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            if (percentage >= 100) extended.success else MaterialTheme.colorScheme.primary
                        )
                )
            }
        }
    }
}

@Composable
private fun SubjectGridCard(
    descriptor: SubjectDescriptor,
    totalUnits: Int,
    completedUnits: Int,
    isProvisional: Boolean,
    onClick: () -> Unit
) {
    val extended = LocalPortalColors.current
    val isComplete = totalUnits > 0 && completedUnits == totalUnits
    val (statusLabel, statusTone) = when {
        isComplete -> "Concluída ✅" to BadgeTone.SUCCESS
        completedUnits > 0 -> "Em andamento ⏳" to BadgeTone.PRIMARY
        else -> "A iniciar" to BadgeTone.NEUTRAL
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("subject_card_${descriptor.slug}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                SubjectIconBox(subject = descriptor)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PortalBadge(text = statusLabel, tone = statusTone)
                    if (isProvisional) {
                        PortalBadge(text = "Em revisão", tone = BadgeTone.WARNING)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = descriptor.nome,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (totalUnits == 1) "1 unidade de estudo" else "$totalUnits unidades didáticas",
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textMuted
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$completedUnits/$totalUnits lições concluídas",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isComplete) extended.success else extended.textMuted
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Estudar →",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
