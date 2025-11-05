package com.raamgroup.salesrecorder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat

class CallReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CALL_ENDED = "com.raamgroup.salesrecorder.CALL_ENDED"
        private const val TAG = "CallReceiver"

        private var callStartTime: Long = 0
        private var savedNumber: String? = null
        private var isIncoming: Boolean = false
        private var wasOffHook = false
        private var isRecordingThisCall = false // Flag to track if we should be recording
        private var lastSimSlot: Int = -99
    }

    override fun onReceive(context: Context, intent: Intent) {
        val sharedPrefs = context.getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        // -1 = Record All, 0 = SIM 1, 1 = SIM 2
        val preferredSlot = sharedPrefs.getInt("SIM_PREFERENCE", -1) 
        Log.d(TAG, "User SIM preference: $preferredSlot")

        when (intent.action) {
            Intent.ACTION_NEW_OUTGOING_CALL -> {
                savedNumber = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER)
                isIncoming = false
                callStartTime = System.currentTimeMillis()
                wasOffHook = false
                isRecordingThisCall = false 

                val slotIndex = getSlotIndexFromSubId(context, intent)
                lastSimSlot = slotIndex
                Log.d(TAG, "Outgoing call to: $savedNumber on SIM slot: $slotIndex")

                if (shouldRecord(preferredSlot, slotIndex)) {
                    isRecordingThisCall = true 
                    Log.d(TAG, "SIM preference matches. Will record this call.")
                } else {
                    Log.d(TAG, "SIM preference does not match. Not recording.")
                }
            }
            TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
                val slotIndex = getSlotIndexFromSubId(context, intent)
                lastSimSlot = slotIndex

                when (stateStr) {
                    TelephonyManager.EXTRA_STATE_RINGING -> {
                        isIncoming = true
                        savedNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                        callStartTime = System.currentTimeMillis()
                        wasOffHook = false
                        isRecordingThisCall = false

                        Log.d(TAG, "Incoming call from: $savedNumber on SIM slot: $slotIndex")

                        if (shouldRecord(preferredSlot, slotIndex)) {
                            isRecordingThisCall = true
                            Log.d(TAG, "SIM preference matches. Will record this call.")
                        } else {
                            Log.d(TAG, "SIM preference does not match. Not recording.")
                        }
                    }
                    TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                        wasOffHook = true
                        if (isRecordingThisCall) {
                            Log.d(TAG, "Call is OFFHOOK & SIM matched. STARTING RECORDING SERVICE.")
                            val serviceIntent = Intent(context, RecordingService::class.java)
                            ContextCompat.startForegroundService(context, serviceIntent)
                        }
                        if (callStartTime == 0L) { // For outgoing calls
                            callStartTime = System.currentTimeMillis()
                        }
                    }
                    TelephonyManager.EXTRA_STATE_IDLE -> {
                        if (isRecordingThisCall) {
                            Log.d(TAG, "Call is IDLE & we were recording. STOPPING RECORDING SERVICE.")
                            val serviceIntent = Intent(context, RecordingService::class.java)
                            context.stopService(serviceIntent)
                        }

                        if (callStartTime > 0) {
                            val callEndTime = System.currentTimeMillis()
                            val durationSeconds = (callEndTime - callStartTime) / 1000
                            val callType = when {
                                !wasOffHook && !isIncoming -> "MISSED_OUTGOING"
                                !wasOffHook && isIncoming -> "MISSED_INCOMING"
                                isIncoming -> "INCOMING"
                                else -> "OUTGOING"
                            }
                            val finalNumber = savedNumber ?: "Unknown"
                            val userName = sharedPrefs.getString("USER_NAME", "Unknown User") ?: "Unknown User"

                            Log.d(TAG, "Call ended. User: $userName, Type: $callType, Duration: $durationSeconds s")
                            val broadcastIntent = Intent(ACTION_CALL_ENDED).apply {
                                putExtra("userName", userName)
                                putExtra("phoneNumber", finalNumber)
                                putExtra("type", callType)
                                putExtra("duration", durationSeconds)
                                putExtra("simSlot", lastSimSlot)
                            }
                            context.sendBroadcast(broadcastIntent)
                        }
                        // Reset all states
                        callStartTime = 0
                        savedNumber = null
                        isIncoming = false
                        wasOffHook = false
                        isRecordingThisCall = false
                    }
                }
            }
        }
    }

    private fun shouldRecord(preferredSlot: Int, callSlot: Int): Boolean {
        if (preferredSlot == -1) return true // "Record All"
        if (callSlot == -99) return true // Can't determine SIM, record to be safe
        return preferredSlot == callSlot
    }

    private fun getSlotIndexFromSubId(context: Context, intent: Intent): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP_MR1) {
            Log.w(TAG, "Cannot get SIM slot on API < 22")
            return -99 // Unknown
        }
        
        val subId = intent.getIntExtra("subscription", -1)
        if (subId == -1) {
             val subId2 = intent.getIntExtra(TelephonyManager.EXTRA_SUBSCRIPTION_ID, -1)
             if (subId2 == -1) {
                 Log.w(TAG, "Failed to get Subscription ID from intent.")
                 return -99
             }
             return getSlotFromManager(context, subId2)
        }
        return getSlotFromManager(context, subId)
    }

    @Suppress("DEPRECATION")
    private fun getSlotFromManager(context: Context, subId: Int): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP_MR1) return -99
        
        try {
            val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_PHONE_STATE) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                val subInfo = subManager.getActiveSubscriptionInfo(subId)
                if (subInfo != null) {
                    Log.d(TAG, "Found SubscriptionInfo. Slot Index: ${subInfo.simSlotIndex}")
                    return subInfo.simSlotIndex // This is 0 or 1
                } else {
                    Log.w(TAG, "Could not find SubscriptionInfo for subId: $subId")
                }
            } else {
                Log.e(TAG, "Missing READ_PHONE_STATE permission to get SubscriptionInfo")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting SubscriptionInfo: ${e.message}", e)
        }
        return -99 // Unknown
    }
}
