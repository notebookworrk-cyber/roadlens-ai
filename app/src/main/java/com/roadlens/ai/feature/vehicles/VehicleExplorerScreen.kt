package com.roadlens.ai.feature.vehicles

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.Icon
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
import com.roadlens.ai.ui.theme.RoadLensSurfaceVariant
import com.roadlens.ai.util.formatPercent

@Composable
fun VehicleExplorerScreen(
    sessionId: String,
    onBack: () -> Unit,
    onOpenVehicle: (Int) -> Unit,
) {
    val container = rememberAppContainer()
    val viewModel: VehiclesViewModel = viewModel(key = "explorer-$sessionId") {
        VehiclesViewModel(container, sessionId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    ScreenBackground {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            RoadLensTopBar(
                title = "Vehicle Explorer",
                subtitle = state.session?.let {
                    "${it.vehicleCount} vehicles | ${it.framesProcessed} frames"
                } ?: "Loading session",
                onBack = onBack,
            )

            val vehicles = state.session?.vehicles.orEmpty()
            if (vehicles.isEmpty()) {
                EmptyState(
                    title = if (state.loading) "Loading" else "No vehicles in this session",
                    message = if (state.loading) "Reading the local session store." else "Vehicles appear here after a camera or video analysis run.",
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(vehicles, key = { it.trackId }) { vehicle ->
                        VehicleCard(vehicle = vehicle, onClick = { onOpenVehicle(vehicle.trackId) })
                    }
                }
            }
        }
    }
}

@Composable
fun VehicleCard(vehicle: VehicleRecord, onClick: () -> Unit) {
    RoadLensCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VehicleThumbnail(vehicle.snapshotPath, Modifier.size(width = 88.dp, height = 66.dp))
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "#${vehicle.trackId.toString().padStart(3, '0')}  ${vehicle.className}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    StatusPill(
                        text = vehicle.plateStatus ?: "No plate",
                        color = if (vehicle.plate != null) RoadLensGreen else RoadLensMuted,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    vehicle.plate ?: "Plate not read",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (vehicle.plate != null) RoadLensAccent else RoadLensMuted,
                )
                Text(
                    "${vehicle.mainColor}  |  ${vehicle.bodyStyle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RoadLensMuted,
                )
                Text(
                    "colour confidence ${formatPercent(vehicle.colorConfidence)}  |  seen in ${vehicle.framesSeen} frames",
                    style = MaterialTheme.typography.labelSmall,
                    color = RoadLensMuted,
                )
            }
        }
    }
}

@Composable
fun VehicleThumbnail(path: String?, modifier: Modifier = Modifier) {
    val bitmap: Bitmap? = remember(path) { path?.let { BitmapFactory.decodeFile(it) } }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(RoadLensSurfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = RoadLensMuted)
        }
    }
}
