package com.raamgroup.salesrecorder

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CallLogAdapter(
    private val callLogs: List<CallLog>,
    private val onPlayClicked: (callLog: CallLog) -> Unit
) : RecyclerView.Adapter<CallLogAdapter.CallLogViewHolder>() {

    class CallLogViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val callTypeIcon: ImageView = itemView.findViewById(R.id.callTypeIcon)
        val callTypeText: TextView = itemView.findViewById(R.id.callTypeText)
        val phoneNumberText: TextView = itemView.findViewById(R.id.phoneNumberText)
        val startTimeText: TextView = itemView.findViewById(R.id.startTimeText)
        val durationText: TextView = itemView.findViewById(R.id.durationText)
        val playButton: Button = itemView.findViewById(R.id.playRecordingButton)
        val statusText: TextView = itemView.findViewById(R.id.statusText) // Added this line
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CallLogViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_call_log, parent, false)
        return CallLogViewHolder(view)
    }

    override fun onBindViewHolder(holder: CallLogViewHolder, position: Int) {
        val callLog = callLogs[position]
        val context = holder.itemView.context

        // Display the actual phone number, or "Unknown" if it's null
        holder.phoneNumberText.text = if (callLog.phoneNumber.isNullOrEmpty()) "Unknown Number" else callLog.phoneNumber
        holder.callTypeText.text = callLog.type.replaceFirstChar { it.uppercase() }

        val iconRes = if (callLog.type == "INCOMING") R.drawable.ic_call_received else R.drawable.ic_call_made
        holder.callTypeIcon.setImageResource(iconRes)

        val timeFormat = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        holder.startTimeText.text = timeFormat.format(Date(callLog.timestamp))

        val duration = callLog.callDurationSeconds
        val minutes = duration / 60
        val seconds = duration % 60
        holder.durationText.text = if (minutes > 0) "${minutes}m ${seconds}s" else "${seconds}s"

        // Display the upload status and set color
        holder.statusText.text = callLog.uploadStatus
        val statusColor = when (callLog.uploadStatus) {
            "Complete" -> R.color.complete_status_color // Define in colors.xml
            "Uploading..." -> R.color.uploading_status_color // Define in colors.xml
            "Upload Failed" -> R.color.failed_status_color // Define in colors.xml
            else -> R.color.pending_status_color // Define in colors.xml
        }
        holder.statusText.setTextColor(ContextCompat.getColor(context, statusColor))


        holder.playButton.isVisible = callLog.uploadStatus == "Complete"
        if (holder.playButton.isVisible) {
            holder.playButton.setOnClickListener {
                onPlayClicked(callLog)
            }
        }
    }

    override fun getItemCount() = callLogs.size
}