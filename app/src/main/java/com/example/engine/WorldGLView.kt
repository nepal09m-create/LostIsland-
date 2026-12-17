package com.example.engine

import android.opengl.GLSurfaceView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.GameState

@Composable
fun WorldGLView(
    simulation: WorldSimulation,
    stateProvider: () -> GameState,
    onTickEvents: (Float, List<WorldEvent>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glSurfaceView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
            preserveEGLContextOnPause = true
            setRenderer(GLWorldRenderer(simulation, stateProvider, onTickEvents))
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(glSurfaceView) {
        runCatching { glSurfaceView.onResume() }
        onDispose {
            simulation.inputMoveX = 0f
            simulation.inputMoveY = 0f
            runCatching { glSurfaceView.onPause() }
        }
    }

    AndroidView(
        factory = { glSurfaceView },
        modifier = modifier
            .fillMaxSize()
            .pointerInput(simulation) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    simulation.camYaw = (simulation.camYaw - dragAmount.x * 0.25f) % 360f
                    simulation.camPitch = (simulation.camPitch + dragAmount.y * 0.16f).coerceIn(10f, 62f)
                }
            }
    )
}
