package com.example.accessbility_service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class MyAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "PhotoZoomService"
        const val SAMSUNG_CAMERA_PACKAGE = "com.sec.android.app.camera"
        const val ID_ZOOM_BUTTON = "com.sec.android.app.camera:id/zoom_lens_text_button_main"
        const val ID_GALLERY_BUTTON = "com.sec.android.app.camera:id/quick_view_button_layout"
        const val DESC_CAPTURE = "사진 촬영"

        // Flutter MethodChannel 브리지 콜백
        var onFlutterEvent: ((event: String, data: Map<String, Any?>) -> Unit)? = null

        // Flutter에서 설정한 목표 줌 배율 (0 = 최대줌)
        var targetZoom: Double = 0.0

        // 서비스 인스턴스 참조 (상태 조회용)
        var instance: MyAccessibilityService? = null
            private set
    }

    var hasAppliedSettings = false
        private set
    private var lastCameraOpenTime = 0L
    private var waitingForCapture = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return

        if (event.packageName == SAMSUNG_CAMERA_PACKAGE) {
            when (event.eventType) {
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                    val now = System.currentTimeMillis()
                    val timeSinceLastOpen = now - lastCameraOpenTime

                    Log.d(TAG, "Camera opened! timeSinceLastOpen=${timeSinceLastOpen}ms")

                    if (timeSinceLastOpen > 3000) {
                        Log.d(TAG, "New session - will apply max zoom")
                        hasAppliedSettings = false
                        waitingForCapture = false

                        // Flutter에 카메라 열림 이벤트 전달
                        sendFlutterEvent("onCameraOpened", mapOf("timestamp" to now))
                    }
                    lastCameraOpenTime = now
                }

                AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                    val desc = event.contentDescription?.toString() ?: ""
                    Log.d(TAG, "Button clicked: $desc")

                    if (desc == DESC_CAPTURE && waitingForCapture) {
                        Log.d(TAG, "Capture detected! Will open gallery...")
                        waitingForCapture = false

                        // Flutter에 촬영 감지 이벤트 전달
                        sendFlutterEvent("onCaptureDetected", mapOf("timestamp" to System.currentTimeMillis()))

                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            clickGalleryButton()
                        }, 1000)
                    }
                }
            }

            if (!hasAppliedSettings) {
                hasAppliedSettings = true
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    clickMaxZoom()
                }, 500)
            }
        }
    }

    private fun clickGalleryButton() {
        val rootNode = rootInActiveWindow ?: return

        val buttons = rootNode.findAccessibilityNodeInfosByViewId(ID_GALLERY_BUTTON)
        if (buttons.isNotEmpty()) {
            Log.d(TAG, "Clicking gallery button...")
            buttons[0].performAction(AccessibilityNodeInfo.ACTION_CLICK)

            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                returnToApp()
            }, 10000)
        } else {
            Log.d(TAG, "Gallery button not found")
        }
    }

    private fun returnToApp() {
        Log.d(TAG, "Returning to app...")
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        startActivity(intent)
    }

    private fun clickMaxZoom() {
        val rootNode = rootInActiveWindow ?: return

        val zoomButtons = rootNode.findAccessibilityNodeInfosByViewId(ID_ZOOM_BUTTON)
        if (zoomButtons.isEmpty()) {
            Log.d(TAG, "Zoom buttons not found")
            return
        }

        var maxZoom = 0.0
        var maxZoomButton: AccessibilityNodeInfo? = null
        var targetButton: AccessibilityNodeInfo? = null

        for (button in zoomButtons) {
            val desc = button.contentDescription?.toString() ?: continue
            val zoomValue = extractZoomValue(desc)
            Log.d(TAG, "Found zoom: $desc, value: $zoomValue")

            if (zoomValue > maxZoom) {
                maxZoom = zoomValue
                maxZoomButton = button
            }

            // 목표 줌이 설정되어 있으면 해당 줌 버튼 찾기
            if (targetZoom > 0 && zoomValue == targetZoom) {
                targetButton = button
            }
        }

        // 목표 줌이 있으면 해당 버튼, 없으면 최대 줌 버튼
        val buttonToClick = if (targetZoom > 0) targetButton ?: maxZoomButton else maxZoomButton
        if (buttonToClick == null) return

        val selectedZoom = if (targetZoom > 0 && targetButton != null) targetZoom else maxZoom

        if (selectedZoom <= 5) {
            Log.d(TAG, "Expanding zoom panel...")
            buttonToClick.performAction(AccessibilityNodeInfo.ACTION_CLICK)

            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                clickMaxZoomAfterExpand()
            }, 400)
        } else {
            Log.d(TAG, "Clicking zoom: $selectedZoom")
            buttonToClick.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            waitingForCapture = true

            sendFlutterEvent("onZoomApplied", mapOf("zoom" to selectedZoom))
            Log.d(TAG, "Now waiting for capture button...")
        }
    }

    private fun clickMaxZoomAfterExpand() {
        val rootNode = rootInActiveWindow ?: return

        val zoomButtons = rootNode.findAccessibilityNodeInfosByViewId(ID_ZOOM_BUTTON)
        var maxZoom = 0.0
        var maxZoomButton: AccessibilityNodeInfo? = null
        var targetButton: AccessibilityNodeInfo? = null

        for (button in zoomButtons) {
            val desc = button.contentDescription?.toString() ?: continue
            val zoomValue = extractZoomValue(desc)
            Log.d(TAG, "Found zoom: $desc, value: $zoomValue")

            if (zoomValue > maxZoom) {
                maxZoom = zoomValue
                maxZoomButton = button
            }

            if (targetZoom > 0 && zoomValue == targetZoom) {
                targetButton = button
            }
        }

        val buttonToClick = if (targetZoom > 0) targetButton ?: maxZoomButton else maxZoomButton

        if (buttonToClick != null) {
            val selectedZoom = if (targetZoom > 0 && targetButton != null) targetZoom else maxZoom
            Log.d(TAG, "Clicking zoom: $selectedZoom")
            buttonToClick.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            waitingForCapture = true

            sendFlutterEvent("onZoomApplied", mapOf("zoom" to selectedZoom))
            Log.d(TAG, "Now waiting for capture button...")
        }
    }

    private fun extractZoomValue(desc: String): Double {
        val regex = Regex("줌\\s*([\\d.]+)")
        val match = regex.find(desc)
        return match?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
    }

    // Flutter로 이벤트 전송
    private fun sendFlutterEvent(event: String, data: Map<String, Any?>) {
        Log.d(TAG, "Sending event to Flutter: $event, data: $data")
        onFlutterEvent?.invoke(event, data)
    }

    override fun onInterrupt() {
        Log.d(TAG, "Service interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d(TAG, "Service connected!")

        sendFlutterEvent("onServiceStatusChanged", mapOf("isRunning" to true))
    }

    override fun onDestroy() {
        instance = null
        sendFlutterEvent("onServiceStatusChanged", mapOf("isRunning" to false))
        super.onDestroy()
    }
}
