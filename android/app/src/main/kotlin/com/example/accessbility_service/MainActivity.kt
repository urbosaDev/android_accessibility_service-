package com.example.accessbility_service

import android.content.Intent
import android.provider.Settings
import android.util.Log
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {

    companion object {
        private const val TAG = "MainActivity"
        private const val CHANNEL = "com.example.accessbility_service/accessibility"

        // Flutter로 이벤트를 보내기 위한 static 참조
        var methodChannel: MethodChannel? = null
            private set
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)

        methodChannel!!.setMethodCallHandler { call, result ->
            when (call.method) {
                // 접근성 서비스 활성화 여부 확인
                "isServiceEnabled" -> {
                    val enabled = isAccessibilityServiceEnabled()
                    result.success(enabled)
                }

                // 접근성 설정 화면 열기
                "openAccessibilitySettings" -> {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    startActivity(intent)
                    result.success(true)
                }

                // 삼성 카메라 앱 열기
                "openCamera" -> {
                    val cameraIntent = packageManager.getLaunchIntentForPackage(
                        MyAccessibilityService.SAMSUNG_CAMERA_PACKAGE
                    )
                    if (cameraIntent != null) {
                        startActivity(cameraIntent)
                        result.success(true)
                    } else {
                        result.error("CAMERA_NOT_FOUND", "삼성 카메라 앱을 찾을 수 없습니다", null)
                    }
                }

                // 줌 배율 설정
                "setTargetZoom" -> {
                    val zoom = call.argument<Double>("zoom")
                    if (zoom != null) {
                        MyAccessibilityService.targetZoom = zoom
                        Log.d(TAG, "Target zoom set to: $zoom")
                        result.success(true)
                    } else {
                        result.error("INVALID_ARGS", "zoom 값이 필요합니다", null)
                    }
                }

                // 서비스 현재 상태 조회
                "getServiceStatus" -> {
                    val status = mapOf(
                        "isEnabled" to isAccessibilityServiceEnabled(),
                        "isRunning" to (MyAccessibilityService.instance != null),
                        "hasAppliedZoom" to (MyAccessibilityService.instance?.hasAppliedSettings ?: false),
                        "targetZoom" to MyAccessibilityService.targetZoom
                    )
                    result.success(status)
                }

                else -> result.notImplemented()
            }
        }

        // AccessibilityService에 채널 참조 전달
        MyAccessibilityService.onFlutterEvent = { event, data ->
            runOnUiThread {
                methodChannel?.invokeMethod(event, data)
            }
        }

        Log.d(TAG, "MethodChannel configured: $CHANNEL")
    }

    override fun onDestroy() {
        methodChannel = null
        MyAccessibilityService.onFlutterEvent = null
        super.onDestroy()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val serviceName = "$packageName/${MyAccessibilityService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(serviceName)
    }
}
