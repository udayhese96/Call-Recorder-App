package com.raamgroup.salesrecorder

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.appcompat.app.AlertDialog

data class SimRow(
    val slot: Int,
    val subId: Int,
    val carrier: String,
    val number: String?
)

@SuppressLint("MissingPermission")
private fun tryReadNumber(ctx: Context, subId: Int): String? {
    val tm = ctx.getSystemService(TelephonyManager::class.java)
        ?.createForSubscriptionId(subId)
    val n1 = tm?.line1Number?.takeIf { !it.isNullOrBlank() }
    if (!n1.isNullOrBlank()) return n1

    return try {
        if (Build.VERSION.SDK_INT >= 33) {
            val sm = ctx.getSystemService(SubscriptionManager::class.java)
            sm?.getPhoneNumber(subId)?.takeIf { !it.isNullOrBlank() }
        } else null
    } catch (_: SecurityException) {
        null
    }
}

@SuppressLint("MissingPermission")
fun listSims(ctx: Context): List<SimRow> {
    val sm = ctx.getSystemService(SubscriptionManager::class.java)
    val infos = sm?.activeSubscriptionInfoList.orEmpty()
    return infos.map { info ->
        val apiNum = tryReadNumber(ctx, info.subscriptionId)
        val carrier = info.carrierName?.toString().takeUnless { it.isNullOrBlank() }
            ?: ctx.getSystemService(TelephonyManager::class.java)
                ?.createForSubscriptionId(info.subscriptionId)
                ?.simOperatorName ?: "Unknown"
        SimRow(
            slot = info.simSlotIndex + 1,
            subId = info.subscriptionId,
            carrier = carrier,
            number = apiNum
        )
    }
}

fun showSimPicker(activity: Activity, onPick: (SimRow?) -> Unit) {
    val sims = listSims(activity)
    val items = sims.map { s ->
        var label = "SIM ${s.slot}: ${s.carrier}"
        if (!s.number.isNullOrBlank()) {
            label += " – ${s.number}"
        }
        label
    } + "Record All"

    AlertDialog.Builder(activity)
        .setTitle("Select SIM to Record")
        .setItems(items.toTypedArray()) { _, index ->
            val selection = if (index >= sims.size) null else sims[index]
            onPick(selection)
        }
        .show()
}
