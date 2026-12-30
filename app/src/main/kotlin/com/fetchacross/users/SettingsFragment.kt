package com.fetchacross.users

import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsFragment : PreferenceFragmentCompat(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private enum class ExportType { USER, SYSTEM }

    private var currentScreenKey: String? = null
    private var pendingExportType: ExportType = ExportType.USER

    private val createJsonDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        uri?.let { exportAppsToJson(it, pendingExportType) }
    }

    override fun onCreatePreferences(
        savedInstanceState: Bundle?,
        rootKey: String?
    ) {
        currentScreenKey =
            savedInstanceState?.getString("PREF_SCREEN_KEY") ?: rootKey

        setPreferencesFromResource(R.xml.preferences, currentScreenKey)
        setupAboutPreferences()
        updateAmoledVisibility()

        requireActivity().onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (preferenceScreen?.key == "pref_screen_themes") {
                        currentScreenKey = null
                        setPreferencesFromResource(R.xml.preferences, null)
                        updateAmoledVisibility()
                        setupAboutPreferences()
                    } else {
                        isEnabled = false
                        requireActivity().onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        )

        findPreference<PaletteSwitchPreference>(
    "pref_use_root_over_shizuku"
)?.setOnPreferenceChangeListener { _, newValue ->
            val wantsRoot = newValue as Boolean

            if (wantsRoot) {
                if (checkRootAccess()) {
                    Toast.makeText(
                        requireContext(),
                        "Root access granted",
                        Toast.LENGTH_SHORT
                    ).show()
                    true
                } else {
                    Toast.makeText(
                        requireContext(),
                        "Root access denied",
                        Toast.LENGTH_LONG
                    ).show()
                    false
                }
            } else {
                true
            }
        }
    }

    private fun updateAmoledVisibility() {
        val mode = ThemeManager.getMode(requireContext())

        val isDark = when (mode) {
            ThemeManager.MODE_DARK -> true
            ThemeManager.MODE_LIGHT -> false
            else -> {
                val nightMode = resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK

                nightMode == Configuration.UI_MODE_NIGHT_YES
            }
        }

        findPreference<Preference>(
            ThemeManager.KEY_OLED_BLACK
        )?.isVisible = isDark
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("PREF_SCREEN_KEY", preferenceScreen?.key)
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        val timeStamp = SimpleDateFormat(
            "yyyyMMdd_HHmmss",
            Locale.US
        ).format(Date())

        when (preference.key) {
            "pref_screen_themes" -> {
                currentScreenKey = "pref_screen_themes"
                setPreferencesFromResource(
                    R.xml.preferences,
                    "pref_screen_themes"
                )
                updateAmoledVisibility()
                return true
            }

            "pref_export_user_apps" -> {
                pendingExportType = ExportType.USER
                createJsonDocumentLauncher.launch(
                    "user_apps_$timeStamp.json"
                )
                return true
            }

            "pref_export_system_apps" -> {
                pendingExportType = ExportType.SYSTEM
                createJsonDocumentLauncher.launch(
                    "system_apps_$timeStamp.json"
                )
                return true
            }
        }

        return super.onPreferenceTreeClick(preference)
    }

    override fun onResume() {
        super.onResume()

        preferenceManager.sharedPreferences
            ?.registerOnSharedPreferenceChangeListener(this)

        updateAmoledVisibility()
    }

    override fun onPause() {
        preferenceManager.sharedPreferences
            ?.unregisterOnSharedPreferenceChangeListener(this)

        super.onPause()
    }

    override fun onSharedPreferenceChanged(
        sharedPreferences: SharedPreferences?,
        key: String?
    ) {
        when (key) {
            ThemeManager.KEY_THEME_MODE,
            ThemeManager.KEY_PALETTE,
            ThemeManager.KEY_OLED_BLACK,
            ThemeManager.KEY_DYNAMIC_COLOR,
            "pref_classic_radio_ui" -> {

                updateAmoledVisibility()
                ThemeManager.applyThemeMode(requireContext())

                view?.postDelayed({
                    if (isAdded && activity != null) {
                        requireActivity().recreate()
                        requireActivity().overridePendingTransition(
                            android.R.anim.fade_in,
                            android.R.anim.fade_out
                        )
                    }
                }, 180)
            }
        }
    }

    private fun exportAppsToJson(uri: Uri, type: ExportType) {
        Thread {
            try {
                val rawData = when (type) {
                    ExportType.USER ->
                        AppDataRepository.preloadedAppsResult ?: ""

                    ExportType.SYSTEM ->
                        AppDataRepository.preloadedSystemAppsResult ?: ""
                }

                if (rawData.isBlank() || rawData.startsWith("ERROR:")) {
                    requireActivity().runOnUiThread {
                        Toast.makeText(
                            requireContext(),
                            "No apps loaded yet to export",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    return@Thread
                }

                val appsArray = JSONArray()

                for (line in rawData.lines()) {
                    if (line.isBlank()) continue

                    val parts = line.split("|")
                    val packageName = parts.getOrNull(0) ?: continue
                    val appName = parts.getOrNull(1)
                        ?.takeIf { it.isNotBlank() } ?: packageName

                    appsArray.put(JSONObject().apply {
                        put("name", appName)
                        put("package", packageName)
                    })
                }

                val exportObject = JSONObject().apply {
                    put(
                        "type",
                        if (type == ExportType.USER) "User Apps"
                        else "System Apps"
                    )
                    put("totalCount", appsArray.length())
                    put("apps", appsArray)
                }

                requireContext().contentResolver
                    .openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(
                            exportObject.toString(2).toByteArray(Charsets.UTF_8)
                        )
                    }

                requireActivity().runOnUiThread {
                    Toast.makeText(
                        requireContext(),
                        "Exported ${appsArray.length()} ${
                            if (type == ExportType.USER) "User" else "System"
                        } apps",
                        Toast.LENGTH_LONG
                    ).show()
                }

            } catch (e: Exception) {
                e.printStackTrace()

                requireActivity().runOnUiThread {
                    Toast.makeText(
                        requireContext(),
                        "Export failed: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

    private fun checkRootAccess(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(
                arrayOf("su", "-c", "id")
            )
            process.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(
                android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(url)
                )
            )
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "No browser found to open link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupAboutPreferences() {
        val ctx = requireContext()
        val pInfo = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        findPreference<Preference>("pref_version")?.summary =
            "v${pInfo.versionName} (${ctx.packageName})"

        findPreference<Preference>("pref_license")?.setOnPreferenceClickListener {
            androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setTitle("Open Source Licenses")
                .setMessage(
                    "Fetch Across Users is licensed under the Apache License, Version 2.0.\n\n" +
                        "Third-party libraries:\n" +
                        "• AndroidX (Core KTX, AppCompat, ConstraintLayout, Preference KTX, Biometric) — Apache-2.0\n" +
                        "• Material Components for Android — Apache-2.0\n" +
                        "• Shizuku API & Provider — Apache-2.0"
                )
                .setPositiveButton("OK", null)
                .setNeutralButton("View Full License") { _, _ ->
                    openUrl("https://www.apache.org/licenses/LICENSE-2.0")
                }
                .show()
            true
        }

        findPreference<Preference>("pref_source")?.setOnPreferenceClickListener {
            openUrl("https://github.com/abductionsworld/fetch_across_users")
            true
        }
    }
}
