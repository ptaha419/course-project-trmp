package com.example.ecomonitorapp.ui.screens.violationCards

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ecomonitorapp.models.CardDocument
import com.example.ecomonitorapp.models.CardDocumentType
import com.example.ecomonitorapp.models.ViolationCard
import com.example.ecomonitorapp.models.ViolationStatus
import com.example.ecomonitorapp.ui.viewmodels.violationCards.CardWithReport
import com.example.ecomonitorapp.ui.viewmodels.violationCards.ViolationCardState
import com.example.ecomonitorapp.ui.viewmodels.violationCards.ViolationCardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import java.io.File
import java.io.IOException
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationCardScreen(
    vm: ViolationCardViewModel,
    cardId: Long,
    onBack: () -> Unit,
) {
    LaunchedEffect(cardId) { vm.loadCard(cardId) }
    DisposableEffect(Unit) { onDispose { vm.reset() } }

    val state by vm.stateFlow.collectAsStateWithLifecycle()
    val isInspector by vm.isInspector.collectAsStateWithLifecycle()
    val documents by vm.documents.collectAsStateWithLifecycle()
    val attachError by vm.attachError.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val onOpenDocument: (String) -> Unit = { path ->
        val file = File(path)
        if (file.exists()) {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, mimeFor(file.name))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("К карточкам") },
                modifier = Modifier.height(48.dp),
                windowInsets = WindowInsets(0.dp),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when (val s = state) {
                is ViolationCardState.Loading -> CircularProgressIndicator()
                is ViolationCardState.Error -> Text("Карточка не найдена")
                is ViolationCardState.Success -> CardContent(
                    data = s.data,
                    modifier = Modifier.fillMaxSize(),
                    isInspector = isInspector,
                    documents = documents,
                    attachError = attachError,
                    onOpenDocument = onOpenDocument,
                    onStatusChange = { newStatus -> vm.updateStatus(cardId, newStatus) },
                    onSendToInspector = { vm.sendToInspector(cardId) },
                    onAttachDocument = { type, uri -> vm.attachDocument(cardId, type, uri) },
                )
                ViolationCardState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun CardContent(
    data: CardWithReport,
    modifier: Modifier = Modifier,
    isInspector: Boolean,
    documents: List<CardDocument>,
    attachError: String?,
    onOpenDocument: (String) -> Unit,
    onSendToInspector: () -> Unit = {},
    onStatusChange: (ViolationStatus) -> Unit = {},
    onAttachDocument: (CardDocumentType, Uri) -> Unit = { _, _ -> },
) {
    val card = data.card
    val report = data.report
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val bitmap = remember(report.photo) { mutableStateOf<Bitmap?>(null) }
    var fullPhoto by remember { mutableStateOf(false) }

    LaunchedEffect(report.photo) {
        if (report.photo != null) {
            withContext(Dispatchers.IO) {
                try {
                    bitmap.value = if (report.photo.startsWith("content://")) {
                        // старые записи, где сохранился URI пикера
                        context.contentResolver.openInputStream(Uri.parse(report.photo))
                            ?.use { BitmapFactory.decodeStream(it) }
                    } else {
                        BitmapFactory.decodeFile(report.photo)
                    }
                } catch (e: SecurityException) {
                    bitmap.value = null
                } catch (e: IOException) {
                    bitmap.value = null
                }
            }
        }
    }

    val canChangeStatus = isInspector && card.status != ViolationStatus.LIQUIDATED

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // шапка с номером карточки и статусом-бейджем
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Карточка № ${card.id}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "Обращение № ${report.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusBadgeWithMenu(
                status = card.status,
                enabled = canChangeStatus,
                expanded = expanded,
                onExpandedChange = { expanded = it },
                onStatusChange = onStatusChange,
            )
        }

        // кнопка для модератора, пока карточка на рассмотрении
        if (!isInspector && card.status == ViolationStatus.UNDER_CONSIDERATION) {
            Button(
                onClick = onSendToInspector,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Направить инспектору")
            }
        }

        SectionCard("Обращение") {
            InfoRow("Тип нарушения", report.violationType.displayName)
            InfoRow("Приоритет", report.reportPriority.displayName)
            Text(
                text = report.description.ifBlank { "—" },
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        SectionCard("Приложения") {
            val geo = report.geoLoc
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Place,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Местоположение",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (geo != null)
                                "${formatCoord(geo.latitude)}, ${formatCoord(geo.longitude)}"
                            else
                                "Не указано",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            val img = bitmap.value
            when {
                report.photo != null && img != null -> Image(
                    bitmap = img.asImageBitmap(),
                    contentDescription = "Фото нарушения (нажмите, чтобы увеличить)",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { fullPhoto = true },
                )
                report.photo != null -> Text(
                    text = "Фото недоступно",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Text(
                    text = "Фото не прикреплено",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // права: смотреть могут все, прикреплять — только инспектор
        val canEditDocs = isInspector && card.status != ViolationStatus.LIQUIDATED
        val canAttachInspection = canEditDocs && card.status in listOf(
            ViolationStatus.INSPECTOR_APPOINTED,
            ViolationStatus.LIQUIDATION_PROCESS,
        )
        val canAttachLiquidation = canEditDocs && card.status == ViolationStatus.LIQUIDATION_PROCESS

        var pendingType by remember { mutableStateOf<CardDocumentType?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            val type = pendingType
            if (uri != null && type != null) onAttachDocument(type, uri)
            pendingType = null
        }

        SectionCard("Документы") {
            attachError?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            DocumentRow(
                title = CardDocumentType.INSPECTION_PROTOCOL.displayName,
                doc = documents.firstOrNull { it.type == CardDocumentType.INSPECTION_PROTOCOL },
                canAttach = canAttachInspection,
                hint = if (canEditDocs && !canAttachInspection)
                    "Станет доступен после смены статуса" else null,
                onOpen = onOpenDocument,
                onAttach = {
                    pendingType = CardDocumentType.INSPECTION_PROTOCOL
                    picker.launch("*/*")
                },
            )
            DocumentRow(
                title = CardDocumentType.LIQUIDATION_PROTOCOL.displayName,
                doc = documents.firstOrNull { it.type == CardDocumentType.LIQUIDATION_PROTOCOL },
                canAttach = canAttachLiquidation,
                hint = if (canEditDocs && !canAttachLiquidation)
                    "Будет доступен в статусе «В процессе ликвидации»" else null,
                onOpen = onOpenDocument,
                onAttach = {
                    pendingType = CardDocumentType.LIQUIDATION_PROTOCOL
                    picker.launch("*/*")
                },
            )
        }

        SectionCard("Детали карточки") {
            val verifierName = data.verifiedBy
                ?.let {
                    listOfNotNull(it.lastName, it.firstName, it.middleName)
                        .joinToString(" ")
                        .ifBlank { "неизвестен" }
                } ?: "неизвестен"
            InfoRow("Проверивший модератор", verifierName)

            // строку инспектора показываем, когда он уже назначен
            if (card.status != ViolationStatus.UNDER_CONSIDERATION &&
                card.status != ViolationStatus.SENT_TO_INSPECTOR
            ) {
                val inspectorName = data.inspectedBy
                    ?.let {
                        listOfNotNull(it.lastName, it.firstName, it.middleName)
                            .joinToString(" ")
                            .ifBlank { "неизвестен" }
                    } ?: "неизвестен"
                InfoRow("Назначенный инспектор", inspectorName)
            }
        }
    }

    if (fullPhoto && bitmap.value != null) {
        FullPhotoDialog(
            bitmap = bitmap.value!!,
            onDismiss = { fullPhoto = false },
        )
    }
}

@Composable
private fun StatusBadgeWithMenu(
    status: ViolationStatus,
    enabled: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onStatusChange: (ViolationStatus) -> Unit,
) {
    val container = statusContainerColor(status)
    val content = statusContentColor(status)

    Box {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = container,
            contentColor = content,
            modifier = if (enabled) {
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onExpandedChange(true) }
            } else {
                Modifier
            },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(
                    statusIcon(status),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    status.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = content,
                )
                if (enabled) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = "Изменить статус",
                        modifier = Modifier.rotate(if (expanded) 180f else 0f),
                    )
                }
            }
        }
        DropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { onExpandedChange(false) },
        ) {
            listOf(
                ViolationStatus.INSPECTOR_APPOINTED,
                ViolationStatus.LIQUIDATION_PROCESS,
                ViolationStatus.LIQUIDATED,
            ).forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.displayName) },
                    enabled = s != status,
                    onClick = {
                        onExpandedChange(false)
                        onStatusChange(s)
                    },
                )
            }
        }
    }
}

