package com.devwithzachary.completelinuxinstaller.ui.screens.desktop

import android.view.HapticFeedbackConstants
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
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopResolution
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopTouchMode
import com.devwithzachary.completelinuxinstaller.x11.IX11ServerInterface
import com.devwithzachary.completelinuxinstaller.x11.X11SurfaceView

@Composable
fun NativeX11CanvasView(
    x11Server: IX11ServerInterface?,
    resolution: DesktopResolution,
    uiScalePercent: Int,
    touchMode: DesktopTouchMode,
    onSurfaceViewReady: (X11SurfaceView?) -> Unit,
    modifier: Modifier = Modifier
) {
    val hostView = LocalView.current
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
                val controller = NativeX11PointerController(
                    sink = object : X11PointerSink {
                        override fun sendPointerMove(x: Float, y: Float, relative: Boolean) {
                            view.sendPointerMove(x, y, relative)
                        }

                        override fun sendPointerButton(
                            x: Float,
                            y: Float,
                            button: Int,
                            down: Boolean,
                            relative: Boolean
                        ) {
                            view.sendPointerButton(x, y, button, down, relative)
                        }

                        override fun sendScroll(dx: Float, dy: Float) {
                            view.sendScroll(dx, dy)
                        }

                        override fun performRightClickHaptic() {
                            if (!hostView.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)) {
                                hostView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            }
                        }
                    }
                )

                fun toLogicalX(screenX: Float): Float {
                    val lw = view.logicalWidth.toFloat().coerceAtLeast(1f)
                    val vw = canvasSize.width.toFloat().coerceAtLeast(1f)
                    return (screenX / vw) * lw
                }

                fun toLogicalY(screenY: Float): Float {
                    val lh = view.logicalHeight.toFloat().coerceAtLeast(1f)
                    val vh = canvasSize.height.toFloat().coerceAtLeast(1f)
                    return (screenY / vh) * lh
                }

                var wasTwoFinger = false

                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        if (changes.isEmpty()) continue
                        val primary = changes.first()

                        // Physical Mouse / External Trackpad hardware events
                        if (primary.type == PointerType.Mouse) {
                            val lx = toLogicalX(primary.position.x)
                            val ly = toLogicalY(primary.position.y)
                            val left = event.buttons.isPrimaryPressed
                            val middle = event.buttons.isTertiaryPressed
                            val right = event.buttons.isSecondaryPressed

                            when (event.type) {
                                PointerEventType.Move, PointerEventType.Enter -> {
                                    controller.onMouseMove(lx, ly, left, middle, right)
                                    primary.consume()
                                }
                                PointerEventType.Press, PointerEventType.Release -> {
                                    controller.onMouseButtonEvent(lx, ly, left, middle, right)
                                    primary.consume()
                                }
                                PointerEventType.Scroll -> {
                                    val scrollDelta = primary.scrollDelta
                                    controller.onMouseScroll(scrollDelta.x, scrollDelta.y)
                                    primary.consume()
                                }
                            }
                            continue
                        }

                        val pressed = changes.filter { it.pressed }
                        val nowMs = System.currentTimeMillis()
                        val mode = currentTouchMode

                        if (pressed.size >= 2) {
                            val p1 = pressed[0].position
                            val p2 = pressed[1].position
                            val midX = (p1.x + p2.x) / 2f
                            val midY = (p1.y + p2.y) / 2f
                            val midLx = toLogicalX(midX)
                            val midLy = toLogicalY(midY)

                            if (!wasTwoFinger) {
                                wasTwoFinger = true
                                controller.onTwoFingerDown(midX, midY, midLx, midLy, mode, nowMs)
                            } else if (event.type == PointerEventType.Move) {
                                controller.onTwoFingerMove(midX, midY, midLx, midLy)
                            }
                            pressed.forEach { it.consume() }
                            continue
                        }

                        if (wasTwoFinger) {
                            if (pressed.isEmpty()) {
                                wasTwoFinger = false
                                controller.onAllFingersUpAfterTwoFinger(mode, nowMs)
                                changes.forEach { it.consume() }
                            }
                            continue
                        }

                        val lx = toLogicalX(primary.position.x)
                        val ly = toLogicalY(primary.position.y)

                        when (event.type) {
                            PointerEventType.Press -> {
                                controller.onSingleFingerDown(
                                    primary.position.x,
                                    primary.position.y,
                                    lx,
                                    ly,
                                    mode,
                                    nowMs
                                )
                                primary.consume()
                            }
                            PointerEventType.Move -> {
                                controller.onSingleFingerMove(
                                    primary.position.x,
                                    primary.position.y,
                                    lx,
                                    ly,
                                    mode
                                )
                                primary.consume()
                            }
                            PointerEventType.Release -> {
                                controller.onSingleFingerUp(
                                    primary.position.x,
                                    primary.position.y,
                                    lx,
                                    ly,
                                    mode,
                                    nowMs
                                )
                                primary.consume()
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
