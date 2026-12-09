package ai.roadlens.ui.explorer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Vehicle Explorer (Screen 3 of the brief) — Phase 03 skeleton.
 * Vehicle cards (snapshot, track ID, plate, colour, category, confidence)
 * arrive with tracking in Phase 05 (T06). No fake cards are shown.
 */
@Composable
fun ExplorerScreen(onOpenLive: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Vehicles", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "No vehicles detected yet.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Vehicle cards appear here once tracking lands (Phase 05). " +
                "Each card will show a snapshot, tracking ID, plate, colour, " +
                "category and confidence scores.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenLive) {
            Text("Go to Live Camera")
        }
    }
}
