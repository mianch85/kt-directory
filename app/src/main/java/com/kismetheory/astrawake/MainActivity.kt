package com.kismetheory.astrawake

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {
    private lateinit var preferences: AstraPreferences
    private lateinit var content: LinearLayout
    private lateinit var listeningSwitch: SwitchCompat
    private var testHits = 0
    private var testMisses = 0

    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.RECORD_AUDIO] == true) startService()
        else toast("Microphone permission is required to listen for the wake word")
    }

    private val modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(::importModel)
    }

    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                WakeWordService.ACTION_HIT -> {
                    if (testHits + testMisses < 10) testHits++
                    if (::content.isInitialized && content.tag == SCREEN_TEST) showTest()
                }
                WakeWordService.ACTION_STATE -> {
                    val active = intent.getBooleanExtra(WakeWordService.EXTRA_ACTIVE, false)
                    listeningSwitch.isChecked = active
                    intent.getStringExtra(WakeWordService.EXTRA_ERROR)?.let(::toast)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = AstraPreferences(this)
        buildShell()
        showWakePhrase()
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            serviceReceiver,
            IntentFilter().apply {
                addAction(WakeWordService.ACTION_HIT)
                addAction(WakeWordService.ACTION_STATE)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStop() {
        unregisterReceiver(serviceReceiver)
        super.onStop()
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(16))
        }
        root.addView(TextView(this).apply {
            text = "Astra Wake"
            textSize = 28f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "A local wake-word companion for your Android assistant"
            textSize = 15f
            setPadding(0, dp(4), 0, dp(18))
        })

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        val navigation = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf(
            "Phrase" to ::showWakePhrase,
            "Listening" to ::showListening,
            "Test" to ::showTest,
            "Target" to ::showTarget,
        ).forEach { (label, action) ->
            navigation.addView(MaterialButton(this).apply {
                text = label
                textSize = 11f
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(navigation)
        setContentView(root)
    }

    private fun showWakePhrase() = screen(SCREEN_PHRASE, "Wake phrase") {
        val phrase = input("Phrase", preferences.phrase)
        addView(phrase)
        addView(TextView(this@MainActivity).apply {
            text = "Train and download an Android .ppn model for this exact phrase in Picovoice Console, then import it here. Detection remains on-device."
            setPadding(0, dp(12), 0, dp(12))
        })
        addView(Button(this@MainActivity).apply {
            text = if (preferences.modelPath.isBlank()) "Import .ppn model" else "Replace imported model"
            setOnClickListener { modelPicker.launch(arrayOf("application/octet-stream", "*/*")) }
        })
        if (preferences.modelPath.isNotBlank()) {
            addView(statusText("✓ Model ready: ${preferences.modelPath.substringAfterLast('/')}", true))
        }
        val key = input("Picovoice AccessKey", preferences.accessKey).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        addView(key)
        addView(Button(this@MainActivity).apply {
            text = "Save"
            setOnClickListener {
                preferences.phrase = phrase.text.toString().ifBlank { "Hey Astra" }
                preferences.accessKey = key.text.toString()
                toast("Wake phrase settings saved")
            }
        })
    }

    private fun showListening() = screen(SCREEN_LISTENING, "Listening") {
        addView(TextView(this@MainActivity).apply {
            text = "Listening starts only when you turn it on. Android will always show a notification while the microphone is active."
            textSize = 16f
            setPadding(0, 0, 0, dp(24))
        })
        listeningSwitch = SwitchCompat(this@MainActivity).apply {
            text = "Wake word active"
            textSize = 21f
            isChecked = preferences.listening
            setPadding(dp(12), dp(18), dp(12), dp(18))
            setOnCheckedChangeListener { _, enabled ->
                if (enabled) requestStart() else stopService()
            }
        }
        addView(listeningSwitch)
        val ready = preferences.modelPath.isNotBlank() && preferences.accessKey.isNotBlank()
        addView(statusText(if (ready) "Ready to listen" else "Setup needed: add a model and AccessKey", ready))
    }

    private fun showTest() = screen(SCREEN_TEST, "Sensitivity / test") {
        addView(TextView(this@MainActivity).apply {
            text = "Say “${preferences.phrase}” ten times. Detections count automatically; tap Miss whenever an attempt is not detected."
            textSize = 16f
        })
        val sensitivityLabel = TextView(this@MainActivity).apply {
            text = "Sensitivity: ${(preferences.sensitivity * 100).toInt()}%"
            textSize = 18f
            setPadding(0, dp(18), 0, 0)
        }
        addView(sensitivityLabel)
        addView(SeekBar(this@MainActivity).apply {
            max = 100
            progress = (preferences.sensitivity * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    sensitivityLabel.text = "Sensitivity: $value%"
                }
                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) {
                    preferences.sensitivity = progress / 100f
                    if (preferences.listening) {
                        stopService()
                        requestStart()
                    }
                }
            })
        })
        val attempts = testHits + testMisses
        addView(TextView(this@MainActivity).apply {
            text = "${attempts.coerceAtMost(10)} / 10 attempts\n$testHits hits · $testMisses misses"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, dp(20))
        })
        addView(Button(this@MainActivity).apply {
            text = "Record a miss"
            isEnabled = attempts < 10
            setOnClickListener { testMisses++; showTest() }
        })
        addView(Button(this@MainActivity).apply {
            text = "Reset test"
            setOnClickListener { testHits = 0; testMisses = 0; showTest() }
        })
    }

    private fun showTarget() = screen(SCREEN_TARGET, "Target") {
        addView(statusText("Default Android Assistant", true).apply { textSize = 20f })
        addView(TextView(this@MainActivity).apply {
            text = "Astra does not become your system assistant. On a hit it requests Android's current voice-command handler, so your selected assistant stays in control. If Android blocks a background launch, tap the handoff notification."
            textSize = 16f
            setPadding(0, dp(18), 0, dp(18))
        })
        addView(Button(this@MainActivity).apply {
            text = "Test assistant handoff"
            setOnClickListener {
                try { startActivity(AssistantLauncher.intent()) }
                catch (_: Exception) { toast("No default assistant is available") }
            }
        })
    }

    private fun screen(tag: String, title: String, populate: LinearLayout.() -> Unit) {
        content.removeAllViews()
        content.tag = tag
        content.addView(TextView(this).apply {
            text = title
            textSize = 23f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, dp(14))
        })
        content.populate()
    }

    private fun LinearLayout.input(hintText: String, value: String) = EditText(this@MainActivity).apply {
        hint = hintText
        setText(value)
        setPadding(dp(12), dp(14), dp(12), dp(14))
    }

    private fun statusText(message: String, positive: Boolean) = TextView(this).apply {
        text = message
        textSize = 15f
        setTextColor(if (positive) 0xff2e7d32.toInt() else 0xffb3261e.toInt())
        setPadding(dp(12), dp(14), dp(12), dp(14))
    }

    private fun requestStart() {
        if (preferences.modelPath.isBlank() || preferences.accessKey.isBlank()) {
            toast("Add a .ppn model and AccessKey first")
            if (::listeningSwitch.isInitialized) listeningSwitch.isChecked = false
            return
        }
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isEmpty()) startService() else microphonePermission.launch(needed.toTypedArray())
    }

    private fun startService() {
        ContextCompat.startForegroundService(this, Intent(this, WakeWordService::class.java))
    }

    private fun stopService() {
        startService(Intent(this, WakeWordService::class.java).setAction(WakeWordService.ACTION_STOP))
    }

    private fun importModel(uri: Uri) {
        val displayName = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else "astra.ppn"
        } ?: "astra.ppn"
        if (!displayName.endsWith(".ppn", ignoreCase = true)) {
            toast("Choose an Android .ppn model")
            return
        }
        val destination = java.io.File(filesDir, "wake_word.ppn")
        contentResolver.openInputStream(uri)?.use { input ->
            destination.outputStream().use(input::copyTo)
        } ?: return toast("Could not read that model")
        preferences.modelPath = destination.absolutePath
        showWakePhrase()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val SCREEN_PHRASE = "phrase"
        private const val SCREEN_LISTENING = "listening"
        private const val SCREEN_TEST = "test"
        private const val SCREEN_TARGET = "target"
    }
}
