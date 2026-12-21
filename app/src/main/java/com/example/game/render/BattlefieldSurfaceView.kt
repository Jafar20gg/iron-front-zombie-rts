package com.example.game.render

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

@SuppressLint("ViewConstructor")
class BattlefieldSurfaceView(
    context: Context,
    val renderer: BattlefieldRenderer,
    private val callbacks: TouchCallbacks
) : GLSurfaceView(context) {

    interface TouchCallbacks {
        fun onTap(screenX: Float, screenY: Float, isRightClick: Boolean)
        fun onDragHover(screenX: Float, screenY: Float, viewW: Int, viewH: Int)
        fun onBoxSelectUpdate(startX: Float, startY: Float, curX: Float, curY: Float)
        fun onBoxSelectFinish(startX: Float, startY: Float, endX: Float, endY: Float)
        fun onPan(dx: Float, dy: Float)
        fun onPanInertia(vx: Float, vy: Float)
        fun onZoomAt(scaleFactor: Float, screenX: Float, screenY: Float)
        fun onRotate(deltaRad: Float)
        fun isSelectMode(): Boolean
        fun isSpacePanActive(): Boolean
    }

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastMoveTimeNs = 0L
    private var velX = 0f
    private var velY = 0f
    private var isDragging = false
    private var isTwoFinger = false
    private var dragIsBox = false
    private var dragIsPan = false
    private var prevAngle = 0f
    private var lastPinchX = 0f
    private var lastPinchY = 0f

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            callbacks.onZoomAt(detector.scaleFactor, detector.focusX, detector.focusY)
            return true
        }
    })

    init {
        setEGLContextClientVersion(3)
        try {
            setEGLConfigChooser(8, 8, 8, 0, 24, 0)
        } catch (_: IllegalArgumentException) {
            try {
                setEGLConfigChooser(8, 8, 8, 0, 16, 0)
            } catch (_: IllegalArgumentException) {
                // Fall back to GLSurfaceView default EGL config on exotic devices
            }
        }
        try {
            holder.setFormat(PixelFormat.OPAQUE)
        } catch (_: Throwable) {
            // Ignore surface format rejection on exotic devices
        }
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_SCROLL) {
            val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
            if (vScroll != 0f) {
                callbacks.onZoomAt(if (vScroll > 0f) 1.14f else 0.87f, event.x, event.y)
                return true
            }
        } else if (event.action == MotionEvent.ACTION_HOVER_MOVE) {
            callbacks.onDragHover(event.x, event.y, width, height)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        val count = event.pointerCount

        if (count >= 2) {
            val x0 = event.getX(0); val y0 = event.getY(0)
            val x1 = event.getX(1); val y1 = event.getY(1)
            val cx = (x0 + x1) * 0.5f
            val cy = (y0 + y1) * 0.5f
            val ang = atan2(y1 - y0, x1 - x0)
            if (!isTwoFinger) {
                isTwoFinger = true
                isDragging = false
                dragIsBox = false
                dragIsPan = true
                lastPinchX = cx; lastPinchY = cy
                prevAngle = ang
                callbacks.onBoxSelectFinish(0f, 0f, 0f, 0f)
            } else {
                val dx = cx - lastPinchX
                val dy = cy - lastPinchY
                callbacks.onPan(dx, dy)
                var da = ang - prevAngle
                if (da > Math.PI) da -= (Math.PI * 2).toFloat()
                if (da < -Math.PI) da += (Math.PI * 2).toFloat()
                if (abs(da) < 0.45f) callbacks.onRotate(da * 0.95f)
                lastPinchX = cx; lastPinchY = cy
                prevAngle = ang
            }
            return true
        }

        val isRight = (event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0
        val isMiddle = (event.buttonState and MotionEvent.BUTTON_TERTIARY) != 0
        val isCtrl = (event.metaState and android.view.KeyEvent.META_CTRL_ON) != 0

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isTwoFinger = false
                downX = event.x; downY = event.y
                lastX = event.x; lastY = event.y
                lastMoveTimeNs = System.nanoTime()
                velX = 0f; velY = 0f
                isDragging = false
                dragIsPan = isMiddle || callbacks.isSpacePanActive() || (!callbacks.isSelectMode() && !isRight && !isCtrl)
                dragIsBox = (callbacks.isSelectMode() && !isMiddle && !callbacks.isSpacePanActive()) || isRight || isCtrl
                callbacks.onDragHover(event.x, event.y, width, height)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isTwoFinger) {
                    val nowNs = System.nanoTime()
                    val dt = ((nowNs - lastMoveTimeNs) / 1_000_000_000.0).toFloat().coerceIn(0.004f, 0.1f)
                    lastMoveTimeNs = nowNs

                    val moved = hypot(event.x - downX, event.y - downY)
                    if (moved > 14f) isDragging = true

                    if (isDragging) {
                        val dx = event.x - lastX
                        val dy = event.y - lastY
                        if (dragIsBox && !dragIsPan) {
                            callbacks.onBoxSelectUpdate(downX, downY, event.x, event.y)
                        } else {
                            callbacks.onPan(dx, dy)
                            velX = velX * 0.55f + (dx / dt) * 0.45f
                            velY = velY * 0.55f + (dy / dt) * 0.45f
                        }
                    } else {
                        callbacks.onDragHover(event.x, event.y, width, height)
                    }
                    lastX = event.x; lastY = event.y
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isTwoFinger) {
                    if (isDragging) {
                        if (dragIsBox && !dragIsPan) {
                            callbacks.onBoxSelectFinish(downX, downY, event.x, event.y)
                        } else {
                            callbacks.onPanInertia(velX.coerceIn(-2200f, 2200f), velY.coerceIn(-2200f, 2200f))
                        }
                    } else {
                        callbacks.onTap(event.x, event.y, isRight)
                    }
                }
                isDragging = false
                isTwoFinger = false
                dragIsBox = false
                dragIsPan = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                isTwoFinger = false
                dragIsBox = false
                dragIsPan = false
                callbacks.onBoxSelectFinish(0f, 0f, 0f, 0f)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        queueEvent { renderer.disposeResources() }
        super.onDetachedFromWindow()
    }
}
