package com.example.ecomonitorapp.ui.screens.map

import com.example.ecomonitorapp.R
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ecomonitorapp.data.repositories.ReportRepository
import com.example.ecomonitorapp.models.CityRepository
import com.example.ecomonitorapp.models.MapPoint
import com.example.ecomonitorapp.models.ReportPriority
import com.example.ecomonitorapp.models.ReportStatus
import com.example.ecomonitorapp.models.ViolationStatus
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker

enum class MarkerGroup(val displayName: String, val color: Color) {
    NEW("Новое обращение", Color(0xFF616161)),
    LIQUIDATED("Ликвидировано", Color(0xFF00BCD4)),
    HIGH("Высокий приоритет", Color(0xFFD32F2F)),
    MEDIUM("Средний приоритет", Color(0xFFF57C00)),
    LOW("Низкий приоритет", Color(0xFF388E3C))
}

fun markerGroup(point: MapPoint): MarkerGroup = when {
    point.cardId == null -> MarkerGroup.NEW
    point.cardStatus == ViolationStatus.LIQUIDATED -> MarkerGroup.LIQUIDATED
    point.reportPriority == ReportPriority.HIGH -> MarkerGroup.HIGH
    point.reportPriority == ReportPriority.MEDIUM -> MarkerGroup.MEDIUM
    else -> MarkerGroup.LOW
}

private fun markerColor(point: MapPoint): Color = markerGroup(point).color

@Composable
fun MapScreen(
    userCity: String,
    repository: ReportRepository,
    onCardClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val points by repository.observeMapPoints()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    // отклонённые обращения на карте не показываем вовсе
    val mapPoints = remember(points) {
        points.filter { it.reportStatus != ReportStatus.REJECTED }
    }

    var selectedGroups by remember { mutableStateOf(MarkerGroup.entries.toSet()) }

    // инициализация карты
    val map = remember {
        MapView(context).apply {
            setTileSource(
                XYTileSource(
                    "OpenStreetMap",
                    0, 19, 256, ".png",
                    arrayOf(
                        "https://a.tile.openstreetmap.fr/hot/",
                        "https://b.tile.openstreetmap.fr/hot/",
                        "https://c.tile.openstreetmap.fr/hot/"
                    ),
                    "© OpenStreetMap contributors"
                )
            )
            setMultiTouchControls(true)
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(56.136, 40.394)) // центр по умолчанию
            overlays.add(CopyrightOverlay(context))
        }
    }

    // центр выбранного города
    val cityCenter = remember(userCity) {
        CityRepository.findByName(context, userCity)
            ?.coords
            ?.let { GeoPoint(it.lat, it.lon) }
    }

    // при изменении города перемещаем центр
    LaunchedEffect(cityCenter) {
        cityCenter?.let { map.controller.animateTo(it) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            map.onDetach()
        }
    }

    // перестраиваем маркеры при изменении данных
    val clickCallback by rememberUpdatedState(onCardClick)
    // пересоздание маркеров по отфильтрованному списку
    val visiblePoints = remember(mapPoints, selectedGroups) {
        mapPoints.filter { markerGroup(it) in selectedGroups }
    }
    LaunchedEffect(visiblePoints) {
        map.overlays.removeAll { it is Marker }
        visiblePoints.forEach { point ->
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_marker_pin)!!
                .mutate() // без mutate() tint покрасит ОБЩИЙ drawable и все маркеры станут одного цвета
            drawable.setTint(markerColor(point).toArgb())

            val marker = Marker(map).apply {
                position = GeoPoint(point.latitude, point.longitude)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = drawable
                title = point.violationType.displayName
                snippet = buildString {
                    append("Приоритет: ${point.reportPriority.displayName}")
                    append("\nШирота: %.5f, Долгота: %.5f".format(point.latitude, point.longitude))
                    point.cardStatus?.let { append("\nСтатус: ${it.displayName}") }
                }
                setOnMarkerClickListener { m, _ ->
                    if (!m.isInfoWindowShown) {
                        m.showInfoWindow()
                    } else {
                        m.closeInfoWindow()
                        val cardId = point.cardId
                        if (cardId != null) clickCallback(cardId)
                        else Toast.makeText(
                            context,
                            "К этому обращению карточка ещё не создана",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    true
                }
            }
            map.overlays.add(marker)
        }
    }

    val counts by remember(mapPoints) {
        derivedStateOf { mapPoints.groupingBy { markerGroup(it) }.eachCount() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { map },
            modifier = Modifier
                .fillMaxSize()
                .testTag("map_picker")
        )
        MarkerFilterRow(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
                .zIndex(1f),
            selected = selectedGroups,
            counts = counts,
            onToggle = { group ->
                val newSet = if (group in selectedGroups) selectedGroups - group
                else selectedGroups + group
                selectedGroups = if (newSet.isEmpty()) MarkerGroup.entries.toSet() else newSet
            }
        )
    }
}

@Composable
fun MarkerFilterRow(
    selected: Set<MarkerGroup>,
    counts: Map<MarkerGroup, Int>,
    onToggle: (MarkerGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(MarkerGroup.entries) { group ->
            val isSelected = group in selected
            FilterChip(
                selected = isSelected,
                onClick = { onToggle(group) },
                label = {
                    val count = counts[group] ?: 0
                    Text(if (count > 0) "${group.displayName} · $count" else group.displayName)
                },
                leadingIcon = {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(group.color)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                }
            )
        }
    }
}