@Composable
private fun statusContainerColor(status: ViolationStatus): Color = when (status) {
    ViolationStatus.LIQUIDATED -> MaterialTheme.colorScheme.tertiaryContainer
    ViolationStatus.LIQUIDATION_PROCESS -> MaterialTheme.colorScheme.errorContainer
    else -> MaterialTheme.colorScheme.secondaryContainer
}

@Composable
private fun statusContentColor(status: ViolationStatus): Color = when (status) {
    ViolationStatus.LIQUIDATED -> MaterialTheme.colorScheme.onTertiaryContainer
    ViolationStatus.LIQUIDATION_PROCESS -> MaterialTheme.colorScheme.onErrorContainer
    else -> MaterialTheme.colorScheme.onSecondaryContainer
}

private fun statusIcon(status: ViolationStatus) = when (status) {
    ViolationStatus.LIQUIDATED -> Icons.Rounded.CheckCircle
    ViolationStatus.LIQUIDATION_PROCESS -> Icons.Rounded.Autorenew
    else -> Icons.Rounded.Schedule
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
    }
}

private fun formatCoord(value: Double): String =
    String.format(Locale.US, "%.5f", value)

private fun formatDateTime(dt: LocalDateTime): String {
    val javaDt = java.time.LocalDateTime.of(
        dt.year, dt.monthNumber, dt.dayOfMonth,
        dt.hour, dt.minute, dt.second,
    )
    val formatter = java.time.format.DateTimeFormatter.ofPattern(
        "d MMMM yyyy, HH:mm",
        Locale("ru"),
    )
    return javaDt.format(formatter)
}

private fun mimeFor(name: String): String =
    when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        else -> "application/octet-stream"
    }

@Composable
private fun FullPhotoDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.9f)),
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Просмотр фото",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Закрыть",
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun DocumentRow(
    title: String,
    doc: CardDocument?,
    canAttach: Boolean,
    hint: String?,
    onOpen: (String) -> Unit,
    onAttach: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            Icons.Default.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (doc != null) {
                Text(
                    doc.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.clickable { onOpen(doc.filePath) },
                )
                Text(
                    "От ${formatDateTime(doc.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    hint ?: "Не прикреплён",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (doc != null && canAttach) {
            TextButton(onClick = onAttach) { Text("Заменить") }
        }
        if (doc == null && canAttach) {
            TextButton(onClick = onAttach) { Text("Прикрепить") }
        }
    }
}