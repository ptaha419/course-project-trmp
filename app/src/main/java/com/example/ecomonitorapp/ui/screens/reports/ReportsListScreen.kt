package com.example.ecomonitorapp.ui.screens.reports

import androidx.compose.foundation.background
import com.example.ecomonitorapp.data.entities.ReportEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.models.ReportPriority
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.ViolationStatus
import com.example.ecomonitorapp.models.ViolationType
import com.example.ecomonitorapp.ui.screens.support.ReportFilterPanel
import com.example.ecomonitorapp.ui.screens.support.ReportSearchField
import kotlinx.coroutines.flow.Flow

@Composable
fun ReportsListScreen(
    reportsFlow: Flow<List<ReportEntity>>,
    onOpenReport: (Long) -> Unit,
    onOpenDraft: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    val repository = remember {
        ReportRepository(context = context, session = SessionManager(context))
    }
    val reports by reportsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedPriority by remember { mutableStateOf<ReportPriority?>(null) }
    var selectedViolationType by remember { mutableStateOf<ViolationType?>(null) }
    var selectedReportStatus by remember { mutableStateOf<ReportStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredReports = remember(
        reports, selectedPriority, selectedViolationType,
        selectedReportStatus, searchQuery
    ) {
        val priority = selectedPriority
        val type = selectedViolationType
        val status = selectedReportStatus
        reports
            .filter { report ->
                report.id != null &&
                        (priority == null || report.reportPriority == priority.name) &&
                        (type == null || report.violationType == type.name) &&
                        (status == null || report.status == status.name) &&
                        matchesSearch(report, searchQuery)
            }
            .sortedWith(
                compareByDescending<ReportEntity> { it.isDraft }
                    .thenByDescending { it.createdAt }
            )
    }

    val hasFilters = selectedPriority != null || selectedViolationType != null ||
            selectedReportStatus != null || searchQuery.isNotBlank()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ReportSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
            )
        }
        item {
            ReportFilterPanel(
                selectedPriority = selectedPriority,
                onPrioritySelected = { selectedPriority = it },
                selectedViolationType = selectedViolationType,
                onViolationTypeSelected = { selectedViolationType = it },
                selectedReportStatus = selectedReportStatus,
                onReportStatusSelected = { selectedReportStatus = it },
            )
        }
        item {
            Text(
                text = "Найдено: ${filteredReports.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (filteredReports.isEmpty()) {
            item { EmptyState(hasFilters) }
        }
        items(filteredReports, key = { it.id!! }) { report ->
            ReportCard(
                report = report,
                onClick = {
                    report.id?.let { id ->
                        if (report.isDraft) onOpenDraft(id) else onOpenReport(id)
                    }
                },
            )
        }
    }
}

@Composable
private fun ReportCard(
    report: ReportEntity,
    onClick: () -> Unit,
) {
    val priority = remember(report.reportPriority) {
        runCatching { ReportPriority.valueOf(report.reportPriority) }.getOrNull()
    }
    val status = remember(report.status) {
        report.status?.let { s -> runCatching { ReportStatus.valueOf(s) }.getOrNull() }
    }
    val violationType = remember(report.violationType) {
        runCatching { ViolationType.valueOf(report.violationType) }.getOrNull()
    }

    val accent = when {
        status == ReportStatus.DONE || status == ReportStatus.REJECTED ->
            Color(0xFF9E9E9E) // выполнена — серый
        priority != null -> priorityColor(priority) // иначе цвет приоритета
        else -> MaterialTheme.colorScheme.outline
    }

    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Surface(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(4.dp),
                color = accent,
            ) {}
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Обращение №${report.id}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (report.isDraft) {
                        DraftBadge()
                    } else if (status != null) {
                        StatusBadge(status)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    priority?.let {
                        Text(
                            text = it.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    violationType?.let {
                        Text(
                            text = "· ${it.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (report.description.isNotBlank()) {
                    Text(
                        text = report.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                    Text(
                        text = formatDate(report.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftBadge() {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Черновик",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyState(hasFilters: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            if (hasFilters) Icons.Default.Search else Icons.Default.Home,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (hasFilters) "Ничего не найдено" else "Обращений пока нет",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = if (hasFilters) "Попробуйте изменить фильтры или запрос"
            else "Создайте первое обращение",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun priorityColor(priority: ReportPriority): Color = when (priority) {
    ReportPriority.HIGH -> Color(0xFFB3261E) // высокий — красный
    ReportPriority.MEDIUM -> Color(0xFFD56B1C) // средний — оранжевый
    else -> Color(0xFF539A24) // низкий — зелёный
}

@Composable
private fun violationStatusColor(status: ViolationStatus): Color = when (status) {
    ViolationStatus.LIQUIDATED -> Color(0xFF9E9E9E) // выполнена — серый
    ViolationStatus.UNDER_CONSIDERATION -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.outline
}

@Composable
private fun formatDate(millis: Long): String {
    val format = remember { SimpleDateFormat("d MMMM yyyy, HH:mm", Locale.getDefault()) }
    return remember(millis) { format.format(Date(millis)) }
}

private val datePatterns = listOf("dd.MM.yyyy", "dd/MM/yyyy", "yyyy-MM-dd", "dd.MM.yy")

private fun matchesSearch(report: ReportEntity, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (report.id.toString().contains(q)) return true
    val date = Date(report.createdAt)
    return datePatterns.any { pattern ->
        SimpleDateFormat(pattern, Locale.getDefault())
            .format(date)
            .contains(q, ignoreCase = true)
    }
}