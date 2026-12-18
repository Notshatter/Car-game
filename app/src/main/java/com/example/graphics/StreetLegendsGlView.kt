package com.example.graphics

import android.annotation.SuppressLint
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.GameEngine

@SuppressLint("ClickableViewAccessibility")
@Composable
fun StreetLegendsGlView(
    engine: GameEngine,
    garageTouchOrbit: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(StreetLegendsRenderer(engine))
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier,
        update = { view ->
            if (garageTouchOrbit) {
                var lastX = 0f
                var lastY = 0f
                val scaleDetector = ScaleGestureDetector(
                    context,
                    object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        override fun onScale(detector: ScaleGestureDetector): Boolean {
                            engine.garageOrbitDist = (engine.garageOrbitDist / detector.scaleFactor).coerceIn(3.8f, 9.5f)
                            return true
                        }
                    }
                )
                view.setOnTouchListener { _, ev ->
                    scaleDetector.onTouchEvent(ev)
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            lastX = ev.x; lastY = ev.y
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (!scaleDetector.isInProgress) {
                                val dx = ev.x - lastX
                                val dy = ev.y - lastY
                                engine.garageOrbitYawDeg -= dx * 0.35f
                                engine.garageOrbitPitchDeg = (engine.garageOrbitPitchDeg + dy * 0.16f).coerceIn(6f, 38f)
                                lastX = ev.x; lastY = ev.y
                            }
                        }
                    }
                    true
                }
            } else {
                view.setOnTouchListener(null)
            }
        },
    )
}
