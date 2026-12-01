package com.example.ecomonitorapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ecomonitorapp.models.UserRole
import com.example.ecomonitorapp.ui.theme.CardAllReportsContainer
import com.example.ecomonitorapp.ui.theme.CardAllReportsOn
import com.example.ecomonitorapp.ui.theme.CardMapContainer
import com.example.ecomonitorapp.ui.theme.CardMapOn
import com.example.ecomonitorapp.ui.theme.CardMyReportsContainer
import com.example.ecomonitorapp.ui.theme.CardMyReportsOn

@Composable
fun HomeScreen(
    userName: String?,
    userRole: UserRole?,
    onOpenAccount: () -> Unit,
    onOpenMap: () -> Unit,
    onCreateReport: () -> Unit,
    onOpenMyReports: () -> Unit,
    onOpenListOfReports: () -> Unit,
    onOpenListOfViolationCards: () -> Unit,
    onOpenDocs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateReport,
                icon = { Icon(Icons.Filled.Add, contentDescription = "Создать обращение") },
                text = { Text("Новое обращение") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
            ) {
                val firstName = userName?.trim()
                    ?.split(" ")
                    ?.firstOrNull { it.isNotBlank() }
                    ?: ""

                Text(
                    text = firstName?.let { "Здравствуйте, $it!" } ?: "Здравствуйте!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            ActionCard(
                title = "Карта города",
                description = "Состояние экологии, точки мониторинга",
                icon = Icons.Filled.Map,
                onClick = onOpenMap,
                containerColor = CardMapContainer,
                contentColor = CardMapOn
            )

            ActionCard(
                title = "Мои обращения",
                description = "Просмотреть мои отправленные обращения",
                icon = Icons.AutoMirrored.Filled.List,
                onClick = onOpenMyReports,
                containerColor = CardMyReportsContainer,
                contentColor = CardMyReportsOn
            )

            if (userRole == UserRole.MODERATOR) {
                ActionCard(
                    title = "Обращения",
                    description = "Просмотреть все поступившие обращения",
                    icon = Icons.Filled.Layers,
                    onClick = onOpenListOfReports,
                    containerColor = CardAllReportsContainer,
                    contentColor = CardAllReportsOn
                )
            }

            if (userRole == UserRole.MODERATOR || userRole == UserRole.INSPECTOR) {
                ActionCard(
                    title = "Карточки нарушений",
                    description = "Просмотреть созданные карточки нарушений",
                    icon = Icons.Filled.Folder,
                    onClick = onOpenListOfViolationCards,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            DocsCard(
                onOpenDocs = onOpenDocs,
            )

            Spacer(Modifier.height(56.dp))
        }
    }
}

fun roleLabel(role: UserRole): String = when (role) {
    UserRole.MODERATOR -> "Модератор"
    UserRole.INSPECTOR -> "Инспектор"
    else -> "Пользователь"
}

@Composable
private fun ActionCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = title }
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = contentColor
                )
            }

            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.7f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
fun DocsCard(onOpenDocs: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenDocs
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
            Column {
                Text("Руководство пользователя", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Как пользоваться приложением",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}