package com.raamgroup.salesrecorder

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.TextView
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.FirebaseApp
import com.raamgroup.salesrecorder.db.AppDatabase
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private lateinit var callLogRecyclerView: RecyclerView
    private lateinit var callLogAdapter: CallLogAdapter
    private val callLogs = mutableListOf<CallLog>()
    private val uploader = FirebaseUploader()
    private val networkClient = NetworkClient()
    private lateinit var simSelectionButton: Button
    private lateinit var simSelectionStatus: TextView
    private lateinit var welcomeTextView: TextView
    private lateinit var btnLogout: Button
    private val db by lazy { AppDatabase.getDatabase(this) }
    private lateinit var repo: SessionRepo

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.entries.all { it.value }) {
            Log.d("MainActivity", "All necessary permissions granted.")
        } else {
            Toast.makeText(this, "Some permissions were denied. App may not function correctly.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = SessionRepo(applicationContext)

        setContentView(R.layout.activity_main)
        FirebaseApp.initializeApp(this)

        setupUI(repo.userName())
        updateSimSelectionStatus()
        requestAllPermissions()
        registerCallEndedReceiver()

        pruneOldLogs()
        loadCallLogs()
    }

    override fun onResume() {
        super.onResume()
        checkAndPromptForAccessibility()
    }

    private fun setupUI(userName: String) {
        callLogRecyclerView = findViewById(R.id.callLogRecyclerView)
        callLogRecyclerView.layoutManager = LinearLayoutManager(this)
        callLogAdapter = CallLogAdapter(callLogs) { callLog -> playRecording(callLog) }
        callLogRecyclerView.adapter = callLogAdapter

        simSelectionButton = findViewById(R.id.simSelectionButton)
        simSelectionStatus = findViewById(R.id.simSelectionStatus)
        welcomeTextView = findViewById(R.id.welcomeTextView)
        btnLogout = findViewById(R.id.btnLogout)

        welcomeTextView.text = "Welcome, $userName"

        simSelectionButton.setOnClickListener { ensurePhonePermissionsAndShowDialog() }

        // Settings icon to open simple SIM preference dialog
        val settingsIcon: ImageView? = findViewById(R.id.settingsIcon)
        settingsIcon?.setOnClickListener { showSimPreferenceDialog() }

        btnLogout.setOnClickListener {
            repo.logout()
            val i = Intent(this, LoginActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(i)
            finish()
        }
    }

    private fun updateSimSelectionStatus() {
        val sharedPrefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        // Migrate legacy SIM_SELECTION if present
        if (!sharedPrefs.contains("SIM_PREFERENCE") && sharedPrefs.contains("SIM_SELECTION")) {
            val legacy = sharedPrefs.getInt("SIM_SELECTION", 2)
            val mapped = if (legacy == 2) -1 else legacy
            sharedPrefs.edit().putInt("SIM_PREFERENCE", mapped).apply()
        }

        val selection = sharedPrefs.getInt("SIM_PREFERENCE", -1) // -1 is Record All
        val sims = try { listSims(this) } catch (_: Exception) { emptyList() }
        val label = when (selection) {
            -1 -> "Record All"
            0, 1 -> {
                val slotWanted = selection + 1
                val match = sims.firstOrNull { it.slot == slotWanted }
                if (match != null) "SIM ${match.slot}: ${match.carrier}" else "SIM $slotWanted"
            }
            else -> "N/A"
        }
        simSelectionStatus.text = "Selected SIM: $label"
    }

    private fun ensurePhonePermissionsAndShowDialog() {
        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_PHONE_NUMBERS, Manifest.permission.READ_PHONE_STATE)
        } else {
            arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS)
        }

        val permissionsToRequest = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }

        if (permissionsToRequest.isEmpty()) {
            showSimPreferenceDialog()
        } else {
            requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    // --- Add this function inside MainActivity ---
    private fun showSimPreferenceDialog() {
        val sharedPrefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val sims = try { listSims(this) } catch (_: Exception) { emptyList() }

        val dynamicOptions = sims.map { s -> "Record SIM ${s.slot} (${s.carrier})" } + "Record All"
        val currentPref = sharedPrefs.getInt("SIM_PREFERENCE", -1)
        val checkedItem = when (currentPref) {
            -1 -> sims.size
            0, 1 -> currentPref
            else -> sims.size
        }

        AlertDialog.Builder(this)
            .setTitle("Select SIM to Record")
            .setSingleChoiceItems(dynamicOptions.toTypedArray(), checkedItem) { dialog, which ->
                val newPref = if (which >= sims.size) -1 else which // 0/1
                sharedPrefs.edit().putInt("SIM_PREFERENCE", newPref).apply()
                Log.d("MainActivity", "SIM preference saved: $newPref")
                Toast.makeText(this, "Preference set to: ${dynamicOptions[which]}", Toast.LENGTH_SHORT).show()
                updateSimSelectionStatus()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun saveSimSelection(selection: Int) {
        val sharedPrefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        sharedPrefs.edit().putInt("SIM_SELECTION", selection).apply()
        updateSimSelectionStatus()
        Toast.makeText(this, "Selection saved", Toast.LENGTH_SHORT).show()
    }

    private fun playRecording(callLog: CallLog) {
        if (callLog.uploadUrl != null) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(callLog.uploadUrl)))
            } catch (e: Exception) {
                Toast.makeText(this, "Could not open recording link.", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Upload not complete or failed.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestAllPermissions() {
        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.PROCESS_OUTGOING_CALLS,
            Manifest.permission.INTERNET
        )
        requestPermissionLauncher.launch(permissions)
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.id.startsWith(packageName) }
    }

    private fun checkAndPromptForAccessibility() {
        if (!isAccessibilityServiceEnabled()) {
            AlertDialog.Builder(this)
                .setTitle("Accessibility Service Required")
                .setMessage("Please enable the 'SalesCallRecorder' service in Accessibility to allow call detection.")
                .setPositiveButton("Open Settings") { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private val callEndedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let {
                val userName = repo.userName()
                val newLog = CallLog(
                    userName = userName,
                    phoneNumber = it.getStringExtra("phoneNumber") ?: "Unknown",
                    type = it.getStringExtra("type") ?: "UNKNOWN",
                    callDurationSeconds = it.getLongExtra("duration", 0),
                    simSlot = it.getIntExtra("simSlot", -1),
                    localFilePath = RecordingService.lastRecordingPath,
                    uploadStatus = if (RecordingService.lastRecordingPath != null) "Uploading..." else "Not Recorded"
                )
                lifecycleScope.launch {
                    val newId = db.callLogDao().insert(newLog)
                    newLog.id = newId
                    loadCallLogs()
                    if (newLog.localFilePath != null) {
                        uploader.uploadFile(newLog.localFilePath!!) { url ->
                            newLog.uploadUrl = url
                            newLog.uploadStatus = if (url != null) "Complete" else "Upload Failed"
                            lifecycleScope.launch {
                                db.callLogDao().update(newLog)
                                loadCallLogs()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadCallLogs() {
        lifecycleScope.launch {
            val logs = db.callLogDao().getAll()
            runOnUiThread {
                callLogs.clear()
                callLogs.addAll(logs)
                callLogAdapter.notifyDataSetChanged()
            }
        }
    }

    private fun pruneOldLogs() {
        lifecycleScope.launch {
            val sevenDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
            db.callLogDao().deleteOldLogs(sevenDaysAgo)
        }
    }

    private fun registerCallEndedReceiver() {
        val intentFilter = IntentFilter(CallReceiver.ACTION_CALL_ENDED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.registerReceiver(this, callEndedReceiver, intentFilter, ContextCompat.RECEIVER_EXPORTED)
        } else {
            registerReceiver(callEndedReceiver, intentFilter)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(callEndedReceiver)
    }
}
