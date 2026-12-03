package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AppDestination
import com.example.model.FlagKind
import com.example.model.LoggedUser
import com.example.model.SubjectDescriptor
import com.example.ui.theme.LocalPortalColors
import java.io.File

enum class BadgeTone {
    PRIMARY,
    SUCCESS,
    WARNING,
    DANGER,
    NEUTRAL
}

@Composable
fun PortalBadge(
    text: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier
) {
    val extended = LocalPortalColors.current
    val (bg, fg) = when (tone) {
        BadgeTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        BadgeTone.SUCCESS -> extended.successContainer to extended.success
        BadgeTone.WARNING -> extended.warningContainer to extended.warning
        BadgeTone.DANGER -> extended.dangerContainer to extended.danger
        BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.outline to extended.textMuted
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PortalTopBar(
    user: LoggedUser,
    profilePhotoPath: String?,
    unreadCount: Int,
    isDarkTheme: Boolean,
    onBrandClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onThemeToggleClick: () -> Unit,
    onProfileClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalPortalColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        BoxWithConstraints(modifier = Modifier.statusBarsPadding()) {
            val isNarrow = maxWidth < 380.dp
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isNarrow) 8.dp else 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBrandClick)
                            .padding(4.dp)
                            .testTag("brand_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isNarrow) 34.dp else 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "📚", fontSize = if (isNarrow) 16.sp else 19.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (isNarrow) "6º Ano D" else stringResource(R.string.brand_title),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isNarrow) {
                                Text(
                                    text = stringResource(R.string.brand_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 0.dp else 4.dp)
                    ) {
                        IconButton(
                            onClick = onNotificationsClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge(
                                            containerColor = extended.danger,
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = "Abrir comunicados",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = onThemeToggleClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "Alternar tema claro ou escuro",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = onProfileClick,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("user_profile_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 4.dp,
                                    end = if (isNarrow) 6.dp else 10.dp,
                                    top = 4.dp,
                                    bottom = 4.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                UserAvatarView(
                                    name = user.nome,
                                    photoPath = profilePhotoPath,
                                    size = 30.dp
                                )
                                if (!isNarrow) {
                                    Column {
                                        Text(
                                            text = user.nome,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                user.nome == com.example.model.PortalConstants.TESTER_NAME -> "Acesso Total"
                                                user.isAdmin -> "Admin"
                                                else -> "6º D"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = onLogoutClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = stringResource(R.string.logout_label),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
fun UserAvatarView(
    name: String,
    photoPath: String?,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        if (!photoPath.isNullOrBlank() && File(photoPath).exists()) {
            AsyncImage(
                model = File(photoPath),
                contentDescription = "Foto de perfil de $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

@Composable
fun SubjectIconBox(
    subject: SubjectDescriptor,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        when (subject.flag) {
            FlagKind.UK -> UkFlagCanvas(Modifier.size(width = 32.dp, height = 20.dp))
            FlagKind.SPAIN -> SpainFlagCanvas(Modifier.size(width = 32.dp, height = 20.dp))
            FlagKind.NONE -> Text(text = subject.emoji, fontSize = 22.sp)
        }
    }
}

@Composable
fun UkFlagCanvas(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier.clip(RoundedCornerShape(4.dp))
    ) {
        val w = size.width
        val h = size.height
        drawRect(color = Color(0xFF1D3F95))
        drawLine(Color.White, Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.2f)
        drawLine(Color.White, Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.2f)
        drawLine(Color(0xFFC8102E), Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.1f)
        drawLine(Color(0xFFC8102E), Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.1f)
        drawRect(Color.White, Offset(w * 0.38f, 0f), Size(w * 0.24f, h))
        drawRect(Color.White, Offset(0f, h * 0.35f), Size(w, h * 0.30f))
        drawRect(Color(0xFFC8102E), Offset(w * 0.43f, 0f), Size(w * 0.14f, h))
        drawRect(Color(0xFFC8102E), Offset(0f, h * 0.41f), Size(w, h * 0.18f))
    }
}

@Composable
fun SpainFlagCanvas(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier.clip(RoundedCornerShape(4.dp))
    ) {
        val w = size.width
        val h = size.height
        drawRect(Color(0xFFAA151B), Offset(0f, 0f), Size(w, h * 0.25f))
        drawRect(Color(0xFFF1BF00), Offset(0f, h * 0.25f), Size(w, h * 0.50f))
        drawRect(Color(0xFFAA151B), Offset(0f, h * 0.75f), Size(w, h * 0.25f))
    }
}

@Composable
fun PortalBottomNavigation(
    currentDestination: AppDestination,
    unreadDirectMessagesCount: Int,
    isAdmin: Boolean,
    onNavigate: (AppDestination) -> Unit
) {
    val extended = LocalPortalColors.current
    val items = buildNavigationDestinations(isAdmin)
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = Modifier.navigationBarsPadding()
    ) {
        items.forEach { dest ->
            val selected = currentDestination == dest
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                icon = {
                    val iconVector = when (dest) {
                        AppDestination.INICIO -> Icons.Filled.Home
                        AppDestination.ESTUDOS -> Icons.Filled.MenuBook
                        AppDestination.MENSAGENS -> Icons.AutoMirrored.Filled.Chat
                        AppDestination.ADMIN -> Icons.Filled.BarChart
                    }
                    if (dest == AppDestination.MENSAGENS && unreadDirectMessagesCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = extended.danger,
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        text = if (unreadDirectMessagesCount > 9) "9+" else unreadDirectMessagesCount.toString(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        ) {
                            Icon(iconVector, contentDescription = destinationLabel(dest))
                        }
                    } else {
                        Icon(iconVector, contentDescription = destinationLabel(dest))
                    }
                },
                label = {
                    Text(
                        text = destinationShortLabel(dest),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}

@Composable
fun PortalSideNavigationRail(
    currentDestination: AppDestination,
    unreadDirectMessagesCount: Int,
    isAdmin: Boolean,
    onNavigate: (AppDestination) -> Unit
) {
    val extended = LocalPortalColors.current
    val items = buildNavigationDestinations(isAdmin)
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        items.forEach { dest ->
            val selected = currentDestination == dest
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                icon = {
                    val iconVector = when (dest) {
                        AppDestination.INICIO -> Icons.Filled.Home
                        AppDestination.ESTUDOS -> Icons.Filled.MenuBook
                        AppDestination.MENSAGENS -> Icons.AutoMirrored.Filled.Chat
                        AppDestination.ADMIN -> Icons.Filled.BarChart
                    }
                    if (dest == AppDestination.MENSAGENS && unreadDirectMessagesCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = extended.danger,
                                    contentColor = Color.White
                                ) {
                                    Text(
                                        text = if (unreadDirectMessagesCount > 9) "9+" else unreadDirectMessagesCount.toString(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        ) {
                            Icon(iconVector, contentDescription = destinationLabel(dest))
                        }
                    } else {
                        Icon(iconVector, contentDescription = destinationLabel(dest))
                    }
                },
                label = { Text(destinationShortLabel(dest), maxLines = 1) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}

private fun buildNavigationDestinations(isAdmin: Boolean): List<AppDestination> = buildList {
    add(AppDestination.INICIO)
    add(AppDestination.ESTUDOS)
    add(AppDestination.MENSAGENS)
    if (isAdmin) add(AppDestination.ADMIN)
}

fun destinationLabel(dest: AppDestination): String = when (dest) {
    AppDestination.INICIO -> "Início & Mural"
    AppDestination.ESTUDOS -> "Estudos & Bimestres"
    AppDestination.MENSAGENS -> "Mensagens Diretas"
    AppDestination.ADMIN -> "Painel Gestão"
}

fun destinationShortLabel(dest: AppDestination): String = when (dest) {
    AppDestination.INICIO -> "Início"
    AppDestination.ESTUDOS -> "Estudos"
    AppDestination.MENSAGENS -> "Mensagens"
    AppDestination.ADMIN -> "Gestão"
}
