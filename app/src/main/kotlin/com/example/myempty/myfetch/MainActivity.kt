package com.example.myempty.myfetch

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.IBinder
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import rikka.shizuku.Shizuku
import rikka.shizuku.Shizuku.UserServiceArgs

class MainActivity : BaseActivity() {

    private lateinit var statusText: TextView
    private lateinit var currentUserName: TextView
    private lateinit var currentUserId: TextView
    private lateinit var loadingIndicator: LinearProgressIndicator
    private lateinit var requestButton: MaterialButton
    private lateinit var loadUsersButton: MaterialButton
    private lateinit var userListContainer: LinearLayout
    private lateinit var continueButton: Button
    
    private var lastOledState = false
    private var lastClassicUiState: Boolean = false
    private var targetUserId = ""
    private val requestCode = 100
    private var isAuthenticationAttempted = false
    private var lastThemeSignature = ""

    private val userServiceArgs =
        UserServiceArgs(
            ComponentName(
                BuildConfig.APPLICATION_ID,
                MyFetchService::class.java.name
            )
        )
            .daemon(false)
            .processNameSuffix("service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val fetchService = IMyFetchService.Stub.asInterface(service)
                AppDataRepository.activeService = fetchService

                runOnUiThread {
                    loadingIndicator.visibility = View.GONE
                    statusText.text = "Fetch Across"
                    loadUsersButton.isEnabled = true
                    loadUsersButton.text = "Load Users"
                }
                
                fetchCurrentUser(fetchService)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                AppDataRepository.activeService = null
                runOnUiThread {
                    statusText.text = "Fetch Across - disconnected"
                    loadUsersButton.isEnabled = false
                    loadUsersButton.text = "Load Users"
                }
            }
        }

    private val binderReceivedListener =
        Shizuku.OnBinderReceivedListener {
            runOnUiThread { updateStatus() }
        }

    private val binderDeadListener =
        Shizuku.OnBinderDeadListener {
            runOnUiThread {
                AppDataRepository.activeService = null
                statusText.text = "Fetch Across"
                requestButton.text = "Request Permission"
                requestButton.isEnabled = true
                loadUsersButton.isEnabled = false
                loadUsersButton.text = "Load Users"
                continueButton.isEnabled = false
            }
        }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { code, result ->
            if (code != requestCode) return@OnRequestPermissionResultListener

            runOnUiThread {
                if (result == PackageManager.PERMISSION_GRANTED) {
                    statusText.text = "Fetch Across"

                    val span = SpannableString("✓ Shizuku Connected")
                    span.setSpan(
                        ForegroundColorSpan(Color.parseColor("#66BB6A")),
                        0,
                        1,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    requestButton.text = span
                    requestButton.isEnabled = true

                    startMyFetchService()
                } else {
                    statusText.text = "Permission denied"
                    requestButton.text = "Request Permission"
                    requestButton.isEnabled = true
                    loadUsersButton.isEnabled = false
                    loadUsersButton.text = "Load Users"
                }
            }
        }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menu?.add(0, R.id.action_theme, 1, "Theme & Palette")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_theme -> {
                Toast.makeText(this, "Theme options coming soon", Toast.LENGTH_SHORT).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyColorPalette(this)
        ThemeManager.applyThemeMode(this)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isOledEnabled = prefs.getBoolean("pref_oled_black", false)

        if (isOledEnabled) {
            setTheme(R.style.Theme_MyFetch_Amoled)
        }

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        lastThemeSignature = getThemeSignature()

        checkAndRequestBiometricLaunch()
        updateCurrentUserPanelStyle()

        val btnSettings = findViewById<Button>(R.id.btnSettings)
        btnSettings.setOnHapticClickListener { view ->
            val popup = android.widget.PopupMenu(this, view)
            popup.menu.add(0, R.id.action_theme, 0, "Preferences")

            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.action_theme -> {
                        startActivity(Intent(this, SettingsActivity::class.java))
                        true
                    }
                    else -> false
                }
            }
            popup.show()
        }

        statusText = findViewById(R.id.statusText)
        loadingIndicator = findViewById(R.id.loadingIndicator)
        requestButton = findViewById(R.id.requestButton)
        loadUsersButton = findViewById(R.id.loadUsersButton)
        currentUserName = findViewById(R.id.currentUserName)
        currentUserId = findViewById(R.id.currentUserId)
        userListContainer = findViewById(R.id.userListContainer)
        continueButton = findViewById(R.id.continueButton)

        requestButton.setOnHapticClickListener { requestShizukuPermission() }
        loadUsersButton.setOnHapticClickListener { loadUsers() }

        continueButton.setOnHapticClickListener {
            if (targetUserId.isEmpty()) return@setOnHapticClickListener

            val intent = Intent(this, AppListActivity::class.java).apply {
                putExtra("TARGET_USER_ID", targetUserId)
                putExtra(
                    "CURRENT_USER_ID",
                    currentUserId.text.toString().removePrefix("User ID:").trim()
                )
            }
            startActivity(intent)
        }

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)

        updateStatus()
    }

    override fun onResume() {
        super.onResume()

        val currentSignature = getThemeSignature()

        if (lastThemeSignature != currentSignature) {
            lastThemeSignature = currentSignature
            recreate()
            overridePendingTransition(0, 0)
            return
        }

        updateCurrentUserPanelStyle()
        updateStatus()
    }

    private fun getThemeSignature(): String {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        return "${prefs.getString("pref_theme_mode", "follow_system")}_" +
               "${prefs.getBoolean("pref_oled_black", false)}_" +
               "${prefs.getBoolean("pref_classic_radio_ui", false)}"
    }

    private fun checkAndRequestBiometricLaunch() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isBiometricEnabled = prefs.getBoolean("pref_enable_biometric", false)
        val rootLayout = findViewById<View>(R.id.rootLayout)

        if (!isBiometricEnabled) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            rootLayout?.visibility = View.VISIBLE
            return
        }

        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        rootLayout?.visibility = View.INVISIBLE

        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = androidx.biometric.BiometricPrompt(this, executor,
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    isAuthenticationAttempted = false
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    rootLayout?.visibility = View.VISIBLE
                    rootLayout?.alpha = 1f
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode == androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED || 
                        errorCode == androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                        finish()
                    }
                }
            })

        val promptInfo = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
            .setTitle("Security Check")
            .setSubtitle("Authenticate with your biometric to open Fetch Across")
            .setNegativeButtonText("Cancel")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
    
    private fun checkRootAccess(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (e: Exception) {
            false
        }
    }
    
    private fun updateCurrentUserPanelStyle() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isClassicUi = prefs.getBoolean("pref_classic_radio_ui", false)
        val currentUserPanel = findViewById<com.google.android.material.card.MaterialCardView>(R.id.currentUserPanel) ?: return

        if (isClassicUi) {
            currentUserPanel.cardElevation = 0f
            currentUserPanel.strokeWidth = 0
            currentUserPanel.setCardBackgroundColor(Color.TRANSPARENT)
        } else {
            val typedValue = android.util.TypedValue()
            theme.resolveAttribute(com.google.android.material.R.attr.colorSurface, typedValue, true)
            currentUserPanel.setCardBackgroundColor(typedValue.data)
            currentUserPanel.strokeWidth = (1 * resources.displayMetrics.density).toInt()
            currentUserPanel.cardElevation = 2f * resources.displayMetrics.density
        }
    }

    private fun updateStatus() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val useRoot = prefs.getBoolean("pref_use_root_over_shizuku", false)

        if (useRoot) {
            if (checkRootAccess()) {
                statusText.text = "Root Connected"

                val span = SpannableString("✓ Root Connected")
                span.setSpan(
                    ForegroundColorSpan(Color.parseColor("#66BB6A")),
                    0,
                    1,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                requestButton.text = span
                requestButton.isEnabled = true
                loadUsersButton.isEnabled = true
                loadUsersButton.text = "Load Users"
                
                fetchCurrentUserRoot()
                return
            } else {
                prefs.edit().putBoolean("pref_use_root_over_shizuku", false).apply()
            }
        }

        if (!Shizuku.pingBinder()) {
            statusText.text = "Fetch Across" 
            requestButton.text = "Service Is Offline"
            requestButton.isEnabled = true
            loadUsersButton.isEnabled = false
            loadUsersButton.text = "Load Users"
            return
        }

        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            statusText.text = "Fetch Across"

            val span = SpannableString("✓ Shizuku Connected")
            span.setSpan(
                ForegroundColorSpan(Color.parseColor("#66BB6A")),
                0,
                1,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            requestButton.text = span
            requestButton.isEnabled = true

            startMyFetchService()
        } else {
            statusText.text = "Fetch Across"
            requestButton.text = "Grant Permission"
            requestButton.isEnabled = true
            loadUsersButton.isEnabled = false
            loadUsersButton.text = "Load Users"
        }
    }

    private fun requestShizukuPermission() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        if (prefs.getBoolean("pref_use_root_over_shizuku", false)) {
            Toast.makeText(this, "Root mode active", Toast.LENGTH_SHORT).show()
            return
        }

        if (!Shizuku.pingBinder()) return

        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(requestCode)
        } else {
            Toast.makeText(this, "Service is running", Toast.LENGTH_SHORT).show()
            requestButton.isEnabled = true
            startMyFetchService()
        }
    }

    private fun startMyFetchService() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        if (prefs.getBoolean("pref_use_root_over_shizuku", false)) {
            return
        }

        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            statusText.text = "Fetch Across - Disconnected"
            loadingIndicator.visibility = View.GONE
            loadUsersButton.isEnabled = false
            loadUsersButton.text = "Load Users"
            return
        }

        if (AppDataRepository.activeService != null) {
            loadUsersButton.isEnabled = true
            loadUsersButton.text = "Load Users"
            fetchCurrentUser(AppDataRepository.activeService!!)
            return
        }

        try {
            statusText.text = "Fetch Across"
            loadingIndicator.visibility = View.VISIBLE
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        } catch (_: Exception) {
            statusText.text = "Fetch Across - Disconnected"
            loadingIndicator.visibility = View.GONE
            loadUsersButton.isEnabled = false
            loadUsersButton.text = "Load Users"
        }
    }

    private fun fetchCurrentUserRoot() {
        Thread {
            try {
                val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "am get-current-user"))
                val currentUserResult = process.inputStream.bufferedReader().use { it.readText() }.trim()
                
                val procUsers = Runtime.getRuntime().exec(arrayOf("su", "-c", "pm list users"))
                val result = procUsers.inputStream.bufferedReader().use { it.readText() }

                var currentName = "Root User"
                for (line in result.lines()) {
                    val match = Regex("""UserInfo\{(\d+):([^:]+):""").find(line)
                    if (match != null) {
                        val userId = match.groupValues[1]
                        val userName = match.groupValues[2]
                        if (userId == currentUserResult) {
                            currentName = userName
                            break
                        }
                    }
                }

                runOnUiThread {
                    currentUserName.text = currentName
                    currentUserId.text = "User ID: $currentUserResult"
                    loadUsersButton.isEnabled = true
                    loadUsersButton.text = "Load Users"
                }
            } catch (_: Exception) {}
        }.start()
    }

    private fun fetchCurrentUser(service: IMyFetchService) {
        Thread {
            try {
                val currentUserResult = service.executeCommand("am get-current-user").trim()
                val result = service.executeCommand("pm list users")
                
                var currentName = "Unknown"
                for (line in result.lines()) {
                    val match = Regex("""UserInfo\{(\d+):([^:]+):""").find(line)
                    if (match != null) {
                        val userId = match.groupValues[1]
                        val userName = match.groupValues[2]
                        if (userId == currentUserResult) {
                            currentName = userName
                            break
                        }
                    }
                }

                runOnUiThread {
                    currentUserName.text = currentName
                    currentUserId.text = "User ID: $currentUserResult"
                }
            } catch (_: Exception) {}
        }.start()
    }

    private fun loadUsers() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val useRoot = prefs.getBoolean("pref_use_root_over_shizuku", false)

        if (useRoot) {
            loadUsersRoot()
            return
        }

        val service = AppDataRepository.activeService ?: run {
            statusText.text = "Fetch Across - Disconnected"
            loadingIndicator.visibility = View.GONE
            loadUsersButton.isEnabled = false
            loadUsersButton.text = "Load Users"
            return
        }

        loadUsersButton.isEnabled = false
        statusText.text = "Fetch Across"
        loadingIndicator.visibility = View.VISIBLE

        Thread {
            try {
                val currentUserResult = service.executeCommand("am get-current-user").trim()
                val result = service.executeCommand("pm list users")

                // Update UI immediately as soon as user list is ready
                runOnUiThread {
                    loadUsersButton.isEnabled = true
                    loadUsersButton.text = "Load Users"
                    loadingIndicator.visibility = View.GONE

                    if (result.startsWith("ERROR:")) {
                        statusText.text = "Fetch Across - Disconnected"
                        return@runOnUiThread
                    }

                    statusText.text = "Fetch Across"
                    displayTargetUsers(result, currentUserResult)
                }

                // Preload current user's app list immediately in background AFTER rendering UI
                preloadCurrentUserAppLists(service, currentUserResult)

            } catch (_: Exception) {
                runOnUiThread {
                    loadUsersButton.isEnabled = true
                    loadUsersButton.text = "Load Users"
                    statusText.text = "Fetch Across - Disconnected"
                    loadingIndicator.visibility = View.GONE
                }
            }
        }.start()
    }

    private fun loadUsersRoot() {
        loadUsersButton.isEnabled = false
        statusText.text = "Fetch Across - Running"
        loadingIndicator.visibility = View.VISIBLE

        Thread {
            try {
                val pUser = Runtime.getRuntime().exec(arrayOf("su", "-c", "am get-current-user"))
                val currentUserResult = pUser.inputStream.bufferedReader().use { it.readText() }.trim()

                val pList = Runtime.getRuntime().exec(arrayOf("su", "-c", "pm list users"))
                val result = pList.inputStream.bufferedReader().use { it.readText() }

                runOnUiThread {
                    loadUsersButton.isEnabled = true
                    loadUsersButton.text = "Load Users"
                    loadingIndicator.visibility = View.GONE
                    statusText.text = "Root Connected"
                    displayTargetUsers(result, currentUserResult)
                }
            } catch (_: Exception) {
                runOnUiThread {
                    loadUsersButton.isEnabled = true
                    loadUsersButton.text = "Load Users"
                    statusText.text = "Root Error"
                    loadingIndicator.visibility = View.GONE
                }
            }
        }.start()
    }

    private fun preloadCurrentUserAppLists(service: IMyFetchService, currentUserIdStr: String) {
        val userId = currentUserIdStr.toIntOrNull() ?: return

        if (AppDataRepository.preloadedAppsResult == null) {
            try {
                val result = service.getInstalledAppsWithLabels(userId, false)
                if (!result.startsWith("ERROR:") && result.isNotBlank()) {
                    AppDataRepository.preloadedAppsResult = result
                }
            } catch (_: Exception) {}
        }

        if (AppDataRepository.preloadedSystemAppsResult == null) {
            try {
                val result = service.getInstalledAppsWithLabels(userId, true)
                if (!result.startsWith("ERROR:") && result.isNotBlank()) {
                    AppDataRepository.preloadedSystemAppsResult = result
                }
            } catch (_: Exception) {}
        }
    }

    private fun displayTargetUsers(output: String, actualCurrentUserId: String) {
        targetUserId = ""
        continueButton.isEnabled = false
        userListContainer.removeAllViews()

        var userCount = 0

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val isClassicUi = prefs.getBoolean("pref_classic_radio_ui", false)

        for (line in output.lines()) {
            val match = Regex("""UserInfo\{(\d+):([^:]+):""").find(line)
            if (match != null) {
                val userId = match.groupValues[1]
                val userName = match.groupValues[2]

                if (userId == actualCurrentUserId) {
                    continue
                }

                val layoutResId = if (isClassicUi) {
                    R.layout.item_target_user_classic
                } else {
                    R.layout.item_target_user
                }

                val view = layoutInflater.inflate(layoutResId, userListContainer, false)
                val userNameView = view.findViewById<TextView>(R.id.userName)
                val userIdView = view.findViewById<TextView>(R.id.userId)
                val radio = view.findViewById<RadioButton>(R.id.userRadio)

                userNameView.text = userName
                userIdView.text = "User ID: $userId"
                radio.tag = userId

                view.setOnHapticClickListener {
                    targetUserId = userId
                    continueButton.isEnabled = true

                    for (i in 0 until userListContainer.childCount) {
                        val child = userListContainer.getChildAt(i)
                        val otherRadio = child.findViewById<RadioButton>(R.id.userRadio)
                        otherRadio?.isChecked = (otherRadio?.tag == targetUserId)
                    }
                }

                radio.setOnHapticClickListener { view.performClick() }
                userListContainer.addView(view)
                userCount++
            }
        }

        statusText.text = if (userCount == 0) "No target users found" else "Fetch Across"
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)

        try {
            Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
        } catch (_: Exception) {}

        super.onDestroy()
    }
}
