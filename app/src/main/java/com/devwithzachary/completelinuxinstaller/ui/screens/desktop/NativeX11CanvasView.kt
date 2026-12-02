package com.devwithzachary.completelinuxinstaller.ui.screens.desktop

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopResolution
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopTouchMode
import com.devwithzachary.completelinuxinstaller.x11.IX11ServerInterface
import com.devwithzachary.completelinuxinstaller.x11.X11SurfaceView
import kotlin.math.abs

@Composable
fun NativeX11CanvasView(
    x11Server: IX11ServerInterface?,
    resolution: DesktopResolution,
    uiScalePercent: Int,
    touchMode: DesktopTouchMode,
    onSurfaceViewReady: (X11SurfaceView?) -> Unit,
    modifier: Modifier = Modifier
) {
    var surfaceView by remember { mutableStateOf<X11SurfaceView?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val currentTouchMode by rememberUpdatedState(touchMode)

    DisposableEffect(Unit) {
        onDispose {
            onSurfaceViewReady(null)
            surfaceView?.detachServer()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { canvasSize = it }
            .pointerInput(surfaceView) {
                val view = surfaceView ?: return@pointerInput
                var pressX = 0f
                var pressY = 0f
                var lastDragX = 0f
                var lastDragY = 0f
                var isMoved = false
                var isLeftDown = false
                var pressedMouseButton = 1

                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        if (changes.isEmpty()) continue
                        val primary = changes.first()

                        // Physical Mouse / Trackpad hardware events
                        if (primary.type == PointerType.Mouse) {
                            val lw = view.logicalWidth.toFloat().coerceAtLeast(1f)
                            val lh = view.logicalHeight.toFloat().coerceAtLeast(1f)
                            val vw = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val vh = canvasSize.height.toFloat().coerceAtLeast(1f)
                            val lx = (primary.position.x / vw) * lw
                            val ly = (primary.position.y / vh) * lh

                            when (event.type) {
                                PointerEventType.Move -> {
                                    view.sendPointerMove(lx, ly, false)
                                }
                                PointerEventType.Press -> {
                                    val button = when {
                                        event.buttons.isSecondaryPressed -> 3
                                        event.buttons.isTertiaryPressed -> 2
                                        else -> 1
                                    }
                                    pressedMouseButton = button
                                    view.sendPointerButton(lx, ly, button, true, false)
                                }
                                PointerEventType.Release -> {
                                    view.sendPointerButton(lx, ly, pressedMouseButton, false, false)
                                }
                                PointerEventType.Scroll -> {
                                    val scrollDelta = primary.scrollDelta
                                    view.sendScroll(-scrollDelta.x * 30f, scrollDelta.y * 30f)
                                }
                            }
                            continue
                        }

                        // Touch screen gestures
                        if (changes.size >= 2) {
                            if (event.type == PointerEventType.Move) {
                                val delta = primary.position - primary.previousPosition
                                view.sendScroll(-delta.x, -delta.y)
                                primary.consume()
                            } else if (event.type == PointerEventType.Press && changes.size == 2) {
                                view.sendPointerButton(0f, 0f, 3, true, true)
                                view.sendPointerButton(0f, 0f, 3, false, true)
                                primary.consume()
                            }
                            continue
                        }

                        if (currentTouchMode == DesktopTouchMode.TRACKPAD) {
                            when (event.type) {
                                PointerEventType.Press -> {
                                    pressX = primary.position.x
                                    pressY = primary.position.y
                                    lastDragX = primary.position.x
                                    lastDragY = primary.position.y
                                    isMoved = false
                                }
                                PointerEventType.Move -> {
                                    val dx = primary.position.x - lastDragX
                                    val dy = primary.position.y - lastDragY
                                    lastDragX = primary.position.x
                                    lastDragY = primary.position.y
                                    if (abs(primary.position.x - pressX) > 10f || abs(primary.position.y - pressY) > 10f) {
                                        isMoved = true
                                    }
                                    if (dx != 0f || dy != 0f) {
                                        view.sendPointerMove(dx, dy, true)
                                    }
                                    primary.consume()
                                }
                                PointerEventType.Release -> {
                                    if (!isMoved) {
                                        view.sendPointerButton(0f, 0f, 1, true, true)
                                        view.sendPointerButton(0f, 0f, 1, false, true)
                                    }
                                }
                            }
                        } else {
                            // Direct Touch Mode
                            val lw = view.logicalWidth.toFloat().coerceAtLeast(1f)
                            val lh = view.logicalHeight.toFloat().coerceAtLeast(1f)
                            val vw = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val vh = canvasSize.height.toFloat().coerceAtLeast(1f)
                            val lx = (primary.position.x / vw) * lw
                            val ly = (primary.position.y / vh) * lh

                            when (event.type) {
                                PointerEventType.Press -> {
                                    view.sendPointerMove(lx, ly, false)
                                    view.sendPointerButton(lx, ly, 1, true, false)
                                    isLeftDown = true
                                    primary.consume()
                                }
                                PointerEventType.Move -> {
                                    view.sendPointerMove(lx, ly, false)
                                    primary.consume()
                                }
                                PointerEventType.Release -> {
                                    if (isLeftDown) {
                                        view.sendPointerButton(lx, ly, 1, false, false)
                                        isLeftDown = false
                                    }
                                    primary.consume()
                                }
                            }
                        }
                    }
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                X11SurfaceView(ctx).apply {
                    configureResolution(
                        resolution.width,
                        resolution.height,
                        resolution.isAutomatic,
                        uiScalePercent
                    )
                    if (x11Server != null) {
                        attachServer(x11Server)
                    }
                    surfaceView = this
                    onSurfaceViewReady(this)
                }
            },
            update = { view ->
                view.configureResolution(
                    resolution.width,
                    resolution.height,
                    resolution.isAutomatic,
                    uiScalePercent
                )
                if (x11Server != null) {
                    view.attachServer(x11Server)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
