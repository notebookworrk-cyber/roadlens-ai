package ai.roadlens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import ai.roadlens.ui.RoadLensNavGraph
import ai.roadlens.ui.theme.RoadLensTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as RoadLensApp
        setContent {
            RoadLensTheme {
                RoadLensNavGraph(
                    sessionRepository = app.sessionRepository,
                    settingsRepository = app.settingsRepository,
                    modelStatusProvider = app.modelStatusProvider
                )
            }
        }
    }
}
