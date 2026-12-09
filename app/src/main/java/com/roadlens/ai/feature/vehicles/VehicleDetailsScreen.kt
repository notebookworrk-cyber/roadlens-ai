package com.roadlens.ai.feature.vehicles

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roadlens.ai.data.model.VehicleRecord
import com.roadlens.ai.ui.components.EmptyState
import com.roadlens.ai.ui.components.RoadLensCard
import com.roadlens.ai.ui.components.RoadLensTopBar
import com.roadlens.ai.ui.components.ScreenBackground
import com.roadlens.ai.ui.components.StatusPill
import com.roadlens.ai.ui.rememberAppContainer
import com.roadlens.ai.ui.theme.RoadLensAccent
import com.roadlens.ai.ui.theme.RoadLensGreen
import com.roadlens.ai.ui.theme.RoadLensMuted
import com.roadlens.ai.util.formatDuration
import com.roadlens.ai.util.formatPercent

@Composable
fun VehicleDetailsScreen(
    sessionId: String,
    trackId: Int,
    onBack: () -> Unit,
) {
    val container = rememberAppContainer()
    val viewModel: VehiclesViewModel = viewModel(key = "details-$sessionId") {
        VehiclesViewModel(container, sessionId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val vehicle = state.session?.vehicles?.firstOrNull { it.trackId == trackId }

    ScreenBackground {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            RoadLensTopBar(
                title = "Vehicle #${trackId.toString().padStart(3, '0')}",
                subtitle = vehicle?.className ?: "Vehicle details",
                onBack = onBack,
            )
            if (vehicle == null) {
                EmptyState(
                    title = "Vehicle not found",
                    message = "This session may have been deleted.",
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VehicleDetailBody(vehicle)
                }
            }
        }
    }
}

@Composable
private fun VehicleDetailBody(vehicle: VehicleRecord) {
    val snapshot: Bitmap? = remember(vehicle.snapshotPath) {
        vehicle.snapshotPath?.let { BitmapFactory.decodeFile(it) }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (snapshot != null) {
            Image(
                bitmap = snapshot.asImageBitmap(),
                contentDescription = "Vehicle snapshot",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        } else {
            Text("No snapshot stored", color = RoadLensMuted)
        }
    }

    RoadLensCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Recognition", style = MaterialTheme.typography.titleMedium)
            StatusPill(
                text = vehicle.plateStatus ?: "No plate",
                color = if (vehicle.plate != null) RoadLensGreen else RoadLensMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        DetailRow("Number plate", vehicle.plate ?: "Not read")
        DetailRow("Plate status", vehicle.plateStatus ?: "No plate candidate")
        DetailRow("Format confidence", formatPercent(vehicle.plateFormatConfidence))
        DetailRow(
            "OCR confidence",
            vehicle.ocrConfidence?.let { formatPercent(it) } ?: "Not provided by OCR engine",
        )
        HorizontalDivider(Modifier.padding(vertical = 10.dp))
        DetailRow("Main colour", vehicle.mainColor)
        DetailRow("Secondary colour", vehicle.secondaryColor ?: "None detected")
        DetailRow("Metallic appearance", if (vehicle.metallic) "Likely" else "Not indicated")
        DetailRow("Colour confidence", formatPercent(vehicle.colorConfidence))
        HorizontalDivider(Modifier.padding(vertical = 10.dp))
        DetailRow("Category", vehicle.className)
        DetailRow("Body style", vehicle.bodyStyle)
        DetailRow("Detection confidence", formatPercent(vehicle.confidence))
        DetailRow("Frames seen", vehicle.framesSeen.toString())
        DetailRow("First seen", formatDuration(vehicle.firstSeenMs))
        DetailRow("Last seen", formatDuration(vehicle.lastSeenMs))
    }

    RoadLensCard(Modifier.fillMaxWidth()) {
        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            vehicle.description.ifBlank { "No description available." },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    RoadLensCard(Modifier.fillMaxWidth()) {
        Text("Evidence limits", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Plate text is OCR output validated for format only. It is not linked to an owner, address or identity. " +
                "Colour and body style are heuristic estimates from the visible pixels. Make and model are reported as unknown unless a dedicated model supports a claim.",
            style = MaterialTheme.typography.bodyMedium,
            color = RoadLensMuted,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = RoadLensMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = RoadLensAccent,
        )
    }
}
