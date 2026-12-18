package io.github.bradley12334.lightline

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch

/** Starts the spatial app: PICO OS 6 asks [mainApp] which windows to show. */
class LightLineApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
