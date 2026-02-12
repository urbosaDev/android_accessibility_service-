import 'package:flutter/services.dart';

class AccessibilityChannel {
  static const _channel =
      MethodChannel('com.example.accessbility_service/accessibility');

  // Native → Flutter 이벤트 콜백
  VoidCallback? onCameraOpened;
  VoidCallback? onCaptureDetected;
  ValueChanged<double>? onZoomApplied;
  ValueChanged<bool>? onServiceStatusChanged;

  AccessibilityChannel() {
    _channel.setMethodCallHandler(_handleNativeCall);
  }

  // Native에서 호출하는 이벤트 수신
  Future<dynamic> _handleNativeCall(MethodCall call) async {
    switch (call.method) {
      case 'onCameraOpened':
        onCameraOpened?.call();
        break;
      case 'onCaptureDetected':
        onCaptureDetected?.call();
        break;
      case 'onZoomApplied':
        final zoom = (call.arguments as Map)['zoom'] as double;
        onZoomApplied?.call(zoom);
        break;
      case 'onServiceStatusChanged':
        final isRunning = (call.arguments as Map)['isRunning'] as bool;
        onServiceStatusChanged?.call(isRunning);
        break;
    }
  }

  // 접근성 서비스 활성화 여부
  Future<bool> isServiceEnabled() async {
    return await _channel.invokeMethod<bool>('isServiceEnabled') ?? false;
  }

  // 접근성 설정 화면 열기
  Future<void> openAccessibilitySettings() async {
    await _channel.invokeMethod('openAccessibilitySettings');
  }

  // 삼성 카메라 열기
  Future<bool> openCamera() async {
    return await _channel.invokeMethod<bool>('openCamera') ?? false;
  }

  // 목표 줌 배율 설정 (0 = 최대줌)
  Future<void> setTargetZoom(double zoom) async {
    await _channel.invokeMethod('setTargetZoom', {'zoom': zoom});
  }

  // 서비스 상태 조회
  Future<Map<String, dynamic>> getServiceStatus() async {
    final result = await _channel.invokeMethod<Map>('getServiceStatus');
    return Map<String, dynamic>.from(result ?? {});
  }

  void dispose() {
    _channel.setMethodCallHandler(null);
  }
}
