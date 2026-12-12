// Mad By Jamal • Asynctric
package com.asynctric.deepai

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebChromeClient.FileChooserParams
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var setupScroll: ScrollView
    private lateinit var setupContent: LinearLayout
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var stepText: TextView
    private lateinit var progress: ProgressBar
    private lateinit var primaryButton: Button
    private lateinit var importButton: Button
    private lateinit var logsToggle: Button
    private lateinit var logsScroll: ScrollView
    private lateinit var logsView: TextView
    private lateinit var popupContainer: FrameLayout
    private lateinit var engineMenu: TextView
    private lateinit var privatePathView: TextView

    private val permissionDots = mutableMapOf<String, TextView>()
    private val permissionButtons = mutableMapOf<String, Button>()

    private var webView: WebView? = null
    private var webViewReady = false
    private var pairingLoaded = false
    private var useBaseUrlNext = false
    private var leftForAuth = false
    private var setupRunning = false
    private var logsVisible = false
    private var errorDialogShown = false
    private var engineExpected = false
    private var importedAppImage: File? = null
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private var webRetries = 0
    private var desktopMode = false
    private var defaultUserAgent = ""

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            refreshPermissions()
        }

    private val storagePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            refreshPermissions()
            if (!StorageAccess.useSharedStorage(this) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                openAllFilesSettings()
            }
        }

    private val fileChooser =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = pendingFileCallback
            pendingFileCallback = null
            callback?.onReceiveValue(
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            )
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                AppState.install.value = InstallState.Working(
                    getString(R.string.setup_step_release),
                    "Checking the selected AppImage…",
                    null,
                    2
                )
                val file = withContext(Dispatchers.IO) { copyImported(uri) }
                if (file == null) {
                    AppState.install.value = InstallState.Idle
                    Toast.makeText(
                        this@MainActivity,
                        R.string.import_invalid,
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    importedAppImage = file
                    startSetup(file)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        RuntimePaths.init(applicationContext)
        RuntimePaths.ensureDirs()
        buildUi()
        observeState()
        refreshPermissions()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val web = webView
                if (web != null && web.visibility == View.VISIBLE && web.canGoBack()) {
                    web.goBack()
                } else {
                    finish()
                }
            }
        })

        if (RootfsInstaller.isInstalled(this) && AsarExtractor.isInstalled()) {
            AppState.install.value = InstallState.Done
            startEngine()
            ensureTools()
        } else {
            AppState.install.value = InstallState.Idle
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        webView?.resumeTimers()
        if (leftForAuth) {
            leftForAuth = false
            Notifier.cancelAuth(this)
            Toast.makeText(this, R.string.auth_returned, Toast.LENGTH_SHORT).show()
            val current = webView?.url
            val host = current?.let { runCatching { Uri.parse(it).host }.getOrNull() }
            if (current.isNullOrBlank() || host !in LOCAL_HOSTS) {
                (AppState.server.value as? ServerState.Ready)?.let { loadBase(it) }
            }
        }
    }

    override fun onDestroy() {
        popupContainer.removeAllViews()
        webView?.let { view ->
            runCatching { view.loadUrl("about:blank") }
            view.removeAllViews()
            view.destroy()
        }
        webView = null
        super.onDestroy()
    }

    private fun buildUi() {
        val ink = ContextCompat.getColor(this, R.color.ink)
        val mist = ContextCompat.getColor(this, R.color.mist)
        val dim = ContextCompat.getColor(this, R.color.mist_dim)
        val accent = ContextCompat.getColor(this, R.color.accent)
        val ok = ContextCompat.getColor(this, R.color.ok)

        root = FrameLayout(this).apply { setBackgroundColor(ink) }
        setContentView(root)

        setupScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        setupContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(32))
        }
        setupScroll.addView(
            setupContent,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        root.addView(
            setupScroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        popupContainer = FrameLayout(this)
        root.addView(popupContainer, FrameLayout.LayoutParams(1, 1))

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_deepai_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(76), dp(76)))

        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, 0, 0)
        }
        val title = TextView(this).apply {
            text = getString(R.string.setup_title)
            setTextColor(mist)
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
        }
        titleBox.addView(title)
        val edition = TextView(this).apply {
            text = getString(R.string.brand_edition)
            setTextColor(accent)
            textSize = 13f
            letterSpacing = 0.08f
            setPadding(0, dp(4), 0, 0)
        }
        titleBox.addView(edition)
        header.addView(
            titleBox,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        setupContent.addView(header)

        val tagline = TextView(this).apply {
            text = getString(R.string.setup_tagline)
            setTextColor(dim)
            textSize = 14f
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp(18), 0, 0)
        }
        setupContent.addView(tagline)

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_card)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val statusParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        statusParams.topMargin = dp(22)
        setupContent.addView(statusCard, statusParams)

        val statusLabel = TextView(this).apply {
            text = getString(R.string.setup_card_status)
            setTextColor(accent)
            textSize = 11f
            letterSpacing = 0.12f
        }
        statusCard.addView(statusLabel)

        statusTitle = TextView(this).apply {
            setTextColor(mist)
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(8), 0, 0)
        }
        statusCard.addView(statusTitle)

        statusDetail = TextView(this).apply {
            setTextColor(dim)
            textSize = 13f
            setLineSpacing(0f, 1.2f)
            setPadding(0, dp(6), 0, 0)
        }
        statusCard.addView(statusDetail)

        stepText = TextView(this).apply {
            setTextColor(accent)
            textSize = 12f
            setPadding(0, dp(10), 0, 0)
        }
        statusCard.addView(stepText)

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(6)
            )
            params.topMargin = dp(12)
            layoutParams = params
        }
        statusCard.addView(progress)

        primaryButton = styledPrimaryButton(getString(R.string.setup_start)) {
            startSetup(importedAppImage)
        }
        val primaryParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        primaryParams.topMargin = dp(18)
        statusCard.addView(primaryButton, primaryParams)

        val runtimeCard = card()
        setupContent.addView(runtimeCard, cardParams())
        runtimeCard.addView(cardTitle(R.string.setup_card_runtime))
        runtimeCard.addView(cardLine(R.string.setup_runtime_line1, mist, 13f))
        runtimeCard.addView(cardLine(R.string.setup_runtime_line2, dim, 13f))
        runtimeCard.addView(cardLine(R.string.setup_runtime_line3, dim, 13f))
        privatePathView = TextView(this).apply {
            setTextColor(accent)
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(0, dp(10), 0, 0)
        }
        runtimeCard.addView(privatePathView)

        val permissionsCard = card()
        setupContent.addView(permissionsCard, cardParams())
        permissionsCard.addView(cardTitle(R.string.setup_card_permissions))
        permissionRow(
            permissionsCard,
            "notifications",
            getString(R.string.perm_notifications),
            getString(R.string.perm_notifications_desc)
        ) { requestNotificationPermission() }
        permissionRow(
            permissionsCard,
            "storage",
            getString(R.string.perm_storage),
            getString(R.string.perm_storage_desc)
        ) { requestStorageAccess() }
        permissionRow(
            permissionsCard,
            "battery",
            getString(R.string.perm_battery),
            getString(R.string.perm_battery_desc)
        ) { requestBatteryExemption() }

        importButton = styledGhostButton(getString(R.string.setup_import)) {
            importLauncher.launch(arrayOf("*/*"))
        }
        val importParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        importParams.topMargin = dp(20)
        setupContent.addView(importButton, importParams)

        logsToggle = styledGhostButton(getString(R.string.setup_logs)) {
            logsVisible = !logsVisible
            logsScroll.visibility = if (logsVisible) View.VISIBLE else View.GONE
            logsToggle.text = getString(
                if (logsVisible) R.string.setup_logs_hide else R.string.setup_logs
            )
            if (logsVisible) updateLogs(Logs.text.value)
        }
        setupContent.addView(logsToggle, cardParams())

        logsView = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 10.5f
            setTextColor(dim)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        logsScroll = ScrollView(this).apply {
            addView(logsView)
            visibility = View.GONE
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_log)
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(240)
            )
            params.topMargin = dp(12)
            layoutParams = params
        }
        setupContent.addView(logsScroll)

        val footer = TextView(this).apply {
            text = getString(R.string.brand_credit)
            setTextColor(dim)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, dp(26), 0, 0)
        }
        setupContent.addView(footer)

        val footerLink = TextView(this).apply {
            text = getString(R.string.brand_footer)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.mist_dim))
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }
        setupContent.addView(footerLink)

        engineMenu = TextView(this).apply {
            text = "⋮"
            gravity = Gravity.CENTER
            setTextColor(mist)
            textSize = 24f
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_fab)
            contentDescription = getString(R.string.menu_trigger)
            elevation = dp(8).toFloat()
            visibility = View.GONE
            setOnClickListener { showEngineMenu(it) }
        }
        val menuParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.END)
        menuParams.topMargin = dp(14)
        menuParams.rightMargin = dp(14)
        root.addView(engineMenu, menuParams)

        privatePathView.text = getString(
            R.string.setup_private_path,
            RuntimePaths.privatePath()
        )
        renderInstall(AppState.install.value)
        setMenuVisible(false)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_card)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun cardParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18) }

    private fun cardTitle(res: Int): TextView = TextView(this).apply {
        text = getString(res)
        setTextColor(ContextCompat.getColor(this@MainActivity, R.color.accent))
        textSize = 11f
        letterSpacing = 0.12f
        setPadding(0, 0, 0, dp(10))
    }

    private fun cardLine(res: Int, color: Int, size: Float): TextView = TextView(this).apply {
        text = getString(res)
        setTextColor(color)
        textSize = size
        setLineSpacing(0f, 1.2f)
        setPadding(0, dp(3), 0, 0)
    }

    private fun permissionRow(
        parent: LinearLayout,
        key: String,
        label: String,
        description: String,
        action: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(4))
        }
        val dot = TextView(this).apply {
            text = "●"
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.mist_dim))
        }
        row.addView(dot, LinearLayout.LayoutParams(dp(22), ViewGroup.LayoutParams.WRAP_CONTENT))

        val textBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, dp(10), 0)
        }
        val name = TextView(this).apply {
            text = label
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.mist))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        }
        textBox.addView(name)
        val desc = TextView(this).apply {
            text = description
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.mist_dim))
            textSize = 12f
            setLineSpacing(0f, 1.15f)
            setPadding(0, dp(2), 0, 0)
        }
        textBox.addView(desc)
        row.addView(textBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val actionButton = Button(this).apply {
            isAllCaps = false
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.mist))
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.button_ghost)
            stateListAnimator = null
            elevation = 0f
            minHeight = dp(38)
            minimumHeight = dp(38)
            minWidth = dp(72)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener {
                if (isEnabled) action()
            }
        }
        row.addView(actionButton)
        parent.addView(row)
        permissionDots[key] = dot
        permissionButtons[key] = actionButton
    }

    private fun styledPrimaryButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setTextColor(Color.WHITE)
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.button_primary)
            stateListAnimator = null
            elevation = 0f
            minHeight = dp(52)
            setOnClickListener { action() }
        }

    private fun styledGhostButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.mist))
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.button_ghost)
            stateListAnimator = null
            elevation = 0f
            minHeight = dp(48)
            setOnClickListener { action() }
        }

    private fun refreshPermissions() {
        if (!::setupContent.isInitialized) return
        updatePermission(
            "notifications",
            PermissionCenter.notificationsGranted(this)
        )
        updatePermission(
            "storage",
            StorageAccess.useSharedStorage(this)
        )
        updatePermission(
            "battery",
            PermissionCenter.batteryExempt(this)
        )
        privatePathView.text = getString(
            R.string.setup_private_path,
            RuntimePaths.privatePath()
        )
    }

    private fun updatePermission(key: String, granted: Boolean) {
        val dot = permissionDots[key] ?: return
        val button = permissionButtons[key] ?: return
        dot.setTextColor(
            ContextCompat.getColor(
                this,
                if (granted) R.color.ok else R.color.mist_dim
            )
        )
        button.text = getString(
            if (granted) R.string.perm_granted else R.string.perm_grant
        )
        button.isEnabled = !granted
        button.alpha = if (granted) 0.55f else 1f
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    AppState.install.collect { renderInstall(it) }
                }
                launch {
                    AppState.server.collect { renderServer(it) }
                }
                launch {
                    Logs.text.collect { if (logsVisible) updateLogs(it) }
                }
            }
        }
    }

    private fun renderInstall(state: InstallState) {
        if (webView?.visibility == View.VISIBLE && state !is InstallState.Failed) return
        when (state) {
            InstallState.Idle -> {
                setupScroll.visibility = View.VISIBLE
                setMenuVisible(false)
                statusTitle.text = getString(R.string.setup_ready_title)
                statusDetail.text = getString(R.string.setup_tagline)
                statusDetail.visibility = View.VISIBLE
                stepText.visibility = View.GONE
                progress.visibility = View.GONE
                primaryButton.visibility = View.VISIBLE
                primaryButton.text = getString(R.string.setup_start)
                importButton.visibility = View.VISIBLE
            }
            is InstallState.Working -> {
                setupScroll.visibility = View.VISIBLE
                setMenuVisible(false)
                statusTitle.text = state.title
                statusDetail.text = state.detail
                statusDetail.visibility = if (state.detail.isBlank()) View.GONE else View.VISIBLE
                if (state.step > 0) {
                    stepText.visibility = View.VISIBLE
                    stepText.text = getString(R.string.setup_step_count, state.step, SETUP_STEPS)
                } else {
                    stepText.visibility = View.GONE
                }
                progress.visibility = View.VISIBLE
                val pct = state.progress
                if (pct == null) {
                    progress.isIndeterminate = true
                } else {
                    progress.isIndeterminate = false
                    progress.progress = pct
                }
                primaryButton.visibility = View.GONE
                importButton.visibility = View.GONE
            }
            InstallState.Done -> {
                setupScroll.visibility = View.VISIBLE
                setMenuVisible(false)
                statusTitle.text = getString(R.string.setup_step_engine)
                statusDetail.text = getString(R.string.setup_done)
                statusDetail.visibility = View.VISIBLE
                stepText.visibility = View.VISIBLE
                stepText.text = getString(R.string.setup_step_count, SETUP_STEPS, SETUP_STEPS)
                progress.visibility = View.VISIBLE
                progress.isIndeterminate = true
                primaryButton.visibility = View.GONE
                importButton.visibility = View.GONE
            }
            is InstallState.Failed -> {
                setupScroll.visibility = View.VISIBLE
                setMenuVisible(false)
                statusTitle.text = getString(R.string.setup_error_title)
                statusDetail.visibility = View.VISIBLE
                statusDetail.text = buildString {
                    append(state.message)
                    if (state.detail.isNotBlank()) append("\n\n").append(state.detail)
                }
                stepText.visibility = View.GONE
                progress.visibility = View.GONE
                primaryButton.visibility = View.VISIBLE
                primaryButton.text = getString(R.string.setup_retry)
                importButton.visibility = View.VISIBLE
                logsVisible = true
                logsScroll.visibility = View.VISIBLE
                logsToggle.text = getString(R.string.setup_logs_hide)
                updateLogs(Logs.text.value)
            }
        }
    }

    private fun renderServer(state: ServerState) {
        when (state) {
            ServerState.Starting -> {
                if (webView?.visibility != View.VISIBLE) {
                    statusTitle.text = getString(R.string.starting_server)
                    statusDetail.visibility = View.GONE
                    stepText.visibility = View.VISIBLE
                    stepText.text = getString(R.string.setup_step_count, SETUP_STEPS, SETUP_STEPS)
                    progress.visibility = View.VISIBLE
                    progress.isIndeterminate = true
                }
            }
            is ServerState.Ready -> {
                engineExpected = true
                setupScroll.visibility = View.GONE
                showWebView()
                setMenuVisible(true)
                loadApp(state)
            }
            is ServerState.Failed -> {
                if (webView?.visibility == View.VISIBLE) {
                    if (!errorDialogShown) {
                        errorDialogShown = true
                        AlertDialog.Builder(this)
                            .setTitle(R.string.server_error)
                            .setMessage(state.message)
                            .setPositiveButton(R.string.restart_server) { _, _ ->
                                errorDialogShown = false
                                restartEngine()
                            }
                            .setNegativeButton(android.R.string.cancel) { _, _ ->
                                errorDialogShown = false
                            }
                            .show()
                    }
                } else {
                    AppState.install.value = InstallState.Failed(
                        getString(R.string.server_error),
                        state.message
                    )
                }
            }
            ServerState.Stopped -> {
                if (engineExpected && webView?.visibility != View.VISIBLE) {
                    AppState.install.value = InstallState.Failed(
                        getString(R.string.server_error),
                        "The engine is not running."
                    )
                }
            }
        }
    }

    private fun updateLogs(text: String) {
        logsView.text = text
        logsScroll.post { logsScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun setMenuVisible(visible: Boolean) {
        if (::engineMenu.isInitialized) {
            engineMenu.visibility = if (visible) View.VISIBLE else View.GONE
        }
    }

    private fun startSetup(imported: File?) {
        if (setupRunning) return
        setupRunning = true
        errorDialogShown = false
        Logs.clear()
        requestNotificationPermission()
        lifecycleScope.launch {
            try {
                ensureFreeSpace()
                if (!RootfsInstaller.isInstalled(this@MainActivity)) {
                    AppState.install.value = InstallState.Working(
                        getString(R.string.setup_step_runtime),
                        getString(R.string.setup_storage_note),
                        0,
                        1
                    )
                    RootfsInstaller.install(this@MainActivity) { done, _ ->
                        val pct = ((done * 100) / EXPECTED_ROOTFS_BYTES).toInt().coerceIn(0, 99)
                        AppState.install.value = InstallState.Working(
                            getString(R.string.setup_step_runtime),
                            getString(R.string.setup_storage_note),
                            pct,
                            1
                        )
                    }
                }

                if (!AppImageExtractor.isInstalled()) {
                    AppState.install.value = InstallState.Working(
                        getString(R.string.setup_step_release),
                        getString(R.string.setup_note),
                        0,
                        2
                    )
                    val image = AppImageProvisioner.ensure(
                        imported = imported,
                        log = { Logs.add(it) },
                        onProgress = { done, total ->
                            val pct = if (total != null && total > 0) {
                                ((done * 100) / total).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            AppState.install.value = InstallState.Working(
                                getString(R.string.setup_step_release),
                                getString(R.string.setup_download_progress, pct),
                                pct,
                                2
                            )
                        }
                    )

                    AppState.install.value = InstallState.Working(
                        getString(R.string.setup_step_extract),
                        getString(R.string.setup_runtime_line1),
                        null,
                        3
                    )
                    AppImageExtractor.extract(image) { message ->
                        AppState.install.value = InstallState.Working(
                            getString(R.string.setup_step_extract),
                            message,
                            null,
                            3
                        )
                    }
                }

                if (!AsarExtractor.isInstalled()) {
                    AsarExtractor.extract { message ->
                        AppState.install.value = InstallState.Working(
                            getString(R.string.setup_step_extract),
                            message,
                            null,
                            3
                        )
                    }
                }

                RuntimeTools.install(this@MainActivity) { message ->
                    AppState.install.value = InstallState.Working(
                        getString(R.string.setup_step_tools),
                        message,
                        null,
                        4
                    )
                }

                AppState.install.value = InstallState.Done
                startEngine()
            } catch (t: Throwable) {
                Logs.add("[setup] ${t.stackTraceToString()}")
                AppState.install.value = InstallState.Failed(
                    t.message ?: t.javaClass.simpleName
                )
            } finally {
                setupRunning = false
            }
        }
    }

    private fun ensureFreeSpace() {
        val free = FileUtils.freeBytes(RuntimePaths.files)
        if (free in 1 until MIN_FREE_BYTES) {
            val gb = String.format("%.1f", free / 1_073_741_824.0)
            throw IllegalStateException(
                "Not enough free space. About 3 GB is required during setup; $gb GB is available."
            )
        }
    }

    private fun copyImported(uri: Uri): File? {
        RuntimePaths.download.mkdirs()
        val target = File(RuntimePaths.download, "imported.AppImage")
        val copied = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output, 256 * 1024) }
            } ?: return null
        }.isSuccess
        if (!copied || !FileUtils.isElf(target) || target.length() < 50L * 1024 * 1024) {
            target.delete()
            return null
        }
        return target
    }

    private fun startEngine() {
        engineExpected = true
        when (AppState.server.value) {
            ServerState.Starting, is ServerState.Ready -> return
            else -> Unit
        }
        AppState.server.value = ServerState.Starting
        try {
            ServerService.start(this)
        } catch (t: Throwable) {
            Logs.add("[server] unable to start service: ${t.message}")
            AppState.server.value = ServerState.Failed(t.message ?: "Unable to start the engine.")
        }
    }

    private fun restartEngine() {
        engineExpected = true
        errorDialogShown = false
        pairingLoaded = false
        useBaseUrlNext = false
        AppState.install.value = InstallState.Done
        ServerController.restart(this)
    }

    private fun stopEngine() {
        engineExpected = false
        pairingLoaded = false
        useBaseUrlNext = false
        ServerService.stop(this)
        webView?.visibility = View.GONE
        setMenuVisible(false)
        setupScroll.visibility = View.VISIBLE
        AppState.install.value = InstallState.Idle
    }

    private fun ensureTools() {
        if (File(RuntimePaths.rootfs, "usr/bin/git").isFile) return
        lifecycleScope.launch {
            runCatching {
                RuntimeTools.install(this@MainActivity) { }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    private fun requestStorageAccess() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            runCatching { storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
            return
        }
        if (!StorageAccess.useSharedStorage(this) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            openAllFilesSettings()
        } else {
            refreshPermissions()
        }
    }

    private fun requestBatteryExemption() {
        if (PermissionCenter.batteryExempt(this)) {
            refreshPermissions()
            return
        }
        if (!PermissionCenter.requestBatteryExemption(this)) {
            Toast.makeText(this, R.string.perm_battery_desc, Toast.LENGTH_LONG).show()
        }
    }

    private fun openAllFilesSettings() {
        try {
            startActivity(PermissionCenter.allFilesSettingsIntent(this))
        } catch (_: ActivityNotFoundException) {
            runCatching {
                startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun showWebView() {
        if (!webViewReady) createWebView()
        webView?.visibility = View.VISIBLE
        setupScroll.visibility = View.GONE
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() {
        val view = WebView(this)
        view.setBackgroundColor(ContextCompat.getColor(this, R.color.ink))
        view.visibility = View.GONE

        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = false
            builtInZoomControls = false
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = userAgentString + " DeepAICodeAndroid/" + BuildConfig.VERSION_NAME
            defaultUserAgent = userAgentString
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                webView: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url ?: return false
                return handleNavigation(url)
            }

            override fun onPageFinished(webView: WebView?, url: String?) {
                super.onPageFinished(webView, url)
                webRetries = 0
                Logs.add("[webview] loaded ${url ?: ""}")
            }

            override fun onReceivedError(
                webView: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    Logs.add("[webview] error ${error?.errorCode}: ${error?.description}")
                    val host = request.url?.host?.lowercase()
                    if (host in LOCAL_HOSTS && webRetries < 6) {
                        webRetries += 1
                        webView?.postDelayed({
                            Logs.add("[webview] retrying local page ($webRetries/6)")
                            webView?.reload()
                        }, 1200L)
                    }
                }
            }

            override fun onRenderProcessGone(
                webView: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                Logs.add("[webview] renderer process gone")
                popupContainer.removeAllViews()
                webView?.let { root.removeView(it); it.destroy() }
                webViewReady = false
                pairingLoaded = false
                useBaseUrlNext = true
                createWebView()
                webView?.visibility = View.VISIBLE
                (AppState.server.value as? ServerState.Ready)?.let { loadBase(it) }
                return true
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                pendingFileCallback?.onReceiveValue(null)
                pendingFileCallback = filePathCallback
                val params = fileChooserParams ?: run {
                    pendingFileCallback = null
                    return false
                }
                return try {
                    fileChooser.launch(params.createIntent())
                    true
                } catch (t: Throwable) {
                    pendingFileCallback = null
                    Logs.add("[webview] file chooser failed: ${t.message}")
                    false
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message
            ): Boolean {
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                val popup = newPopupWebView()
                popupContainer.addView(popup, FrameLayout.LayoutParams(1, 1))
                transport.webView = popup
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView?) {
                if (window != null && window !== webView) {
                    popupContainer.removeView(window)
                    window.destroy()
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                val message = consoleMessage ?: return true
                if (message.messageLevel() >= ConsoleMessage.MessageLevel.WARNING) {
                    Logs.add("[console] ${message.message()} (${message.sourceId()}:${message.lineNumber()})")
                }
                return true
            }
        }

        view.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (url.startsWith("http://") || url.startsWith("https://")) {
                enqueueDownload(url, userAgent, contentDisposition, mimeType)
            } else {
                Logs.add("[download] unsupported scheme: $url")
                Toast.makeText(this, R.string.download_failed, Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(
            view,
            0,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        webView = view
        webViewReady = true
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun newPopupWebView(): WebView {
        val popup = WebView(this)
        popup.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            userAgentString = defaultUserAgent.ifBlank { userAgentString }
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(popup, true)
        popup.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                popupView: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url ?: return false
                return handleNavigation(url)
            }
        }
        popup.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message
            ): Boolean {
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                val nested = newPopupWebView()
                popupContainer.addView(nested, FrameLayout.LayoutParams(1, 1))
                transport.webView = nested
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView?) {
                if (window != null) {
                    popupContainer.removeView(window)
                    window.destroy()
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }
        }
        return popup
    }

    private fun loadApp(state: ServerState.Ready) {
        val view = webView ?: return
        val baseUrl = "http://127.0.0.1:${state.port}/"
        val target = when {
            useBaseUrlNext -> baseUrl
            !pairingLoaded && !state.pairingUrl.isNullOrBlank() -> state.pairingUrl
            !pairingLoaded -> baseUrl
            else -> return
        }
        useBaseUrlNext = false
        pairingLoaded = true
        webRetries = 0
        Logs.add("[webview] loading $target")
        view.loadUrl(target)
        view.requestFocus()
    }

    private fun loadBase(state: ServerState.Ready) {
        if (!webViewReady) createWebView()
        val view = webView ?: return
        val baseUrl = "http://127.0.0.1:${state.port}/"
        useBaseUrlNext = true
        pairingLoaded = true
        webView?.visibility = View.VISIBLE
        setupScroll.visibility = View.GONE
        setMenuVisible(true)
        view.loadUrl(baseUrl)
    }

    private fun handleNavigation(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "http" || scheme == "https") {
            val host = uri.host?.lowercase() ?: return false
            if (host in LOCAL_HOSTS) return false
            if (AUTH_HOSTS.any { host == it || host.endsWith(".$it") }) {
                leftForAuth = true
                Notifier.showAuth(this)
            }
            return openExternal(uri)
        }
        if (scheme == "about" || scheme == "data" || scheme == "blob" || scheme == "javascript") {
            return false
        }
        if (scheme == "intent") {
            return runCatching {
                val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                startActivity(intent)
                true
            }.getOrDefault(false)
        }
        return openExternal(uri)
    }

    private fun openExternal(uri: Uri): Boolean {
        if (ChromeHandoff.openUrl(this, uri)) return true
        Logs.add("[webview] no handler for $uri")
        return false
    }

    private fun openInChrome() {
        val state = AppState.server.value as? ServerState.Ready
        if (state == null) {
            Toast.makeText(this, R.string.server_error, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, R.string.chrome_preparing, Toast.LENGTH_SHORT).show()
        ChromeHandoff.open(this, state.port, webView) { opened, reason ->
            val message = when {
                !opened -> R.string.chrome_failed
                reason == "fallback" -> R.string.chrome_fallback
                else -> R.string.chrome_opened
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun enqueueDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ) {
        runCatching {
            val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(name)
                setDescription(getString(R.string.app_name))
                setMimeType(mimeType)
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                CookieManager.getInstance().getCookie(url)?.let { cookie ->
                    addRequestHeader("Cookie", cookie)
                }
            }
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            Toast.makeText(
                this,
                getString(R.string.download_started, name),
                Toast.LENGTH_SHORT
            ).show()
        }.onFailure {
            Logs.add("[download] failed: ${it.message}")
            Toast.makeText(this, R.string.download_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun showEngineMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, MENU_RELOAD, 0, R.string.menu_reload)
        popup.menu.add(0, MENU_CHROME, 1, R.string.menu_chrome)
        popup.menu.add(
            0,
            MENU_DESKTOP,
            2,
            if (desktopMode) R.string.menu_desktop_on else R.string.menu_desktop_off
        )
        popup.menu.add(0, MENU_RESTART, 3, R.string.menu_restart)
        popup.menu.add(0, MENU_STOP, 4, R.string.menu_stop)
        popup.menu.add(0, MENU_ABOUT, 5, R.string.menu_about)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_RELOAD -> {
                    webView?.reload()
                    true
                }
                MENU_CHROME -> {
                    openInChrome()
                    true
                }
                MENU_DESKTOP -> {
                    toggleDesktopMode()
                    true
                }
                MENU_RESTART -> {
                    restartEngine()
                    true
                }
                MENU_STOP -> {
                    stopEngine()
                    true
                }
                MENU_ABOUT -> {
                    showAbout()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun toggleDesktopMode() {
        val view = webView ?: return
        desktopMode = !desktopMode
        view.settings.apply {
            useWideViewPort = true
            loadWithOverviewMode = desktopMode
            userAgentString = if (desktopMode) DESKTOP_USER_AGENT else defaultUserAgent
            builtInZoomControls = desktopMode
            displayZoomControls = false
        }
        view.reload()
        Toast.makeText(
            this,
            if (desktopMode) R.string.menu_desktop_on else R.string.menu_desktop_off,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle(R.string.about_title)
            .setMessage(getString(R.string.about_body, BuildConfig.VERSION_NAME))
            .setPositiveButton(R.string.about_ok, null)
            .show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val SETUP_STEPS = 5
        private const val EXPECTED_ROOTFS_BYTES = 320_000_000L
        private const val MIN_FREE_BYTES = 3_000_000_000L
        private const val MENU_RELOAD = 1
        private const val MENU_CHROME = 2
        private const val MENU_DESKTOP = 3
        private const val MENU_RESTART = 4
        private const val MENU_STOP = 5
        private const val MENU_ABOUT = 6
        private val LOCAL_HOSTS = setOf("127.0.0.1", "localhost", "::1")
        private val AUTH_HOSTS = listOf(
            "accounts.google.com",
            "accounts.youtube.com",
            "appleid.apple.com",
            "github.com",
            "login.microsoftonline.com",
            "auth.openai.com",
            "claude.ai",
            "api.deepai.org"
        )
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/140.0.0.0 Safari/537.36"
    }
}
// Mad By Jamal • Asynctric
