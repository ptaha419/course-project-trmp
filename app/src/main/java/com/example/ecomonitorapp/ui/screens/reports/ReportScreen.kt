package com.example.ecomonitorapp.ui.screens.reports

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ecomonitorapp.data.managers.GeoLocationManager
import com.example.ecomonitorapp.data.mappers.toPriority
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.ViolationType
import com.example.ecomonitorapp.ui.screens.map.LocationSourceDialog
import com.example.ecomonitorapp.ui.screens.map.MapPickerDialog
import com.example.ecomonitorapp.ui.viewmodels.reports.LocationPickerMode
import com.example.ecomonitorapp.ui.viewmodels.reports.ReportState
import com.example.ecomonitorapp.ui.viewmodels.reports.ReportViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    vm: ReportViewModel,
    userCity: String = "",
    openReportId: Long? = null,
    openDraftId: Long? = null,
    initialViolationType: String? = null,
    onOpenCard: (Long) -> Unit = {},
    onBack: () -> Unit,
    onBackToHome: () -> Unit,
) {
    LaunchedEffect(initialViolationType) {
        vm.onViolationTypeChange(initialViolationType)
    }

    LaunchedEffect(openReportId, openDraftId) {
        when {
            openReportId != null -> vm.loadReport(openReportId)
            openDraftId != null -> vm.loadDraft(openDraftId)
        }
    }

    LaunchedEffect(userCity) {
        if (userCity.isNotEmpty()) vm.onCityChange(userCity)
    }

    // сброс состояния при выходе
    DisposableEffect(Unit) {
        onDispose { vm.reset() }
    }

    val state by vm.stateFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state) {
        when (val s = state) {
            is ReportState.Error ->
                snackbarHostState.showSnackbar(s.message)
            is ReportState.Success -> onBack()
            ReportState.Rejected -> {
                snackbarHostState.showSnackbar("Обращение отклонено")
                onBack()
            }
            ReportState.ViolationCardCreated -> {
                val newCardId = vm.existingCardId.value
                snackbarHostState.showSnackbar("Карточка нарушения создана")
                newCardId?.let(onOpenCard) ?: onBack()
            }
            else -> Unit
        }
    }

    val isExisting = openReportId != null || openDraftId != null

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Назад") },
                modifier = Modifier.height(48.dp),
                windowInsets = WindowInsets(0.dp),
                navigationIcon = {
                    IconButton(onClick = {
                        if (isExisting) onBack()
                        else onBackToHome()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier
            .fillMaxSize()
            .padding(padding)
            .consumeWindowInsets(padding)
            .imePadding(),
            contentAlignment = Alignment.Center) {
            when (state) {
                is ReportState.Loading -> CircularProgressIndicator()
                else -> ReportForm(vm = vm, onOpenCard = onOpenCard, onBack = onBack, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

private fun copyPhotoToInternal(context: Context, uri: Uri): String? =
    try {
        val dir = File(context.filesDir, "report_photos").apply { mkdirs() }
        val file = File(dir, "${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        file.absolutePath
    } catch (e: SecurityException) {
        null
    } catch (e: IOException) {
        null
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReportForm(
    vm: ReportViewModel,
    userCity: String = "",
    onOpenCard: (Long) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val form by vm.formFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isModerator by vm.isModerator.collectAsStateWithLifecycle()

    val creatorName by vm.creatorName.collectAsStateWithLifecycle()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            val path = copyPhotoToInternal(context, it)
            if (path != null) {
                vm.onPhotoChange(path)
            } else {
                Toast.makeText(context, "Не удалось сохранить фото", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val draftSaved by vm.draftSaved.collectAsState()
    val isEditingDraft by vm.isEditingDraft.collectAsStateWithLifecycle()
    val viewOnly by vm.viewOnly.collectAsStateWithLifecycle()
    val cardId by vm.existingCardId.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            GeoLocationManager.getCurrentLocation(context) { geo ->
                vm.onGeoLocChange(geo)
            }
        } else {
            Toast.makeText(
                context,
                "Разрешите доступ к местоположению в настройках",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val pickerMode by vm.pickerMode.collectAsStateWithLifecycle()

    fun detectCurrentLocation() {
        if (GeoLocationManager.hasPermissions(context)) {
            GeoLocationManager.getCurrentLocation(context) { geo ->
                vm.onGeoLocChange(geo)
            }
        } else {
            permissionLauncher.launch(GeoLocationManager.requiredPermissions)
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard("Тип нарушения") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ViolationType.entries
                    .filter { it != ViolationType.NOT_SELECTED }
                    .forEach { type ->
                        FilterChip(
                            selected = form.violationType == type,
                            onClick = { vm.onViolationTypeChange(type.name) },
                            enabled = !viewOnly,
                            label = { Text(type.displayName) },
                        )
                    }
            }
            if (form.violationType != ViolationType.NOT_SELECTED) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "Приоритет: ${form.violationType.toPriority().displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Приоритет определяется автоматически по выбранному типу нарушения",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionCard("Описание") {
            OutlinedTextField(
                value = form.description,
                onValueChange = vm::onDescriptionChange,
                readOnly = viewOnly,
                enabled = !viewOnly,
                label = { Text("Опишите проблему") },
                isError = form.description.isNotEmpty() && !form.isDescriptionValid,
                supportingText = {
                    if (form.description.isNotEmpty() && !form.isDescriptionValid) {
                        Text("Минимум 10 символов")
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionCard("Приложения") {
            val geo = form.geoLoc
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
                    if (!viewOnly) {
                        TextButton(onClick = { vm.showLocationPicker() }) {
                            Text(if (geo != null) "Изменить" else "Указать")
                        }
                    }
                }
            }

            val photo = form.photo
            if (photo != null) {
                PhotoPreview(photo, Modifier.fillMaxWidth().height(180.dp))
                if (!viewOnly) {
                    TextButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    ) {
                        Text("Заменить фото")
                    }
                }
            } else if (viewOnly) {
                Text(
                    text = "Фото не прикреплено",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Прикрепить фото")
                }
            }
        }

        if (!viewOnly) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isEditingDraft) {
                    OutlinedButton(
                        onClick = { vm.deleteDraft(onDeleted = onBack) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Удалить")
                    }
                } else {
                    FilledTonalButton(
                        onClick = { vm.saveDraft() },
                        modifier = Modifier.weight(1f),
                    ) {
                        if (draftSaved) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Сохранено")
                        } else {
                            Text("В черновик")
                        }
                    }
                    LaunchedEffect(draftSaved) {
                        if (draftSaved) {
                            kotlinx.coroutines.delay(2000)
                            vm.resetDraftSaved()
                        }
                    }
                }
                Button(
                    onClick = vm::submit,
                    enabled = form.canSubmit,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Отправить")
                }
            }
        }

        if (viewOnly) {
            val report = vm.loadedReport.collectAsStateWithLifecycle().value

            if (cardId != null && isModerator) {
                Button(
                    onClick = { cardId?.let(onOpenCard) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Открыть карточку нарушения")
                }
            }

            SectionCard("Детали обращения") {
                report?.let {
                    val createdAtMillis = it.createdAt
                        .toInstant(TimeZone.currentSystemDefault())
                        .toEpochMilliseconds()
                    val dateFormat = remember(createdAtMillis) {
                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    }
                    InfoRow("Дата создания", dateFormat.format(Date(createdAtMillis)))
                }
                InfoRow(
                    label = "Создано пользователем",
                    value = creatorName ?: "—",
                )
                InfoRow(
                    label = "Статус обращения",
                    value = report?.status?.displayName ?: "—",
                    valueColor = statusColor(report?.status),
                )
            }

            val actionable = report != null &&
                    report.status != ReportStatus.REJECTED &&
                    report.status != ReportStatus.ACCEPTED &&
                    cardId == null
            if (actionable && isModerator) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = { vm.rejectReport() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Отклонить")
                    }
                    Button(
                        onClick = { vm.createViolationCard() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Создать карточку")
                    }
                }
            }

            val reportStatus = report?.status
            if (reportStatus == ReportStatus.DONE) {
                val isAuthor by vm.isReportAuthor.collectAsStateWithLifecycle()
                val fb by vm.savedFeedback.collectAsStateWithLifecycle()
                when {
                    isAuthor -> {
                        val rating by vm.rating.collectAsStateWithLifecycle()
                        val feedbackText by vm.feedbackText.collectAsStateWithLifecycle()
                        val feedbackSaved by vm.feedbackSaved.collectAsStateWithLifecycle()
                        RatingSection(
                            rating = rating,
                            onRatingChange = vm::onRatingChange,
                            comment = feedbackText,
                            onCommentChange = vm::onFeedbackTextChange,
                            saved = feedbackSaved,
                            onSave = vm::saveFeedback,
                        )
                    }
                    // чужое обращение с отзывом - только констатация
                    fb != null -> {
                        val saved = fb
                        FeedbackView(rating = saved?.rating ?: 0, comment = saved?.comment)
                    }
                    // чужое обращение без отзыва
                    else -> Unit
                }
            }
        }

        when (pickerMode) {
            LocationPickerMode.Choosing -> LocationSourceDialog(
                onAuto = {
                    vm.dismissLocationPicker()
                    detectCurrentLocation()
                },
                onMap = { vm.startMapPick() },
                onDismiss = { vm.dismissLocationPicker() },
            )
            LocationPickerMode.PickingOnMap -> MapPickerDialog(
                userCity = form.city,
                initialPoint = form.geoLoc,
                onConfirm = { vm.confirmPickedPoint(it) },
                onDismiss = { vm.dismissLocationPicker() },
            )
            LocationPickerMode.Hidden -> Unit
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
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
private fun RatingSection(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    comment: String,
    onCommentChange: (String) -> Unit,
    saved: Boolean,
    onSave: () -> Unit,
) {
    SectionCard("Оценка работы") {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { index ->
                val filled = index < rating
                IconButton(onClick = { if (!saved) onRatingChange(index + 1) }) {
                    Icon(
                        imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Оценка ${index + 1}",
                        // заполненные звёзды - цветом, пустые - контуром
                        tint = if (filled) Color(0xFFFFC107)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (saved) {
            Text(
                text = "Спасибо за отзыв!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (comment.isNotBlank()) {
                Text(text = comment, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            OutlinedTextField(
                value = comment,
                onValueChange = onCommentChange,
                label = { Text("Ваш отзыв о работе по обращению") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onSave,
                enabled = rating > 0,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Сохранить отзыв")
            }
        }
    }
}

@Composable
private fun FeedbackView(rating: Int, comment: String?) {
    SectionCard("Оценка работы") {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { index ->
                Icon(
                    imageVector = if (index < rating) Icons.Rounded.Star
                    else Icons.Rounded.StarBorder,
                    contentDescription = null,
                    tint = if (index < rating) Color(0xFFFFC107)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!comment.isNullOrBlank()) {
            Text(text = comment, style = MaterialTheme.typography.bodyMedium)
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

@Composable
fun StatusBadge(status: ReportStatus) {
    val (container, content, icon) = when (status) {
        ReportStatus.ACCEPTED -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.CheckCircle,
        )
        ReportStatus.REJECTED -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.Cancel,
        )
        else -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Rounded.Schedule,
        )
    }
    Surface(shape = MaterialTheme.shapes.small, color = container) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            Text(status.displayName, style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
}

@Composable
private fun statusColor(status: ReportStatus?): Color = when (status) {
    ReportStatus.ACCEPTED -> MaterialTheme.colorScheme.tertiary
    ReportStatus.REJECTED -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurface
}

@Composable
private fun PhotoPreview(path: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(path) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(path) { mutableStateOf(false) }

    LaunchedEffect(path) {
        withContext(Dispatchers.IO) {
            try {
                bitmap = path?.let {
                    if (it.startsWith("content://")) {
                        // старые записи, где сохранился URI пикера
                        context.contentResolver.openInputStream(Uri.parse(it))
                            ?.use { input -> BitmapFactory.decodeStream(input) }
                    } else {
                        BitmapFactory.decodeFile(it)
                    }
                }
                if (bitmap == null) failed = true
            } catch (e: SecurityException) {
                failed = true
            } catch (e: IOException) {
                failed = true
            }
        }
    }

    when {
        bitmap != null -> Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Фото обращения",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(MaterialTheme.shapes.medium),
        )
        failed -> Box(
            modifier = modifier.fillMaxWidth().height(120.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Фото недоступно",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        else -> Box(
            modifier = modifier.fillMaxWidth().height(120.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(24.dp))
        }
    }
}

private fun formatCoord(value: Double): String =
    String.format(Locale.US, "%.5f", value)