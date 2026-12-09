package ai.roadlens.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Vehicle Details (Screen 5 of the brief) — Phase 03 skeleton.
 * The full per-vehicle analysis (original crop, segmentation result,
 * plate, colour, description) arrives with Phases 05–07.
 */
@Composable
fun VehicleDetailsScreen(trackId: Int) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Vehicle #$trackId", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "No data for this vehicle yet. Detailed analysis — image crop, " +
                "segmentation result, plate, colour and description — arrives " +
                "with tracking (Phase 05) and vehicle analysis (Phase 07).",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
