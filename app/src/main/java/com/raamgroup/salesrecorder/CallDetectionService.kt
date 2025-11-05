package com.raamgroup.salesrecorder

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent

class CallDetectionService : AccessibilityService() {

    companion object {
        const val TAG = "CallDetectionService"
    }

    private var isCallActive = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val className = event.className?.toString() ?: ""
            Log.d(TAG, "Window state changed: $className")

            // Check if it's a native call UI (handled by CallReceiver) and ignore
            val classLower = className.lowercase()
            val isNativeInCall = classLower.contains("incallui") || classLower.contains("incallactivity")
            if (isNativeInCall) {
                Log.d(TAG, "Native call detected. Ignoring. CallReceiver will handle this.")
                return
            }

            // Placeholder for handling other app call UIs (e.g., WhatsApp) if needed
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Service was interrupted.")
        // If the service is interrupted, make sure we stop any active recording.
        if (isCallActive) {
            stopService(Intent(this, RecordingService::class.java))
            isCallActive = false
        }
    }
}