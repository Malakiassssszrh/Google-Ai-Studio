package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.SubjectContent
import com.example.ui.theme.LocalPortalColors

@Composable
fun StudiesHubScreen(
    selectedBimester: Int,
    unlockedBimesters: Set<Int>,
    bimesterContents: Map<Int, Map<String, SubjectContent>>,
    completedUnits: Map<Pair<String, Int>, Set<String>>,
    isLoading: Boolean,
    onSelectBimester: (Int) -> Unit,
    onSubjectClick: (String, Int) -> Unit
) {
    val extended = LocalPortalColors.current
    val bimesters = listOf(1, 2, 3, 4)

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(bimesters, key = { it }) { bim ->
                    val isSelected = bim == selectedBimester
                    val isLocked = bim !in unlockedBimesters
                    Surface(
                        onClick = { onSelectBimester(bim) },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            else -> extended.inputBackground
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .alpha(if (isLocked) 0.56f else 1f)
                            .testTag("bimester_chip_$bim")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else extended.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${bim}º Bim",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        BimesterSubjectsScreen(
            bimester = selectedBimester,
            subjectsContent = bimesterContents[selectedBimester].orEmpty(),
            completedUnits = completedUnits,
            isLoading = isLoading,
            onSubjectClick = { slug -> onSubjectClick(slug, selectedBimester) }
        )
    }
}
