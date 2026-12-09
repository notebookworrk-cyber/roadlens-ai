package ai.roadlens.ui.videolab

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Video Laboratory (Screen 4 of the brief) — Phase 03 skeleton.
 * Import via the system picker is real; processing, timeline and export
 * arrive in Phase 08 (T11) once the vision engine exists. Nothing here
 * pretends to process a video.
 */
@Composable
fun VideoLabScreen() {
    var pickedVideo by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pickedVideo = uri
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Video Laboratory", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Import a video from storage and run the same detection pipeline over it.",
            style = MaterialTheme.typography.bodyMedium
        )

        Button(onClick = { picker.launch("video/*") }) {
            Text("Import video")
        }

        pickedVideo?.let { uri ->
            Text("Selected: ${uri.lastPathSegment ?: uri}", style = MaterialTheme.typography.bodySmall)
        } ?: Text("No video selected yet.", style = MaterialTheme.typography.bodySmall)

        Spacer(Modifier.height(8.dp))
        Text("Timeline", style = MaterialTheme.typography.titleMedium)
        // Disabled placeholder: the timeline appears once frames can be processed (Phase 08).
        Slider(value = 0f, onValueChange = {}, enabled = false, modifier = Modifier.fillMaxWidth())
        Text(
            "Timeline, frame inspection and annotated export arrive in Phase 08. " +
                "Processing is disabled until the vision engine is wired (Phase 04).",
            style = MaterialTheme.typography.bodySmall
        )

        Button(onClick = { /* no-op until Phase 08 */ }, enabled = false) {
            Text("Process video")
        }
        Text(
            "Detected vehicles: none yet — the detector lands in Phase 04.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
