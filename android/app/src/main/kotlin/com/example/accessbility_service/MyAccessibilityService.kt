

package com.example.camera_photo_zoom

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class MyAccessibilityService : AccessibilityService() {

    companion object {
        // 줌서비스
        private const val TAG = "PhotoZoomService"
        // 삼성 카메라 패키지
        const val SAMSUNG_CAMERA_PACKAGE = "com.sec.android.app.camera"
        const val ID_ZOOM_BUTTON = "com.sec.android.app.camera:id/zoom_lens_text_button_main"
        //갤러리버튼
        const val ID_GALLERY_BUTTON = "com.sec.android.app.camera:id/quick_view_button_layout"
        const val DESC_CAPTURE = "사진 촬영"
    }

    private var hasAppliedSettings = false
    private var lastCameraOpenTime = 0L
    private var waitingForCapture = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
// 삼성카메라 앱 켜졌을때
        // 그 아래에서 이벤트가 발생할때마다 .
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
                    }
                    lastCameraOpenTime = now
                }

                // 촬영 버튼 클릭 감지
                AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                    val desc = event.contentDescription?.toString() ?: ""
                    Log.d(TAG, "Button clicked: $desc")

                    if (desc == DESC_CAPTURE && waitingForCapture) {
                        Log.d(TAG, "Capture detected! Will open gallery...")
                        waitingForCapture = false

                        // 1초 후 갤러리 열기 (사진 저장 대기)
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

    // 갤러리 버튼 클릭
    private fun clickGalleryButton() {
        val rootNode = rootInActiveWindow ?: return

        val buttons = rootNode.findAccessibilityNodeInfosByViewId(ID_GALLERY_BUTTON)
        if (buttons.isNotEmpty()) {
            Log.d(TAG, "Clicking gallery button...")
            buttons[0].performAction(AccessibilityNodeInfo.ACTION_CLICK)

            // 10초 후 앱으로 돌아가기
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                returnToApp()
            }, 10000)
        } else {
            Log.d(TAG, "Gallery button not found")
        }
    }

    // 원래 앱으로 돌아가기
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

        for (button in zoomButtons) {
            val desc = button.contentDescription?.toString() ?: continue
            val zoomValue = extractZoomValue(desc)
            Log.d(TAG, "Found zoom: $desc, value: $zoomValue")

            if (zoomValue > maxZoom) {
                maxZoom = zoomValue
                maxZoomButton = button
            }
        }

        if (maxZoomButton == null) return

        // 패널 확장 필요
        if (maxZoom <= 5) {
            Log.d(TAG, "Expanding zoom panel...")
            maxZoomButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)

            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                clickMaxZoomAfterExpand()
            }, 400)
        } else {
            Log.d(TAG, "Clicking max zoom: $maxZoom")
            maxZoomButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            waitingForCapture = true
            Log.d(TAG, "Now waiting for capture button...")
        }
    }

    private fun clickMaxZoomAfterExpand() {
        val rootNode = rootInActiveWindow ?: return

        val zoomButtons = rootNode.findAccessibilityNodeInfosByViewId(ID_ZOOM_BUTTON)
        var maxZoom = 0.0
        var maxZoomButton: AccessibilityNodeInfo? = null

        for (button in zoomButtons) {
            val desc = button.contentDescription?.toString() ?: continue
            val zoomValue = extractZoomValue(desc)
            Log.d(TAG, "Found zoom: $desc, value: $zoomValue")

            if (zoomValue > maxZoom) {
                maxZoom = zoomValue
                maxZoomButton = button
            }
        }

        if (maxZoomButton != null) {
            Log.d(TAG, "Clicking max zoom: $maxZoom")
            maxZoomButton.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            waitingForCapture = true
            Log.d(TAG, "Now waiting for capture button...")
        }
    }

    private fun extractZoomValue(desc: String): Double {
        val regex = Regex("줌\\s*([\\d.]+)")
        val match = regex.find(desc)
        return match?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
    }

    override fun onInterrupt() {
        Log.d(TAG, "Service interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "Service connected!")
    }
}
