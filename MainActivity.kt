package com.amarvoice.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PreferencesManager
    private lateinit var switchBackgroundRun: MaterialSwitch
    private lateinit var switchOnlyBangla: MaterialSwitch
    private lateinit var switchBanglaEnglish: MaterialSwitch
    private lateinit var switchFixRepeat: MaterialSwitch
    private lateinit var switchAutoPunctuation: MaterialSwitch
    private lateinit var switchVibrate: MaterialSwitch
    private lateinit var spinnerTone: Spinner
    private lateinit var seekBubbleSize: SeekBar
    private lateinit var tvBubbleSize: TextView
    private lateinit var etApiKey: EditText
    private lateinit var btnSaveApiKey: Button
    private lateinit var cardApiWarning: MaterialCardView
    private lateinit var viewStatusDot: View

    private var updatingLangSwitches = false
    private var updatingBgSwitch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = PreferencesManager(this)

        bindViews()
        loadSavedState()
        setupListeners()
        requestRuntimePermissions()
    }

    override fun onResume() {
        super.onResume()
        refreshStatusUI()
    }

    private fun bindViews() {
        switchBackgroundRun = findViewById(R.id.switchBackgroundRun)
        switchOnlyBangla = findViewById(R.id.switchOnlyBangla)
        switchBanglaEnglish = findViewById(R.id.switchBanglaEnglish)
        switchFixRepeat = findViewById(R.id.switchFixRepeat)
        switchAutoPunctuation = findViewById(R.id.switchAutoPunctuation)
        switchVibrate = findViewById(R.id.switchVibrate)
        spinnerTone = findViewById(R.id.spinnerTone)
        seekBubbleSize = findViewById(R.id.seekBubbleSize)
        tvBubbleSize = findViewById(R.id.tvBubbleSize)
        etApiKey = findViewById(R.id.etApiKey)
        btnSaveApiKey = findViewById(R.id.btnSaveApiKey)
        cardApiWarning = findViewById(R.id.cardApiWarning)
        viewStatusDot = findViewById(R.id.viewStatusDot)

        val tones = listOf("Natural", "Formal")
        spinnerTone.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tones)
    }

    private fun loadSavedState() {
        updatingLangSwitches = true
        switchOnlyBangla.isChecked = prefs.isOnlyBangla
        switchBanglaEnglish.isChecked = !prefs.isOnlyBangla
        updatingLangSwitches = false

        switchFixRepeat.isChecked = prefs.fixRepeatWords
        switchAutoPunctuation.isChecked = prefs.autoPunctuation
        switchVibrate.isChecked = prefs.vibrateOnTap
        spinnerTone.setSelection(if (prefs.toneStyle.equals("Formal", true)) 1 else 0)

        seekBubbleSize.progress = (prefs.bubbleSizeDp - 40).coerceIn(0, 40)
        tvBubbleSize.text = "Bubble Size: ${prefs.bubbleSizeDp} dp"

        etApiKey.setText(prefs.apiKey)
        refreshStatusUI()
    }

    private fun refreshStatusUI() {
        cardApiWarning.visibility = if (prefs.hasApiKey()) View.GONE else View.VISIBLE
        viewStatusDot.setBackgroundResource(
            if (FloatingVoiceService.isRunning) R.drawable.bg_bubble_on else R.drawable.bg_bubble_off
        )
        updatingBgSwitch = true
        switchBackgroundRun.isChecked = FloatingVoiceService.isRunning
        updatingBgSwitch = false
    }

    private fun setupListeners() {
        // Mutually exclusive Language Mode switches
        switchOnlyBangla.setOnCheckedChangeListener { _, isChecked ->
            if (updatingLangSwitches) return@setOnCheckedChangeListener
            updatingLangSwitches = true
            if (isChecked) {
                switchBanglaEnglish.isChecked = false
                prefs.isOnlyBangla = true
            } else {
                switchBanglaEnglish.isChecked = true
                prefs.isOnlyBangla = false
            }
            updatingLangSwitches = false
        }

        switchBanglaEnglish.setOnCheckedChangeListener { _, isChecked ->
            if (updatingLangSwitches) return@setOnCheckedChangeListener
            updatingLangSwitches = true
            if (isChecked) {
                switchOnlyBangla.isChecked = false
                prefs.isOnlyBangla = false
            } else {
                switchOnlyBangla.isChecked = true
                prefs.isOnlyBangla = true
            }
            updatingLangSwitches = false
        }

        // Smart options
        switchFixRepeat.setOnCheckedChangeListener { _, isChecked ->
            prefs.fixRepeatWords = isChecked
        }
        switchAutoPunctuation.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoPunctuation = isChecked
        }
        switchVibrate.setOnCheckedChangeListener { _, isChecked ->
            prefs.vibrateOnTap = isChecked
        }
        spinnerTone.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.toneStyle = if (position == 1) "Formal" else "Natural"
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Bubble size
        seekBubbleSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val dp = 40 + progress
                prefs.bubbleSizeDp = dp
                tvBubbleSize.text = "Bubble Size: $dp dp"
                if (FloatingVoiceService.isRunning) {
                    val intent = Intent(this@MainActivity, FloatingVoiceService::class.java).apply {
                        action = FloatingVoiceService.ACTION_UPDATE_SIZE
                    }
                    startService(intent)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Background Run Toggle with Consent Dialog
        switchBackgroundRun.setOnCheckedChangeListener { _, isChecked ->
            if (updatingBgSwitch) return@setOnCheckedChangeListener
            if (isChecked) {
                if (!Settings.canDrawOverlays(this)) {
                    updatingBgSwitch = true
                    switchBackgroundRun.isChecked = false
                    updatingBgSwitch = false
                    Toast.makeText(this, "প্রথমে 'Display Over Apps' অনুমতি দিন।", Toast.LENGTH_LONG).show()
                    openOverlaySettings()
                    return@setOnCheckedChangeListener
                }
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    updatingBgSwitch = true
                    switchBackgroundRun.isChecked = false
                    updatingBgSwitch = false
                    requestRuntimePermissions()
                    return@setOnCheckedChangeListener
                }

                // Show user-requested Bengali background notification dialog
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.bg_consent_title))
                    .setMessage(getString(R.string.bg_consent_message))
                    .setPositiveButton("হ্যাঁ, চালু করুন") { _, _ ->
                        startFloatingService()
                    }
                    .setNegativeButton("বাতিল") { _, _ ->
                        updatingBgSwitch = true
                        switchBackgroundRun.isChecked = false
                        updatingBgSwitch = false
                    }
                    .setCancelable(false)
                    .show()
            } else {
                stopFloatingService()
            }
        }

        // Permission buttons
        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            openOverlaySettings()
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            requestBatteryExemption()
        }

        // Save API Key (with optional Master Password Lock)
        btnSaveApiKey.setOnClickListener {
            val enteredKey = etApiKey.text.toString().trim()
            if (PreferencesManager.MASTER_PASSWORD.isNotEmpty() && !prefs.isMasterUnlocked) {
                showMasterPasswordDialog {
                    saveApiKey(enteredKey)
                }
            } else {
                saveApiKey(enteredKey)
            }
        }
    }

    private fun showMasterPasswordDialog(onUnlocked: () -> Unit) {
        val input = EditText(this).apply {
            hint = "মাস্টার পাসওয়ার্ড লিখুন"
        }
        AlertDialog.Builder(this)
            .setTitle("পাসওয়ার্ড যাচাই")
            .setMessage("API Key সেট বা চালু করার জন্য নির্ধারিত পাসওয়ার্ডটি দিন:")
            .setView(input)
            .setPositiveButton("যাচাই করুন") { _, _ ->
                if (input.text.toString() == PreferencesManager.MASTER_PASSWORD) {
                    prefs.isMasterUnlocked = true
                    Toast.makeText(this, "সফলভাবে আনলক হয়েছে!", Toast.LENGTH_SHORT).show()
                    onUnlocked()
                } else {
                    Toast.makeText(this, "ভুল পাসওয়ার্ড!", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    private fun saveApiKey(key: String) {
        prefs.apiKey = key
        refreshStatusUI()
        if (key.isBlank()) {
            Toast.makeText(this, "API Key মুছে ফেলা হয়েছে। এখন ভয়েস AI কাজ করবে না।", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "API Key সেভ হয়েছে! এখন ভাসমান আইকন দিয়ে কথা বলতে পারবেন।", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startFloatingService() {
        prefs.backgroundRunEnabled = true
        val intent = Intent(this, FloatingVoiceService::class.java)
        ContextCompat.startForegroundService(this, intent)
        viewStatusDot.postDelayed({ refreshStatusUI() }, 300)
    }

    private fun stopFloatingService() {
        prefs.backgroundRunEnabled = false
        stopService(Intent(this, FloatingVoiceService::class.java))
        viewStatusDot.postDelayed({ refreshStatusUI() }, 200)
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun requestBatteryExemption() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } else {
            Toast.makeText(this, "ব্যাটারি অপটিমাইজেশন আগেই বন্ধ আছে।", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 200)
        }
    }
}
