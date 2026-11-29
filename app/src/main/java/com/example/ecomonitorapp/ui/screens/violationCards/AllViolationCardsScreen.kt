package com.example.ecomonitorapp.ui.screens.violationCards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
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
import androidx.room.Embedded
import androidx.room.Relation
import com.example.ecomonitorapp.data.entities.ReportEntity
import com.example.ecomonitorapp.data.entities.ViolationCardEntity
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.models.ReportPriority
import com.example.ecomonitorapp.models.ViolationStatus
import com.example.ecomonitorapp.models.ViolationType
import com.example.ecomonitorapp.ui.screens.support.ViolationCardSearchField
import com.example.ecomonitorapp.ui.screens.support.ViolationFilterPanel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.collections.emptyList

data class CardWithReportRow(
    @Embedded val card: ViolationCardEntity,
    @Relation(parentColumn = "report", entityColumn = "id")
    val report: ReportEntity
)

@Composable
fun AllViolationCardsScreen(
    isInspector: Boolean,
    onOpenCard: (Long) -> Unit,
) {
    val context = LocalContext.current
    val repository = remember {
        ReportRepository(context = context, session = SessionManager(context))
    }
    val cards by repository.observeAllCards()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedPriority by remember { mutableStateOf<ReportPriority?>(null) }
    var selectedViolationType by remember { mutableStateOf<ViolationType?>(null) }
    var selectedViolationStatus by remember { mutableStateOf<ViolationStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredCards = remember(
        cards, selectedPriority, selectedViolationType,
        selectedViolationStatus, isInspector, searchQuery,
    ) {
        val priority = selectedPriority
        val type = selectedViolationType
        val status = selectedViolationStatus
        cards
            .filter { row ->
                row.card.id != null &&
                        // инспектор видит карточку только после того, как её направили
                        (!isInspector || row.card.status != ViolationStatus.UNDER_CONSIDERATION.name) &&
                        (priority == null || row.report.reportPriority == priority.name) &&
                        (type == null || row.report.violationType == type.name) &&
                        (status == null || row.card.status == status.name) &&
                        matchesSearch(row.card, row.report, searchQuery)
            }
            .sortedWith(compareByDescending<CardWithReportRow> { it.card.createdAt })
    }

    val hasFilters = selectedPriority != null || selectedViolationType != null ||
            selectedViolationStatus != null || searchQuery.isNotBlank()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ViolationCardSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
            )
        }
        item {
            ViolationFilterPanel(
                selectedPriority = selectedPriority,
                onPrioritySelected = { selectedPriority = it },
                selectedViolationType = selectedViolationType,
                onViolationTypeSelected = { selectedViolationType = it },
                selectedViolationStatus = selectedViolationStatus,
                onViolationStatusSelected = { selectedViolationStatus = it },
            )
        }
        item {
            Text(
                text = "Найдено: ${filteredCards.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (filteredCards.isEmpty()) {
            item { EmptyState(hasFilters) }
        }
        items(filteredCards, key = { it.card.id!! }) { row ->
            ViolationCard(
                cardWithReport = row,
                onClick = { row.card.id?.let(onOpenCard) },
            )
        }
    }
}

@Composable
private fun ViolationCard(
    cardWithReport: CardWithReportRow,
    onClick: () -> Unit,
) {
    val card = cardWithReport.card
    val report = cardWithReport.report

    val status = remember(card.status) {
        runCatching { ViolationStatus.valueOf(card.status) }.getOrNull()
    }
    val priority = remember(report.reportPriority) {
        runCatching { ReportPriority.valueOf(report.reportPriority) }.getOrNull()
    }
    val violationType = remember(report.violationType) {
        runCatching { ViolationType.valueOf(report.violationType) }.getOrNull()
    }

    val accent = when {
        status == ViolationStatus.LIQUIDATED -> Color(0xFF9E9E9E) // выполнена — серый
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
                        text = "Карточка № ${card.id}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    status?.let { ViolationStatusBadge(status = it) }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent),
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

                Text(
                    text = "Обращение № ${report.id}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (report.description.isNotBlank()) {
                    Text(
                        text = report.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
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
                        text = formatDate(card.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

@Composable
private fun ViolationStatusBadge(status: ViolationStatus) {
    val color = violationStatusColor(status)
    Surface(
        shape = MaterialTheme.shapes.small,
        color = color.copy(alpha = 0.12f),
    ) {
        Text(
            text = status.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun violationStatusColor(status: ViolationStatus): Color = when (status) {
    ViolationStatus.LIQUIDATED -> Color(0xFF9E9E9E) // выполнена — серый
    ViolationStatus.UNDER_CONSIDERATION -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.outline
}

fun priorityColor(priority: ReportPriority) = when (priority) {
    ReportPriority.HIGH -> Color(0xFFB3261E)
    ReportPriority.MEDIUM -> Color(0xFFD56B1C)
    else -> Color(0xFF539A24)
}

@Composable
fun EmptyState(
    hasFilters: Boolean,
    nothingFoundText: String = "Ничего не найдено",
    nothingFoundHint: String = "Попробуйте изменить фильтры или запрос",
    emptyText: String = "Пока ничего нет",
    emptyHint: String = "Данные появятся здесь позже",
) {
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
            text = if (hasFilters) nothingFoundText else emptyText,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = if (hasFilters) nothingFoundHint else emptyHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun formatDate(millis: Long): String {
    val format = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale.getDefault())
    return format.format(Date(millis))
}

private val datePatterns = listOf("dd.MM.yyyy", "dd/MM/yyyy", "yyyy-MM-dd", "dd.MM.yy")

private fun matchesSearch(
    card: ViolationCardEntity,
    report: ReportEntity,
    query: String,
): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true

    // поиск по номеру карточки и номеру обращения
    if (card.id.toString().contains(q)) return true
    if (report.id.toString().contains(q)) return true

    // поиск по типу нарушения
    if (report.violationType.contains(q, ignoreCase = true)) return true

    // поиск по дате создания
    val date = Date(card.createdAt)
    return datePatterns.any { pattern ->
        SimpleDateFormat(pattern, Locale.getDefault())
            .format(date)
            .contains(q, ignoreCase = true)
    }
}