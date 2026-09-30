package com.example.myempty.myfetch

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class AppListActivity : BaseActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var counterLabel: TextView
    private lateinit var searchBox: EditText
    private lateinit var installButton: Button
    private lateinit var systemAppsSwitch: Switch
    private lateinit var targetUserText: TextView
    private lateinit var currentUserText: TextView

    private lateinit var adapter: AppAdapter

    private val apps = mutableListOf<AppInfo>()
    private val allApps = mutableListOf<AppInfo>()

    private var lastThemeSignature = ""
    private var currentUserId = ""
    private var targetUserId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        // 1. Theme configuration
        ThemeManager.applyColorPalette(this)
        ThemeManager.applyThemeMode(this)

        // 2. Read preferences and apply OLED theme
        val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
        val isOledEnabled = prefs.getBoolean("pref_oled_black", false)

        if (isOledEnabled) {
            setTheme(R.style.Theme_MyFetch_Amoled)
        }

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_list)

        // Save current theme state for comparison onResume
        lastThemeSignature = getThemeSignature()

        targetUserId = intent.getStringExtra("TARGET_USER_ID") ?: ""
        currentUserId = intent.getStringExtra("CURRENT_USER_ID") ?: ""

        recyclerView = findViewById(R.id.appRecyclerView)
        counterLabel = findViewById(R.id.counterLabel)
        searchBox = findViewById(R.id.searchBox)
        installButton = findViewById(R.id.installButton)
        systemAppsSwitch = findViewById(R.id.systemAppsSwitch)
        currentUserText = findViewById(R.id.currentUserText)
        targetUserText = findViewById(R.id.targetUserText)

        currentUserText.text = "Current User: $currentUserId"
        targetUserText.text = "Target User: $targetUserId"

        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = AppAdapter(apps)
        recyclerView.adapter = adapter

        installButton.isEnabled = false

        checkAndDisplayApps()

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateList()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        
        if (prefs.getBoolean("pref_focus_mode", false)) {
            searchBox.requestFocus()
            searchBox.post {
                val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                imm.showSoftInput(searchBox, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            }
        }

        systemAppsSwitch.setOnCheckedChangeListener { _, _ ->
            checkAndDisplayApps()
        }

        installButton.setOnClickListener {
            installSelectedApps()
        }
    }

    override fun onResume() {
        super.onResume()

        val currentSignature = getThemeSignature()
        // Checks BOTH Light/Dark theme AND AMOLED mode changes
        if (lastThemeSignature != currentSignature) {
            lastThemeSignature = currentSignature
            recreate()
            overridePendingTransition(0, 0) // Prevents transition flickering
        }
    }

    private fun getThemeSignature(): String {
        val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
        return "${prefs.getString("pref_theme_mode", "follow_system")}_${prefs.getBoolean("pref_oled_black", false)}"
    }

    private fun checkAndDisplayApps() {
        val isSystem = systemAppsSwitch.isChecked
        val cached = if (isSystem) {
            AppDataRepository.preloadedSystemAppsResult
        } else {
            AppDataRepository.preloadedAppsResult
        }

        if (!cached.isNullOrBlank()) {
            buildAppListFromRich(cached)
        } else {
            Thread {
                var data: String? = null
                var retries = 0
                while (data.isNullOrBlank() && retries < 150 && !isFinishing) {
                    Thread.sleep(100)
                    data = if (systemAppsSwitch.isChecked) {
                        AppDataRepository.preloadedSystemAppsResult
                    } else {
                        AppDataRepository.preloadedAppsResult
                    }
                    retries++
                }

                if (!data.isNullOrBlank()) {
                    runOnUiThread { buildAppListFromRich(data) }
                }
            }.start()
        }
    }

    private fun buildAppListFromRich(output: String) {
        allApps.clear()
        val defaultIcon = packageManager.defaultActivityIcon

        output.lines()
            .map { it.trim() }
            .filter { it.contains("|") }
            .forEach { line ->
                val parts = line.split("|")
                if (parts.size >= 5) {
                    val packageName = parts[0]
                    val label = parts[1]
                    val iconRes = parts[3].toIntOrNull() ?: 0
                    val apkPath = parts[4]

                    allApps.add(
                        AppInfo(
                            appName = label,
                            packageName = packageName,
                            icon = defaultIcon,
                            selected = false,
                            apkPath = apkPath,
                            iconRes = iconRes
                        )
                    )
                }
            }

        allApps.sortBy { it.appName.lowercase() }
        updateList()
    }

    private fun updateList() {
        val query = searchBox.text.toString().trim()

        val filtered = allApps.filter {
            it.appName.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }

        apps.clear()
        apps.addAll(filtered)
        adapter.notifyDataSetChanged()

        val labelPrefix = if (systemAppsSwitch.isChecked) "System Apps" else "Apps"
        counterLabel.text = "$labelPrefix: ${apps.size}"

        installButton.isEnabled = allApps.any { it.selected }
    }

    private fun installSelectedApps() {
        val selectedApps = allApps.filter { it.selected }
        if (selectedApps.isEmpty()) return

        val service = AppDataRepository.activeService ?: return

        Thread {
            val success = try {
                service.installPackagesToUser(
                    selectedApps.map { it.packageName },
                    targetUserId.toInt()
                )
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this@AppListActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
                return@Thread
            }

            runOnUiThread {
                val msg = if (success) "Installation completed" else "Some apps failed"
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
        }.start()
    }
}
