package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.HolidayDisplayItem
import com.example.model.HolidayTiming
import com.example.model.LoggedUser
import com.example.model.NoticeCategory
import com.example.model.NoticeItem
import com.example.model.PortalConstants
import com.example.ui.components.BadgeTone
import com.example.ui.components.PortalBadge
import com.example.ui.theme.LocalPortalColors
import java.io.File

@Composable
fun HomeDashboardScreen(
    user: LoggedUser,
    notices: List<NoticeItem>,
    holidays: List<HolidayDisplayItem>,
    isExpandedWidth: Boolean,
    isPublishingNotice: Boolean,
    isCloudSyncActive: Boolean,
    onOpenCloudLink: () -> Unit,
    onPublishNotice: (String, String, String, String, Uri?, () -> Unit) -> Unit,
    onDeleteNotice: (String) -> Unit
) {
    val canPublish = user.isAdmin || user.nome.equals("Walber", ignoreCase = true)
    var noticeToDelete by remember { mutableStateOf<NoticeItem?>(null) }

    if (noticeToDelete != null) {
        AlertDialog(
            onDismissRequest = { noticeToDelete = null },
            title = { Text("Remover comunicado") },
            text = { Text("Deseja realmente remover este comunicado?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        noticeToDelete?.let { onDeleteNotice(it.id) }
                        noticeToDelete = null
                    }
                ) {
                    Text("Excluir", color = LocalPortalColors.current.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { noticeToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (isExpandedWidth) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1.45f),
                contentPadding = PaddingValues(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    WelcomeBannerCard(
                        userName = user.nome,
                        isCloudSyncActive = isCloudSyncActive,
                        onOpenCloudLink = onOpenCloudLink
                    )
                }
                if (canPublish) {
                    item {
                        NoticePublisherCard(
                            isPublishing = isPublishingNotice,
                            onPublish = onPublishNotice
                        )
                    }
                }
                if (notices.isEmpty()) {
                    item { EmptyNoticesCard() }
                } else {
                    items(notices.size, key = { notices[it].id }) { idx ->
                        NoticeItemCard(
                            notice = notices[idx],
                            canDelete = user.isAdmin,
                            onDeleteClick = { noticeToDelete = notices[idx] }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { SchoolAgendaCard() }
                item { HolidaysCalendarCard(holidays) }
                item { MasterStudyTipCard() }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                WelcomeBannerCard(
                    userName = user.nome,
                    isCloudSyncActive = isCloudSyncActive,
                    onOpenCloudLink = onOpenCloudLink
                )
            }
            if (canPublish) {
                item {
                    NoticePublisherCard(
                        isPublishing = isPublishingNotice,
                        onPublish = onPublishNotice
                    )
                }
            }
            if (notices.isEmpty()) {
                item { EmptyNoticesCard() }
            } else {
                items(notices.size, key = { notices[it].id }) { idx ->
                    NoticeItemCard(
                        notice = notices[idx],
                        canDelete = user.isAdmin,
                        onDeleteClick = { noticeToDelete = notices[idx] }
                    )
                }
            }
            item { SchoolAgendaCard() }
            item { HolidaysCalendarCard(holidays) }
            item { MasterStudyTipCard() }
        }
    }
}

@Composable
private fun WelcomeBannerCard(
    userName: String,
    isCloudSyncActive: Boolean,
    onOpenCloudLink: () -> Unit
) {
    val extended = LocalPortalColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, extended.primaryBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Olá, $userName! 👋",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.home_welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isCloudSyncActive) extended.successContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (isCloudSyncActive) extended.success else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCloudSyncActive) {
                            "Nuvem ativa · Mural, tarefas e progresso sincronizados"
                        } else {
                            "Modo local · Vincule o Google para sincronizar na nuvem"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCloudSyncActive) extended.success else extended.textMuted,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isCloudSyncActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = onOpenCloudLink,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("home_link_cloud_button")
                        ) {
                            Text("Vincular", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun NoticePublisherCard(
    isPublishing: Boolean,
    onPublish: (String, String, String, String, Uri?, () -> Unit) -> Unit
) {
    val extended = LocalPortalColors.current
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NoticeCategory.AVISO.label) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var recipient by remember { mutableStateOf("todos") }
    var recipientExpanded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var attachmentUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) attachmentUri = uri
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.publish_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Título do Comunicado") },
                placeholder = { Text("Ex: Lembrete da Prova de Ciências") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_title_input")
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackDropdowns = maxWidth < 360.dp
                if (stackDropdowns) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = category,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Categoria") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false }
                            ) {
                                NoticeCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            category = cat.label
                                            categoryExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = recipientExpanded,
                            onExpandedChange = { recipientExpanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = if (recipient == "todos") "Toda a Turma 6º D" else recipient,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Destinatário") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = recipientExpanded) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = recipientExpanded,
                                onDismissRequest = { recipientExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Toda a Turma 6º D") },
                                    onClick = {
                                        recipient = "todos"
                                        recipientExpanded = false
                                    }
                                )
                                PortalConstants.ALUNOS.forEach { student ->
                                    DropdownMenuItem(
                                        text = { Text(student) },
                                        onClick = {
                                            recipient = student
                                            recipientExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = categoryExpanded,
                            onExpandedChange = { categoryExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = category,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Categoria") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = categoryExpanded,
                                onDismissRequest = { categoryExpanded = false }
                            ) {
                                NoticeCategory.entries.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.label) },
                                        onClick = {
                                            category = cat.label
                                            categoryExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = recipientExpanded,
                            onExpandedChange = { recipientExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = if (recipient == "todos") "Toda a Turma 6º D" else recipient,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Destinatário") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = recipientExpanded) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = recipientExpanded,
                                onDismissRequest = { recipientExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Toda a Turma 6º D") },
                                    onClick = {
                                        recipient = "todos"
                                        recipientExpanded = false
                                    }
                                )
                                PortalConstants.ALUNOS.forEach { student ->
                                    DropdownMenuItem(
                                        text = { Text(student) },
                                        onClick = {
                                            recipient = student
                                            recipientExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Mensagem do Comunicado") },
                placeholder = { Text("Escreva a mensagem clara para os alunos...") },
                minLines = 3,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_message_input")
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (attachmentUri == null) "Anexar foto" else "Foto selecionada")
                    }
                    if (attachmentUri != null) {
                        IconButton(onClick = { attachmentUri = null }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remover anexo",
                                tint = extended.textMuted
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        onPublish(title, category, recipient, message, attachmentUri) {
                            title = ""
                            message = ""
                            attachmentUri = null
                            recipient = "todos"
                            category = NoticeCategory.AVISO.label
                        }
                    },
                    enabled = !isPublishing,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("publish_submit_button")
                ) {
                    Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPublishing) "Publicando..." else stringResource(R.string.publish_cta))
                }
            }
        }
    }
}

@Composable
private fun EmptyNoticesCard() {
    val extended = LocalPortalColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "📭", fontSize = 32.sp)
            Text(
                text = stringResource(R.string.notices_empty),
                style = MaterialTheme.typography.titleSmall,
                color = extended.textMuted
            )
        }
    }
}

@Composable
private fun NoticeItemCard(
    notice: NoticeItem,
    canDelete: Boolean,
    onDeleteClick: () -> Unit
) {
    val extended = LocalPortalColors.current
    val badgeTone = when (notice.tipo) {
        "Tarefa" -> BadgeTone.WARNING
        "Avaliação" -> BadgeTone.DANGER
        else -> BadgeTone.PRIMARY
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PortalBadge(text = notice.tipo.ifBlank { "Aviso" }, tone = badgeTone)
                Text(
                    text = notice.data,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textMuted
                )
            }

            Text(
                text = notice.titulo,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = notice.texto,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val localFile = notice.imagemPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
            val imageModel: Any? = localFile ?: notice.imageUrl?.takeIf { it.startsWith("https://") }
            if (imageModel != null) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = "Anexo do comunicado ${notice.titulo}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val scopeText = if (notice.destino == "todos") "Turma 6º D" else "Exclusivo para ${notice.destino}"
                Text(
                    text = "Por ${notice.autor} · $scopeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textMuted
                )
                if (canDelete) {
                    TextButton(onClick = onDeleteClick) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = extended.danger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Excluir", color = extended.danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolAgendaCard() {
    val extended = LocalPortalColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Event, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.agenda_title), style = MaterialTheme.typography.titleMedium)
                }
                PortalBadge(text = "2026", tone = BadgeTone.PRIMARY)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            PortalConstants.REUNIOES_ESCOLARES.forEach { meeting ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extended.inputBackground,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = meeting.titulo,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "🗓️ ${meeting.data} às ${meeting.horario}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HolidaysCalendarCard(holidays: List<HolidayDisplayItem>) {
    val extended = LocalPortalColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🏛️ ${stringResource(R.string.holidays_title)}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.holidays_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textMuted
                    )
                }
                PortalBadge(text = "2026", tone = BadgeTone.SUCCESS)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            holidays.forEach { holiday ->
                val isPassed = holiday.timing == HolidayTiming.PASSED
                val bgColor = when (holiday.timing) {
                    HolidayTiming.TODAY -> MaterialTheme.colorScheme.primaryContainer
                    HolidayTiming.NEXT_UPCOMING -> extended.successContainer
                    HolidayTiming.UPCOMING -> MaterialTheme.colorScheme.surface
                    HolidayTiming.PASSED -> extended.inputBackground
                }
                val borderColor = when (holiday.timing) {
                    HolidayTiming.TODAY -> MaterialTheme.colorScheme.primary
                    HolidayTiming.NEXT_UPCOMING -> extended.success
                    HolidayTiming.UPCOMING -> extended.primaryBorder
                    HolidayTiming.PASSED -> MaterialTheme.colorScheme.outline
                }
                val (badgeLabel, badgeTone) = when (holiday.timing) {
                    HolidayTiming.PASSED -> "Já passou (${holiday.diffDays}d atrás) ✔" to BadgeTone.NEUTRAL
                    HolidayTiming.TODAY -> "É HOJE! 🎈" to BadgeTone.PRIMARY
                    HolidayTiming.NEXT_UPCOMING -> {
                        val unit = if (holiday.diffDays == 1L) "dia" else "dias"
                        "Próximo Feriado ⏳ (em ${holiday.diffDays} $unit)" to BadgeTone.SUCCESS
                    }
                    HolidayTiming.UPCOMING -> "Em ${holiday.diffDays} dias" to BadgeTone.PRIMARY
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isPassed) 0.54f else 1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = holiday.nome,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            PortalBadge(text = badgeLabel, tone = badgeTone)
                        }
                        Text(
                            text = "🗓️ ${holiday.data}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = holiday.observacao,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterStudyTipCard() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = stringResource(R.string.master_tip_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Text(
                text = stringResource(R.string.master_tip_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
