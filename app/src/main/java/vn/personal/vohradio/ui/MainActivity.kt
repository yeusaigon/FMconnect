package vn.personal.vohradio.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.SearchManager
import android.appwidget.AppWidgetManager
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch
import vn.personal.vohradio.BuildConfig
import vn.personal.vohradio.R
import vn.personal.vohradio.data.AmbientLightMonitor
import vn.personal.vohradio.data.AppShortcutRepository
import vn.personal.vohradio.data.ConfigBackupHelper
import vn.personal.vohradio.data.DeviceEnvironmentDetector
import vn.personal.vohradio.data.DeviceEnvironmentSnapshot
import vn.personal.vohradio.data.DeviceRunMode
import vn.personal.vohradio.data.DriverAppEntry
import vn.personal.vohradio.data.DriverMapsHelper
import vn.personal.vohradio.data.DriverToolsRepository
import vn.personal.vohradio.data.DrivingSensorFusion
import vn.personal.vohradio.data.VehicleCareEvaluator
import vn.personal.vohradio.data.FoldablePostureClassifier
import vn.personal.vohradio.data.GitHubReleaseInfo
import vn.personal.vohradio.data.GitHubUpdateChecker
import vn.personal.vohradio.data.HardwareSensorSnapshot
import vn.personal.vohradio.data.InternationalCatalog
import vn.personal.vohradio.data.LocalMusicRepository
import vn.personal.vohradio.data.LocalTrack
import vn.personal.vohradio.data.PodcastChannel
import vn.personal.vohradio.data.PodcastRepository
import vn.personal.vohradio.data.PodcastResolveResult
import vn.personal.vohradio.data.PodcastSearchHit
import vn.personal.vohradio.data.PostureLayoutSpec
import vn.personal.vohradio.data.RadioStation
import vn.personal.vohradio.data.LiveCaptionPolicy
import vn.personal.vohradio.data.LiveCaptionRepository
import vn.personal.vohradio.data.LiveScenarioContext
import vn.personal.vohradio.data.ScenarioAction
import vn.personal.vohradio.data.ScenarioCategory
import vn.personal.vohradio.data.SettingsSearchEngine
import vn.personal.vohradio.data.SettingsSearchItem
import vn.personal.vohradio.data.SmartScenario
import vn.personal.vohradio.data.SmartScenarioEngine
import vn.personal.vohradio.data.StationLayoutPolicy
import vn.personal.vohradio.data.StationRepository
import vn.personal.vohradio.data.UiPostureMode
import vn.personal.vohradio.data.VietnamCalendar
import vn.personal.vohradio.data.WindowPostureInput
import vn.personal.vohradio.databinding.ActivityMainBinding
import vn.personal.vohradio.service.ArtworkGenerator
import vn.personal.vohradio.service.AudioEnhancerManager
import vn.personal.vohradio.service.AudioVisualizerHub
import vn.personal.vohradio.service.LiveCaptionManager
import vn.personal.vohradio.service.LiveCaptionState
import vn.personal.vohradio.service.RadioPlaybackService
import vn.personal.vohradio.service.VehicleReminderNotifier
import vn.personal.vohradio.widget.FMConnectCompactWidgetProvider
import vn.personal.vohradio.widget.FMConnectWidgetProvider
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: StationRepository
    private lateinit var driverToolsRepo: DriverToolsRepository
    private lateinit var musicRepository: LocalMusicRepository
    private lateinit var podcastRepository: PodcastRepository
    private lateinit var appShortcutRepo: AppShortcutRepository
    private lateinit var liveCaptionRepo: LiveCaptionRepository
    private var currentCaptionState: LiveCaptionState = LiveCaptionState()
    private val liveCaptionListener: (LiveCaptionState) -> Unit = { state ->
        currentCaptionState = state
        renderLiveCaptionsUi()
    }
    private var selectedPodcastChannelId: String? = null
    private var lastPodcastActiveId: String? = null
    private var lastPodcastPlaying: Boolean = false
    private var currentSheetBaseSub: String = ""
    private var ambientLightMonitor: AmbientLightMonitor? = null
    private var drivingSensorFusion: DrivingSensorFusion? = null
    private var sensorDarkNow: Boolean = false
    private var pendingNotifCallback: (() -> Unit)? = null
    private var vehicleCareSummaryTv: TextView? = null
    private var rescueSummaryTv: TextView? = null
    private var mapsShortcutSummaryTv: TextView? = null
    private var weatherSummaryTv: TextView? = null
    private var coverSwipeStartX = 0f
    private var coverSwipeDragging = false
    private var allStations: List<RadioStation> = emptyList()
    private var allTracks: List<LocalTrack> = emptyList()
    private lateinit var stationAdapter: StationAdapter
    private lateinit var intlStationAdapter: IntlStationAdapter
    private lateinit var orderAdapter: OrderAdapter
    private lateinit var trackAdapter: TrackAdapter
    private var greetingPlayedThisLaunch = false
    private var isSheetOpen = false
    private var isUserSeeking = false
    private var lastSheetArtKey: String? = null
    private var activeTabId = R.id.nav_home
    private var currentSettingsSub = SUB_HUB
    private var sheetDragStartY = 0f
    private var pendingLaunchAction: String? = null
    private var pendingVoiceQuery: String? = null
    private val scenarioCooldownMap = mutableMapOf<String, Long>()
    private var latestUpdateAvailableNow: Boolean = false
    private val appLaunchMs = System.currentTimeMillis()
    private var streamErrorCount = 0
    private var offlineSinceMs = 0L
    private var phantomNetSinceMs = 0L
    private var uiNetCallbackRegistered = false
    private val scenarioDelayedCheckRunnable = Runnable { evaluateLiveScenariosNow() }
    private val uiNetworkCallback = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) {
            runOnUiThread {
                mainHandler.removeCallbacks(scenarioDelayedCheckRunnable)
                mainHandler.postDelayed(scenarioDelayedCheckRunnable, 1_800L)
            }
        }

        override fun onLost(network: android.net.Network) {
            runOnUiThread {
                if (offlineSinceMs == 0L) offlineSinceMs = System.currentTimeMillis()
                mainHandler.removeCallbacks(scenarioDelayedCheckRunnable)
                mainHandler.postDelayed(scenarioDelayedCheckRunnable, 6_500L)
            }
        }

        override fun onCapabilitiesChanged(
            network: android.net.Network,
            networkCapabilities: android.net.NetworkCapabilities
        ) {
            val validated = networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            runOnUiThread {
                if (validated) {
                    offlineSinceMs = 0L
                    phantomNetSinceMs = 0L
                } else if (networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    if (phantomNetSinceMs == 0L) {
                        phantomNetSinceMs = System.currentTimeMillis()
                        mainHandler.removeCallbacks(scenarioDelayedCheckRunnable)
                        mainHandler.postDelayed(scenarioDelayedCheckRunnable, 8_500L)
                    }
                }
            }
        }
    }
    private var scenarioAutoHideRunnable: Runnable? = null
    private var lastRawLeftInsetPx = 0
    private var lastRawRightInsetPx = 0
    private var lastTopInsetPx = 0
    private var lastBottomInsetPx = 0
    private var activeSafeLeftPx = 0
    private var activeSafeRightPx = 0
    private var lastCarLandscapeApplied: Boolean? = null
    private var lastCarNarrowApplied: Boolean? = null
    private var carPodcastCardHeightPx: Int = 0
    private var latestFoldingFeature: FoldingFeature? = null
    private var currentPostureSpec: PostureLayoutSpec = PostureLayoutSpec(UiPostureMode.PHONE_PORTRAIT)
    private var lastPostureModeApplied: UiPostureMode? = null
    private var lastRootMeasuredW = 0
    private var lastRootMeasuredH = 0
    private var isActivityStarted = false
    private var lastFlexPresetActiveId: String? = null
    private var lastFlexPresetPlaying: Boolean = false
    private lateinit var backCallback: OnBackPressedCallback

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controller: MediaController?
        get() = if (controllerFuture?.isDone == true) controllerFuture?.get() else null

    private val seekUpdateRunnable = object : Runnable {
        override fun run() {
            val ctrl = controller ?: return
            val isLocalOrPod = ctrl.currentMediaItem?.mediaId?.let { it.startsWith("local_") || PodcastRepository.isPodcastId(it) } == true
            val needsSeekTick = isSheetOpen || isPersistentStudioVisible()
            if (needsSeekTick && isLocalOrPod && !isUserSeeking) {
                val dur = ctrl.duration.takeIf { it > 0L }
                    ?: allTracks.firstOrNull { it.id == ctrl.currentMediaItem?.mediaId }?.durationMs
                    ?: 0L
                val safeDur = dur.coerceAtLeast(1000L)
                val pos = ctrl.currentPosition.coerceAtLeast(0L)
                val clampedPos = pos.coerceAtMost(safeDur).toInt()
                val elapsedText = LocalTrack.formatDuration(pos)
                val durText = LocalTrack.formatDuration(dur)
                binding.sheetSeekBar.max = safeDur.toInt()
                binding.sheetSeekBar.progress = clampedPos
                binding.tvSheetPos.text = elapsedText
                binding.tvSheetDur.text = durText
                binding.foldableStage.seekStudio.max = safeDur.toInt()
                binding.foldableStage.seekStudio.progress = clampedPos
                binding.foldableStage.tvStudioElapsed.text = elapsedText
                binding.foldableStage.tvStudioDuration.text = durText
                mainHandler.postDelayed(this, 500L)
            }
        }
    }

    private val sleepTimerTickRunnable = object : Runnable {
        override fun run() {
            val remMs = repository.getRemainingSleepTimerMs()
            if (remMs > 0L) {
                updateSleepTimerUi(controller)
                mainHandler.postDelayed(this, 1_000L)
            } else {
                if (repository.getSleepTimerEndAtMs() > 0L || repository.getSleepTimerMinutes() > 0) {
                    repository.setSleepTimerMinutes(0)
                    repository.setSleepTimerEndAtMs(0L)
                }
                updateSleepTimerUi(controller)
            }
        }
    }

    private fun attachPressFeedback(view: View, scaleDown: Float = 0.92f) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(scaleDown).scaleY(scaleDown).setDuration(75L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(170L)
                        .setInterpolator(OvershootInterpolator(1.35f)).start()
            }
            false
        }
    }

    private fun spinRefreshIcon(view: View) {
        view.animate().cancel()
        view.rotation = 0f
        view.animate().rotation(360f).setDuration(480L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun resolveSelectableRipple(): Int {
        val tv = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true)
        return tv.resourceId
    }

    private fun updateSleepTimerUi(player: Player?) {
        val remMs = repository.getRemainingSleepTimerMs()
        val active = remMs > 0L
        val presetMin = if (active) repository.getSleepTimerMinutes() else 0

        if (active) {
            val countdown = StationRepository.formatSleepTimerCountdown(remMs)
            val softBg = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fm_accent_soft_bg))
            val softText = ContextCompat.getColor(this, R.color.fm_accent_soft_text)
            val softIcon = ColorStateList.valueOf(softText)
            binding.tvSleepTimerStatus.text = if (isEnglishUi()) "Counting down: $countdown" else "Đang đếm ngược: $countdown"
            listOf(binding.btnSheetSleepTimer, binding.foldableStage.btnStudioTimer, binding.foldableStage.btnFlexTimer).forEach { btn ->
                btn.text = countdown
                btn.backgroundTintList = softBg
                btn.setTextColor(softText)
                btn.iconTint = softIcon
                btn.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fm_accent_cyan))
            }
            binding.tvSheetSub.text = if (currentSheetBaseSub.isNotBlank()) {
                "$currentSheetBaseSub · Tắt $countdown"
            } else {
                "Tắt sau $countdown"
            }
        } else {
            val tonalBg = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fm_tonal_bg))
            val tonalText = ContextCompat.getColor(this, R.color.fm_tonal_text)
            val tonalIcon = ColorStateList.valueOf(tonalText)
            binding.tvSleepTimerStatus.text = if (isEnglishUi()) "Sleep timer: Off" else "Hẹn giờ tắt: Tắt"
            listOf(binding.btnSheetSleepTimer, binding.foldableStage.btnStudioTimer, binding.foldableStage.btnFlexTimer).forEach { btn ->
                btn.text = getString(R.string.sheet_timer)
                btn.backgroundTintList = tonalBg
                btn.setTextColor(tonalText)
                btn.iconTint = tonalIcon
                btn.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fm_card_stroke))
            }
            if (currentSheetBaseSub.isNotBlank() || player != null) {
                binding.tvSheetSub.text = currentSheetBaseSub
            }
        }
        styleSegPillButton(binding.btnTimerOff, presetMin == 0)
        styleSegPillButton(binding.btnTimer15, presetMin == 15)
        styleSegPillButton(binding.btnTimer30, presetMin == 30)
        styleSegPillButton(binding.btnTimer60, presetMin == 60)
        styleSegPillButton(binding.btnTimer90, presetMin == 90)
    }

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val cb = pendingNotifCallback
            pendingNotifCallback = null
            if (granted) {
                cb?.invoke()
            } else {
                Toast.makeText(
                    this,
                    if (isEnglishUi()) "Notification permission denied." else "Chưa cấp quyền thông báo trên thiết bị.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    private fun ensureNotificationPermission(onGranted: () -> Unit) {
        if (VehicleReminderNotifier.hasNotificationPermission(this)) {
            onGranted()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingNotifCallback = onGranted
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onGranted()
        }
    }

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                rescanMusicAndNotify()
            } else {
                updateMusicListUi()
                Toast.makeText(this, "Chưa cấp quyền đọc nhạc trên thiết bị.", Toast.LENGTH_SHORT).show()
            }
        }

    private val bluetoothPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                showBtCarPickerDialog()
            } else {
                repository.setBtAutoTriggerEnabled(false)
                syncSettingsControls()
                Toast.makeText(this, "Cần quyền Bluetooth để nhận diện loa/màn xe.", Toast.LENGTH_SHORT).show()
            }
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
            if (uri == null) return@registerForActivityResult
            try {
                val json = ConfigBackupHelper.exportToJson(this)
                contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(this, "Đã xuất file sao lưu cấu hình!", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Không xuất được file sao lưu.", Toast.LENGTH_SHORT).show()
            }
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@registerForActivityResult
            try {
                val json = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: return@registerForActivityResult
                if (ConfigBackupHelper.importFromJson(this, json)) {
                    allStations = repository.loadConfig().stations
                    stationAdapter.submitList(allStations)
                    orderAdapter.replaceItems(allStations)
                    ArtworkGenerator.clearCache()
                    applySavedNightMode(repository.getUiTheme())
                    applySavedAppLanguage(repository.getAppLanguage())
                    applyWallpaperTheme()
                    applyVisualizerStyle(repository.getVisualizerStyle())
                    LiveCaptionManager.addListener(liveCaptionListener)
                    renderPodcastChannelGrid()
                    renderPodcastCatalogManager()
                    rebuildStartupStationOptions()
                    refreshDriverAppsDock()
                    applyAdaptiveOrientationPolicy()
                    applyResponsiveLayout()
                    sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
                    sendServiceCommand(
                        RadioPlaybackService.CMD_SET_EQ_PRESET,
                        Bundle().apply { putString(RadioPlaybackService.EXTRA_EQ_PRESET, repository.getAudioEqPreset()) }
                    )
                    sendServiceCommand(RadioPlaybackService.CMD_SET_PODCAST_PRO)
                    syncSettingsControls()
                    if (repository.isSmartScenariosEnabled()) {
                        triggerDiscreteScenario("S086")
                    } else {
                        Toast.makeText(this, "Đã khôi phục toàn bộ cấu hình!", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this, "File sao lưu không hợp lệ.", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                Toast.makeText(this, "Không đọc được file sao lưu.", Toast.LENGTH_SHORT).show()
            }
        }

    private val pickWallpaperLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) {
                ioExecutor.execute {
                    saveCustomWallpaper(uri)
                    runOnUiThread {
                        repository.setWallpaperTheme("custom")
                        ArtworkGenerator.clearCache()
                        applyWallpaperTheme()
                        syncSettingsControls()
                        sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        repository = StationRepository(this)
        driverToolsRepo = DriverToolsRepository(this)
        musicRepository = LocalMusicRepository(this)
        podcastRepository = PodcastRepository(this)
        appShortcutRepo = AppShortcutRepository(this)
        liveCaptionRepo = LiveCaptionRepository(this)
        applySavedAppLanguage(repository.getAppLanguage())
        applySavedNightMode(repository.getUiTheme())

        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarAppearance()
        applySystemBarInsets()

        allStations = repository.loadConfig().stations
        applyAdaptiveOrientationPolicy()
        greetingPlayedThisLaunch = savedInstanceState?.getBoolean(STATE_GREETING_DONE, false) ?: false
        activeTabId = savedInstanceState?.getInt(STATE_ACTIVE_TAB, R.id.nav_home) ?: R.id.nav_home
        currentSettingsSub = savedInstanceState?.getString(STATE_SETTINGS_SUB, SUB_HUB) ?: SUB_HUB
        isSheetOpen = savedInstanceState?.getBoolean(STATE_SHEET_OPEN, false) ?: false
        pendingLaunchAction = intent?.action
        pendingVoiceQuery = intent?.getStringExtra(SearchManager.QUERY)

        // Clean up any stale expired sleep timer on launch
        if (repository.getSleepTimerEndAtMs() > 0L && repository.getRemainingSleepTimerMs() == 0L) {
            repository.setSleepTimerMinutes(0)
            repository.setSleepTimerEndAtMs(0L)
        }
        setupLists()
        setupMusicPage()
        setupBottomNavigation()
        setupMiniAndSheetPlayer()
        setupFoldableControls()
        setupHomeCategorySwitcher()
        setupSettingsHubNavigation()
        setupSettingsControls()
        setupDriverToolsUi()
        setupSettingsSearch()
        setupSmartScenarioBanner()
        setupBackNavigation()

        binding.bottomAiGlow.setAiEdgeMode(true)
        binding.foldableStage.studioAiGlow.setAiEdgeMode(true)
        binding.foldableStage.flexAiGlow.setAiEdgeMode(true)
        applyWallpaperTheme()
        updateGreetingBanner()
        updateAmbientGlow(allStations.firstOrNull())
        applyVisualizerStyle(repository.getVisualizerStyle())
        applyResponsiveLayout()
        refreshDriverAppsDock()

        // Observe Jetpack WindowManager FoldingFeature live (unfold, fold, Flex half-open tabletop)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@MainActivity)
                    .windowLayoutInfo(this@MainActivity)
                    .collect { layoutInfo ->
                        val feature = layoutInfo.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
                        if (feature != latestFoldingFeature) {
                            latestFoldingFeature = feature
                            applyAdaptiveOrientationPolicy()
                            applyResponsiveLayout()
                            syncSettingsControls()
                        }
                    }
            }
        }

        // Re-align Dual-Pane / Flex hinge bounds whenever window width/height genuinely changes
        binding.rootContainer.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val newW = right - left
            val newH = bottom - top
            if (newW > 0 && newH > 0 && (newW != lastRootMeasuredW || newH != lastRootMeasuredH)) {
                lastRootMeasuredW = newW
                lastRootMeasuredH = newH
                binding.rootContainer.post { applyResponsiveLayout() }
            }
        }

        ambientLightMonitor = AmbientLightMonitor(this) { isDark ->
            sensorDarkNow = isDark
            runOnUiThread {
                if (isDark) evaluateLiveScenariosNow()
            }
        }
        drivingSensorFusion = DrivingSensorFusion(this) { hw ->
            runOnUiThread {
                val env = currentDeviceEnvironment(hw)
                if (hw.vehicleMovingByAccel && env.mode == DeviceRunMode.DIRECT_HEAD_UNIT) {
                    evaluateLiveScenariosNow()
                }
            }
        }
        LiveCaptionManager.addListener(liveCaptionListener)

        binding.bottomNav.selectedItemId = activeTabId
        binding.tvSheetHeaderTag.visibility = View.GONE
        showTab(activeTabId, animate = false)
        showSettingsSubPage(currentSettingsSub, animate = false)

        if (savedInstanceState != null) {
            binding.splashOverlay.visibility = View.GONE
            if (isSheetOpen) showSheetImmediate()
        } else if (isDirectLaunchAction(pendingLaunchAction)) {
            binding.splashOverlay.visibility = View.GONE
            syncBackCallbackState()
        } else {
            runBrandedSplash()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingLaunchAction = intent.action
        pendingVoiceQuery = intent.getStringExtra(SearchManager.QUERY)
        consumePendingLaunchAction()
    }

    private fun isDirectLaunchAction(action: String?): Boolean {
        return action == ACTION_OPEN_PLAYER ||
            action == ACTION_SHORTCUT_PLAY_LAST ||
            action == ACTION_SHORTCUT_JUMP_910 ||
            action == ACTION_SHORTCUT_OPEN_MUSIC ||
            action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH
    }

    private fun consumePendingLaunchAction() {
        val act = pendingLaunchAction ?: return
        val ctrl = controller ?: return
        val vQuery = pendingVoiceQuery.orEmpty()
        pendingLaunchAction = null
        pendingVoiceQuery = null
        when (act) {
            MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH -> {
                sendServiceCommand(
                    RadioPlaybackService.CMD_VOICE_QUERY,
                    Bundle().apply { putString(RadioPlaybackService.EXTRA_QUERY, vQuery) }
                )
                openNowPlayingSheet()
            }
            ACTION_OPEN_PLAYER -> {
                if (ctrl.isPlaying || ctrl.playWhenReady) openNowPlayingSheet()
            }
            ACTION_SHORTCUT_PLAY_LAST -> {
                sendServiceCommand(RadioPlaybackService.CMD_JUMP_LAST_RADIO)
                openNowPlayingSheet()
            }
            ACTION_SHORTCUT_JUMP_910 -> {
                sendServiceCommand(RadioPlaybackService.CMD_JUMP_VOVGT)
                openNowPlayingSheet()
            }
            ACTION_SHORTCUT_OPEN_MUSIC -> {
                binding.bottomNav.selectedItemId = R.id.nav_music
                showTab(R.id.nav_music, animate = false)
            }
        }
    }

    private fun pinWidget(providerClass: Class<*>, label: String) {
        val mgr = AppWidgetManager.getInstance(this)
        val component = ComponentName(this, providerClass)
        if (mgr.isRequestPinAppWidgetSupported) {
            val ok = mgr.requestPinAppWidget(component, null, null)
            if (!ok) {
                Toast.makeText(this, "Nhấn giữ màn hình chính → Widget → FM Connect", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Nhấn giữ màn hình chính → Widget → chọn FM Connect ($label)", Toast.LENGTH_LONG).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_ACTIVE_TAB, activeTabId)
        outState.putString(STATE_SETTINGS_SUB, currentSettingsSub)
        outState.putBoolean(STATE_SHEET_OPEN, isSheetOpen)
        outState.putBoolean(STATE_GREETING_DONE, greetingPlayedThisLaunch)
    }

    private fun isNightActive(): Boolean {
        val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    private fun applySavedNightMode(theme: String) {
        val desiredMode = when (theme) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "system" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_YES
        }
        if (AppCompatDelegate.getDefaultNightMode() != desiredMode) {
            AppCompatDelegate.setDefaultNightMode(desiredMode)
        }
    }

    private fun applySystemBarAppearance() {
        val isLight = !isNightActive()
        val insetsCtrl = WindowInsetsControllerCompat(window, window.decorView)
        insetsCtrl.isAppearanceLightStatusBars = isLight
        insetsCtrl.isAppearanceLightNavigationBars = isLight
    }

    private fun isCarUiMode(): Boolean {
        val uiModeType = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        val hasAutoFeature = try {
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_AUTOMOTIVE)
        } catch (_: Exception) {
            false
        }
        return uiModeType == Configuration.UI_MODE_TYPE_CAR || hasAutoFeature
    }

    private fun isLandscapeWide(): Boolean =
        isWideScreen() && resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val mask = WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.tappableElement()
            val bars = insets.getInsets(mask)
            lastRawLeftInsetPx = bars.left
            lastRawRightInsetPx = bars.right
            lastTopInsetPx = bars.top
            lastBottomInsetPx = bars.bottom
            reapplyEdgeInsets()
            insets
        }
    }

    private fun reapplyEdgeInsets() {
        val mode = repository.getCarDockSide()
        val extraDockPx = dp(92)
        val (safeLeft, safeRight) = when (mode) {
            "off" -> 0 to 0
            "left" -> maxOf(lastRawLeftInsetPx, extraDockPx) to lastRawRightInsetPx
            "right" -> lastRawLeftInsetPx to maxOf(lastRawRightInsetPx, extraDockPx)
            else -> {
                if (lastRawLeftInsetPx > 0 || lastRawRightInsetPx > 0) {
                    lastRawLeftInsetPx to lastRawRightInsetPx
                } else if (isCarUiMode()) {
                    extraDockPx to 0
                } else {
                    0 to 0
                }
            }
        }
        activeSafeLeftPx = safeLeft
        activeSafeRightPx = safeRight
        applyPageInsetsForCurrentPosture()

        val isCompactLandSheet = isWideScreen() && resources.configuration.screenHeightDp < 480
        binding.sheetInnerContainer.setPadding(
            safeLeft + dp(if (isCompactLandSheet) 14 else 20),
            lastTopInsetPx + dp(if (isCompactLandSheet) 4 else 10),
            safeRight + dp(if (isCompactLandSheet) 14 else 20),
            lastBottomInsetPx + dp(if (isCompactLandSheet) 40 else if (isWideScreen()) 48 else 18)
        )
        val miniLp = binding.miniPlayerCard.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        if (miniLp != null) {
            miniLp.marginStart = safeLeft + dp(10)
            miniLp.marginEnd = safeRight + dp(10)
            binding.miniPlayerCard.layoutParams = miniLp
        }
        val carBarLp = binding.carUnifiedBar.root.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        if (carBarLp != null) {
            carBarLp.marginStart = safeLeft + dp(10)
            carBarLp.marginEnd = safeRight + dp(10)
            carBarLp.bottomMargin = lastBottomInsetPx + dp(6)
            binding.carUnifiedBar.root.layoutParams = carBarLp
        }
        val scenarioLp = binding.smartScenarioBanner.root.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        if (scenarioLp != null) {
            scenarioLp.topMargin = lastTopInsetPx + dp(8)
            scenarioLp.marginStart = safeLeft + dp(12)
            scenarioLp.marginEnd = safeRight + dp(12)
            binding.smartScenarioBanner.root.layoutParams = scenarioLp
        }
        binding.bottomNav.setPadding(safeLeft, 0, safeRight, lastBottomInsetPx)
        updateCarDockStatusHint()
    }

    private fun applyPageInsetsForCurrentPosture() {
        val dualOrPhoneLand = isDualPaneOrPhoneLandscape()
        val flexMode = currentPostureSpec.mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP

        val railLp = binding.adaptiveRail.root.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        if (railLp != null) {
            val targetW = if (currentPostureSpec.mode == UiPostureMode.PHONE_LANDSCAPE) dp(56) else dp(64)
            if (railLp.width != targetW || railLp.marginStart != activeSafeLeftPx) {
                railLp.width = targetW
                railLp.marginStart = activeSafeLeftPx
                binding.adaptiveRail.root.layoutParams = railLp
            }
        }
        binding.adaptiveRail.root.setPadding(dp(6), lastTopInsetPx + dp(10), dp(6), lastBottomInsetPx + dp(12))

        if (dualOrPhoneLand) {
            binding.pageHome.setPadding(dp(12), lastTopInsetPx + dp(8), dp(8), lastBottomInsetPx + dp(8))
            binding.pagePodcastInclude.root.setPadding(dp(12), lastTopInsetPx + dp(8), dp(8), lastBottomInsetPx + dp(8))
            binding.pageMusic.setPadding(dp(12), lastTopInsetPx + dp(8), dp(8), lastBottomInsetPx + dp(8))
            binding.pageSettings.setPadding(dp(12), lastTopInsetPx + dp(8), dp(8), lastBottomInsetPx + dp(8))
            val rightLp = binding.foldableStage.foldableRightContainer.layoutParams as? FrameLayout.LayoutParams
            if (rightLp != null && rightLp.marginEnd != activeSafeRightPx) {
                rightLp.marginEnd = activeSafeRightPx
                binding.foldableStage.foldableRightContainer.layoutParams = rightLp
            }
            binding.foldableStage.foldableRightContainer.setPadding(
                0,
                lastTopInsetPx + dp(8),
                dp(12),
                lastBottomInsetPx + dp(10)
            )
        } else {
            binding.pageHome.setPadding(activeSafeLeftPx + dp(14), lastTopInsetPx + dp(8), activeSafeRightPx + dp(14), 0)
            binding.pagePodcastInclude.root.setPadding(activeSafeLeftPx + dp(14), lastTopInsetPx + dp(8), activeSafeRightPx + dp(14), 0)
            binding.pageMusic.setPadding(activeSafeLeftPx + dp(14), lastTopInsetPx + dp(8), activeSafeRightPx + dp(14), 0)
            binding.pageSettings.setPadding(activeSafeLeftPx + dp(16), lastTopInsetPx + dp(8), activeSafeRightPx + dp(16), 0)
        }

        if (flexMode) {
            binding.foldableStage.flexTopInner.setPadding(
                activeSafeLeftPx + dp(20),
                lastTopInsetPx + dp(10),
                activeSafeRightPx + dp(20),
                dp(42)
            )
            binding.foldableStage.flexBottomDeck.setPadding(
                activeSafeLeftPx + dp(18),
                dp(12),
                activeSafeRightPx + dp(18),
                lastBottomInsetPx + dp(14)
            )
        }
    }

    private fun currentDeviceEnvironment(hw: HardwareSensorSnapshot? = drivingSensorFusion?.snapshot()): DeviceEnvironmentSnapshot =
        DeviceEnvironmentDetector.detect(
            context = this,
            hasRealBattery = hw?.hasRealBattery ?: true,
            isAndroidAutoSessionConnected = RadioPlaybackService.isAndroidAutoConnected
        )

    private fun updateCarDockStatusHint() {
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val sysLeftDp = (lastRawLeftInsetPx / density).toInt()
        val sysRightDp = (lastRawRightInsetPx / density).toInt()
        val env = currentDeviceEnvironment()
        val en = isEnglishUi()
        val envLabel = when (env.mode) {
            DeviceRunMode.DIRECT_HEAD_UNIT -> if (en) "Android Car Head-Unit" else "Đầu Android ô tô"
            DeviceRunMode.ANDROID_AUTO_PROJECTION -> when {
                env.isAutoWifiLink -> if (en) "Phone · Auto Wi-Fi" else "Điện thoại · Auto Wi-Fi"
                else -> if (en) "Phone · Auto USB" else "Điện thoại · Auto USB"
            }
            DeviceRunMode.STANDALONE_PHONE -> when {
                isWideScreen() -> if (en) "Tablet / Foldable" else "Máy tính bảng / Màn gập"
                else -> if (en) "Smartphone" else "Điện thoại"
            }
        }
        val mode = repository.getCarDockSide()
        binding.tvCarDockStatus.text = if (en) {
            when (mode) {
                "left" -> "$envLabel · Left margin (${(activeSafeLeftPx / density).toInt()}dp)"
                "right" -> "$envLabel · Right margin (${(activeSafeRightPx / density).toInt()}dp)"
                "off" -> "$envLabel · No side-bar margin"
                else -> when {
                    sysLeftDp > 0 -> "$envLabel · Auto left inset (${sysLeftDp}dp)"
                    sysRightDp > 0 -> "$envLabel · Auto right inset (${sysRightDp}dp)"
                    isCarUiMode() -> "$envLabel · Auto left dock (${(activeSafeLeftPx / density).toInt()}dp)"
                    env.mode == DeviceRunMode.DIRECT_HEAD_UNIT -> "$envLabel · Tap Left/Right if side bar overlaps"
                    else -> "$envLabel · Automatic system insets"
                }
            }
        } else {
            when (mode) {
                "left" -> "$envLabel · Đang chừa mép trái (${(activeSafeLeftPx / density).toInt()}dp)"
                "right" -> "$envLabel · Đang chừa mép phải (${(activeSafeRightPx / density).toInt()}dp)"
                "off" -> "$envLabel · Không chừa mép thanh bên"
                else -> when {
                    sysLeftDp > 0 -> "$envLabel · Tự tránh thanh trái hệ thống (${sysLeftDp}dp)"
                    sysRightDp > 0 -> "$envLabel · Tự tránh thanh phải hệ thống (${sysRightDp}dp)"
                    isCarUiMode() -> "$envLabel · Tự chừa thanh trái (${(activeSafeLeftPx / density).toInt()}dp)"
                    env.mode == DeviceRunMode.DIRECT_HEAD_UNIT -> "$envLabel · Nếu thanh bên che chữ, bấm chọn Trái/Phải"
                    else -> "$envLabel · Tự động theo hệ thống"
                }
            }
        }
    }

    private fun isWideScreen(): Boolean = resources.configuration.screenWidthDp >= 600

    private fun isCarLandscape(): Boolean =
        currentPostureSpec.mode == UiPostureMode.CAR_HEAD_UNIT_COCKPIT

    private fun isNarrowCarWidth(): Boolean {
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val rawRootW = binding.rootContainer.width.takeIf { it > 0 }
            ?: (resources.configuration.screenWidthDp * density).toInt()
        val availRootW = (rawRootW - activeSafeLeftPx - activeSafeRightPx).coerceAtLeast(dp(300))
        return availRootW < dp(680)
    }

    private fun isDualPaneOrPhoneLandscape(): Boolean =
        currentPostureSpec.mode == UiPostureMode.FOLDABLE_DUAL_PANE ||
            currentPostureSpec.mode == UiPostureMode.PHONE_LANDSCAPE

    private fun isSettingsMasterDetailActive(): Boolean =
        currentPostureSpec.mode == UiPostureMode.FOLDABLE_DUAL_PANE &&
            activeTabId == R.id.nav_settings

    private fun isPersistentStudioVisible(): Boolean =
        isDualPaneOrPhoneLandscape() && !isSettingsMasterDetailActive()

    private fun applyAdaptiveOrientationPolicy() {
        val env = currentDeviceEnvironment()
        val profileOverride = repository.getDisplayProfileOverride()
        val allowFullOrientation = repository.isPhoneLandscapeRotationEnabled() ||
            resources.configuration.smallestScreenWidthDp >= 600 ||
            latestFoldingFeature != null ||
            isCarUiMode() ||
            env.mode == DeviceRunMode.DIRECT_HEAD_UNIT ||
            profileOverride == "car" ||
            (resources.configuration.screenWidthDp > resources.configuration.screenHeightDp &&
                resources.configuration.screenWidthDp >= 600)
        val desired = if (allowFullOrientation) {
            ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != desired) {
            requestedOrientation = desired
        }
    }

    private fun computeCurrentPostureSpec(): PostureLayoutSpec {
        val cfg = resources.configuration
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val rawRootW = binding.rootContainer.width.takeIf { it > 0 } ?: (cfg.screenWidthDp * density).toInt()
        val rawRootH = binding.rootContainer.height.takeIf { it > 0 } ?: (cfg.screenHeightDp * density).toInt()
        val availW = (rawRootW - activeSafeLeftPx - activeSafeRightPx).coerceAtLeast(dp(300))
        val feature = latestFoldingFeature
        val hasVerticalFold = feature != null &&
            feature.orientation == FoldingFeature.Orientation.VERTICAL
        val hasHorizontalHalfOpen = feature != null &&
            feature.orientation == FoldingFeature.Orientation.HORIZONTAL &&
            feature.state == FoldingFeature.State.HALF_OPENED
        val bounds = feature?.bounds
        val input = WindowPostureInput(
            deviceMode = currentDeviceEnvironment().mode,
            isCarUiMode = isCarUiMode(),
            screenWidthDp = cfg.screenWidthDp,
            screenHeightDp = cfg.screenHeightDp,
            smallestScreenWidthDp = cfg.smallestScreenWidthDp,
            rootWidthPx = availW,
            rootHeightPx = rawRootH,
            hasVerticalFold = hasVerticalFold,
            hasHorizontalHalfOpenFold = hasHorizontalHalfOpen,
            foldLeftPx = ((bounds?.left ?: 0) - activeSafeLeftPx).coerceAtLeast(0),
            foldTopPx = bounds?.top ?: 0,
            foldWidthPx = bounds?.width() ?: 0,
            foldHeightPx = bounds?.height() ?: 0,
            dualPaneEnabled = repository.isFoldableDualPaneEnabled(),
            flexTabletopEnabled = repository.isFoldableFlexTabletopEnabled(),
            phoneLandscapeEnabled = repository.isPhoneLandscapeRotationEnabled(),
            displayProfileOverride = repository.getDisplayProfileOverride()
        )
        return FoldablePostureClassifier.classify(input, density)
    }

    private fun moveViewToSlot(view: View, slot: ViewGroup, lp: ViewGroup.LayoutParams? = null) {
        if (view.parent !== slot) {
            (view.parent as? ViewGroup)?.removeView(view)
            if (lp != null) slot.addView(view, lp) else slot.addView(view)
        } else if (lp != null) {
            view.layoutParams = lp
        }
    }

    private fun applyPagePaneConstraints(
        page: View,
        dualMode: Boolean,
        leftWidthPx: Int,
        bottomAnchorId: Int
    ) {
        val lp = page.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams ?: return
        val unset = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.UNSET
        val parent = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        val targetStartToStart = if (dualMode) unset else parent
        val targetStartToEnd = if (dualMode) R.id.adaptiveRail else unset
        val targetEndToEnd = if (dualMode) unset else parent
        val targetBottomToTop = if (dualMode) unset else bottomAnchorId
        val targetBottomToBottom = if (dualMode) parent else unset
        val targetWidth = if (dualMode) leftWidthPx.coerceAtLeast(dp(220)) else 0

        if (lp.startToStart != targetStartToStart ||
            lp.startToEnd != targetStartToEnd ||
            lp.endToEnd != targetEndToEnd ||
            lp.bottomToTop != targetBottomToTop ||
            lp.bottomToBottom != targetBottomToBottom ||
            lp.width != targetWidth
        ) {
            lp.startToStart = targetStartToStart
            lp.startToEnd = targetStartToEnd
            lp.endToEnd = targetEndToEnd
            lp.bottomToTop = targetBottomToTop
            lp.bottomToBottom = targetBottomToBottom
            lp.width = targetWidth
            lp.height = 0
            page.layoutParams = lp
        }
    }

    private fun restoreSettingsSubPagesToParent() {
        val subPages = listOf(
            binding.subSettingsVoice,
            binding.subSettingsTheme,
            binding.subSettingsOrder,
            binding.subSettingsPodcast,
            binding.subSettingsPlayback,
            binding.subSettingsGuide
        )
        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        subPages.forEach { sub ->
            if (sub.parent !== binding.pageSettings) {
                moveViewToSlot(sub, binding.pageSettings, lp)
            }
        }
        highlightActiveSettingsHubRow(null)
    }

    private fun highlightActiveSettingsHubRow(activeSub: String?) {
        val activeBg = ContextCompat.getColor(this, R.color.fm_accent_soft_bg)
        val rows = mapOf(
            SUB_VOICE to binding.rowHubVoice,
            SUB_THEME to binding.rowHubTheme,
            SUB_ORDER to binding.rowHubOrder,
            SUB_PODCAST to binding.rowHubPodcast,
            SUB_PLAYBACK to binding.rowHubPlayback,
            SUB_GUIDE to binding.rowHubGuide
        )
        rows.forEach { (key, row) ->
            if (activeSub != null && key == activeSub) {
                row.setBackgroundColor(activeBg)
            } else {
                row.setBackgroundResource(resolveSelectableRipple())
            }
        }
    }

    private fun syncFoldableSettingsPane() {
        val stage = binding.foldableStage
        val dualOrPhoneLand = isDualPaneOrPhoneLandscape()
        if (!dualOrPhoneLand) {
            restoreSettingsSubPagesToParent()
            return
        }
        if (isSettingsMasterDetailActive()) {
            stage.foldableStudioCard.visibility = View.GONE
            stage.foldableSettingsDetailCard.visibility = View.VISIBLE
            binding.settingsHub.visibility = View.VISIBLE
            binding.settingsHub.alpha = 1f
            binding.settingsHub.translationX = 0f

            val detailKey = if (currentSettingsSub == SUB_HUB) SUB_THEME else currentSettingsSub
            currentSettingsSub = detailKey
            val detailMap = mapOf(
                SUB_VOICE to binding.subSettingsVoice,
                SUB_THEME to binding.subSettingsTheme,
                SUB_ORDER to binding.subSettingsOrder,
                SUB_PODCAST to binding.subSettingsPodcast,
                SUB_PLAYBACK to binding.subSettingsPlayback,
                SUB_GUIDE to binding.subSettingsGuide
            )
            val slotLp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            detailMap.forEach { (key, sub) ->
                if (key == detailKey) {
                    moveViewToSlot(sub, stage.foldableSettingsDetailSlot, slotLp)
                    sub.visibility = View.VISIBLE
                    sub.alpha = 1f
                    sub.translationX = 0f
                } else {
                    if (sub.parent !== binding.pageSettings) {
                        moveViewToSlot(sub, binding.pageSettings, slotLp)
                    }
                    sub.visibility = View.GONE
                }
            }
            highlightActiveSettingsHubRow(detailKey)
        } else {
            restoreSettingsSubPagesToParent()
            stage.foldableSettingsDetailCard.visibility = View.GONE
            stage.foldableStudioCard.visibility = View.VISIBLE
            if (activeTabId == R.id.nav_settings) {
                showSettingsSubPage(currentSettingsSub, animate = false)
            }
        }
        syncVisualizerObservation()
    }

    private fun syncAdaptiveRailTabs(itemId: Int) {
        val activeColor = ContextCompat.getColor(this, R.color.fm_nav_selected)
        val idleColor = ContextCompat.getColor(this, R.color.fm_nav_unselected)
        val rail = binding.adaptiveRail
        val tabs = listOf(
            Triple(R.id.nav_home, rail.btnRailRadio, rail.ivRailRadio to rail.tvRailRadio),
            Triple(R.id.nav_podcast, rail.btnRailPodcast, rail.ivRailPodcast to rail.tvRailPodcast),
            Triple(R.id.nav_music, rail.btnRailMusic, rail.ivRailMusic to rail.tvRailMusic),
            Triple(R.id.nav_settings, rail.btnRailSettings, rail.ivRailSettings to rail.tvRailSettings)
        )
        for ((id, container, pair) in tabs) {
            val active = id == itemId
            container.setBackgroundResource(if (active) R.drawable.bg_car_tab_active else 0)
            val tint = if (active) activeColor else idleColor
            pair.first.imageTintList = ColorStateList.valueOf(tint)
            pair.second.setTextColor(tint)
        }
    }

    private fun setupFoldableControls() {
        val rail = binding.adaptiveRail
        rail.btnRailRadio.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_home
        }
        rail.btnRailPodcast.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_podcast
        }
        rail.btnRailMusic.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_music
        }
        rail.btnRailSettings.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_settings
        }
        rail.tvRailAvatar.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_settings
            showSettingsSubPage(SUB_VOICE, animate = true)
        }

        val stage = binding.foldableStage
        androidx.appcompat.widget.TooltipCompat.setTooltipText(
            stage.btnStudioExpand,
            if (isEnglishUi()) "Open Full Screen Player" else "Mở trình phát toàn màn hình"
        )
        stage.btnStudioExpand.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            openNowPlayingSheet()
        }
        androidx.appcompat.widget.TooltipCompat.setTooltipText(
            stage.btnStudioCaptions,
            getString(R.string.cd_live_captions)
        )
        stage.btnStudioCaptions.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            handleLiveCaptionsButtonTap()
        }
        stage.btnStudioCaptions.setOnLongClickListener {
            showLiveCaptionsManageDialog()
            true
        }
        stage.cardStudioCaptions.setOnClickListener {
            toggleCaptionTranslateQuick()
        }
        stage.btnStudioExpand.setOnLongClickListener {
            Toast.makeText(
                this,
                if (isEnglishUi()) "Open Full Screen Player" else "Mở trình phát toàn màn hình",
                Toast.LENGTH_SHORT
            ).show()
            true
        }
        stage.ivStudioArt.setOnClickListener { openNowPlayingSheet() }

        val togglePlay = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.btnSheetPlayPause.performClick()
        }
        val goPrev = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            animateTrackSwitchArt(-1)
            controller?.seekToPreviousMediaItem()
        }
        val goNext = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            animateTrackSwitchArt(+1)
            controller?.seekToNextMediaItem()
        }
        stage.btnStudioPlay.setOnClickListener(togglePlay)
        stage.btnStudioPrev.setOnClickListener(goPrev)
        stage.btnStudioNext.setOnClickListener(goNext)
        stage.btnFlexPlay.setOnClickListener(togglePlay)
        stage.btnFlexPrev.setOnClickListener(goPrev)
        stage.btnFlexNext.setOnClickListener(goNext)

        stage.btnStudioQuickRadio.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val curId = controller?.currentMediaItem?.mediaId
            if (PodcastRepository.isPodcastId(curId)) {
                sendServiceCommand(RadioPlaybackService.CMD_JUMP_LAST_RADIO)
            } else {
                val targetId = if (curId == "vovgthcm") "fm999mhz" else "vovgthcm"
                sendServiceCommand(
                    RadioPlaybackService.CMD_PLAY_STATION_ID,
                    Bundle().apply { putString(RadioPlaybackService.EXTRA_STATION_ID, targetId) }
                )
            }
        }
        val cycleTimer = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.btnSheetSleepTimer.performClick()
        }
        val toggleMode = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            toggleRadioOfflineMusicDirect()
        }
        stage.btnStudioToggleMode.setOnClickListener(toggleMode)
        stage.btnStudioTimer.setOnClickListener(cycleTimer)
        stage.btnFlexTimer.setOnClickListener(cycleTimer)

        stage.seekStudio.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) stage.tvStudioElapsed.text = LocalTrack.formatDuration(progress.toLong())
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = false
                controller?.seekTo(seekBar?.progress?.toLong() ?: 0L)
            }
        })

        stage.btnFlexMusic.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            if (allTracks.isNotEmpty()) {
                val targetId = repository.getLastLocalTrackId()
                    ?.takeIf { id -> allTracks.any { it.id == id } }
                    ?: allTracks.first().id
                val pos = if (targetId == repository.getLastLocalTrackId()) repository.getLastLocalPositionMs() else 0L
                sendServiceCommand(
                    RadioPlaybackService.CMD_PLAY_LOCAL_TRACK,
                    Bundle().apply {
                        putString(RadioPlaybackService.EXTRA_TRACK_ID, targetId)
                        putBoolean(RadioPlaybackService.EXTRA_SHUFFLE, repository.isMusicShuffleEnabled())
                        putLong(RadioPlaybackService.EXTRA_RESUME_MS, pos)
                    }
                )
            } else {
                sendServiceCommand(RadioPlaybackService.CMD_TOGGLE_RADIO_MUSIC)
                if (!musicRepository.hasAudioPermission()) {
                    Toast.makeText(
                        this,
                        if (isEnglishUi()) "Grant music permission in Music tab first" else "Mở tab Music để cấp quyền đọc nhạc offline",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        stage.btnFlexIntl.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val intl = InternationalCatalog.stations
            if (intl.isEmpty()) return@setOnClickListener
            val curId = controller?.currentMediaItem?.mediaId
            val curIdx = intl.indexOfFirst { it.id == curId }
            val nextStation = intl[(curIdx + 1) % intl.size]
            sendServiceCommand(
                RadioPlaybackService.CMD_PLAY_STATION_ID,
                Bundle().apply { putString(RadioPlaybackService.EXTRA_STATION_ID, nextStation.id) }
            )
        }
        stage.btnFlexPodcast.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val channels = podcastRepository.channels
            if (channels.isEmpty()) {
                Toast.makeText(this, "Chưa có kênh Podcast đang bật", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val curId = controller?.currentMediaItem?.mediaId
            val curChIdx = channels.indexOfFirst { curId != null && curId.startsWith("pod_${it.id}_") }
            val nextCh = channels[(curChIdx + 1) % channels.size]
            val firstEp = podcastRepository.getCachedEpisodes(nextCh.id).firstOrNull()
            sendServiceCommand(
                RadioPlaybackService.CMD_PLAY_PODCAST,
                Bundle().apply {
                    putString(RadioPlaybackService.EXTRA_CHANNEL_ID, nextCh.id)
                    if (firstEp != null) putString(RadioPlaybackService.EXTRA_EPISODE_ID, firstEp.id)
                }
            )
        }

        // Foldable & Landscape Settings toggles inside Theme sub-page
        val fCard = binding.foldableSettingsCard
        fCard.switchFoldableDualPane.setOnCheckedChangeListener { _, isChecked ->
            if (repository.isFoldableDualPaneEnabled() != isChecked) {
                repository.setFoldableDualPaneEnabled(isChecked)
                applyResponsiveLayout()
                syncSettingsControls()
            }
        }
        fCard.switchFoldableFlexMode.setOnCheckedChangeListener { _, isChecked ->
            if (repository.isFoldableFlexTabletopEnabled() != isChecked) {
                repository.setFoldableFlexTabletopEnabled(isChecked)
                applyResponsiveLayout()
                syncSettingsControls()
            }
        }
        fCard.switchPhoneLandscape.setOnCheckedChangeListener { _, isChecked ->
            if (repository.isPhoneLandscapeRotationEnabled() != isChecked) {
                repository.setPhoneLandscapeRotationEnabled(isChecked)
                applyAdaptiveOrientationPolicy()
                applyResponsiveLayout()
                syncSettingsControls()
            }
        }
        listOf(
            fCard.btnProfileAuto to "auto",
            fCard.btnProfileCar to "car",
            fCard.btnProfileTablet to "tablet"
        ).forEach { (btn, modeValue) ->
            btn.setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                if (repository.getDisplayProfileOverride() != modeValue) {
                    repository.setDisplayProfileOverride(modeValue)
                    applyAdaptiveOrientationPolicy()
                    applyResponsiveLayout()
                    syncSettingsControls()
                }
            }
        }

        listOf(
            stage.btnStudioPrev, stage.btnStudioPlay, stage.btnStudioNext,
            stage.btnStudioQuickRadio, stage.btnStudioToggleMode, stage.btnStudioTimer,
            stage.btnFlexPrev, stage.btnFlexPlay, stage.btnFlexNext,
            stage.btnFlexMusic, stage.btnFlexTimer, stage.btnFlexIntl, stage.btnFlexPodcast,
            fCard.btnProfileAuto, fCard.btnProfileCar, fCard.btnProfileTablet
        ).forEach { attachPressFeedback(it, 0.92f) }
    }

    private fun renderFlexPresetsRow(activeId: String?, isPlaying: Boolean) {
        val row = binding.foldableStage.flexPresetsRow
        row.removeAllViews()
        val stations = allStations.take(6)
        if (stations.isEmpty()) return
        val compact = resources.configuration.screenWidthDp < 560
        val rippleRes = resolveSelectableRipple()
        stations.forEachIndexed { idx, st ->
            val selected = st.id == activeId
            val accentColor = try { Color.parseColor(st.color) } catch (_: Exception) { Color.parseColor("#0284C7") }
            val darkAccent = Color.argb(
                if (selected) 235 else 155,
                Color.red(accentColor),
                Color.green(accentColor),
                Color.blue(accentColor)
            )
            val tile = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    if (idx > 0) marginStart = dp(if (compact) 5 else 8)
                }
                radius = dp(14).toFloat()
                isClickable = true
                isFocusable = true
                foreground = ContextCompat.getDrawable(this@MainActivity, rippleRes)
                setCardBackgroundColor(darkAccent)
                strokeColor = if (selected) ContextCompat.getColor(this@MainActivity, R.color.fm_accent_cyan) else Color.argb(55, 255, 255, 255)
                strokeWidth = if (selected) dp(2) else dp(1)
                contentDescription = st.title
                attachPressFeedback(this, 0.94f)
                setOnClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    sendServiceCommand(
                        RadioPlaybackService.CMD_PLAY_STATION_ID,
                        Bundle().apply { putString(RadioPlaybackService.EXTRA_STATION_ID, st.id) }
                    )
                }
            }
            val box = LinearLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            box.addView(TextView(this).apply {
                text = if (selected && isPlaying) "● ${st.freq}" else st.freq
                textSize = if (compact) 12.5f else 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(Color.WHITE)
                maxLines = 1
                gravity = Gravity.CENTER
            })
            if (!compact) {
                box.addView(TextView(this).apply {
                    text = if (st.id == "vovgthcm") "HCM" else st.unit
                    textSize = 10f
                    setTextColor(Color.argb(210, 255, 255, 255))
                    maxLines = 1
                    gravity = Gravity.CENTER
                })
            }
            tile.addView(box)
            row.addView(tile)
        }
    }

    private fun syncChromeVisibility() {
        val mode = currentPostureSpec.mode
        when {
            isSheetOpen -> {
                binding.miniPlayerCard.visibility = View.GONE
                binding.bottomNav.visibility = View.GONE
                binding.carUnifiedBar.root.visibility = View.GONE
                binding.adaptiveRail.root.visibility = View.GONE
                binding.foldableStage.root.visibility = View.GONE
            }
            mode == UiPostureMode.CAR_HEAD_UNIT_COCKPIT -> {
                binding.miniPlayerCard.visibility = View.GONE
                binding.bottomNav.visibility = View.GONE
                binding.adaptiveRail.root.visibility = View.GONE
                binding.foldableStage.root.visibility = View.GONE
                binding.carUnifiedBar.root.visibility = View.VISIBLE
            }
            mode == UiPostureMode.FOLDABLE_DUAL_PANE || mode == UiPostureMode.PHONE_LANDSCAPE -> {
                binding.miniPlayerCard.visibility = View.GONE
                binding.bottomNav.visibility = View.GONE
                binding.carUnifiedBar.root.visibility = View.GONE
                binding.adaptiveRail.root.visibility = View.VISIBLE
                binding.foldableStage.root.visibility = View.VISIBLE
                binding.foldableStage.foldableRightContainer.visibility = View.VISIBLE
                binding.foldableStage.flexTabletopHost.visibility = View.GONE
            }
            mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP -> {
                binding.miniPlayerCard.visibility = View.GONE
                binding.bottomNav.visibility = View.GONE
                binding.carUnifiedBar.root.visibility = View.GONE
                binding.adaptiveRail.root.visibility = View.GONE
                binding.foldableStage.root.visibility = View.VISIBLE
                binding.foldableStage.foldableRightContainer.visibility = View.GONE
                binding.foldableStage.flexTabletopHost.visibility = View.VISIBLE
            }
            else -> {
                binding.carUnifiedBar.root.visibility = View.GONE
                binding.adaptiveRail.root.visibility = View.GONE
                binding.foldableStage.root.visibility = View.GONE
                binding.miniPlayerCard.visibility = View.VISIBLE
                binding.bottomNav.visibility = View.VISIBLE
            }
        }
    }

    private fun syncCarTabIndicators(itemId: Int) {
        val activeColor = ContextCompat.getColor(this, R.color.fm_nav_selected)
        val idleColor = ContextCompat.getColor(this, R.color.fm_nav_unselected)
        val tabs = listOf(
            Triple(R.id.nav_home, binding.carUnifiedBar.btnCarTabRadio, binding.carUnifiedBar.ivCarTabRadio to binding.carUnifiedBar.tvCarTabRadio),
            Triple(R.id.nav_podcast, binding.carUnifiedBar.btnCarTabPodcast, binding.carUnifiedBar.ivCarTabPodcast to binding.carUnifiedBar.tvCarTabPodcast),
            Triple(R.id.nav_music, binding.carUnifiedBar.btnCarTabMusic, binding.carUnifiedBar.ivCarTabMusic to binding.carUnifiedBar.tvCarTabMusic),
            Triple(R.id.nav_settings, binding.carUnifiedBar.btnCarTabSettings, binding.carUnifiedBar.ivCarTabSettings to binding.carUnifiedBar.tvCarTabSettings)
        )
        for ((id, container, pair) in tabs) {
            val active = id == itemId
            container.setBackgroundResource(if (active) R.drawable.bg_car_tab_active else 0)
            val tint = if (active) activeColor else idleColor
            pair.first.imageTintList = ColorStateList.valueOf(tint)
            pair.second.setTextColor(tint)
        }
    }

    private fun applyResponsiveLayout() {
        val spec = computeCurrentPostureSpec()
        currentPostureSpec = spec
        val mode = spec.mode
        val wide = isWideScreen()
        val carLand = mode == UiPostureMode.CAR_HEAD_UNIT_COCKPIT
        val dualOrPhoneLand = isDualPaneOrPhoneLandscape()
        val flexMode = mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP
        val modeChanged = lastCarLandscapeApplied != carLand || lastPostureModeApplied != mode
        lastCarLandscapeApplied = carLand
        lastPostureModeApplied = mode

        val showDock = appShortcutRepo.isDriverDockEnabled()
        binding.driverAppsDockHome.visibility = if (showDock && !carLand && !dualOrPhoneLand && !flexMode) View.VISIBLE else View.GONE
        binding.headerAppsDock.visibility = if (showDock && carLand) View.VISIBLE else View.GONE
        binding.driverAppsDockSheet.visibility = if (showDock && wide) View.VISIBLE else View.GONE

        // 1. Anchor all 3 pages cleanly for current posture (Car Cockpit / Dual-Pane / Portrait)
        val bottomAnchor = if (carLand) R.id.carUnifiedBar else R.id.miniPlayerCard
        applyPagePaneConstraints(binding.pageHome, dualOrPhoneLand, spec.leftPaneWidthPx, bottomAnchor)
        applyPagePaneConstraints(binding.pagePodcastInclude.root, dualOrPhoneLand, spec.leftPaneWidthPx, bottomAnchor)
        applyPagePaneConstraints(binding.pageMusic, dualOrPhoneLand, spec.leftPaneWidthPx, bottomAnchor)
        applyPagePaneConstraints(binding.pageSettings, dualOrPhoneLand, spec.leftPaneWidthPx, bottomAnchor)
        applyPageInsetsForCurrentPosture()
        syncChromeVisibility()
        syncCarTabIndicators(activeTabId)
        syncAdaptiveRailTabs(activeTabId)

        // 1b. Configure Foldable / Phone Landscape Right Panel & Flex Tabletop Dimensions
        val stage = binding.foldableStage
        val cfg = resources.configuration
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val rawRootW = binding.rootContainer.width.takeIf { it > 0 } ?: (cfg.screenWidthDp * density).toInt()
        val availRootW = (rawRootW - activeSafeLeftPx - activeSafeRightPx).coerceAtLeast(dp(300))

        if (dualOrPhoneLand) {
            val railW = if (mode == UiPostureMode.PHONE_LANDSCAPE) dp(56) else dp(64)
            val rightW = (availRootW - railW - spec.leftPaneWidthPx - spec.hingeGutterWidthPx).coerceAtLeast(dp(220))
            val rightLp = stage.foldableRightContainer.layoutParams as? FrameLayout.LayoutParams
            if (rightLp != null && rightLp.width != rightW) {
                rightLp.width = rightW
                stage.foldableRightContainer.layoutParams = rightLp
            }

            val isPhoneLand = mode == UiPostureMode.PHONE_LANDSCAPE
            val artLp = stage.ivStudioArt.layoutParams as LinearLayout.LayoutParams
            val stackLp = stage.studioTextStack.layoutParams as LinearLayout.LayoutParams
            val deckLp = stage.studioTransportDeck.layoutParams as LinearLayout.LayoutParams
            val aiLp = stage.studioAiGlow.layoutParams

            val actionRowLp = stage.studioActionRow.layoutParams as? LinearLayout.LayoutParams
            val quickBtnLp = stage.btnStudioQuickRadio.layoutParams
            val modeBtnLp = stage.btnStudioToggleMode.layoutParams
            val timerBtnLp = stage.btnStudioTimer.layoutParams

            if (isPhoneLand) {
                stage.studioContentBox.setPadding(dp(12), dp(10), dp(12), dp(38))
                stage.studioArtMetaBox.orientation = LinearLayout.HORIZONTAL
                stage.studioArtMetaBox.gravity = Gravity.CENTER_VERTICAL
                artLp.width = dp(68)
                artLp.height = dp(68)
                stackLp.width = 0
                stackLp.weight = 1f
                stackLp.topMargin = 0
                stackLp.marginStart = dp(12)
                stage.studioTextStack.gravity = Gravity.START
                stage.tvStudioTitle.gravity = Gravity.START
                stage.tvStudioTitle.textSize = 15.5f
                stage.tvStudioSubtitle.gravity = Gravity.START
                stage.tvStudioSubtitle.textSize = 11.5f
                deckLp.height = dp(52)
                deckLp.topMargin = dp(6)
                actionRowLp?.topMargin = dp(8)
                quickBtnLp.height = dp(35)
                modeBtnLp.height = dp(35)
                timerBtnLp.height = dp(35)
                aiLp.height = dp(32)
                stage.studioDriverDock.visibility = View.GONE
            } else {
                val tallEnough = cfg.screenHeightDp >= 640
                val artSize = dp(if (tallEnough) 176 else 140)
                stage.studioContentBox.setPadding(dp(16), dp(14), dp(16), dp(46))
                stage.studioArtMetaBox.orientation = LinearLayout.VERTICAL
                stage.studioArtMetaBox.gravity = Gravity.CENTER_HORIZONTAL
                artLp.width = artSize
                artLp.height = artSize
                stackLp.width = LinearLayout.LayoutParams.MATCH_PARENT
                stackLp.weight = 0f
                stackLp.topMargin = dp(12)
                stackLp.marginStart = 0
                stage.studioTextStack.gravity = Gravity.CENTER_HORIZONTAL
                stage.tvStudioTitle.gravity = Gravity.CENTER
                stage.tvStudioTitle.textSize = 18f
                stage.tvStudioSubtitle.gravity = Gravity.CENTER
                stage.tvStudioSubtitle.textSize = 12.5f
                deckLp.height = dp(64)
                deckLp.topMargin = dp(8)
                actionRowLp?.topMargin = dp(10)
                quickBtnLp.height = dp(38)
                modeBtnLp.height = dp(38)
                timerBtnLp.height = dp(38)
                aiLp.height = dp(68)
                stage.studioDriverDock.visibility = if (showDock && tallEnough) View.VISIBLE else View.GONE
            }
            if (actionRowLp != null) stage.studioActionRow.layoutParams = actionRowLp
            stage.btnStudioQuickRadio.layoutParams = quickBtnLp
            stage.btnStudioToggleMode.layoutParams = modeBtnLp
            stage.btnStudioTimer.layoutParams = timerBtnLp
            stage.ivStudioArt.layoutParams = artLp
            stage.studioTextStack.layoutParams = stackLp
            stage.studioTransportDeck.layoutParams = deckLp
            stage.studioAiGlow.layoutParams = aiLp
            syncFoldableSettingsPane()
        } else {
            restoreSettingsSubPagesToParent()
        }

        if (flexMode) {
            val topLp = stage.flexTopDisplay.layoutParams as LinearLayout.LayoutParams
            if (spec.flexTopHeightPx > 0 && topLp.height != spec.flexTopHeightPx) {
                topLp.height = spec.flexTopHeightPx
                stage.flexTopDisplay.layoutParams = topLp
            }
            val hingeLp = stage.flexHingeGap.layoutParams as LinearLayout.LayoutParams
            if (spec.flexHingeHeightPx > 0 && hingeLp.height != spec.flexHingeHeightPx) {
                hingeLp.height = spec.flexHingeHeightPx
                stage.flexHingeGap.layoutParams = hingeLp
            }
            val compactFlex = cfg.screenWidthDp < 560
            val flexArtLp = stage.ivFlexArt.layoutParams as LinearLayout.LayoutParams
            val flexArtSize = dp(if (compactFlex) 104 else 168)
            if (flexArtLp.width != flexArtSize) {
                flexArtLp.width = flexArtSize
                flexArtLp.height = flexArtSize
                stage.ivFlexArt.layoutParams = flexArtLp
            }
            stage.tvFlexTitle.textSize = if (compactFlex) 18f else 23f
            stage.flexControlsRow.orientation = if (compactFlex) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            val capLp = stage.flexTransportCapsule.layoutParams as LinearLayout.LayoutParams
            val padLp = stage.flexQuickPad.layoutParams as LinearLayout.LayoutParams
            if (compactFlex) {
                capLp.width = LinearLayout.LayoutParams.MATCH_PARENT
                capLp.weight = 0f
                capLp.height = dp(64)
                capLp.marginEnd = 0
                padLp.width = LinearLayout.LayoutParams.MATCH_PARENT
                padLp.weight = 0f
                padLp.topMargin = dp(10)
            } else {
                capLp.width = 0
                capLp.weight = 1.15f
                capLp.height = dp(76)
                capLp.marginEnd = dp(14)
                padLp.width = 0
                padLp.weight = 1f
                padLp.topMargin = 0
            }
            stage.flexTransportCapsule.layoutParams = capLp
            stage.flexQuickPad.layoutParams = padLp
            renderFlexPresetsRow(controller?.currentMediaItem?.mediaId, controller?.isPlaying == true)
        }

        // 2. Adaptive Home layout: Car Landscape Cockpit (6x1 or 3x2 on narrow units + Intl | Podcast) vs Phone/Foldable Left Pane
        val narrowCar = carLand && availRootW < dp(680)
        val veryNarrowCar = carLand && availRootW < dp(580)
        val carNarrowChanged = carLand && lastCarNarrowApplied != narrowCar
        lastCarNarrowApplied = if (carLand) narrowCar else null

        val podOverlayOpen = selectedPodcastChannelId != null
        val carClassic = carLand && repository.isCarClassicLayoutEnabled()
        binding.carUnifiedBar.btnCarTabPodcast.visibility = if (carLand && !carClassic) View.VISIBLE else View.GONE
        if (carClassic && activeTabId == R.id.nav_podcast) {
            binding.bottomNav.selectedItemId = R.id.nav_home
        }
        if (carLand) {
            if (!podOverlayOpen || !carClassic) {
                binding.scrollHomeSections.visibility = View.GONE
                binding.panelPodcastEpisodes.visibility = View.GONE
                binding.carHomeContainer.root.visibility = View.VISIBLE
            }
            moveViewToSlot(
                binding.rvStationsVn,
                binding.carHomeContainer.carVnSlot,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            moveViewToSlot(
                binding.rvStationsIntl,
                binding.carHomeContainer.carIntlSlot,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            binding.rvStationsIntl.setPadding(0, 0, 0, 0)
            binding.rvStationsIntl.isHorizontalFadingEdgeEnabled = false
            intlStationAdapter.setGridMode(false)

            if (carClassic) {
                binding.carHomeContainer.carPodcastCol.visibility =
                    if (podcastRepository.getVisibleHomeChannels().isEmpty()) View.GONE else View.VISIBLE
                moveViewToSlot(
                    binding.btnRefreshPodcasts,
                    binding.carHomeContainer.carPodRefreshSlot,
                    FrameLayout.LayoutParams(dp(22), dp(22))
                )
                binding.btnRefreshPodcasts.setPadding(dp(2), dp(2), dp(2), dp(2))
                binding.btnRefreshPodcasts.scaleType = ImageView.ScaleType.FIT_CENTER
                moveViewToSlot(
                    binding.gridPodcastChannels,
                    binding.carHomeContainer.carPodcastSlot,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
                moveViewToSlot(
                    binding.listPodcastContainer,
                    binding.carPodcastEpisodesSlot,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            } else {
                binding.carHomeContainer.carPodcastCol.visibility = View.GONE
                moveViewToSlot(
                    binding.btnRefreshPodcasts,
                    binding.pagePodcastInclude.podTabRefreshSlot,
                    FrameLayout.LayoutParams(dp(34), dp(34))
                )
                binding.btnRefreshPodcasts.setPadding(dp(5), dp(5), dp(5), dp(5))
                binding.btnRefreshPodcasts.scaleType = ImageView.ScaleType.FIT_CENTER
                moveViewToSlot(
                    binding.gridPodcastChannels,
                    binding.pagePodcastInclude.podTabChannelsSlot,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
                moveViewToSlot(
                    binding.listPodcastContainer,
                    binding.pagePodcastInclude.podTabEpisodesSlot,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }

            val carTabHPad = dp(if (narrowCar) 6 else if (!carClassic) 9 else 12)
            val carTabTextSp = if (narrowCar) 10.5f else if (!carClassic) 11.5f else 12f
            listOf(
                binding.carUnifiedBar.btnCarTabRadio to binding.carUnifiedBar.tvCarTabRadio,
                binding.carUnifiedBar.btnCarTabPodcast to binding.carUnifiedBar.tvCarTabPodcast,
                binding.carUnifiedBar.btnCarTabMusic to binding.carUnifiedBar.tvCarTabMusic,
                binding.carUnifiedBar.btnCarTabSettings to binding.carUnifiedBar.tvCarTabSettings
            ).forEach { (btn, tv) ->
                if (btn.paddingLeft != carTabHPad) {
                    btn.setPadding(carTabHPad, btn.paddingTop, carTabHPad, btn.paddingBottom)
                }
                tv.textSize = carTabTextSp
            }

            val targetVnSpan = if (veryNarrowCar) 3 else 6
            val gmVn = binding.rvStationsVn.layoutManager as? GridLayoutManager
            if (gmVn == null || gmVn.spanCount != targetVnSpan) {
                binding.rvStationsVn.layoutManager = GridLayoutManager(this, targetVnSpan)
            }
            val targetIntlSpan = if (!carClassic) {
                if (veryNarrowCar) 3 else 6
            } else {
                if (narrowCar) 2 else 3
            }
            val gmIntl = binding.rvStationsIntl.layoutManager as? GridLayoutManager
            if (gmIntl == null || gmIntl.spanCount != targetIntlSpan) {
                binding.rvStationsIntl.layoutManager = GridLayoutManager(this, targetIntlSpan)
            }
            stationAdapter.setCompactVectorMode(false)
            stationAdapter.setCarLandscapeMode(true)
        } else {
            binding.carHomeContainer.root.visibility = View.GONE
            binding.panelPodcastEpisodes.visibility = View.GONE
            binding.scrollHomeSections.visibility = View.VISIBLE
            binding.phonePodcastHeader.visibility = View.GONE
            binding.phonePodcastSlot.visibility = View.GONE

            moveViewToSlot(
                binding.rvStationsVn,
                binding.phoneVnSlot,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            moveViewToSlot(
                binding.rvStationsIntl,
                binding.phoneIntlSlot,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            moveViewToSlot(
                binding.btnRefreshPodcasts,
                binding.pagePodcastInclude.podTabRefreshSlot,
                FrameLayout.LayoutParams(dp(34), dp(34))
            )
            binding.btnRefreshPodcasts.setPadding(dp(5), dp(5), dp(5), dp(5))
            binding.btnRefreshPodcasts.scaleType = ImageView.ScaleType.FIT_CENTER
            moveViewToSlot(
                binding.gridPodcastChannels,
                binding.pagePodcastInclude.podTabChannelsSlot,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            moveViewToSlot(
                binding.listPodcastContainer,
                binding.pagePodcastInclude.podTabEpisodesSlot,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )

            val gmVn = binding.rvStationsVn.layoutManager as? GridLayoutManager
            if (gmVn == null || gmVn.spanCount != 3) {
                binding.rvStationsVn.layoutManager = GridLayoutManager(this, 3)
            }
            val useIntlCarousel = mode == UiPostureMode.PHONE_LANDSCAPE
            if (useIntlCarousel) {
                binding.rvStationsIntl.setPadding(0, 0, dp(8), 0)
                binding.rvStationsIntl.isHorizontalFadingEdgeEnabled = true
                binding.tvIntlScrollHint.setText(R.string.intl_hint_swipe)
                intlStationAdapter.setGridMode(false)
                val lmIntl = binding.rvStationsIntl.layoutManager as? LinearLayoutManager
                if (lmIntl == null || lmIntl is GridLayoutManager || lmIntl.orientation != LinearLayoutManager.HORIZONTAL) {
                    binding.rvStationsIntl.layoutManager =
                        LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
                }
            } else {
                binding.rvStationsIntl.setPadding(0, 0, 0, 0)
                binding.rvStationsIntl.isHorizontalFadingEdgeEnabled = false
                binding.tvIntlScrollHint.setText(R.string.intl_hint_6ch)
                intlStationAdapter.setGridMode(true)
                val gmIntl = binding.rvStationsIntl.layoutManager as? GridLayoutManager
                if (gmIntl == null || gmIntl.spanCount != 3) {
                    binding.rvStationsIntl.layoutManager = GridLayoutManager(this, 3)
                }
            }
            stationAdapter.setCarLandscapeMode(false)
            stationAdapter.setCompactVectorMode(dualOrPhoneLand)
            intlStationAdapter.setCarLandscapeMode(false)
            intlStationAdapter.setPhoneLandscapeMode(useIntlCarousel)
        }

        if (modeChanged || carNarrowChanged) {
            refreshDriverAppsDock()
            renderPodcastChannelGrid()
            controller?.let { syncUi(it) }
        }
        syncVisualizerObservation()
        if (isPersistentStudioVisible()) {
            mainHandler.removeCallbacks(seekUpdateRunnable)
            mainHandler.post(seekUpdateRunnable)
        }

        if (!carLand) {
            binding.rvStationsVn.post {
                val rvW = binding.rvStationsVn.width
                if (rvW > dp(120)) {
                    val densityVal = resources.displayMetrics.density.coerceAtLeast(1f)
                    val cellWdp = (((rvW / 3) - dp(10)) / densityVal).toInt()
                    val coverHdp = StationLayoutPolicy.computePhoneVnTileHeightDp(mode, cellWdp, wide)
                    stationAdapter.setCoverHeightPx(dp(coverHdp))
                }
            }
        }
        updateGreetingBanner()

        // 3. Adaptive Full-Screen Now Playing Sheet + Car Landscape tile sizing:
        //    - Phone (incl. tall S23 Ultra): huge cover (up to 340dp) + balanced vertical spacing + bottom AI Edge Glow
        //    - Tablet / Foldable / Landscape wide (>=600dp): 2-column CarPlay/Android Auto split layout!
        binding.rootContainer.post {
            val w = binding.rootContainer.width
            val h = binding.rootContainer.height
            if (w <= 0 || h <= 0) return@post

            if (isCarLandscape()) {
                val carClassicNow = repository.isCarClassicLayoutEnabled()
                val availH = (h - lastTopInsetPx - lastBottomInsetPx).coerceAtLeast(dp(300))
                val vnRows = if ((binding.rvStationsVn.layoutManager as? GridLayoutManager)?.spanCount == 3) 2 else 1
                val intlSpan = (binding.rvStationsIntl.layoutManager as? GridLayoutManager)?.spanCount ?: 6
                val intlRows = if (intlSpan == 6) 1 else if (intlSpan == 2) 3 else 2
                val carHomeH = binding.carHomeContainer.root.height
                    .takeIf { it > dp(180) }
                    ?: (availH - dp(114))
                val vnCoverH: Int
                val intlCardH: Int
                if (!carClassicNow) {
                    // New Default: Spacious 12 big icons (NO Podcast column competing for height/width!)
                    val totalRows = vnRows + intlRows
                    val usable = (carHomeH - dp(72)).coerceAtLeast(dp(180))
                    val each = (usable / totalRows.coerceAtLeast(2)).coerceIn(dp(64), dp(148))
                    vnCoverH = each
                    intlCardH = each
                } else {
                    vnCoverH = if (vnRows == 2) {
                        (availH * 0.125f).toInt().coerceIn(dp(56), dp(80))
                    } else {
                        (availH * 0.17f).toInt().coerceIn(dp(66), dp(110))
                    }
                    val vnBlockH = vnCoverH * vnRows + dp(7) * vnRows
                    val lowerAvail = carHomeH - dp(30) - vnBlockH - dp(14)
                    val bodyH = (lowerAvail - dp(38)).coerceAtLeast(dp(166))
                    val syncedBody = minOf(bodyH, dp(312))
                    intlCardH = ((syncedBody - dp(6) * intlRows) / intlRows).coerceIn(dp(58), dp(150))
                    val podCardH = if (isNarrowCarWidth()) {
                        ((syncedBody - dp(18)) / 3).coerceIn(dp(54), dp(78))
                    } else {
                        ((intlCardH * intlRows + dp(6) * intlRows - dp(18)) / 3).coerceIn(dp(52), dp(98))
                    }
                    if (podCardH != carPodcastCardHeightPx) {
                        carPodcastCardHeightPx = podCardH
                        renderPodcastChannelGrid()
                    }
                }
                stationAdapter.setCoverHeightPx(vnCoverH)
                intlStationAdapter.setCarLandscapeMode(true, intlCardH)
            }

            val artLp = binding.ivSheetArt.layoutParams as LinearLayout.LayoutParams
            val rightLp = binding.sheetRightPanel.layoutParams as LinearLayout.LayoutParams
            val visLp = binding.audioVisualizer.layoutParams
            val aiLp = binding.bottomAiGlow.layoutParams
            val headerLp = binding.sheetHeader.layoutParams
            val deckLp = binding.transportDeck.layoutParams as LinearLayout.LayoutParams
            val sheetActionRow = binding.btnSheetJumpLastRadio.parent as? LinearLayout
            val actionRowLp = sheetActionRow?.layoutParams as? LinearLayout.LayoutParams
            val actionButtons = listOf(
                binding.btnSheetSeekBack15,
                binding.btnSheetPodcastSpeed,
                binding.btnSheetSeekFwd30,
                binding.btnSheetJumpLastRadio,
                binding.btnSheetJumpVovgt,
                binding.btnSheetToMusic,
                binding.btnSheetReconnect
            )

            if (wide) {
                val availW = (w - activeSafeLeftPx - activeSafeRightPx).coerceAtLeast(dp(300))
                val availH = (h - lastTopInsetPx - lastBottomInsetPx).coerceAtLeast(dp(260))
                val compactLand = availH < dp(480)
                binding.spaceSheetTop.visibility = View.GONE
                binding.spaceSheetMid.visibility = View.GONE
                binding.spaceSheetBottom.visibility = View.GONE
                binding.sheetMainArea.orientation = LinearLayout.HORIZONTAL

                if (compactLand) {
                    headerLp.height = dp(34)
                    binding.sheetMainArea.setPadding(dp(10), dp(2), dp(10), dp(2))
                    val artSize = minOf((availW * 0.34f).toInt(), (availH * 0.54f).toInt(), dp(215))
                    artLp.width = artSize
                    artLp.height = artSize
                    artLp.bottomMargin = 0
                    rightLp.width = 0
                    rightLp.weight = 1f
                    rightLp.topMargin = 0
                    rightLp.marginStart = dp(20)
                    binding.tvSheetTitle.textSize = 17f
                    binding.tvSheetSub.textSize = 11.5f
                    applyCaptionCompactMode(compact = true)
                    deckLp.topMargin = dp(6)
                    binding.transportDeck.setPadding(dp(8), dp(5), dp(8), dp(5))
                    setSheetPlayButtonSize(dp(48), dp(12))
                    listOf(binding.btnSheetPrev, binding.btnSheetNext).forEach { btn ->
                        btn.layoutParams = btn.layoutParams.apply { width = dp(42); height = dp(42) }
                    }
                    actionRowLp?.topMargin = dp(6)
                    actionButtons.forEach { btn ->
                        btn.layoutParams = btn.layoutParams.apply { height = dp(34) }
                    }
                    binding.btnSheetSleepTimer.layoutParams = binding.btnSheetSleepTimer.layoutParams.apply { height = dp(30) }
                    visLp.height = dp(56)
                    aiLp.height = dp(38)
                } else {
                    headerLp.height = dp(44)
                    binding.sheetMainArea.setPadding(dp(16), dp(8), dp(16), dp(8))
                    val artSize = minOf((availW * 0.40f).toInt(), (availH * 0.64f).toInt(), dp(360))
                    artLp.width = artSize
                    artLp.height = artSize
                    artLp.bottomMargin = 0
                    rightLp.width = 0
                    rightLp.weight = 1f
                    rightLp.topMargin = 0
                    rightLp.marginStart = dp(28)
                    binding.tvSheetTitle.textSize = 24f
                    binding.tvSheetSub.textSize = 13f
                    applyCaptionCompactMode(compact = false)
                    deckLp.topMargin = dp(18)
                    binding.transportDeck.setPadding(dp(10), dp(10), dp(10), dp(10))
                    setSheetPlayButtonSize(dp(68), dp(18))
                    listOf(binding.btnSheetPrev, binding.btnSheetNext).forEach { btn ->
                        btn.layoutParams = btn.layoutParams.apply { width = dp(52); height = dp(52) }
                    }
                    actionRowLp?.topMargin = dp(14)
                    actionButtons.forEach { btn ->
                        btn.layoutParams = btn.layoutParams.apply { height = dp(44) }
                    }
                    binding.btnSheetSleepTimer.layoutParams = binding.btnSheetSleepTimer.layoutParams.apply { height = dp(34) }
                    visLp.height = dp(82)
                    aiLp.height = dp(88)
                }
            } else {
                headerLp.height = dp(44)
                binding.spaceSheetTop.visibility = View.VISIBLE
                binding.spaceSheetMid.visibility = View.VISIBLE
                binding.spaceSheetBottom.visibility = View.VISIBLE
                binding.sheetMainArea.orientation = LinearLayout.VERTICAL
                binding.sheetMainArea.setPadding(0, 0, 0, 0)
                val artSize = minOf(w - dp(56), (h - dp(380)).coerceAtLeast(dp(180)), dp(340))
                artLp.width = artSize
                artLp.height = artSize
                rightLp.width = LinearLayout.LayoutParams.MATCH_PARENT
                rightLp.weight = 0f
                rightLp.topMargin = 0
                rightLp.marginStart = 0
                binding.tvSheetTitle.textSize = 24f
                binding.tvSheetSub.textSize = 13f
                applyCaptionCompactMode(compact = false)
                deckLp.topMargin = dp(20)
                binding.transportDeck.setPadding(dp(10), dp(10), dp(10), dp(10))
                setSheetPlayButtonSize(dp(68), dp(18))
                listOf(binding.btnSheetPrev, binding.btnSheetNext).forEach { btn ->
                    btn.layoutParams = btn.layoutParams.apply { width = dp(52); height = dp(52) }
                }
                actionRowLp?.topMargin = dp(14)
                actionButtons.forEach { btn ->
                    btn.layoutParams = btn.layoutParams.apply { height = dp(44) }
                }
                binding.btnSheetSleepTimer.layoutParams = binding.btnSheetSleepTimer.layoutParams.apply { height = dp(34) }
                visLp.height = if (h > dp(820)) dp(76) else dp(58)
                aiLp.height = if (h > dp(820)) dp(220) else dp(175)
            }
            binding.sheetHeader.layoutParams = headerLp
            binding.transportDeck.layoutParams = deckLp
            if (actionRowLp != null) sheetActionRow?.layoutParams = actionRowLp
            binding.ivSheetArt.layoutParams = artLp
            binding.sheetRightPanel.layoutParams = rightLp
            binding.audioVisualizer.layoutParams = visLp
            binding.bottomAiGlow.layoutParams = aiLp
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        reapplyEdgeInsets()
        applyResponsiveLayout()
        syncSettingsControls()
    }

    /**
     * Android 15 Predictive Back compliant navigation stack:
     * Splash -> Player lớn -> Trang con Cài đặt -> Hub Cài đặt -> Radio Home (system exit).
     */
    private fun setupBackNavigation() {
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                when {
                    binding.splashOverlay.visibility == View.VISIBLE -> dismissSplashNow()
                    isSheetOpen -> closeNowPlayingSheet()
                    activeTabId == R.id.nav_home && selectedPodcastChannelId != null && isCarClassicActive() -> {
                        selectedPodcastChannelId = null
                        showPodcastEpisodesOverlay(false)
                    }
                    activeTabId == R.id.nav_settings && currentSettingsSub != SUB_HUB && !isSettingsMasterDetailActive() ->
                        showSettingsSubPage(SUB_HUB, animate = true)
                    activeTabId == R.id.nav_settings || activeTabId == R.id.nav_music || activeTabId == R.id.nav_podcast ->
                        binding.bottomNav.selectedItemId = R.id.nav_home
                }
                syncBackCallbackState()
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback)
        syncBackCallbackState()
    }

    private fun syncBackCallbackState() {
        if (!::backCallback.isInitialized) return
        backCallback.isEnabled =
            binding.splashOverlay.visibility == View.VISIBLE ||
            isSheetOpen ||
            (activeTabId == R.id.nav_home && selectedPodcastChannelId != null && isCarClassicActive()) ||
            activeTabId == R.id.nav_settings ||
            activeTabId == R.id.nav_music ||
            activeTabId == R.id.nav_podcast
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun saveCustomWallpaper(uri: Uri) {
        try {
            val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return
            val maxDim = 1080
            val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
            } else bitmap
            FileOutputStream(repository.getCustomWallpaperFile()).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
        } catch (_: Exception) { }
    }

    private fun applyWallpaperTheme() {
        val theme = repository.getWallpaperTheme()
        val customBmp = repository.loadCustomWallpaperBitmap()
        if (theme == "custom" && customBmp != null) {
            binding.ivWallpaperBg.setImageBitmap(customBmp)
            binding.ivWallpaperBg.visibility = View.VISIBLE
            binding.wallpaperScrim.visibility = View.VISIBLE
        } else {
            binding.ivWallpaperBg.visibility = View.GONE
            binding.wallpaperScrim.visibility = View.GONE
            if (isNightActive()) {
                val bgHex = when (theme) {
                    "oled" -> "#000000"
                    "titanium" -> "#15181F"
                    "crimson" -> "#160A0E"
                    else -> "#050A14"
                }
                binding.rootContainer.setBackgroundColor(Color.parseColor(bgHex))
            } else {
                val bgHex = when (theme) {
                    "oled" -> "#F5F5F7"
                    "titanium" -> "#ECEEF2"
                    "crimson" -> "#F6EFF1"
                    else -> "#EDF2F9"
                }
                binding.rootContainer.setBackgroundColor(Color.parseColor(bgHex))
            }
        }
        stationAdapter.updateWallpaper(theme, customBmp)
        renderPodcastChannelGrid()
        lastSheetArtKey = null
        controller?.let { syncUi(it) }
    }

    private fun updateGreetingBanner() {
        val info = VietnamCalendar.buildTodayInfo(repository.getUserName())
        val rawName = repository.getUserName().trim()
        val displayName = rawName.ifEmpty { "Bạn" }
        val shortName = if (displayName.length > 10) displayName.split(" ").lastOrNull() ?: displayName else displayName
        val initial = shortName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "B"
        binding.tvUserAvatarInitial.text = initial
        binding.tvUserAvatarName.text = shortName
        binding.adaptiveRail.tvRailAvatar.text = initial

        // Show full date ONLY on Car Head-Unit screens (clean header on Phone, Foldable & Landscape!)
        val showDate = isCarLandscape() || isCarUiMode()
        binding.tvAutoDateChip.visibility = if (showDate) View.VISIBLE else View.GONE
        if (showDate) {
            binding.tvAutoDateChip.text = "${info.dayOfWeekLabel}, ${info.day}/${info.month}/${info.year}"
        }
    }

    private val splashDismissRunnable = Runnable { dismissSplashNow() }

    private fun runBrandedSplash() {
        binding.splashOverlay.setOnClickListener { dismissSplashNow() }
        mainHandler.postDelayed(splashDismissRunnable, 1_100L)
    }

    private fun dismissSplashNow() {
        mainHandler.removeCallbacks(splashDismissRunnable)
        if (binding.splashOverlay.visibility == View.VISIBLE) {
            binding.splashOverlay.animate()
                .alpha(0f)
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(320L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    binding.splashOverlay.visibility = View.GONE
                    syncBackCallbackState()
                    maybePlayStartupGreeting()
                }
                .start()
        }
    }

    private fun maybePlayStartupGreeting() {
        if (greetingPlayedThisLaunch || !repository.shouldAutoGreetToday()) return
        if (controller != null) {
            greetingPlayedThisLaunch = true
            repository.markGreetedToday()
            sendServiceCommand(RadioPlaybackService.CMD_PLAY_GREETING)
        }
    }

    private fun setupLists() {
        val stationClick: (RadioStation) -> Unit = { station ->
            val ctrl = controller
            val currentId = ctrl?.currentMediaItem?.mediaId
            if (repository.isDoubleTapOpenPlayerEnabled() && currentId == station.id && ctrl.playWhenReady) {
                openNowPlayingSheet()
            } else {
                val args = Bundle().apply { putString(RadioPlaybackService.EXTRA_STATION_ID, station.id) }
                sendServiceCommand(RadioPlaybackService.CMD_PLAY_STATION_ID, args)
            }
        }
        stationAdapter = StationAdapter(stationClick)
        intlStationAdapter = IntlStationAdapter(stationClick)

        binding.rvStationsVn.layoutManager = GridLayoutManager(this, 3)
        binding.rvStationsVn.itemAnimator = DefaultItemAnimator().apply {
            moveDuration = 220
            changeDuration = 160
        }
        binding.rvStationsVn.adapter = stationAdapter
        stationAdapter.submitList(allStations)

        binding.rvStationsIntl.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvStationsIntl.itemAnimator = DefaultItemAnimator().apply {
            moveDuration = 220
            changeDuration = 160
        }
        binding.rvStationsIntl.adapter = intlStationAdapter
        intlStationAdapter.submitList(InternationalCatalog.stations)
        attachIntlHorizontalBounceEffect()

        orderAdapter = OrderAdapter(allStations.toMutableList()) { newOrder ->
            repository.saveStationOrder(newOrder.map { it.id })
            allStations = repository.loadConfig().stations
            binding.switchSortAZ.isChecked = false
            stationAdapter.submitList(allStations)
            updateHubSummaries()
            sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
        }
        binding.rvOrder.layoutManager = LinearLayoutManager(this)
        binding.rvOrder.adapter = orderAdapter

        trackAdapter = TrackAdapter { track ->
            val args = Bundle().apply {
                putString(RadioPlaybackService.EXTRA_TRACK_ID, track.id)
                putBoolean(RadioPlaybackService.EXTRA_SHUFFLE, repository.isMusicShuffleEnabled())
            }
            sendServiceCommand(RadioPlaybackService.CMD_PLAY_LOCAL_TRACK, args)
        }
        binding.rvMusicTracks.layoutManager = LinearLayoutManager(this)
        binding.rvMusicTracks.adapter = trackAdapter
    }

    private fun setupMusicPage() {
        binding.btnRescanMusic.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinRefreshIcon(v)
            if (!musicRepository.hasAudioPermission()) {
                audioPermissionLauncher.launch(musicRepository.requiredPermission())
            } else {
                rescanMusicAndNotify()
                Toast.makeText(this, "Đang quét lại toàn bộ nhạc ≥ 3 phút...", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnMusicEmptyAction.setOnClickListener {
            if (!musicRepository.hasAudioPermission()) {
                audioPermissionLauncher.launch(musicRepository.requiredPermission())
            } else {
                binding.etSearchMusic.setText("")
                rescanMusicAndNotify()
            }
        }

        binding.etSearchMusic.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                updateMusicListUi()
            }
        })

        binding.cardMusicResume.setOnClickListener {
            val savedId = repository.getLastLocalTrackId() ?: return@setOnClickListener
            val track = allTracks.firstOrNull { it.id == savedId } ?: return@setOnClickListener
            val pos = repository.getLastLocalPositionMs()
                .coerceIn(0L, (track.durationMs - 3_000L).coerceAtLeast(0L))
            sendServiceCommand(
                RadioPlaybackService.CMD_PLAY_LOCAL_TRACK,
                Bundle().apply {
                    putString(RadioPlaybackService.EXTRA_TRACK_ID, savedId)
                    putBoolean(RadioPlaybackService.EXTRA_SHUFFLE, repository.isMusicShuffleEnabled())
                    putLong(RadioPlaybackService.EXTRA_RESUME_MS, pos)
                }
            )
        }

        updateMusicListUi()
        if (musicRepository.hasAudioPermission()) {
            rescanMusicAndNotify(silent = true)
        }
    }

    private fun rescanMusicAndNotify(silent: Boolean = false) {
        ioExecutor.execute {
            val scanned = musicRepository.scanTracks()
            runOnUiThread {
                allTracks = scanned
                updateMusicListUi()
                sendServiceCommand(RadioPlaybackService.CMD_RESCAN_MUSIC)
                if (!silent) {
                    Toast.makeText(
                        this,
                        "Tìm thấy ${scanned.size} bài nhạc ≥ 3 phút",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun filteredMusicTracks(): List<LocalTrack> {
        val query = binding.etSearchMusic.text?.toString()?.trim()?.lowercase().orEmpty()
        if (query.isEmpty()) return allTracks
        return allTracks.filter {
            it.title.lowercase().contains(query) || it.artist.lowercase().contains(query)
        }
    }

    private fun updateMusicListUi() {
        val visible = filteredMusicTracks()
        val needsPermission = !musicRepository.hasAudioPermission()

        binding.etSearchMusic.hint = if (allTracks.isNotEmpty()) {
            "Tìm trong ${allTracks.size} bài..."
        } else {
            "Tìm bài hát..."
        }

        when {
            needsPermission -> {
                binding.cardMusicEmpty.visibility = View.VISIBLE
                binding.tvMusicEmptyTitle.text = "Cần quyền đọc nhạc trên máy"
                binding.tvMusicEmptyDesc.text =
                    "Tự động quét nhạc dài từ 3 phút trên thiết bị."
                binding.btnMusicEmptyAction.text = "Cấp quyền & Quét nhạc"
                binding.rvMusicTracks.visibility = View.GONE
            }
            visible.isEmpty() -> {
                binding.cardMusicEmpty.visibility = View.VISIBLE
                binding.tvMusicEmptyTitle.text = if (allTracks.isEmpty()) {
                    "Chưa tìm thấy nhạc ≥ 3 phút"
                } else {
                    "Không có bài phù hợp từ khóa"
                }
                binding.tvMusicEmptyDesc.text = if (allTracks.isEmpty()) {
                    "Chép file MP3/M4A/FLAC dài từ 3 phút rồi bấm quét lại."
                } else {
                    "Thử xóa từ khóa để xem lại danh sách."
                }
                binding.btnMusicEmptyAction.text = if (allTracks.isEmpty()) "Quét lại nhạc" else "Hiện tất cả"
                binding.rvMusicTracks.visibility = View.GONE
            }
            else -> {
                binding.cardMusicEmpty.visibility = View.GONE
                binding.rvMusicTracks.visibility = View.VISIBLE
            }
        }

        trackAdapter.submitList(visible)
        val savedId = repository.getLastLocalTrackId()
        val savedPos = repository.getLastLocalPositionMs()
        val savedTrack = allTracks.firstOrNull { it.id == savedId }
        val activeId = controller?.currentMediaItem?.mediaId
        if (!needsPermission && repository.isSmartResumeEnabled() && savedTrack != null && savedPos >= 5_000L && savedId != activeId) {
            binding.cardMusicResume.visibility = View.VISIBLE
            binding.tvMusicResumeTitle.text = "Tiếp tục: ${savedTrack.title}"
            binding.tvMusicResumePos.text = LocalTrack.formatDuration(savedPos)
        } else {
            binding.cardMusicResume.visibility = View.GONE
        }
        if (activeId?.startsWith("local_") == true) {
            trackAdapter.updateActive(activeId, repository.getWallpaperTheme())
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            activeTabId = item.itemId
            showTab(item.itemId, animate = true)
            true
        }
        binding.carUnifiedBar.btnCarTabRadio.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_home
        }
        binding.carUnifiedBar.btnCarTabPodcast.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_podcast
        }
        binding.carUnifiedBar.btnCarTabMusic.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_music
        }
        binding.carUnifiedBar.btnCarTabSettings.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_settings
        }
    }

    private fun showTab(itemId: Int, animate: Boolean) {
        activeTabId = itemId
        syncCarTabIndicators(itemId)
        syncAdaptiveRailTabs(itemId)
        syncBackCallbackState()
        val targetView = when (itemId) {
            R.id.nav_settings -> {
                syncSettingsControls()
                checkForUpdatesOnSettingsOpen()
                binding.pageSettings
            }
            R.id.nav_podcast -> {
                if (selectedPodcastChannelId == null || podcastRepository.channels.none { it.id == selectedPodcastChannelId }) {
                    val activePodId = controller?.currentMediaItem?.mediaId
                    selectedPodcastChannelId = podcastRepository.channels.firstOrNull {
                        activePodId != null && activePodId.startsWith("pod_${it.id}_")
                    }?.id ?: podcastRepository.channels.firstOrNull()?.id
                }
                renderPodcastResumeCard()
                renderPodcastChannelGrid()
                renderPodcastEpisodesList()
                binding.pagePodcastInclude.root
            }
            R.id.nav_music -> {
                updateMusicListUi()
                if (allTracks.isEmpty() && musicRepository.hasAudioPermission()) {
                    rescanMusicAndNotify(silent = true)
                }
                mainHandler.postDelayed({
                    if (activeTabId == R.id.nav_music) evaluateLiveScenariosNow()
                }, 1_200L)
                binding.pageMusic
            }
            else -> {
                updateGreetingBanner()
                renderPodcastChannelGrid()
                binding.pageHome
            }
        }
        listOf(binding.pageHome, binding.pagePodcastInclude.root, binding.pageMusic, binding.pageSettings).forEach { page ->
            if (page == targetView) {
                page.visibility = View.VISIBLE
                if (animate) {
                    page.alpha = 0f
                    page.animate().alpha(1f).setDuration(180L).start()
                } else {
                    page.alpha = 1f
                }
            } else {
                page.visibility = View.GONE
            }
        }
        syncFoldableSettingsPane()
        if (isPersistentStudioVisible()) {
            mainHandler.removeCallbacks(seekUpdateRunnable)
            mainHandler.post(seekUpdateRunnable)
        }
    }


    private fun setupHomeCategorySwitcher() {
        binding.btnUserAvatar.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_settings
            showSettingsSubPage(SUB_VOICE, animate = true)
        }
        binding.btnPodcastBack.setOnClickListener {
            selectedPodcastChannelId = null
            showPodcastEpisodesOverlay(false)
        }
        binding.btnRefreshPodcasts.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinRefreshIcon(v)
            ioExecutor.execute {
                val ok = podcastRepository.refreshAllFeeds()
                runOnUiThread {
                    renderPodcastChannelGrid()
                    if (selectedPodcastChannelId != null) renderPodcastEpisodesList()
                    sendServiceCommand(RadioPlaybackService.CMD_REFRESH_PODCASTS)
                    Toast.makeText(
                        this,
                        if (ok) "Đã cập nhật ${podcastRepository.channels.size} kênh Podcast" else "Chưa kết nối được RSS",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        val openPodManager = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.bottomNav.selectedItemId = R.id.nav_settings
            showSettingsSubPage(SUB_PODCAST, animate = true)
        }
        binding.tvPhonePodCount.setOnClickListener(openPodManager)
        binding.carHomeContainer.tvCarPodCount.setOnClickListener(openPodManager)
        binding.pagePodcastInclude.btnPodcastAddSource.setOnClickListener(openPodManager)
        attachPressFeedback(binding.pagePodcastInclude.btnPodcastAddSource, 0.94f)
        attachPressFeedback(binding.pagePodcastInclude.cardPodcastResume, 0.97f)
        attachPressFeedback(binding.pagePodcastInclude.btnPodResumePlay, 0.90f)
        renderPodcastChannelGrid()
        ioExecutor.execute {
            if (podcastRepository.refreshAllFeeds()) {
                runOnUiThread {
                    renderPodcastChannelGrid()
                    if (selectedPodcastChannelId != null) renderPodcastEpisodesList()
                }
            }
        }
    }

    private fun showPodcastEpisodesOverlay(show: Boolean) {
        val carLand = isCarLandscape()
        if (show) {
            binding.scrollHomeSections.visibility = View.GONE
            binding.carHomeContainer.root.visibility = View.GONE
            binding.panelPodcastEpisodes.visibility = View.VISIBLE
        } else {
            binding.panelPodcastEpisodes.visibility = View.GONE
            binding.scrollHomeSections.visibility = if (carLand) View.GONE else View.VISIBLE
            binding.carHomeContainer.root.visibility = if (carLand) View.VISIBLE else View.GONE
        }
        syncBackCallbackState()
        if (show) renderPodcastEpisodesList()
    }

    private fun renderPodcastChannelGrid() {
        val container = binding.gridPodcastChannels
        container.removeAllViews()
        val rippleRes = resolveSelectableRipple()
        val carLand = isCarLandscape()
        val carClassic = isCarClassicActive()
        val visibleChannels = if (carClassic) podcastRepository.getVisibleHomeChannels() else podcastRepository.channels
        val totalActive = podcastRepository.channels.size
        val countLabel = when {
            visibleChannels.isEmpty() -> "Đang ẩn ($totalActive) · Nguồn ›"
            visibleChannels.size < totalActive -> "${visibleChannels.size}/$totalActive kênh · Nguồn ›"
            else -> "$totalActive kênh · Nguồn ›"
        }
        binding.tvPhonePodCount.text = countLabel
        binding.carHomeContainer.tvCarPodCount.text = countLabel
        binding.pagePodcastInclude.tvPodTabCount.text = "${podcastRepository.channels.size} kênh RSS"
        binding.carHomeContainer.carPodcastCol.visibility =
            if (carClassic && visibleChannels.isNotEmpty()) View.VISIBLE else View.GONE
        if (visibleChannels.isEmpty()) {
            container.visibility = View.GONE
            return
        }
        container.visibility = View.VISIBLE

        val activePodId = controller?.currentMediaItem?.mediaId
        val activeChId = podcastRepository.channels.firstOrNull { activePodId != null && activePodId.startsWith("pod_${it.id}_") }?.id

        fun buildPodcastCard(ch: vn.personal.vohradio.data.PodcastChannel, lp: LinearLayout.LayoutParams): MaterialCardView {
            val isSelected = ch.id == activeChId || (!carClassic && ch.id == selectedPodcastChannelId)
            val (monogram, gradStart, gradEnd) = when (ch.id) {
                "vnexpress" -> Triple("VNE", "#BE123C", "#881337")
                "tuoitre" -> Triple("TT", "#0284C7", "#0C4A6E")
                "triky" -> Triple("TK", "#7C3AED", "#4C1D95")
                "diemtin" -> Triple("ĐT", "#E11D48", "#881337")
                "hopden" -> Triple("HĐ", "#475569", "#1E293B")
                "ntc" -> Triple("NTC", "#B45309", "#451A03")
                else -> Triple(ch.badge.take(3), ch.color, "#0F172A")
            }

            val card = MaterialCardView(this).apply {
                layoutParams = lp
                radius = dp(if (carLand) 14 else 15).toFloat()
                isClickable = true
                isFocusable = true
                foreground = ContextCompat.getDrawable(this@MainActivity, rippleRes)
                setCardBackgroundColor(
                    ContextCompat.getColor(
                        this@MainActivity,
                        if (carLand) R.color.fm_car_card_bg else R.color.fm_card_bg
                    )
                )
                strokeColor = ContextCompat.getColor(
                    this@MainActivity,
                    if (isSelected) R.color.fm_accent_cyan else R.color.fm_card_stroke
                )
                strokeWidth = if (isSelected) 4 else 2
                contentDescription = "${ch.title}. ${ch.description}"
                attachPressFeedback(this, 0.97f)
                setOnClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    selectedPodcastChannelId = ch.id
                    if (isCarClassicActive()) {
                        showPodcastEpisodesOverlay(true)
                    } else {
                        renderPodcastChannelGrid()
                        renderPodcastEpisodesList()
                    }
                }
            }

            val compactPod = carLand && carPodcastCardHeightPx in 1 until dp(70)
            val row = LinearLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                if (carLand) setPadding(dp(9), dp(6), dp(9), dp(6))
                else setPadding(dp(10), dp(8), dp(12), dp(8))
            }

            val badgePx = dp(if (compactPod) 32 else if (carLand) 38 else 42)
            val logoBadge = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(badgePx, badgePx)
                gravity = Gravity.CENTER
                text = monogram
                textSize = when {
                    carLand && monogram.length >= 3 -> 10.5f
                    carLand -> 12f
                    monogram.length >= 3 -> 11.5f
                    else -> 13f
                }
                setTextColor(Color.WHITE)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor(gradStart), Color.parseColor(gradEnd))
                ).apply {
                    cornerRadius = dp(if (carLand) 10 else 11).toFloat()
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(if (carLand) 9 else 12)
                    marginEnd = dp(if (carLand) 2 else 8)
                }
            }
            val tvTitle = TextView(this).apply {
                text = ch.title
                textSize = if (carLand) 12.5f else 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_primary))
                maxLines = if (carLand) 1 else 1
                ellipsize = TextUtils.TruncateAt.END
            }
            textCol.addView(tvTitle)
            if (!compactPod) {
                val tvDesc = TextView(this).apply {
                    text = ch.description
                    textSize = if (carLand) 10.5f else 11.5f
                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                textCol.addView(tvDesc)
            }

            row.addView(logoBadge)
            row.addView(textCol)
            if (!carLand) {
                val chevron = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                    setImageResource(R.drawable.ic_chevron_right)
                    imageTintList = ColorStateList.valueOf(
                        ContextCompat.getColor(
                            this@MainActivity,
                            if (isSelected) R.color.fm_accent_cyan else R.color.fm_text_secondary
                        )
                    )
                }
                row.addView(chevron)
            }
            card.addView(row)
            return card
        }

        if (carLand && !isNarrowCarWidth()) {
            val targetCardH = if (carPodcastCardHeightPx > 0) carPodcastCardHeightPx else dp(84)
            for (pair in visibleChannels.chunked(2)) {
                val hRow = LinearLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    orientation = LinearLayout.HORIZONTAL
                    isBaselineAligned = false
                }
                pair.forEachIndexed { idx, ch ->
                    val cardLp = LinearLayout.LayoutParams(0, targetCardH, 1f).apply {
                        if (idx == 0) marginEnd = dp(3) else marginStart = dp(3)
                    }
                    hRow.addView(buildPodcastCard(ch, cardLp))
                }
                if (pair.size == 1) {
                    hRow.addView(View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(0, targetCardH, 1f).apply { marginStart = dp(3) }
                    })
                }
                container.addView(hRow)
            }
        } else if (carLand) {
            val targetCardH = if (carPodcastCardHeightPx > 0) carPodcastCardHeightPx else dp(62)
            for (ch in visibleChannels) {
                val cardLp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    targetCardH
                ).apply { bottomMargin = dp(6) }
                container.addView(buildPodcastCard(ch, cardLp))
            }
        } else {
            for (ch in visibleChannels) {
                val cardLp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                container.addView(buildPodcastCard(ch, cardLp))
            }
        }
    }

    private fun renderPodcastEpisodesList() {
        val container = binding.listPodcastContainer
        container.removeAllViews()
        val chId = selectedPodcastChannelId ?: return
        val ch = podcastRepository.channels.firstOrNull { it.id == chId } ?: return
        val eps = podcastRepository.getCachedEpisodes(chId)
        val rippleRes = resolveSelectableRipple()
        val activePodId = controller?.currentMediaItem?.mediaId
        val isPodPlaying = controller?.isPlaying == true
        binding.tvPodcastHeaderInfo.text = ch.title
        binding.pagePodcastInclude.tvPodTabEpisodesHeader.text = getString(R.string.podcast_episodes_heading, ch.title)
        if (eps.isEmpty()) {
            val empty = TextView(this).apply {
                text = "Chưa tải được tập mới — bấm ↻ ở mục Podcast để cập nhật."
                textSize = 12.5f
                setPadding(dp(4), dp(16), dp(4), dp(16))
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            }
            container.addView(empty)
            return
        }
        for (ep in eps) {
            val isSelected = ep.id == activePodId
            val card = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(7) }
                radius = dp(14).toFloat()
                isClickable = true
                isFocusable = true
                foreground = ContextCompat.getDrawable(this@MainActivity, rippleRes)
                setCardBackgroundColor(
                    ContextCompat.getColor(
                        this@MainActivity,
                        if (isSelected) R.color.fm_accent_soft_bg else R.color.fm_card_bg
                    )
                )
                strokeColor = ContextCompat.getColor(
                    this@MainActivity,
                    if (isSelected) R.color.fm_accent_cyan else R.color.fm_card_stroke
                )
                strokeWidth = if (isSelected) dp(2) else dp(1)
                attachPressFeedback(this, 0.965f)
                setOnClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    lastPodcastActiveId = ep.id
                    lastPodcastPlaying = true
                    sendServiceCommand(
                        RadioPlaybackService.CMD_PLAY_PODCAST,
                        Bundle().apply {
                            putString(RadioPlaybackService.EXTRA_CHANNEL_ID, ch.id)
                            putString(RadioPlaybackService.EXTRA_EPISODE_ID, ep.id)
                        }
                    )
                    renderPodcastEpisodesList()
                }
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val tvEp = TextView(this).apply {
                text = when {
                    isSelected && isPodPlaying -> "▶ ${ep.title}"
                    isSelected -> "♪ ${ep.title}"
                    else -> ep.title
                }
                textSize = 13.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(
                    ContextCompat.getColor(
                        this@MainActivity,
                        if (isSelected) R.color.fm_accent_cyan else R.color.fm_text_primary
                    )
                )
            }
            val meta = listOfNotNull(
                ep.dateLabel.takeIf { it.isNotBlank() },
                ep.durationLabel.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            val tvMeta = TextView(this).apply {
                text = if (isSelected && isPodPlaying) "Đang phát · ${meta.ifBlank { ch.title }}" else meta.ifBlank { ch.title }
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_accent_cyan))
            }
            col.addView(tvEp)
            if (meta.isNotBlank() || isSelected) col.addView(tvMeta)
            card.addView(col)
            container.addView(card)
        }
    }

    private fun setupSettingsHubNavigation() {
        binding.rowHubVoice.setOnClickListener { showSettingsSubPage(SUB_VOICE, true) }
        binding.rowHubTheme.setOnClickListener { showSettingsSubPage(SUB_THEME, true) }
        binding.rowHubOrder.setOnClickListener { showSettingsSubPage(SUB_ORDER, true) }
        binding.rowHubPodcast.setOnClickListener { showSettingsSubPage(SUB_PODCAST, true) }
        binding.rowHubPlayback.setOnClickListener { showSettingsSubPage(SUB_PLAYBACK, true) }
        binding.rowHubGuide.setOnClickListener { showSettingsSubPage(SUB_GUIDE, true) }

        binding.btnBackFromVoice.setOnClickListener { showSettingsSubPage(SUB_HUB, true) }
        binding.btnBackFromTheme.setOnClickListener { showSettingsSubPage(SUB_HUB, true) }
        binding.btnBackFromOrder.setOnClickListener { showSettingsSubPage(SUB_HUB, true) }
        binding.btnBackFromPodcast.setOnClickListener { showSettingsSubPage(SUB_HUB, true) }
        binding.btnBackFromPlayback.setOnClickListener { showSettingsSubPage(SUB_HUB, true) }
        binding.btnBackFromGuide.setOnClickListener { showSettingsSubPage(SUB_HUB, true) }
    }

    private fun showSettingsSubPage(pageKey: String, animate: Boolean) {
        currentSettingsSub = pageKey
        syncBackCallbackState()
        syncSettingsControls()

        if (isSettingsMasterDetailActive()) {
            if (pageKey == SUB_HUB) {
                currentSettingsSub = SUB_THEME
            }
            syncFoldableSettingsPane()
            val activeDetail = binding.foldableStage.foldableSettingsDetailSlot.getChildAt(0)
            if (animate && activeDetail != null) {
                activeDetail.alpha = 0f
                activeDetail.animate().alpha(1f).setDuration(170L).setInterpolator(DecelerateInterpolator()).start()
            }
            return
        }

        val pages = mapOf(
            SUB_HUB to binding.settingsHub,
            SUB_VOICE to binding.subSettingsVoice,
            SUB_THEME to binding.subSettingsTheme,
            SUB_ORDER to binding.subSettingsOrder,
            SUB_PODCAST to binding.subSettingsPodcast,
            SUB_PLAYBACK to binding.subSettingsPlayback,
            SUB_GUIDE to binding.subSettingsGuide
        )
        pages.forEach { (key, view) ->
            if (key == pageKey) {
                view.visibility = View.VISIBLE
                if (animate) {
                    view.alpha = 0f
                    view.translationX = if (key == SUB_HUB) -dp(16).toFloat() else dp(22).toFloat()
                    view.animate().alpha(1f).translationX(0f).setDuration(190L).setInterpolator(DecelerateInterpolator()).start()
                } else {
                    view.alpha = 1f
                    view.translationX = 0f
                }
            } else {
                view.visibility = View.GONE
            }
        }
    }

    private fun setupMiniAndSheetPlayer() {
        binding.miniPlayerCard.setOnClickListener { openNowPlayingSheet() }
        binding.carUnifiedBar.carMiniOpenArea.setOnClickListener { openNowPlayingSheet() }
        binding.btnCloseSheet.setOnClickListener { closeNowPlayingSheet() }

        // Tap top-right minimal icon to cycle bottom-edge visualizer effects (no text label!)
        val cycleWave = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val next = when (repository.getVisualizerStyle()) {
                "wave" -> "bars"
                "bars" -> "pulse"
                else -> "wave"
            }
            repository.setVisualizerStyle(next)
            applyVisualizerStyle(next)
            syncSettingsControls()
        }
        binding.btnSheetWaveMode.setOnClickListener(cycleWave)
        androidx.appcompat.widget.TooltipCompat.setTooltipText(
            binding.btnSheetCaptions,
            getString(R.string.cd_live_captions)
        )
        binding.btnSheetCaptions.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            handleLiveCaptionsButtonTap()
        }
        binding.btnSheetCaptions.setOnLongClickListener {
            showLiveCaptionsManageDialog()
            true
        }
        binding.btnSheetCaptionTranslate.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            toggleCaptionTranslateQuick()
        }
        binding.btnSheetCaptionHide.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            hideLiveCaptionsQuick()
        }

        // Top-bar Sleep Timer button opens 30 / 60 / 90 / Off chooser dialog
        binding.btnSheetSleepTimer.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            showSleepTimerChooserDialog()
        }

        // Smooth swipe-down gesture on full player header to dismiss naturally
        binding.sheetHeader.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sheetDragStartY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - sheetDragStartY).coerceAtLeast(0f)
                    if (dy > 12f) binding.nowPlayingSheet.translationY = dy
                    false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = event.rawY - sheetDragStartY
                    if (dy > dp(90)) {
                        closeNowPlayingSheet()
                    } else {
                        binding.nowPlayingSheet.animate().translationY(0f).setDuration(160L).start()
                    }
                    false
                }
                else -> false
            }
        }

        val togglePlay = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            pulsePlayToggle(v)
            val ctrl = controller ?: return@OnClickListener
            if (ctrl.isPlaying) {
                ctrl.pause()
            } else if (ctrl.mediaItemCount == 0) {
                val firstId = allStations.firstOrNull()?.id ?: return@OnClickListener
                sendServiceCommand(
                    RadioPlaybackService.CMD_PLAY_STATION_ID,
                    Bundle().apply { putString(RadioPlaybackService.EXTRA_STATION_ID, firstId) }
                )
            } else {
                val curId = ctrl.currentMediaItem?.mediaId
                val isSeekableMedia = curId?.startsWith("local_") == true || PodcastRepository.isPodcastId(curId)
                if (!isSeekableMedia) {
                    ctrl.seekToDefaultPosition(ctrl.currentMediaItemIndex.coerceAtLeast(0))
                }
                if (ctrl.playbackState == Player.STATE_IDLE || !isSeekableMedia) {
                    ctrl.prepare()
                }
                ctrl.play()
            }
        }
        binding.btnMiniPlayPause.setOnClickListener(togglePlay)
        binding.carUnifiedBar.btnCarMiniPlayPause.setOnClickListener(togglePlay)
        binding.btnSheetPlayPause.setOnClickListener(togglePlay)

        val goPrev = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            animateTrackSwitchArt(-1)
            controller?.seekToPreviousMediaItem()
        }
        val goNext = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            animateTrackSwitchArt(+1)
            controller?.seekToNextMediaItem()
        }
        binding.btnMiniPrev.setOnClickListener(goPrev)
        binding.carUnifiedBar.btnCarMiniPrev.setOnClickListener(goPrev)
        binding.btnSheetPrev.setOnClickListener(goPrev)
        binding.btnMiniNext.setOnClickListener(goNext)
        binding.carUnifiedBar.btnCarMiniNext.setOnClickListener(goNext)
        binding.btnSheetNext.setOnClickListener(goNext)

        val toggleRadioMusic = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            toggleRadioOfflineMusicDirect()
        }
        binding.btnMiniToggleMode.setOnClickListener(toggleRadioMusic)
        binding.carUnifiedBar.btnCarMiniToggleMode.setOnClickListener(toggleRadioMusic)

        // Smart quick-jump button: 91.0 HCM <-> 99.9 MHz when already on 91.0!
        binding.btnSheetJumpVovgt.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val curId = controller?.currentMediaItem?.mediaId
            val targetId = if (curId == "vovgthcm") "fm999mhz" else "vovgthcm"
            sendServiceCommand(
                RadioPlaybackService.CMD_PLAY_STATION_ID,
                Bundle().apply { putString(RadioPlaybackService.EXTRA_STATION_ID, targetId) }
            )
        }
        binding.btnSheetJumpLastRadio.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendServiceCommand(RadioPlaybackService.CMD_JUMP_LAST_RADIO)
        }
        binding.btnSheetToMusic.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            toggleRadioOfflineMusicDirect()
        }
        binding.btnSheetReconnect.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinRefreshIcon(v)
            sendServiceCommand(RadioPlaybackService.CMD_RECONNECT)
            Toast.makeText(this, "Đang làm mới luồng phát...", Toast.LENGTH_SHORT).show()
        }
        binding.btnSheetShuffle.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendServiceCommand(RadioPlaybackService.CMD_TOGGLE_SHUFFLE)
        }
        binding.btnSheetRepeat.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendServiceCommand(RadioPlaybackService.CMD_CYCLE_REPEAT)
        }

        // Podcast Pro quick controls on Full Player (-15s | speed | +30s)
        binding.btnSheetSeekBack15.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendServiceCommand(RadioPlaybackService.CMD_SEEK_BACK_15)
        }
        binding.btnSheetSeekFwd30.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            sendServiceCommand(RadioPlaybackService.CMD_SEEK_FORWARD_30)
        }
        binding.btnSheetPodcastSpeed.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val cur = repository.getPodcastSpeed()
            val next = when {
                cur < 1.15f -> 1.25f
                cur < 1.4f -> 1.5f
                else -> 1.0f
            }
            setPodcastSpeed(next)
        }
        // Swipe left/right on large cover artwork to switch station/track/episode hands-free!
        binding.ivSheetArt.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    coverSwipeStartX = event.rawX
                    coverSwipeDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - coverSwipeStartX
                    if (kotlin.math.abs(dx) > 14f) {
                        coverSwipeDragging = true
                        v.translationX = (dx * 0.35f).coerceIn(-dp(70).toFloat(), dp(70).toFloat())
                        v.alpha = (1f - kotlin.math.abs(dx) / 700f).coerceIn(0.7f, 1f)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dx = event.rawX - coverSwipeStartX
                    v.animate().translationX(0f).alpha(1f).setDuration(180L)
                        .setInterpolator(OvershootInterpolator(1.2f)).start()
                    if (coverSwipeDragging && kotlin.math.abs(dx) > dp(64)) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        if (dx < 0) controller?.seekToNextMediaItem() else controller?.seekToPreviousMediaItem()
                    }
                    coverSwipeDragging = false
                    true
                }
                else -> false
            }
        }

        // Consistent tactile press feedback across all primary transport & action buttons
        listOf(
            binding.btnMiniPrev, binding.btnMiniPlayPause, binding.btnMiniNext, binding.btnMiniToggleMode,
            binding.carUnifiedBar.btnCarMiniPrev, binding.carUnifiedBar.btnCarMiniPlayPause, binding.carUnifiedBar.btnCarMiniNext, binding.carUnifiedBar.btnCarMiniToggleMode,
            binding.btnSheetPrev, binding.btnSheetPlayPause, binding.btnSheetNext,
            binding.btnSheetShuffle, binding.btnSheetRepeat,
            binding.btnSheetJumpVovgt, binding.btnSheetJumpLastRadio, binding.btnSheetToMusic,
            binding.btnSheetSeekBack15, binding.btnSheetSeekFwd30, binding.btnSheetPodcastSpeed,
            binding.btnSheetSleepTimer, binding.btnSheetReconnect,
            binding.btnSheetCaptions, binding.btnSheetCaptionTranslate, binding.btnSheetCaptionHide,
            binding.btnSheetWaveMode, binding.btnRescanMusic, binding.btnRefreshPodcasts,
            binding.foldableStage.btnStudioCaptions, binding.foldableStage.btnStudioExpand,
            binding.foldableStage.btnStudioQuickRadio, binding.foldableStage.btnStudioToggleMode,
            binding.foldableStage.btnStudioTimer, binding.foldableStage.btnStudioPlay,
            binding.foldableStage.btnStudioPrev, binding.foldableStage.btnStudioNext,
            binding.btnMiniToggleMode, binding.carUnifiedBar.btnCarMiniToggleMode,
            binding.btnUserAvatar
        ).forEach { attachPressFeedback(it, 0.91f) }

        binding.sheetSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) binding.tvSheetPos.text = LocalTrack.formatDuration(progress.toLong())
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = false
                val targetMs = seekBar?.progress?.toLong() ?: 0L
                controller?.seekTo(targetMs)
            }
        })
    }

    private fun toggleRadioOfflineMusicDirect() {
        val curId = controller?.currentMediaItem?.mediaId
        if (curId?.startsWith("local_") == true) {
            sendServiceCommand(RadioPlaybackService.CMD_JUMP_LAST_RADIO)
            return
        }
        if (!musicRepository.hasAudioPermission()) {
            if (isSheetOpen) closeNowPlayingSheet()
            binding.bottomNav.selectedItemId = R.id.nav_music
            audioPermissionLauncher.launch(musicRepository.requiredPermission())
            Toast.makeText(
                this,
                if (isEnglishUi()) "Grant music permission to play offline tracks" else "Cấp quyền đọc nhạc để phát nhạc offline",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (allTracks.isNotEmpty()) {
            val lastId = repository.getLastLocalTrackId()
                ?.takeIf { id -> allTracks.any { it.id == id } }
                ?: allTracks.first().id
            val pos = if (lastId == repository.getLastLocalTrackId()) repository.getLastLocalPositionMs() else 0L
            sendServiceCommand(
                RadioPlaybackService.CMD_PLAY_LOCAL_TRACK,
                Bundle().apply {
                    putString(RadioPlaybackService.EXTRA_TRACK_ID, lastId)
                    putBoolean(RadioPlaybackService.EXTRA_SHUFFLE, repository.isMusicShuffleEnabled())
                    putLong(RadioPlaybackService.EXTRA_RESUME_MS, pos)
                }
            )
        } else {
            sendServiceCommand(RadioPlaybackService.CMD_TOGGLE_RADIO_MUSIC)
            Toast.makeText(
                this,
                if (isEnglishUi()) "No offline tracks ≥ 3 min found on device" else "Chưa tìm thấy file nhạc ≥ 3 phút trong máy",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun updateModeToggleButtons(isLocal: Boolean) {
        val miniIcon = if (isLocal) R.drawable.ic_tab_radio else R.drawable.ic_tab_music
        val miniCd = getString(if (isLocal) R.string.cd_switch_to_radio else R.string.cd_switch_to_music)
        listOf(binding.btnMiniToggleMode, binding.carUnifiedBar.btnCarMiniToggleMode).forEach { btn ->
            btn.setImageResource(miniIcon)
            btn.contentDescription = miniCd
        }
        val studioBtn = binding.foldableStage.btnStudioToggleMode
        studioBtn.setText(if (isLocal) R.string.btn_studio_to_radio else R.string.btn_studio_to_music)
        studioBtn.setIconResource(miniIcon)
        studioBtn.contentDescription = miniCd
    }

    private fun applyVisualizerStyle(style: String) {
        // ALL 3 visualizer modes render unified along the bottom edge (Sheet + Studio + Flex)
        listOf(
            binding.bottomAiGlow,
            binding.foldableStage.studioAiGlow,
            binding.foldableStage.flexAiGlow
        ).forEach { viz ->
            viz.setAiEdgeMode(true)
            viz.setStyleMode(style)
            viz.visibility = View.VISIBLE
        }
        binding.audioVisualizer.visibility = View.GONE
        syncVisualizerObservation()
        binding.btnSheetWaveMode.setImageResource(
            when (style) {
                "bars" -> R.drawable.ic_viz_bars
                "pulse" -> R.drawable.ic_viz_pulse
                else -> R.drawable.ic_sparkle
            }
        )
        val deckLp = binding.transportDeck.layoutParams as? LinearLayout.LayoutParams
        if (deckLp != null) {
            val isCompactLand = isWideScreen() && resources.configuration.screenHeightDp < 480
            deckLp.topMargin = dp(if (isCompactLand) 8 else if (isWideScreen()) 18 else 20)
            binding.transportDeck.layoutParams = deckLp
        }
    }

    private fun syncVisualizerObservation(windowActive: Boolean = isActivityStarted) {
        binding.audioVisualizer.setObserving(false)
        if (!windowActive) {
            binding.bottomAiGlow.setObserving(false)
            binding.foldableStage.studioAiGlow.setObserving(false)
            binding.foldableStage.flexAiGlow.setObserving(false)
            AudioVisualizerHub.isUiObserving = false
            return
        }
        val sheetVis = isSheetOpen
        val studioVis = !isSheetOpen && isPersistentStudioVisible()
        val flexVis = !isSheetOpen && currentPostureSpec.mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP
        binding.bottomAiGlow.setObserving(sheetVis)
        binding.foldableStage.studioAiGlow.setObserving(studioVis)
        binding.foldableStage.flexAiGlow.setObserving(flexVis)
        val anyVisible = sheetVis || studioVis || flexVis
        AudioVisualizerHub.isUiObserving = anyVisible
        if (anyVisible) {
            controller?.let { AudioVisualizerHub.isPlayingLive = it.isPlaying }
        }
    }

    private fun setActiveVisualizersObserving(active: Boolean) {
        syncVisualizerObservation(windowActive = active)
    }

    private fun showSheetImmediate() {
        isSheetOpen = true
        syncBackCallbackState()
        binding.nowPlayingSheet.visibility = View.VISIBLE
        binding.nowPlayingSheet.translationY = 0f
        syncChromeVisibility()
        syncVisualizerObservation()
        mainHandler.removeCallbacks(seekUpdateRunnable)
        mainHandler.post(seekUpdateRunnable)
    }

    private fun openNowPlayingSheet() {
        if (isSheetOpen) return
        isSheetOpen = true
        syncBackCallbackState()
        binding.nowPlayingSheet.visibility = View.VISIBLE
        binding.nowPlayingSheet.translationY = binding.rootContainer.height.toFloat().coerceAtLeast(1000f)
        syncVisualizerObservation()
        mainHandler.removeCallbacks(seekUpdateRunnable)
        mainHandler.post(seekUpdateRunnable)
        binding.nowPlayingSheet.animate()
            .translationY(0f)
            .setDuration(260L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                if (isSheetOpen) syncChromeVisibility()
            }
            .start()
        applyResponsiveLayout()
    }

    private fun closeNowPlayingSheet() {
        if (!isSheetOpen) return
        isSheetOpen = false
        syncBackCallbackState()
        mainHandler.removeCallbacks(seekUpdateRunnable)
        if (isPersistentStudioVisible()) {
            mainHandler.post(seekUpdateRunnable)
        }
        syncVisualizerObservation()
        syncChromeVisibility()
        binding.nowPlayingSheet.animate()
            .translationY(binding.rootContainer.height.toFloat().coerceAtLeast(1000f))
            .setDuration(230L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                if (!isSheetOpen) {
                    binding.nowPlayingSheet.visibility = View.GONE
                    binding.nowPlayingSheet.translationY = 0f
                }
            }
            .start()
    }

    private fun rebuildStartupStationOptions() {
        val group = binding.chipGroupStartup
        group.removeAllViews()
        val selectedId = repository.getDefaultStartupStationId()

        val options = mutableListOf("last" to "Gần nhất")
        allStations.forEach {
            val shortLabel = if (it.id == "vovgthcm") "91.0 HCM" else if (it.unit == "AM") "${it.freq} AM" else it.freq
            options.add(it.id to shortLabel)
        }

        val chipBg = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(
                ContextCompat.getColor(this, R.color.fm_chip_selected),
                ContextCompat.getColor(this, R.color.fm_chip_unselected)
            )
        )
        val chipText = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(
                ContextCompat.getColor(this, R.color.fm_chip_selected_text),
                ContextCompat.getColor(this, R.color.fm_chip_unselected_text)
            )
        )

        options.forEach { (id, label) ->
            val chip = Chip(this).apply {
                this.id = View.generateViewId()
                text = label
                isCheckable = true
                isChecked = id == selectedId
                textSize = 12f
                chipCornerRadius = dp(999).toFloat()
                chipStrokeWidth = 0f
                chipBackgroundColor = chipBg
                setTextColor(chipText)
                isCheckedIconVisible = false
                setEnsureMinTouchTargetSize(false)
                setOnClickListener {
                    repository.setDefaultStartupStationId(id)
                    rebuildStartupStationOptions()
                    updateHubSummaries()
                }
            }
            group.addView(chip)
        }
    }

    private fun setupSettingsControls() {
        binding.etUserName.setText(repository.getUserName())
        binding.etUserName.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                repository.setUserName(s?.toString() ?: "")
                updateGreetingBanner()
            }
        })

        binding.btnTestGreeting.setOnClickListener {
            sendServiceCommand(RadioPlaybackService.CMD_PLAY_GREETING)
        }
        binding.btnResetGreetToday.setOnClickListener {
            repository.clearLastGreetedDate()
            syncSettingsControls()
            Toast.makeText(this, "Sẽ chào lại ở lần mở app tiếp theo", Toast.LENGTH_SHORT).show()
        }
        binding.btnVoiceFemale.setOnClickListener {
            repository.setVoiceId("hoaimy")
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_PREVIEW_VOICE)
        }
        binding.btnVoiceMale.setOnClickListener {
            repository.setVoiceId("namminh")
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_PREVIEW_VOICE)
        }

        binding.btnThemeDark.setOnClickListener { selectUiTheme("dark") }
        binding.btnThemeLight.setOnClickListener { selectUiTheme("light") }
        binding.btnThemeSystem.setOnClickListener { selectUiTheme("system") }

        binding.btnWpMidnight.setOnClickListener { selectWallpaperTheme("midnight") }
        binding.btnWpOled.setOnClickListener { selectWallpaperTheme("oled") }
        binding.btnWpTitanium.setOnClickListener { selectWallpaperTheme("titanium") }
        binding.btnWpCrimson.setOnClickListener { selectWallpaperTheme("crimson") }
        binding.btnPickWallpaper.setOnClickListener {
            pickWallpaperLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.btnClearWallpaper.setOnClickListener {
            repository.setWallpaperTheme("midnight")
            ArtworkGenerator.clearCache()
            applyWallpaperTheme()
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
        }

        binding.languageSettingsCard.btnLangSystem.setOnClickListener { selectAppLanguage("system") }
        binding.languageSettingsCard.btnLangVi.setOnClickListener { selectAppLanguage("vi") }
        binding.languageSettingsCard.btnLangEn.setOnClickListener { selectAppLanguage("en") }

        binding.scenarioSettingsCard.switchSmartScenarios.setOnCheckedChangeListener { _, isChecked ->
            repository.setSmartScenariosEnabled(isChecked)
            if (!isChecked) hideSmartScenarioBanner()
        }

        binding.btnPinWidgetFull.setOnClickListener { pinWidget(FMConnectWidgetProvider::class.java, "thanh 4×1") }
        binding.btnPinWidgetCompact.setOnClickListener { pinWidget(FMConnectCompactWidgetProvider::class.java, "ô nhỏ 2×1") }

        val setDockSide: (String) -> Unit = { side ->
            repository.setCarDockSide(side)
            reapplyEdgeInsets()
            applyResponsiveLayout()
            syncSettingsControls()
        }
        binding.btnDockAuto.setOnClickListener { setDockSide("auto") }
        binding.btnDockLeft.setOnClickListener { setDockSide("left") }
        binding.btnDockRight.setOnClickListener { setDockSide("right") }
        binding.btnDockOff.setOnClickListener { setDockSide("off") }

        rebuildStartupStationOptions()
        syncSettingsControls()

        binding.switchGreetOnOpen.setOnCheckedChangeListener { _, isChecked ->
            repository.setGreetOnOpenEnabled(isChecked)
            syncSettingsControls()
        }
        binding.switchGreetOncePerDay.setOnCheckedChangeListener { _, isChecked ->
            repository.setGreetOncePerDayEnabled(isChecked)
            updateHubSummaries()
        }
        binding.switchVoiceAnnounce.setOnCheckedChangeListener { _, isChecked ->
            repository.setVoiceAnnounceEnabled(isChecked)
            updateHubSummaries()
            sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
        }
        binding.sliderVoiceVolume.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                val pct = value.toInt()
                repository.setVoiceVolumePercent(pct)
                binding.tvVoiceVolumePct.text = "$pct%"
                updateHubSummaries()
            }
        }
        binding.sliderVoiceVolume.addOnSliderTouchListener(object : com.google.android.material.slider.Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: com.google.android.material.slider.Slider) {}
            override fun onStopTrackingTouch(slider: com.google.android.material.slider.Slider) {
                sendServiceCommand(RadioPlaybackService.CMD_PREVIEW_VOICE)
            }
        })
        binding.btnTestVoiceVol.setOnClickListener {
            sendServiceCommand(RadioPlaybackService.CMD_PREVIEW_VOICE)
        }
        binding.btnCaptionsSettingAction.setOnClickListener {
            showLiveCaptionsManageDialog()
        }
        binding.switchCaptionsViTranslate.setOnCheckedChangeListener { _, isChecked ->
            liveCaptionRepo.setTranslateToViEnabled(isChecked)
            LiveCaptionManager.translateToVi = isChecked
            renderLiveCaptionsUi()
        }
        binding.btnDuckLight.setOnClickListener {
            repository.setDuckVolumePercent(25)
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_PREVIEW_VOICE)
        }
        binding.btnDuckMid.setOnClickListener {
            repository.setDuckVolumePercent(14)
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_PREVIEW_VOICE)
        }
        binding.btnDuckDeep.setOnClickListener {
            repository.setDuckVolumePercent(5)
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_PREVIEW_VOICE)
        }
        binding.switchSortAZ.setOnCheckedChangeListener { _, isChecked ->
            repository.setSortAZEnabled(isChecked)
            allStations = repository.loadConfig().stations
            orderAdapter.replaceItems(allStations)
            stationAdapter.submitList(allStations)
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
        }
        binding.btnAaGrid.setOnClickListener {
            repository.setGridMode(true)
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
        }
        binding.btnAaList.setOnClickListener {
            repository.setGridMode(false)
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
        }
        binding.btnBuf60.setOnClickListener {
            repository.setHighStabilityBuffer(true)
            syncSettingsControls()
        }
        binding.btnBuf15.setOnClickListener {
            repository.setHighStabilityBuffer(false)
            syncSettingsControls()
        }
        binding.switchAutoPlay.setOnCheckedChangeListener { _, isChecked -> repository.setAutoPlayEnabled(isChecked) }
        binding.switchPauseOnNav.setOnCheckedChangeListener { _, isChecked ->
            repository.setPauseOnNavigationEnabled(isChecked)
            sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
        }
        binding.switchKeepScreenOn.setOnCheckedChangeListener { _, isChecked ->
            repository.setKeepScreenOnEnabled(isChecked)
            binding.switchKeepScreenOnCharging.visibility = if (isChecked) View.VISIBLE else View.GONE
            applySmartKeepScreenOn(controller?.isPlaying == true)
        }
        binding.switchKeepScreenOnCharging.setOnCheckedChangeListener { _, isChecked ->
            repository.setKeepScreenOnChargingOnly(isChecked)
            applySmartKeepScreenOn(controller?.isPlaying == true)
        }
        binding.switchShowDriverDock.setOnCheckedChangeListener { _, isChecked ->
            appShortcutRepo.setDriverDockEnabled(isChecked)
            refreshDriverAppsDock()
            applyResponsiveLayout()
        }
        binding.btnManageDriverApps.setOnClickListener { showDriverAppsPickerDialog() }
        binding.switchSteeringTripleToggle.setOnCheckedChangeListener { _, isChecked ->
            repository.setSteeringTripleToggleEnabled(isChecked)
        }
        binding.switchDoubleTapPlayer.setOnCheckedChangeListener { _, isChecked ->
            repository.setDoubleTapOpenPlayerEnabled(isChecked)
        }
        binding.btnRadioBackOff.setOnClickListener {
            repository.setRadioBackMode(StationRepository.RADIO_BACK_OFF)
            syncSettingsControls()
        }
        binding.btnRadioBackVoice.setOnClickListener {
            repository.setRadioBackMode(StationRepository.RADIO_BACK_VOICE)
            syncSettingsControls()
        }
        binding.btnRadioBackAuto.setOnClickListener {
            repository.setRadioBackMode(StationRepository.RADIO_BACK_AUTO_AFTER_TRACK)
            syncSettingsControls()
        }

        binding.btnTimerOff.setOnClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); setSleepTimer(0) }
        binding.btnTimer15.setOnClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); setSleepTimer(15) }
        binding.btnTimer30.setOnClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); setSleepTimer(30) }
        binding.btnTimer60.setOnClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); setSleepTimer(60) }
        binding.btnTimer90.setOnClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); setSleepTimer(90) }

        binding.btnRestOff.setOnClickListener { setRestReminder(0) }
        binding.btnRest60.setOnClickListener { setRestReminder(60) }
        binding.btnRest90.setOnClickListener { setRestReminder(90) }
        binding.btnRest120.setOnClickListener { setRestReminder(120) }
        binding.btnRest180.setOnClickListener { setRestReminder(180) }
        binding.btnTestRestVoice.setOnClickListener { sendServiceCommand(RadioPlaybackService.CMD_TEST_REST_VOICE) }
        binding.btnResetDriveTimer.setOnClickListener {
            sendServiceCommand(RadioPlaybackService.CMD_RESET_DRIVE_TIMER)
            Toast.makeText(this, "Đã đặt lại bộ đếm giờ lái", Toast.LENGTH_SHORT).show()
        }
        binding.switchAutoFallback.setOnCheckedChangeListener { _, isChecked ->
            repository.setAutoFallbackEnabled(isChecked)
            updateHubSummaries()
        }
        binding.switchValidateRealNet.setOnCheckedChangeListener { _, isChecked ->
            repository.setValidateRealInternetEnabled(isChecked)
        }
        binding.switchOfflineMusicFallback.setOnCheckedChangeListener { _, isChecked ->
            repository.setOfflineMusicFallbackEnabled(isChecked)
            binding.groupFallbackDelay.visibility = if (isChecked) View.VISIBLE else View.GONE
            updateHubSummaries()
        }
        binding.btnFallback3s.setOnClickListener {
            repository.setOfflineFallbackDelaySec(3)
            syncSettingsControls()
        }
        binding.btnFallback8s.setOnClickListener {
            repository.setOfflineFallbackDelaySec(8)
            syncSettingsControls()
        }
        binding.btnFallback15s.setOnClickListener {
            repository.setOfflineFallbackDelaySec(15)
            syncSettingsControls()
        }
        binding.switchSmartResume.setOnCheckedChangeListener { _, isChecked ->
            repository.setSmartResumeEnabled(isChecked)
            updateMusicListUi()
        }
        binding.btnTestFallbackVoice.setOnClickListener { sendServiceCommand(RadioPlaybackService.CMD_TEST_FALLBACK_VOICE) }

        // ---- v18: Voice Boost & Car EQ Presets ----
        binding.btnEqOff.setOnClickListener { setAudioEqPreset(AudioEnhancerManager.PRESET_OFF) }
        binding.btnEqVoice.setOnClickListener { setAudioEqPreset(AudioEnhancerManager.PRESET_VOICE) }
        binding.btnEqBass.setOnClickListener { setAudioEqPreset(AudioEnhancerManager.PRESET_BASS) }
        binding.btnEqNight.setOnClickListener { setAudioEqPreset(AudioEnhancerManager.PRESET_NIGHT) }

        // ---- Car Head-Unit Layout Toggle (New Big Icons vs Classic) ----
        binding.carLayoutSetting.btnCarLayoutNew.setOnClickListener {
            repository.setCarClassicLayoutEnabled(false)
            syncSettingsControls()
            applyResponsiveLayout()
            Toast.makeText(
                this,
                if (isEnglishUi()) "Switched to New Big Icons (4 tabs)" else "Đã bật Mới · Icon lớn (4 tab)",
                Toast.LENGTH_SHORT
            ).show()
        }
        binding.carLayoutSetting.btnCarLayoutClassic.setOnClickListener {
            repository.setCarClassicLayoutEnabled(true)
            syncSettingsControls()
            applyResponsiveLayout()
            Toast.makeText(
                this,
                if (isEnglishUi()) "Switched to Classic Car Layout (3 tabs)" else "Đã bật bố cục Cổ điển (3 tab)",
                Toast.LENGTH_SHORT
            ).show()
        }

        // ---- v18: Sleep Timer Fade-Out ----
        binding.switchSleepFadeOut.setOnCheckedChangeListener { _, isChecked ->
            repository.setSleepFadeOutEnabled(isChecked)
        }

        // ---- v18: Podcast Pro Sub-Page ----
        binding.btnPodSpeed10.setOnClickListener { setPodcastSpeed(1.0f) }
        binding.btnPodSpeed125.setOnClickListener { setPodcastSpeed(1.25f) }
        binding.btnPodSpeed15.setOnClickListener { setPodcastSpeed(1.5f) }
        binding.switchPodcastSkipSilence.setOnCheckedChangeListener { _, isChecked ->
            repository.setPodcastSkipSilenceEnabled(isChecked)
            sendServiceCommand(RadioPlaybackService.CMD_SET_PODCAST_PRO)
        }
        binding.switchPodcastWifiCache.setOnCheckedChangeListener { _, isChecked ->
            repository.setPodcastWifiCacheEnabled(isChecked)
            if (isChecked) sendServiceCommand(RadioPlaybackService.CMD_REFRESH_PODCASTS)
        }
        binding.btnCachePodcastsNow.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.tvPodcastCacheStatus.text = "Đang tải ${podcastRepository.channels.size} tập mới nhất..."
            ioExecutor.execute {
                podcastRepository.refreshAllFeeds()
                val n = podcastRepository.cacheLatestEpisodes(requireWifi = false)
                runOnUiThread {
                    updatePodcastCacheStatus()
                    Toast.makeText(this, "Đã lưu $n tập Podcast offline!", Toast.LENGTH_SHORT).show()
                }
            }
        }
        binding.btnClearPodcastCache.setOnClickListener {
            podcastRepository.clearAudioCache()
            updatePodcastCacheStatus()
            Toast.makeText(this, "Đã xóa cache Podcast offline", Toast.LENGTH_SHORT).show()
        }

        val setPodLimit: (Int) -> Unit = { limit ->
            podcastRepository.setHomeDisplayLimit(limit)
            renderPodcastChannelGrid()
            syncSettingsControls()
        }
        binding.podcastSourceSection.btnPodLimit0.setOnClickListener { setPodLimit(0) }
        binding.podcastSourceSection.btnPodLimit2.setOnClickListener { setPodLimit(2) }
        binding.podcastSourceSection.btnPodLimit4.setOnClickListener { setPodLimit(4) }
        binding.podcastSourceSection.btnPodLimit6.setOnClickListener { setPodLimit(6) }
        binding.podcastSourceSection.btnPodLimitAll.setOnClickListener { setPodLimit(-1) }
        binding.podcastSourceSection.btnPodcastSourceGuide.setOnClickListener {
            showPodcastSourceGuideDialog()
        }
        binding.podcastSourceSection.btnAnalyzePodcastSource.setOnClickListener {
            val raw = binding.podcastSourceSection.etPodcastSourceInput.text?.toString().orEmpty()
            runPodcastSourceAnalyze(raw)
        }
        binding.podcastSourceSection.btnRestoreDefaultPodcasts.setOnClickListener {
            podcastRepository.restoreDefaultChannels()
            renderPodcastChannelGrid()
            renderPodcastCatalogManager()
            syncSettingsControls()
            sendServiceCommand(RadioPlaybackService.CMD_REFRESH_PODCASTS)
            Toast.makeText(this, "Đã khôi phục 6 kênh Podcast mặc định", Toast.LENGTH_SHORT).show()
        }

        // ---- v18: Car Bluetooth Auto-Play / Auto-Pause ----
        binding.switchBtAutoTrigger.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                binding.switchBtAutoTrigger.isChecked = false
                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return@setOnCheckedChangeListener
            }
            repository.setBtAutoTriggerEnabled(isChecked)
            if (isChecked && repository.getBtCarDeviceAddress().isNullOrBlank()) {
                showBtCarPickerDialog()
            }
        }
        binding.btnPickBtCarDevice.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                showBtCarPickerDialog()
            }
        }

        binding.btnExportBackup.setOnClickListener {
            exportBackupLauncher.launch("FMConnect_Backup_v35.json")
        }
        binding.btnImportBackup.setOnClickListener {
            importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }

        binding.btnSyncVoh.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            binding.tvSyncStatus.text = "Đang đồng bộ dữ liệu đài..."
            ioExecutor.execute {
                val ok = repository.refreshLiveMetadataAndUrls()
                if (ok) {
                    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
                    repository.setLastSyncTime(
                        String.format(Locale.US, "%02d:%02d hôm nay", cal.get(java.util.Calendar.HOUR_OF_DAY), cal.get(java.util.Calendar.MINUTE))
                    )
                }
                runOnUiThread {
                    allStations = repository.loadConfig().stations
                    stationAdapter.submitList(allStations)
                    orderAdapter.replaceItems(allStations)
                    sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
                    syncSettingsControls()
                    if (!ok) binding.tvSyncStatus.text = "Không lấy được dữ liệu mới"
                }
            }
        }

        binding.btnResetDefaults.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Khôi phục mặc định?")
                .setMessage("Toàn bộ tùy chỉnh giao diện, giọng đọc và thứ tự kênh sẽ trở về mặc định.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Khôi phục") { _, _ ->
                    repository.resetSettingsToDefaults()
                    allStations = repository.loadConfig().stations
                    orderAdapter.replaceItems(allStations)
                    ArtworkGenerator.clearCache()
                    applyVisualizerStyle("wave")
                    applySavedNightMode("dark")
                    applyWallpaperTheme()
                    stationAdapter.submitList(allStations)
                    rebuildStartupStationOptions()
                    applyAdaptiveOrientationPolicy()
                    applyResponsiveLayout()
                    syncSettingsControls()
                    sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
                    if (repository.isSmartScenariosEnabled()) {
                        triggerDiscreteScenario("S088")
                    } else {
                        Toast.makeText(this, "Đã khôi phục mặc định", Toast.LENGTH_SHORT).show()
                    }
                }
                .show()
        }

        try {
            val pkg = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            val verName = pkg.versionName ?: BuildConfig.VERSION_NAME
            binding.tvAppVersionBadge.text = "v$verName"
            binding.tvAppVersionLine.text = getString(R.string.app_name)
        } catch (_: Exception) { }
        binding.tvAppAuthorDate.text = "${getString(R.string.author_footer)} · ${BuildConfig.BUILD_DATE}"
        styleAuthorUpdateButton()

        binding.btnCallAuthor.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val cached = latestFoundRelease
            if (cached != null) {
                showUpdateAvailableDialog(cached, resolveInstalledVersion().first, manual = true)
            } else {
                checkAppUpdates(manual = true)
            }
        }
        mainHandler.postDelayed({
            checkAppUpdates(manual = false, minIntervalMs = GitHubUpdateChecker.AUTO_CHECK_INTERVAL_MS, fromSettingsOpen = false)
        }, 2_200L)
    }

    private var latestFoundRelease: GitHubReleaseInfo? = null
    private var latestFoundReleaseSkipped: Boolean = false
    private var isCheckingUpdateNow: Boolean = false
    private var lastAutoPromptedTag: String? = null
    private var lastAutoScrolledIntlId: String? = null

    private fun resolveInstalledVersion(): Pair<String, Long> {
        val pkgInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
        } catch (_: Exception) { null }
        val verName = pkgInfo?.versionName ?: BuildConfig.VERSION_NAME
        val verCode = if (pkgInfo != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode
            else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
        } else BuildConfig.VERSION_CODE.toLong()
        return verName to verCode
    }

    private fun checkForUpdatesOnSettingsOpen() {
        val cached = latestFoundRelease
        if (cached != null) {
            styleAuthorUpdateButton()
            if (!latestFoundReleaseSkipped && lastAutoPromptedTag != cached.tagName) {
                lastAutoPromptedTag = cached.tagName
                showUpdateAvailableDialog(cached, resolveInstalledVersion().first, manual = false)
            }
        }
        checkAppUpdates(
            manual = false,
            minIntervalMs = GitHubUpdateChecker.SETTINGS_OPEN_CHECK_INTERVAL_MS,
            fromSettingsOpen = true
        )
    }

    private fun styleAuthorUpdateButton() {
        val btn = binding.btnCallAuthor
        val found = latestFoundRelease
        if (found != null) {
            btn.text = "• ${getString(R.string.btn_update_now)} ${found.tagName}"
            btn.setTextColor(Color.WHITE)
            btn.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fm_accent))
        } else if (latestUpdateAvailableNow) {
            btn.text = "• ${getString(R.string.btn_update_now)}"
            btn.setTextColor(Color.WHITE)
            btn.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fm_accent))
        } else {
            btn.text = getString(R.string.btn_check_update)
            btn.setTextColor(ContextCompat.getColor(this, R.color.fm_tonal_text))
            btn.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fm_tonal_bg))
        }
    }

    private fun openExternalUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Không mở được liên kết", Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkAppUpdates(
        manual: Boolean,
        minIntervalMs: Long = GitHubUpdateChecker.AUTO_CHECK_INTERVAL_MS,
        fromSettingsOpen: Boolean = false
    ) {
        if (isCheckingUpdateNow) return
        isCheckingUpdateNow = true
        if (manual) {
            Toast.makeText(this, "Đang kiểm tra cập nhật trên GitHub...", Toast.LENGTH_SHORT).show()
        }
        val (verName, verCode) = resolveInstalledVersion()

        ioExecutor.execute {
            val result = GitHubUpdateChecker.checkLatestRelease(this, verName, verCode, manual, minIntervalMs)
            runOnUiThread {
                isCheckingUpdateNow = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                when (result) {
                    is GitHubUpdateChecker.CheckResult.UpdateAvailable -> {
                        latestFoundRelease = result.release
                        latestFoundReleaseSkipped = result.userPreviouslySkipped
                        latestUpdateAvailableNow = true
                        styleAuthorUpdateButton()
                        evaluateLiveScenariosNow()
                        val shouldAutoShowDialog = manual ||
                            (!result.userPreviouslySkipped &&
                                (fromSettingsOpen || activeTabId == R.id.nav_settings) &&
                                lastAutoPromptedTag != result.release.tagName)
                        if (shouldAutoShowDialog) {
                            lastAutoPromptedTag = result.release.tagName
                            showUpdateAvailableDialog(result.release, verName, manual)
                        }
                    }
                    GitHubUpdateChecker.CheckResult.UpToDate -> {
                        latestFoundRelease = null
                        latestFoundReleaseSkipped = false
                        latestUpdateAvailableNow = false
                        styleAuthorUpdateButton()
                        if (manual) {
                            Toast.makeText(this, "Bạn đang dùng bản mới nhất (v$verName)", Toast.LENGTH_SHORT).show()
                        }
                    }
                    GitHubUpdateChecker.CheckResult.Error -> if (manual) {
                        if (!currentDeviceEnvironment().hasValidatedInternet) {
                            triggerDiscreteScenario("S095")
                        } else {
                            Toast.makeText(this, "Chưa kiểm tra được bản mới trên GitHub", Toast.LENGTH_SHORT).show()
                        }
                    }
                    GitHubUpdateChecker.CheckResult.SkippedOrThrottled -> Unit
                }
            }
        }
    }

    private fun showUpdateAvailableDialog(release: GitHubReleaseInfo, currentVer: String, manual: Boolean) {
        val msg = buildString {
            append("Phiên bản hiện tại: v$currentVer\n")
            append("Phiên bản mới: ${release.tagName}")
            if (release.notes.isNotBlank()) {
                append("\n\n${release.notes}")
            }
        }
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle("Có bản cập nhật mới (${release.tagName})")
            .setMessage(msg)
            .setPositiveButton("Tải cập nhật") { _, _ ->
                openExternalUrl(release.apkDownloadUrl ?: release.htmlUrl)
            }
            .setNegativeButton("Để sau", null)
        if (!manual) {
            builder.setNeutralButton("Bỏ qua bản này") { _, _ ->
                latestFoundReleaseSkipped = true
                GitHubUpdateChecker.markTagSkipped(this, release.tagName)
            }
        }
        builder.show()
    }

    private fun selectUiTheme(theme: String) {
        repository.setUiTheme(theme)
        syncSettingsControls()
        applySavedNightMode(theme)
    }

    private fun selectWallpaperTheme(theme: String) {
        repository.setWallpaperTheme(theme)
        ArtworkGenerator.clearCache()
        applyWallpaperTheme()
        syncSettingsControls()
        sendServiceCommand(RadioPlaybackService.CMD_RELOAD_CONFIG)
    }

    private fun styleSegmentButton(btn: MaterialButton, selected: Boolean) {
        val bg = ContextCompat.getColor(this, if (selected) R.color.fm_btn_selected_bg else R.color.fm_btn_idle_bg)
        val fg = ContextCompat.getColor(this, if (selected) R.color.fm_btn_selected_text else R.color.fm_btn_idle_text)
        btn.setBackgroundColor(bg)
        btn.setTextColor(fg)
        btn.iconTint = android.content.res.ColorStateList.valueOf(fg)
    }

    private fun styleSegPillButton(btn: MaterialButton, selected: Boolean) {
        val bg = if (selected) ContextCompat.getColor(this, R.color.fm_seg_active) else Color.TRANSPARENT
        val fg = ContextCompat.getColor(this, if (selected) R.color.fm_text_primary else R.color.fm_text_secondary)
        btn.setBackgroundColor(bg)
        btn.setTextColor(fg)
        btn.setTypeface(null, if (selected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
    }

    private fun styleSwatchCard(card: MaterialCardView, selected: Boolean) {
        card.strokeWidth = if (selected) dp(2) else 0
        card.strokeColor = ContextCompat.getColor(this, R.color.fm_accent_cyan)
    }

    private fun updateHubSummaries() {
        val vName = if (repository.getVoiceId() == "namminh") "Nam Minh" else "Hoài My"
        binding.tvHubVoiceSummary.text = if (repository.isVoiceAnnounceEnabled() || repository.isGreetOnOpenEnabled()) {
            "$vName · ${repository.getVoiceVolumePercent()}%"
        } else {
            "Đang tắt"
        }

        val tName = when (repository.getUiTheme()) {
            "light" -> if (isEnglishUi()) "Light" else "Sáng"
            "system" -> if (isEnglishUi()) "Auto" else "Tự động"
            else -> if (isEnglishUi()) "Dark" else "Tối"
        }
        val wpName = when (repository.getWallpaperTheme()) {
            "oled" -> "OLED"
            "titanium" -> if (isEnglishUi()) "Titanium" else "Xám"
            "crimson" -> "Ruby"
            "custom" -> if (isEnglishUi()) "Custom" else "Ảnh riêng"
            else -> if (isEnglishUi()) "Midnight" else "Xanh"
        }
        val langTag = when (repository.getAppLanguage()) {
            "en" -> "EN"
            "vi" -> "VI"
            else -> if (isEnglishUi()) "EN" else "VI"
        }
        binding.tvHubThemeSummary.text = "$tName · $wpName · $langTag"

        val sortTag = if (repository.isSortAZEnabled()) "A–Z" else (if (isEnglishUi()) "Custom" else "Tùy chỉnh")
        val defId = repository.getDefaultStartupStationId()
        val defTag = if (defId == "last") (if (isEnglishUi()) "Last" else "Gần nhất") else allStations.firstOrNull { it.id == defId }?.freq ?: "Last"
        binding.tvHubOrderSummary.text = "$sortTag · $defTag"

        val bufTag = if (repository.isHighStabilityBuffer()) "60s" else "15s"
        val restMin = repository.getRestReminderMinutes()
        val restTag = if (restMin > 0) (if (restMin == 90) "1.5h" else "${restMin / 60}h") else (if (isEnglishUi()) "Off" else "Tắt nghỉ")
        binding.tvHubPlaybackSummary.text = "$bufTag · $restTag"

        val podSpd = formatSpeedLabel(repository.getPodcastSpeed())
        val cachedCnt = podcastRepository.getCachedCount()
        val podCnt = podcastRepository.channels.size
        val unitCh = if (isEnglishUi()) "ch" else "kênh"
        binding.tvHubPodcastSummary.text = if (cachedCnt > 0) "$podCnt $unitCh · $podSpd · $cachedCnt offline" else "$podCnt $unitCh · $podSpd"
    }

    private fun formatSpeedLabel(speed: Float): String = when {
        speed >= 1.45f -> "1.5×"
        speed >= 1.15f -> "1.25×"
        else -> "1.0×"
    }

    private fun setAudioEqPreset(preset: String) {
        repository.setAudioEqPreset(preset)
        sendServiceCommand(
            RadioPlaybackService.CMD_SET_EQ_PRESET,
            Bundle().apply { putString(RadioPlaybackService.EXTRA_EQ_PRESET, preset) }
        )
        syncSettingsControls()
    }

    private fun setPodcastSpeed(speed: Float) {
        repository.setPodcastSpeed(speed)
        binding.btnSheetPodcastSpeed.text = formatSpeedLabel(speed)
        sendServiceCommand(RadioPlaybackService.CMD_SET_PODCAST_PRO)
        syncSettingsControls()
    }

    private fun styleStudioBadgeDefault(badge: TextView) {
        badge.setBackgroundResource(R.drawable.bg_status_badge)
        badge.setTextColor(ContextCompat.getColor(this, R.color.fm_accent_cyan))
    }

    private fun styleStudioBadgeLiveRadio(badge: TextView, isLivePlaying: Boolean) {
        val fill = if (isLivePlaying) Color.parseColor("#33EF4444") else Color.parseColor("#2294A3B8")
        val stroke = if (isLivePlaying) Color.parseColor("#88EF4444") else Color.parseColor("#4494A3B8")
        val fg = if (isLivePlaying) Color.parseColor("#FF453A") else ContextCompat.getColor(this, R.color.fm_text_secondary)
        badge.background = GradientDrawable().apply {
            setColor(fill)
            setStroke(dp(1), stroke)
            cornerRadius = dp(999).toFloat()
        }
        badge.setTextColor(fg)
    }

    private fun refreshDriverToolsSummaries() {
        if (!::driverToolsRepo.isInitialized) return
        val en = isEnglishUi()
        val info = driverToolsRepo.loadVehicleCare()
        val due = VehicleCareEvaluator.findDueItems(info)
        vehicleCareSummaryTv?.text = when {
            due.isNotEmpty() -> "⚠ ${VehicleCareEvaluator.buildReminderSummary(info, due, en)}"
            info.inspectionDate.isNotBlank() || info.insuranceDate.isNotBlank() || info.oilServiceDate.isNotBlank() ->
                if (en) "All dates tracked (> ${info.warnDaysBefore}d left)" else "Đang theo dõi (còn > ${info.warnDaysBefore} ngày)"
            else -> if (en) "Inspection, insurance, oil + test notification" else "Đăng kiểm, bảo hiểm, thay nhớt + Test thông báo"
        }
        val customCount = listOf(driverToolsRepo.getCustomGaragePhone(), driverToolsRepo.getCustomInsurancePhone()).count { it.isNotBlank() }
        rescueSummaryTv?.text = if (en) {
            "113/114/115, Traffic Police, VETC/ePass + GPS coords" + if (customCount > 0) " ($customCount saved)" else ""
        } else {
            "113/114/115, Cục CSGT, VETC/ePass + Tọa độ GPS" + if (customCount > 0) " ($customCount số riêng)" else ""
        }
        val hasHome = driverToolsRepo.getHomeDestination().isNotBlank()
        val hasWork = driverToolsRepo.getWorkDestination().isNotBlank()
        mapsShortcutSummaryTv?.text = when {
            hasHome && hasWork -> if (en) "Home & Work ready on dock" else "Đã gắn sẵn nút Nhà & Công ty"
            hasHome -> if (en) "Home ready on dock" else "Đã gắn sẵn nút Về Nhà"
            hasWork -> if (en) "Work ready on dock" else "Đã gắn sẵn nút Đi Làm"
            else -> if (en) "Set 1-tap Home / Work navigation" else "Gắn nút dẫn đường nhanh Về Nhà / Đi Làm"
        }
        val city = vn.personal.vohradio.data.DriverEmergencyCatalog.findCity(driverToolsRepo.getWeatherCityKey())
        weatherSummaryTv?.text = if (driverToolsRepo.isWeatherGreetingEnabled()) {
            if (en) "Open-Meteo · ${city.nameEn}" else "Open-Meteo · ${city.nameVi}"
        } else {
            if (en) "Weather greeting: Off" else "Đọc thời tiết sáng: Tắt"
        }
    }

    private fun setupDriverToolsUi() {
        // Insert sleek "Tiện ích Tài xế" card inside Settings Hub (zero new XML IDs in activity_main.xml!)
        val hubInner = binding.settingsHub.getChildAt(0) as? LinearLayout ?: return
        val en = isEnglishUi()
        val card = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
            radius = dp(18).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.fm_card_bg))
            strokeColor = ContextCompat.getColor(this@MainActivity, R.color.fm_card_stroke)
            strokeWidth = dp(1)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(8))
        }
        box.addView(TextView(this).apply {
            text = if (en) "DRIVER UTILITIES" else "TIỆN ÍCH TÀI XẾ"
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_accent_cyan))
            setPadding(0, 0, 0, dp(2))
        })

        var addedRow = false
        fun addDividerIfNeeded() {
            if (addedRow) {
                box.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                    setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.fm_row_sep))
                })
            }
            addedRow = true
        }

        fun addToolRow(title: String, initialSub: String, onClick: () -> Unit): TextView {
            addDividerIfNeeded()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                setBackgroundResource(resolveSelectableRipple())
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { onClick() }
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = title
                textSize = 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_primary))
            })
            val subTv = TextView(this).apply {
                text = initialSub
                textSize = 11f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            }
            col.addView(subTv)
            val chev = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                setImageResource(R.drawable.ic_chevron_right)
                imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            }
            row.addView(col)
            row.addView(chev)
            box.addView(row)
            return subTv
        }

        vehicleCareSummaryTv = addToolRow(
            if (en) "Vehicle Expiry Book" else "Sổ Nhắc Hạn Xe",
            ""
        ) {
            DriverToolsUiHelper.showVehicleCareDialog(
                this, driverToolsRepo, isEnglishUi(),
                ensureNotifPermission = { cb -> ensureNotificationPermission(cb) },
                onSaved = { refreshDriverToolsSummaries() }
            )
        }
        rescueSummaryTv = addToolRow(
            if (en) "Rescue & GPS Coordinates (Offline)" else "Cứu hộ & Tọa độ GPS (100% Offline)",
            ""
        ) {
            val coords = DriverToolsRepository.captureLastKnownLocation(this)
            DriverToolsUiHelper.showEmergencyDialog(
                this, driverToolsRepo, isEnglishUi(), coords,
                onSaved = { refreshDriverToolsSummaries() }
            )
        }
        mapsShortcutSummaryTv = addToolRow(
            if (en) "Google Maps Home / Work" else "Mở nhanh Maps Về Nhà / Đi Làm",
            ""
        ) {
            val coords = DriverToolsRepository.captureLastKnownLocation(this)
            DriverToolsUiHelper.showHomeWorkMapsDialog(
                this, driverToolsRepo, isEnglishUi(), coords,
                onSaved = {
                    refreshDriverToolsSummaries()
                    refreshDriverAppsDock()
                }
            )
        }
        weatherSummaryTv = addToolRow(
            if (en) "Morning Weather Greeting" else "Thời tiết buổi sáng",
            ""
        ) {
            val coords = DriverToolsRepository.captureLastKnownLocation(this)
            DriverToolsUiHelper.showWeatherSettingsDialog(
                this, driverToolsRepo, ioExecutor, isEnglishUi(), coords,
                onTestSpeakWeather = {
                    sendServiceCommand(RadioPlaybackService.CMD_SPEAK_WEATHER)
                },
                onSaved = {
                    refreshDriverToolsSummaries()
                    syncSettingsControls()
                }
            )
        }

        card.addView(box)
        // Group Driver Utilities right below the main Settings rows and push Author & Update cleanly to bottom!
        val authorCard = binding.btnCallAuthor.parent?.parent as? View
        val authorIdx = if (authorCard != null) hubInner.indexOfChild(authorCard) else -1
        val insertIdx = when {
            authorIdx > 1 -> authorIdx - 1 // right before the weight=1 spacer above Author & Update card
            authorIdx > 0 -> authorIdx
            else -> hubInner.indexOfChild(binding.btnResetDefaults).coerceAtLeast(1)
        }
        hubInner.addView(card, insertIdx)
        refreshDriverToolsSummaries()
    }

    private fun updatePodcastCacheStatus() {
        val cnt = podcastRepository.getCachedCount()
        val mb = podcastRepository.getTotalCacheSizeBytes() / (1024f * 1024f)
        binding.tvPodcastCacheStatus.text = if (cnt > 0) {
            String.format(Locale.US, "Đã lưu %d tập offline (%.1f MB)", cnt, mb)
        } else {
            "Chưa lưu tập Podcast offline nào."
        }
    }

    @SuppressLint("MissingPermission")
    private fun showBtCarPickerDialog() {
        val bm = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter
        val bonded = try { adapter?.bondedDevices?.toList().orEmpty() } catch (_: SecurityException) { emptyList() }
        if (bonded.isEmpty()) {
            Toast.makeText(this, "Chưa có thiết bị Bluetooth nào được ghép đôi với máy.", Toast.LENGTH_SHORT).show()
            return
        }
        val names = bonded.map { "${it.name ?: "Thiết bị"} (${it.address.takeLast(5)})" }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Chọn Bluetooth xe")
            .setItems(names) { _, idx ->
                val dev = bonded[idx]
                repository.setBtCarDevice(dev.address, dev.name ?: "Thiết bị xe")
                repository.setBtAutoTriggerEnabled(true)
                syncSettingsControls()
                Toast.makeText(this, "Đã gắn với ${dev.name ?: dev.address}", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Gỡ thiết bị") { _, _ ->
                repository.setBtCarDevice(null, null)
                repository.setBtAutoTriggerEnabled(false)
                syncSettingsControls()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun syncSettingsControls() {
        val greetOn = repository.isGreetOnOpenEnabled()
        binding.groupGreetDetails.visibility = if (greetOn) View.VISIBLE else View.GONE

        val greetedToday = repository.getLastGreetedDate() == VietnamCalendar.todayDateKey()
        binding.tvGreetStatusInfo.text = if (greetedToday) "Hôm nay đã chào rồi" else "Sẽ chào khi mở app lần tới"
        binding.btnResetGreetToday.visibility = if (greetedToday && repository.isGreetOncePerDayEnabled()) View.VISIBLE else View.GONE

        val isMale = repository.getVoiceId() == "namminh"
        styleSegPillButton(binding.btnVoiceFemale, !isMale)
        styleSegPillButton(binding.btnVoiceMale, isMale)

        val uiTheme = repository.getUiTheme()
        styleSegPillButton(binding.btnThemeDark, uiTheme == "dark")
        styleSegPillButton(binding.btnThemeLight, uiTheme == "light")
        styleSegPillButton(binding.btnThemeSystem, uiTheme == "system")
        binding.tvThemeDayHint.visibility = if (!isNightActive()) View.VISIBLE else View.GONE

        val wp = repository.getWallpaperTheme()
        styleSwatchCard(binding.btnWpMidnight, wp == "midnight")
        styleSwatchCard(binding.btnWpOled, wp == "oled")
        styleSwatchCard(binding.btnWpTitanium, wp == "titanium")
        styleSwatchCard(binding.btnWpCrimson, wp == "crimson")

        val customBmp = repository.loadCustomWallpaperBitmap()
        if (wp == "custom" && customBmp != null) {
            binding.ivCustomWpThumb.setImageBitmap(customBmp)
            binding.rowCustomWpPreview.visibility = View.VISIBLE
        } else {
            binding.rowCustomWpPreview.visibility = View.GONE
        }

        val dockSide = repository.getCarDockSide()
        styleSegPillButton(binding.btnDockAuto, dockSide == "auto")
        styleSegPillButton(binding.btnDockLeft, dockSide == "left")
        styleSegPillButton(binding.btnDockRight, dockSide == "right")
        styleSegPillButton(binding.btnDockOff, dockSide == "off")
        updateCarDockStatusHint()

        val sortAz = repository.isSortAZEnabled()
        binding.switchSortAZ.isChecked = sortAz
        binding.rvOrder.visibility = if (sortAz) View.GONE else View.VISIBLE
        binding.tvOrderHint.visibility = if (sortAz) View.VISIBLE else View.GONE

        binding.switchGreetOnOpen.isChecked = greetOn
        binding.switchGreetOncePerDay.isChecked = repository.isGreetOncePerDayEnabled()
        binding.switchVoiceAnnounce.isChecked = repository.isVoiceAnnounceEnabled()
        val voicePct = repository.getVoiceVolumePercent()
        val snappedPct = ((voicePct + 2) / 5 * 5).coerceIn(10, 100)
        if (binding.sliderVoiceVolume.value.toInt() != snappedPct) {
            binding.sliderVoiceVolume.value = snappedPct.toFloat()
        }
        binding.tvVoiceVolumePct.text = "$voicePct%"
        val duckPct = repository.getDuckVolumePercent()
        styleSegPillButton(binding.btnDuckLight, duckPct >= 20)
        styleSegPillButton(binding.btnDuckMid, duckPct in 10..19)
        binding.btnDuckDeep.let {
            styleSegPillButton(it, duckPct < 10)
        }
        syncLiveCaptionsSettingsCard()

        val isGrid = repository.isGridMode()
        styleSegPillButton(binding.btnAaGrid, isGrid)
        styleSegPillButton(binding.btnAaList, !isGrid)

        val isHighBuf = repository.isHighStabilityBuffer()
        styleSegPillButton(binding.btnBuf60, isHighBuf)
        styleSegPillButton(binding.btnBuf15, !isHighBuf)

        binding.switchAutoPlay.isChecked = repository.isAutoPlayEnabled()
        binding.switchPauseOnNav.isChecked = repository.isPauseOnNavigationEnabled()
        val keepOn = repository.isKeepScreenOnEnabled()
        binding.switchKeepScreenOn.isChecked = keepOn
        binding.switchKeepScreenOnCharging.isChecked = repository.isKeepScreenOnChargingOnly()
        binding.switchKeepScreenOnCharging.visibility = if (keepOn) View.VISIBLE else View.GONE

        binding.switchShowDriverDock.isChecked = appShortcutRepo.isDriverDockEnabled()
        binding.tvDriverAppsCount.text = "${appShortcutRepo.getSelectedPackages().size}/${AppShortcutRepository.MAX_SHORTCUTS} app"
        binding.switchSteeringTripleToggle.isChecked = repository.isSteeringTripleToggleEnabled()
        binding.switchDoubleTapPlayer.isChecked = repository.isDoubleTapOpenPlayerEnabled()
        binding.switchValidateRealNet.isChecked = repository.isValidateRealInternetEnabled()
        val offMusicOn = repository.isOfflineMusicFallbackEnabled()
        binding.groupFallbackDelay.visibility = if (offMusicOn) View.VISIBLE else View.GONE
        val delaySec = repository.getOfflineFallbackDelaySec()
        styleSegPillButton(binding.btnFallback3s, delaySec <= 3)
        styleSegPillButton(binding.btnFallback8s, delaySec in 4..11)
        styleSegPillButton(binding.btnFallback15s, delaySec >= 12)
        binding.tvFallbackDelayHint.text = "Mở hầm: ${delaySec}s · Rớt giữa chừng: ${delaySec + 9}s"
        binding.switchSmartResume.isChecked = repository.isSmartResumeEnabled()

        val backMode = repository.getRadioBackMode()
        styleSegPillButton(binding.btnRadioBackOff, backMode == StationRepository.RADIO_BACK_OFF)
        styleSegPillButton(binding.btnRadioBackVoice, backMode == StationRepository.RADIO_BACK_VOICE)
        styleSegPillButton(binding.btnRadioBackAuto, backMode == StationRepository.RADIO_BACK_AUTO_AFTER_TRACK)

        updateSleepTimerUi(controller)

        val restMin = repository.getRestReminderMinutes()
        val restLabel = when (restMin) {
            0 -> "Tắt"
            60 -> "1h"
            90 -> "1,5h"
            120 -> "2h"
            else -> "3h"
        }
        binding.tvRestReminderStatus.text = "Nhắc nghỉ lái: $restLabel"
        styleSegPillButton(binding.btnRestOff, restMin == 0)
        styleSegPillButton(binding.btnRest60, restMin == 60)
        styleSegPillButton(binding.btnRest90, restMin == 90)
        styleSegPillButton(binding.btnRest120, restMin == 120)
        styleSegPillButton(binding.btnRest180, restMin == 180)
        binding.switchAutoFallback.isChecked = repository.isAutoFallbackEnabled()
        binding.switchOfflineMusicFallback.isChecked = repository.isOfflineMusicFallbackEnabled()
        binding.tvOfflineMusicHint.text = when {
            !musicRepository.hasAudioPermission() -> "Chưa cấp quyền đọc nhạc trong tab Music"
            allTracks.isNotEmpty() -> "${allTracks.size} bài sẵn sàng (≥ 3 phút)"
            else -> "Chưa thấy nhạc ≥ 3 phút trên máy"
        }

        val lastSync = repository.getLastSyncTime()
        binding.tvSyncStatus.text = if (lastSync.isNotBlank()) "Cập nhật gần nhất: $lastSync" else "Chưa đồng bộ thủ công"

        // ---- Sync v18 controls ----
        val eq = repository.getAudioEqPreset()
        styleSegPillButton(binding.btnEqOff, eq == AudioEnhancerManager.PRESET_OFF)
        styleSegPillButton(binding.btnEqVoice, eq == AudioEnhancerManager.PRESET_VOICE)
        styleSegPillButton(binding.btnEqBass, eq == AudioEnhancerManager.PRESET_BASS)
        styleSegPillButton(binding.btnEqNight, eq == AudioEnhancerManager.PRESET_NIGHT)

        val carClassic = repository.isCarClassicLayoutEnabled()
        styleSegPillButton(binding.carLayoutSetting.btnCarLayoutNew, !carClassic)
        styleSegPillButton(binding.carLayoutSetting.btnCarLayoutClassic, carClassic)

        binding.switchSleepFadeOut.isChecked = repository.isSleepFadeOutEnabled()

        val pSpd = repository.getPodcastSpeed()
        styleSegPillButton(binding.btnPodSpeed10, pSpd < 1.15f)
        styleSegPillButton(binding.btnPodSpeed125, pSpd in 1.15f..1.39f)
        styleSegPillButton(binding.btnPodSpeed15, pSpd >= 1.4f)
        binding.btnSheetPodcastSpeed.text = formatSpeedLabel(pSpd)
        binding.switchPodcastSkipSilence.isChecked = repository.isPodcastSkipSilenceEnabled()
        binding.switchPodcastWifiCache.isChecked = repository.isPodcastWifiCacheEnabled()
        updatePodcastCacheStatus()

        val podLimit = podcastRepository.getHomeDisplayLimit()
        styleSegPillButton(binding.podcastSourceSection.btnPodLimit0, podLimit == 0)
        styleSegPillButton(binding.podcastSourceSection.btnPodLimit2, podLimit == 2)
        styleSegPillButton(binding.podcastSourceSection.btnPodLimit4, podLimit == 4)
        styleSegPillButton(binding.podcastSourceSection.btnPodLimit6, podLimit == 6)
        styleSegPillButton(binding.podcastSourceSection.btnPodLimitAll, podLimit < 0)
        binding.podcastSourceSection.tvPodLimitLabel.text = when (podLimit) {
            0 -> "Số kênh hiện ngoài màn hình chính: Đang ẩn cho gọn"
            -1 -> "Số kênh hiện ngoài màn hình chính: Hiện tất cả"
            else -> "Số kênh hiện ngoài màn hình chính: $podLimit kênh"
        }
        renderPodcastCatalogManager()

        binding.switchBtAutoTrigger.isChecked = repository.isBtAutoTriggerEnabled()
        binding.tvBtCarDeviceName.text = repository.getBtCarDeviceName() ?: "Chưa chọn"
        refreshDriverToolsSummaries()
        styleAuthorUpdateButton()

        val appLang = repository.getAppLanguage()
        styleSegPillButton(binding.languageSettingsCard.btnLangSystem, appLang == "system")
        styleSegPillButton(binding.languageSettingsCard.btnLangVi, appLang == "vi")
        styleSegPillButton(binding.languageSettingsCard.btnLangEn, appLang == "en")
        binding.scenarioSettingsCard.switchSmartScenarios.isChecked = repository.isSmartScenariosEnabled()

        val fCard = binding.foldableSettingsCard
        fCard.tvFoldableCurrentPosture.text =
            FoldablePostureClassifier.displayLabel(currentPostureSpec.mode, isEnglishUi())
        if (fCard.switchFoldableDualPane.isChecked != repository.isFoldableDualPaneEnabled()) {
            fCard.switchFoldableDualPane.isChecked = repository.isFoldableDualPaneEnabled()
        }
        if (fCard.switchFoldableFlexMode.isChecked != repository.isFoldableFlexTabletopEnabled()) {
            fCard.switchFoldableFlexMode.isChecked = repository.isFoldableFlexTabletopEnabled()
        }
        if (fCard.switchPhoneLandscape.isChecked != repository.isPhoneLandscapeRotationEnabled()) {
            fCard.switchPhoneLandscape.isChecked = repository.isPhoneLandscapeRotationEnabled()
        }
        val displayProfile = repository.getDisplayProfileOverride()
        styleSegPillButton(fCard.btnProfileAuto, displayProfile == "auto")
        styleSegPillButton(fCard.btnProfileCar, displayProfile == "car")
        styleSegPillButton(fCard.btnProfileTablet, displayProfile == "tablet")

        updateHubSummaries()
    }

    private fun showSleepTimerChooserDialog() {
        val remMs = repository.getRemainingSleepTimerMs()
        val activePresetMin = if (remMs > 0L) repository.getSleepTimerMinutes() else 0

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(16))
        }
        val statusTv = TextView(this).apply {
            text = if (remMs > 0L) {
                getString(R.string.timer_dialog_sub_active, StationRepository.formatSleepTimerCountdown(remMs))
            } else {
                getString(R.string.timer_dialog_sub_off)
            }
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
            textSize = 13.5f
            setPadding(dp(2), 0, dp(2), dp(14))
        }
        container.addView(statusTv)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.timer_dialog_title))
            .setView(container)
            .create()

        fun buildOptionPill(minutes: Int, label: String): MaterialButton {
            val selected = (minutes == 0 && activePresetMin == 0) || (minutes > 0 && activePresetMin == minutes)
            return MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = label
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                cornerRadius = dp(16)
                insetTop = 0
                insetBottom = 0
                minHeight = dp(52)
                val lp = LinearLayout.LayoutParams(0, dp(52), 1f)
                layoutParams = lp
                backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(context, if (selected) R.color.fm_accent_soft_bg else R.color.fm_tonal_bg)
                )
                setTextColor(
                    ContextCompat.getColor(context, if (selected) R.color.fm_accent_soft_text else R.color.fm_tonal_text)
                )
                strokeColor = ColorStateList.valueOf(
                    ContextCompat.getColor(context, if (selected) R.color.fm_accent_cyan else R.color.fm_card_stroke)
                )
                strokeWidth = dp(1)
                setOnClickListener { btn ->
                    btn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    setSleepTimer(minutes)
                    val msg = if (minutes > 0) {
                        getString(R.string.timer_toast_started, minutes)
                    } else {
                        getString(R.string.timer_toast_stopped)
                    }
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
            }
        }

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val b30 = buildOptionPill(30, getString(R.string.timer_opt_minutes, 30))
            val b60 = buildOptionPill(60, getString(R.string.timer_opt_minutes, 60)).apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart = dp(10)
            }
            addView(b30)
            addView(b60)
        }
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lpRow = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            layoutParams = lpRow
            val b90 = buildOptionPill(90, getString(R.string.timer_opt_minutes, 90))
            val bOff = buildOptionPill(0, getString(R.string.timer_opt_off)).apply {
                (layoutParams as LinearLayout.LayoutParams).marginStart = dp(10)
            }
            addView(b90)
            addView(bOff)
        }
        container.addView(row1)
        container.addView(row2)
        dialog.show()
    }

    private fun setSleepTimer(minutes: Int) {
        val safeMin = minutes.coerceAtLeast(0)
        repository.setSleepTimerMinutes(safeMin)
        repository.setSleepTimerEndAtMs(
            if (safeMin > 0) System.currentTimeMillis() + safeMin * 60_000L else 0L
        )
        sendServiceCommand(
            RadioPlaybackService.CMD_SET_SLEEP_TIMER,
            Bundle().apply { putInt(RadioPlaybackService.EXTRA_MINUTES, safeMin) }
        )
        mainHandler.removeCallbacks(sleepTimerTickRunnable)
        if (safeMin > 0) {
            mainHandler.post(sleepTimerTickRunnable)
        } else {
            updateSleepTimerUi(controller)
        }
        syncSettingsControls()
    }

    private fun setRestReminder(minutes: Int) {
        repository.setRestReminderMinutes(minutes)
        sendServiceCommand(
            RadioPlaybackService.CMD_SET_REST_REMINDER,
            Bundle().apply { putInt(RadioPlaybackService.EXTRA_MINUTES, minutes) }
        )
        syncSettingsControls()
    }

    private var powerReceiverRegistered = false

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            applySmartKeepScreenOn(controller?.isPlaying == true)
        }
    }

    private fun isDeviceChargingNow(): Boolean {
        val statusIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val plugged = statusIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        return plugged != 0
    }

    private fun applySmartKeepScreenOn(isPlayingNow: Boolean) {
        val enabled = repository.isKeepScreenOnEnabled() && isPlayingNow
        val chargingOk = !repository.isKeepScreenOnChargingOnly() || isDeviceChargingNow()
        if (enabled && chargingOk) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun sendServiceCommand(action: String, args: Bundle = Bundle.EMPTY) {
        controller?.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
    }

    override fun onStart() {
        super.onStart()
        isActivityStarted = true
        if (!powerReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            ContextCompat.registerReceiver(this, powerReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            powerReceiverRegistered = true
        }
        if (repository.getRemainingSleepTimerMs() > 0L) {
            mainHandler.removeCallbacks(sleepTimerTickRunnable)
            mainHandler.post(sleepTimerTickRunnable)
        }
        ambientLightMonitor?.start()
        drivingSensorFusion?.start()
        if (!uiNetCallbackRegistered) {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            try {
                cm?.registerDefaultNetworkCallback(uiNetworkCallback)
                uiNetCallbackRegistered = true
            } catch (_: Throwable) { }
        }
        LiveCaptionManager.addListener(liveCaptionListener)
        val dueMsg = VehicleReminderNotifier.checkAndNotifyDue(this, isEnglishUi())
        if (!dueMsg.isNullOrBlank()) {
            Toast.makeText(this, dueMsg, Toast.LENGTH_LONG).show()
        }
        mainHandler.postDelayed(scenarioDelayedCheckRunnable, 21_000L)
        val token = SessionToken(this, ComponentName(this, RadioPlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            val ctrl = controller ?: return@addListener
            ctrl.addListener(playerListener)
            syncUi(ctrl)
            consumePendingLaunchAction()
            AudioVisualizerHub.isPlayingLive = ctrl.isPlaying
            syncVisualizerObservation(true)
            if (isSheetOpen || isPersistentStudioVisible()) {
                mainHandler.removeCallbacks(seekUpdateRunnable)
                mainHandler.post(seekUpdateRunnable)
            }
            if (binding.splashOverlay.visibility != View.VISIBLE) {
                maybePlayStartupGreeting()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        isActivityStarted = false
        if (powerReceiverRegistered) {
            try { unregisterReceiver(powerReceiver) } catch (_: Exception) { }
            powerReceiverRegistered = false
        }
        mainHandler.removeCallbacks(seekUpdateRunnable)
        mainHandler.removeCallbacks(sleepTimerTickRunnable)
        mainHandler.removeCallbacks(scenarioDelayedCheckRunnable)
        if (uiNetCallbackRegistered) {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            try { cm?.unregisterNetworkCallback(uiNetworkCallback) } catch (_: Throwable) { }
            uiNetCallbackRegistered = false
        }
        ambientLightMonitor?.stop()
        drivingSensorFusion?.stop()
        syncVisualizerObservation(false)
        LiveCaptionManager.removeListener(liveCaptionListener)
        LiveCaptionManager.stop()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (player.isPlaying && streamErrorCount > 0) {
                streamErrorCount = 0
            }
            syncUi(player)
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            streamErrorCount = 0
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            streamErrorCount += 1
            evaluateLiveScenariosNow()
        }
    }

    private fun updateAmbientGlowHex(colorHex: String?) {
        val accent = try {
            Color.parseColor(colorHex ?: "#0A84FF")
        } catch (_: Exception) {
            Color.parseColor("#0A84FF")
        }
        val homeAlpha = if (isNightActive()) 105 else 42
        val homeGlow = Color.argb(homeAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
        binding.ambientGlowView.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(homeGlow, Color.TRANSPARENT)
        )

        // Rich full-height ambient backdrop inside Now Playing Sheet + Foldable Studio & Flex Stage
        val sheetAlphaTop = if (isNightActive()) 128 else 56
        val sheetAlphaMid = if (isNightActive()) 48 else 18
        val sheetTop = Color.argb(sheetAlphaTop, Color.red(accent), Color.green(accent), Color.blue(accent))
        val sheetMid = Color.argb(sheetAlphaMid, Color.red(accent), Color.green(accent), Color.blue(accent))
        binding.sheetAmbientGlow.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(sheetTop, sheetMid, Color.TRANSPARENT)
        )
        binding.foldableStage.foldableAmbientGlow.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(sheetTop, sheetMid, Color.TRANSPARENT)
        )
        binding.foldableStage.flexAmbientGlow.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(sheetTop, sheetMid, Color.TRANSPARENT)
        )
    }

    private fun updateAmbientGlow(station: RadioStation?) {
        updateAmbientGlowHex(station?.color)
    }

    private fun updateCarMiniDisplay(title: String, rawStatus: String, player: Player) {
        binding.carUnifiedBar.tvCarMiniTitle.text = title
        val displayStatus = if (player.isPlaying && !rawStatus.startsWith("●") && !rawStatus.startsWith("♪")) {
            "● $rawStatus"
        } else rawStatus
        binding.carUnifiedBar.tvCarMiniStatus.text = displayStatus
        val statusColor = when {
            player.isPlaying -> Color.parseColor(if (isNightActive()) "#34D399" else "#059669")
            player.playbackState == Player.STATE_BUFFERING ->
                ContextCompat.getColor(this, R.color.fm_accent_cyan)
            else -> Color.parseColor(if (isNightActive()) "#CBD5E1" else "#475569")
        }
        binding.carUnifiedBar.tvCarMiniStatus.setTextColor(statusColor)
    }

    private fun syncUi(player: Player) {
        val activeMediaId = player.currentMediaItem?.mediaId
        val isLocal = activeMediaId?.startsWith("local_") == true

        AudioVisualizerHub.isPlayingLive = player.isPlaying
        applySmartKeepScreenOn(player.isPlaying)

        val iconRes = if (player.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        binding.btnMiniPlayPause.setImageResource(iconRes)
        binding.carUnifiedBar.btnCarMiniPlayPause.setImageResource(iconRes)
        binding.btnSheetPlayPause.setImageResource(iconRes)
        binding.foldableStage.btnStudioPlay.setImageResource(iconRes)
        binding.foldableStage.btnFlexPlay.setImageResource(iconRes)

        updateSleepTimerUi(player)
        updateModeToggleButtons(isLocal)
        val stage = binding.foldableStage

        if (isLocal) {
            // Adaptive Full Player: Offline Local Music mode
            binding.btnSheetJumpVovgt.visibility = View.GONE
            binding.btnSheetToMusic.visibility = View.GONE
            binding.btnSheetReconnect.visibility = View.GONE
            binding.btnSheetSeekBack15.visibility = View.GONE
            binding.btnSheetPodcastSpeed.visibility = View.GONE
            binding.btnSheetSeekFwd30.visibility = View.GONE
            val allLiveRadio = allStations + InternationalCatalog.stations
            val lastRadioId = repository.getLastStationId()?.takeIf { id -> allLiveRadio.any { it.id == id } }
                ?: repository.resolveStartupStationId(allStations)
            val lastRadio = allLiveRadio.firstOrNull { it.id == lastRadioId }
            val lastLabel = if (lastRadio != null) {
                getString(R.string.sheet_back_radio, lastRadio.freq)
            } else {
                getString(R.string.sheet_back_radio_default)
            }
            binding.btnSheetJumpLastRadio.text = lastLabel
            binding.btnSheetJumpLastRadio.visibility = View.VISIBLE
            binding.sheetSeekContainer.visibility = View.VISIBLE
            binding.slotSheetShuffle.visibility = View.VISIBLE
            binding.slotSheetRepeat.visibility = View.VISIBLE

            val accentPurple = Color.parseColor(if (isNightActive()) "#C084FC" else "#7C3AED")
            val mutedTint = ContextCompat.getColor(this, R.color.fm_text_secondary)

            val shuffleOn = player.shuffleModeEnabled
            binding.btnSheetShuffle.setColorFilter(if (shuffleOn) accentPurple else mutedTint)
            binding.dotShuffle.visibility = if (shuffleOn) View.VISIBLE else View.INVISIBLE

            val repeatMode = player.repeatMode
            binding.btnSheetRepeat.setImageResource(
                if (repeatMode == Player.REPEAT_MODE_ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat
            )
            val repeatActive = repeatMode != Player.REPEAT_MODE_OFF
            binding.btnSheetRepeat.setColorFilter(if (repeatActive) accentPurple else mutedTint)
            binding.dotRepeat.visibility = if (repeatActive) View.VISIBLE else View.INVISIBLE
            binding.btnSheetRepeat.contentDescription = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> "Lặp 1 bài"
                Player.REPEAT_MODE_OFF -> "Tắt lặp"
                else -> "Lặp tất cả"
            }

            val track = allTracks.firstOrNull { it.id == activeMediaId }
            val meta = player.currentMediaItem?.mediaMetadata
            val title = track?.title ?: meta?.title?.toString() ?: "Nhạc trên máy"
            val artist = track?.artist ?: meta?.artist?.toString() ?: "Nhạc offline"
            val durMs = player.duration.takeIf { it > 0L } ?: track?.durationMs ?: 0L
            val subText = when {
                player.isPlaying -> "♪ Offline · $artist"
                player.playbackState == Player.STATE_BUFFERING -> "Đang mở bài hát..."
                else -> "Tạm dừng · $artist"
            }
            currentSheetBaseSub = "$artist · Nhạc máy"
            val remMs = repository.getRemainingSleepTimerMs()
            val sheetSub = if (remMs > 0L) {
                "$currentSheetBaseSub · Tắt ${StationRepository.formatSleepTimerCountdown(remMs)}"
            } else currentSheetBaseSub

            binding.tvMiniTitle.text = title
            binding.tvMiniStatus.text = subText
            updateCarMiniDisplay(title, subText, player)
            binding.tvSheetTitle.text = title
            binding.tvSheetSub.text = sheetSub
            styleStudioBadgeDefault(stage.tvStudioLiveBadge)
            stage.tvStudioLiveBadge.text = if (isEnglishUi()) "OFFLINE MUSIC" else "NHẠC OFFLINE"
            stage.tvStudioTitle.text = title
            stage.tvStudioSubtitle.text = sheetSub
            stage.studioSeekRow.visibility = View.VISIBLE
            stage.btnStudioQuickRadio.text = "91.0 HCM"
            stage.tvFlexTitle.text = title
            stage.tvFlexSubtitle.text = subText

            if (!isUserSeeking) {
                val safeDur = durMs.coerceAtLeast(1000L)
                val pos = player.currentPosition.coerceAtLeast(0L)
                val clampedPos = pos.coerceAtMost(safeDur).toInt()
                val elapsedStr = LocalTrack.formatDuration(pos)
                val durStr = LocalTrack.formatDuration(durMs)
                binding.sheetSeekBar.max = safeDur.toInt()
                binding.sheetSeekBar.progress = clampedPos
                binding.tvSheetPos.text = elapsedStr
                binding.tvSheetDur.text = durStr
                stage.seekStudio.max = safeDur.toInt()
                stage.seekStudio.progress = clampedPos
                stage.tvStudioElapsed.text = elapsedStr
                stage.tvStudioDuration.text = durStr
            }

            val wpTheme = repository.getWallpaperTheme()
            val artKey = "local|$activeMediaId|$wpTheme"
            if (artKey != lastSheetArtKey) {
                lastSheetArtKey = artKey
                val artUriStr = track?.albumArtUri ?: meta?.artworkUri?.toString()
                var loadedFromUri = false
                if (!artUriStr.isNullOrBlank()) {
                    try {
                        val uri = Uri.parse(artUriStr)
                        binding.ivMiniArt.setImageURI(uri)
                        binding.carUnifiedBar.ivCarMiniArt.setImageURI(uri)
                        binding.ivSheetArt.setImageURI(uri)
                        stage.ivStudioArt.setImageURI(uri)
                        stage.ivFlexArt.setImageURI(uri)
                        loadedFromUri = binding.ivSheetArt.drawable != null
                    } catch (_: Exception) { }
                }
                if (!loadedFromUri) {
                    val bytes = ArtworkGenerator.getMusicArtworkBytes(wpTheme)
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    binding.ivMiniArt.setImageBitmap(bmp)
                    binding.carUnifiedBar.ivCarMiniArt.setImageBitmap(bmp)
                    binding.ivSheetArt.setImageBitmap(bmp)
                    stage.ivStudioArt.setImageBitmap(bmp)
                    stage.ivFlexArt.setImageBitmap(bmp)
                }
            }

            binding.audioVisualizer.setAccentPalette("#A855F7", isNightActive())
            binding.bottomAiGlow.setAccentPalette("#A855F7", isNightActive())
            stage.studioAiGlow.setAccentPalette("#A855F7", isNightActive())
            stage.flexAiGlow.setAccentPalette("#A855F7", isNightActive())
            updateAmbientGlowHex("#A855F7")
            syncLiveCaptionsForPlayback(null, false)
            stationAdapter.updatePlaybackState(null, false)
            intlStationAdapter.updatePlaybackState(null, false)
            trackAdapter.updateActive(activeMediaId, wpTheme, player.isPlaying)
            if (currentPostureSpec.mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP &&
                (lastFlexPresetActiveId != null || lastFlexPresetPlaying != player.isPlaying)
            ) {
                lastFlexPresetActiveId = null
                lastFlexPresetPlaying = player.isPlaying
                renderFlexPresetsRow(null, player.isPlaying)
            }

            mainHandler.removeCallbacks(seekUpdateRunnable)
            if (isSheetOpen || isPersistentStudioVisible()) mainHandler.post(seekUpdateRunnable)
            return
        }

        // Podcast episode playback (seekable HTTP/Offline MP3 + Podcast Pro -15s | speed | +30s)
        if (PodcastRepository.isPodcastId(activeMediaId)) {
            binding.btnSheetJumpVovgt.visibility = View.GONE
            binding.btnSheetToMusic.visibility = View.GONE
            binding.btnSheetReconnect.visibility = View.GONE
            binding.btnSheetJumpLastRadio.visibility = View.GONE
            binding.slotSheetShuffle.visibility = View.GONE
            binding.slotSheetRepeat.visibility = View.GONE
            binding.btnSheetSeekBack15.visibility = View.VISIBLE
            binding.btnSheetPodcastSpeed.visibility = View.VISIBLE
            binding.btnSheetSeekFwd30.visibility = View.VISIBLE
            binding.btnSheetPodcastSpeed.text = formatSpeedLabel(repository.getPodcastSpeed())
            binding.sheetSeekContainer.visibility = View.VISIBLE

            val ch = podcastRepository.channels.firstOrNull { activeMediaId != null && activeMediaId.startsWith("pod_${it.id}_") }
            val ep = if (ch != null) podcastRepository.getCachedEpisodes(ch.id).firstOrNull { it.id == activeMediaId } else null
            val meta = player.currentMediaItem?.mediaMetadata
            val title = ep?.title ?: meta?.title?.toString() ?: "Podcast"
            val chName = ch?.title ?: meta?.artist?.toString() ?: "Podcast VN"
            val accentHex = ch?.color ?: "#7C3AED"

            val podStatus = when {
                player.playbackState == Player.STATE_BUFFERING -> "Đang tải tập podcast..."
                player.isPlaying -> "● $chName"
                else -> "Tạm dừng · $chName"
            }
            binding.tvMiniTitle.text = title
            binding.tvMiniStatus.text = podStatus
            updateCarMiniDisplay(title, podStatus, player)
            binding.tvSheetTitle.text = title
            currentSheetBaseSub = buildString {
                append(chName)
                if (!ep?.dateLabel.isNullOrBlank()) append(" · ${ep?.dateLabel}")
            }
            val remMs = repository.getRemainingSleepTimerMs()
            val podSheetSub = if (remMs > 0L) {
                "$currentSheetBaseSub · Tắt ${StationRepository.formatSleepTimerCountdown(remMs)}"
            } else currentSheetBaseSub
            binding.tvSheetSub.text = podSheetSub

            val allLiveRadio = allStations + InternationalCatalog.stations
            val lastRadioId = repository.getLastStationId()?.takeIf { id -> allLiveRadio.any { it.id == id } }
                ?: repository.resolveStartupStationId(allStations)
            val lastRadio = allLiveRadio.firstOrNull { it.id == lastRadioId }
            styleStudioBadgeDefault(stage.tvStudioLiveBadge)
            stage.tvStudioLiveBadge.text = "PODCAST · ${formatSpeedLabel(repository.getPodcastSpeed())}"
            stage.tvStudioTitle.text = title
            stage.tvStudioSubtitle.text = podSheetSub
            stage.studioSeekRow.visibility = View.VISIBLE
            stage.btnStudioQuickRadio.text = if (lastRadio != null) {
                getString(R.string.sheet_back_radio, lastRadio.freq)
            } else {
                getString(R.string.sheet_back_radio_default)
            }
            stage.tvFlexTitle.text = title
            stage.tvFlexSubtitle.text = podStatus

            if (!isUserSeeking) {
                val durMs = player.duration.takeIf { it > 0L } ?: 0L
                val safeDur = durMs.coerceAtLeast(1000L)
                val pos = player.currentPosition.coerceAtLeast(0L)
                val clampedPos = pos.coerceAtMost(safeDur).toInt()
                val elapsedStr = LocalTrack.formatDuration(pos)
                val durStr = LocalTrack.formatDuration(durMs)
                binding.sheetSeekBar.max = safeDur.toInt()
                binding.sheetSeekBar.progress = clampedPos
                binding.tvSheetPos.text = elapsedStr
                binding.tvSheetDur.text = durStr
                stage.seekStudio.max = safeDur.toInt()
                stage.seekStudio.progress = clampedPos
                stage.tvStudioElapsed.text = elapsedStr
                stage.tvStudioDuration.text = durStr
            }

            val wpTheme = repository.getWallpaperTheme()
            val artKey = "pod|${ch?.id}|$wpTheme"
            if (artKey != lastSheetArtKey && ch != null) {
                lastSheetArtKey = artKey
                val bytes = ArtworkGenerator.getPodcastArtworkBytes(ch.id, ch.badge, ch.subTag, ch.color, wpTheme)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                binding.ivMiniArt.setImageBitmap(bmp)
                binding.carUnifiedBar.ivCarMiniArt.setImageBitmap(bmp)
                binding.ivSheetArt.setImageBitmap(bmp)
                stage.ivStudioArt.setImageBitmap(bmp)
                stage.ivFlexArt.setImageBitmap(bmp)
            }
            binding.audioVisualizer.setAccentPalette(accentHex, isNightActive())
            binding.bottomAiGlow.setAccentPalette(accentHex, isNightActive())
            stage.studioAiGlow.setAccentPalette(accentHex, isNightActive())
            stage.flexAiGlow.setAccentPalette(accentHex, isNightActive())
            updateAmbientGlowHex(accentHex)
            syncLiveCaptionsForPlayback(null, false)
            stationAdapter.updatePlaybackState(null, false)
            intlStationAdapter.updatePlaybackState(null, false)
            trackAdapter.updateActive(null, wpTheme, false)
            if (activeMediaId != lastPodcastActiveId || player.isPlaying != lastPodcastPlaying) {
                lastPodcastActiveId = activeMediaId
                lastPodcastPlaying = player.isPlaying
                renderPodcastChannelGrid()
                if (selectedPodcastChannelId != null) {
                    renderPodcastEpisodesList()
                }
                renderPodcastResumeCard()
            }
            if (currentPostureSpec.mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP &&
                (lastFlexPresetActiveId != null || lastFlexPresetPlaying != player.isPlaying)
            ) {
                lastFlexPresetActiveId = null
                lastFlexPresetPlaying = player.isPlaying
                renderFlexPresetsRow(null, player.isPlaying)
            }
            mainHandler.removeCallbacks(seekUpdateRunnable)
            if (isSheetOpen || isPersistentStudioVisible()) mainHandler.post(seekUpdateRunnable)
            return
        }

        // Live Radio Mode (VN + International 24/7)
        mainHandler.removeCallbacks(seekUpdateRunnable)
        binding.sheetSeekContainer.visibility = View.GONE
        stage.studioSeekRow.visibility = View.GONE
        binding.btnSheetJumpLastRadio.visibility = View.GONE
        binding.btnSheetSeekBack15.visibility = View.GONE
        binding.btnSheetPodcastSpeed.visibility = View.GONE
        binding.btnSheetSeekFwd30.visibility = View.GONE
        binding.slotSheetShuffle.visibility = View.GONE
        binding.slotSheetRepeat.visibility = View.GONE
        binding.btnSheetJumpVovgt.visibility = View.VISIBLE
        binding.btnSheetToMusic.visibility = View.VISIBLE
        binding.btnSheetToMusic.setText(R.string.btn_studio_to_music)
        binding.btnSheetReconnect.visibility = View.VISIBLE

        val allLive = allStations + InternationalCatalog.stations
        val station = allLive.firstOrNull { it.id == activeMediaId }
            ?: allLive.getOrNull(player.currentMediaItemIndex.coerceIn(0, (allLive.size - 1).coerceAtLeast(0)))

        // Smart quick-jump label: when already on 91.0 HCM, offer 99.9 MHz return!
        val onVovgt = station?.id == "vovgthcm"
        binding.btnSheetJumpVovgt.text = if (onVovgt) "99.9" else "91.0"
        binding.btnSheetJumpVovgt.contentDescription = if (onVovgt) "Chuyển nhanh FM 99.9" else "Chuyển nhanh Giao thông 91.0"
        stage.btnStudioQuickRadio.text = if (onVovgt) "99.9 MHz" else "91.0 HCM"

        val subText = when {
            !player.isPlaying && RadioPlaybackService.liveFocusPausedForNavOrCall -> getString(R.string.status_yielding_nav)
            player.playbackState == Player.STATE_BUFFERING -> getString(R.string.status_buffering)
            player.isPlaying -> {
                if (!station?.liveProgram.isNullOrBlank()) "● ${station?.liveProgram}"
                else getString(R.string.status_playing)
            }
            player.playbackState == Player.STATE_READY -> getString(R.string.status_paused)
            else -> getString(R.string.status_ready)
        }
        currentSheetBaseSub = if (!station?.liveProgram.isNullOrBlank()) station?.liveProgram.orEmpty() else station?.subtitle ?: ""
        val remMs = repository.getRemainingSleepTimerMs()
        val sheetSub = if (remMs > 0L) {
            if (currentSheetBaseSub.isNotBlank()) {
                "$currentSheetBaseSub · Tắt ${StationRepository.formatSleepTimerCountdown(remMs)}"
            } else {
                "Tắt sau ${StationRepository.formatSleepTimerCountdown(remMs)}"
            }
        } else currentSheetBaseSub

        val liveTitle = station?.title ?: getString(R.string.app_name)
        binding.tvMiniTitle.text = liveTitle
        binding.tvMiniStatus.text = subText
        updateCarMiniDisplay(liveTitle, subText, player)
        binding.tvSheetTitle.text = liveTitle
        binding.tvSheetSub.text = sheetSub
        styleStudioBadgeLiveRadio(stage.tvStudioLiveBadge, player.isPlaying)
        stage.tvStudioLiveBadge.text = if (player.isPlaying) "● LIVE" else "LIVE"
        stage.tvStudioTitle.text = liveTitle
        stage.tvStudioSubtitle.text = sheetSub
        stage.tvFlexTitle.text = liveTitle
        stage.tvFlexSubtitle.text = subText
        syncLiveCaptionsForPlayback(station?.id, player.isPlaying)

        if (station != null) {
            val wpTheme = repository.getWallpaperTheme()
            val artKey = "radio|${station.id}|$wpTheme"
            if (artKey != lastSheetArtKey) {
                lastSheetArtKey = artKey
                val bytes = ArtworkGenerator.getStationArtworkBytes(
                    station,
                    wpTheme,
                    repository.loadCustomWallpaperBitmap()
                )
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                binding.ivMiniArt.setImageBitmap(bmp)
                binding.carUnifiedBar.ivCarMiniArt.setImageBitmap(bmp)
                binding.ivSheetArt.setImageBitmap(bmp)
                stage.ivStudioArt.setImageBitmap(bmp)
                stage.ivFlexArt.setImageBitmap(bmp)
            }
            binding.audioVisualizer.setAccentPalette(station.color, isNightActive())
            binding.bottomAiGlow.setAccentPalette(station.color, isNightActive())
            stage.studioAiGlow.setAccentPalette(station.color, isNightActive())
            stage.flexAiGlow.setAccentPalette(station.color, isNightActive())
            updateAmbientGlow(station)
        }

        stationAdapter.updatePlaybackState(station?.id, player.isPlaying)
        intlStationAdapter.updatePlaybackState(station?.id, player.isPlaying)
        if (!isCarLandscape() && station != null && InternationalCatalog.isInternationalId(station.id) &&
            station.id != lastAutoScrolledIntlId
        ) {
            lastAutoScrolledIntlId = station.id
            val intlIdx = InternationalCatalog.stations.indexOfFirst { it.id == station.id }
            if (intlIdx >= 0) {
                binding.rvStationsIntl.post { binding.rvStationsIntl.smoothScrollToPosition(intlIdx) }
            }
        } else if (station != null && !InternationalCatalog.isInternationalId(station.id)) {
            lastAutoScrolledIntlId = null
        }
        trackAdapter.updateActive(null, repository.getWallpaperTheme())
        if (currentPostureSpec.mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP &&
            (station?.id != lastFlexPresetActiveId || player.isPlaying != lastFlexPresetPlaying)
        ) {
            lastFlexPresetActiveId = station?.id
            lastFlexPresetPlaying = player.isPlaying
            renderFlexPresetsRow(station?.id, player.isPlaying)
        }
    }

    private fun refreshDriverAppsDock() {
        val enabled = appShortcutRepo.isDriverDockEnabled()
        val carLand = isCarLandscape()
        val dualOrPhoneLand = isDualPaneOrPhoneLandscape()
        val flexMode = currentPostureSpec.mode == UiPostureMode.FOLDABLE_FLEX_TABLETOP
        val selected = appShortcutRepo.resolveSelectedApps()
        binding.tvDriverAppsCount.text = "${selected.size}/${AppShortcutRepository.MAX_SHORTCUTS} app"
        binding.driverAppsDockHome.visibility = if (enabled && !carLand && !dualOrPhoneLand && !flexMode) View.VISIBLE else View.GONE
        binding.headerAppsDock.visibility = if (enabled && carLand) View.VISIBLE else View.GONE
        binding.driverAppsDockSheet.visibility = if (enabled && isWideScreen()) View.VISIBLE else View.GONE
        val showStudioDock = enabled &&
            currentPostureSpec.mode == UiPostureMode.FOLDABLE_DUAL_PANE &&
            resources.configuration.screenHeightDp >= 640
        binding.foldableStage.studioDriverDock.visibility = if (showStudioDock) View.VISIBLE else View.GONE
        populateDockContainer(binding.containerAppsHome, selected, compact = false)
        populateDockContainer(binding.containerAppsHeader, selected, compact = true)
        populateDockContainer(binding.containerAppsSheet, selected, compact = false)
        populateDockContainer(binding.foldableStage.studioDriverDock, selected, compact = true)
    }

    private fun populateDockContainer(container: LinearLayout, apps: List<DriverAppEntry>, compact: Boolean = false) {
        container.removeAllViews()
        val iconSize = dp(if (compact) 27 else 34)
        val iconMargin = dp(if (compact) 4 else 8)
        if (::driverToolsRepo.isInitialized) {
            val homeDest = driverToolsRepo.getHomeDestination()
            if (homeDest.isNotBlank()) {
                val homePill = DriverToolsUiHelper.makeActionPill(
                    context = this,
                    label = if (isEnglishUi()) "Home" else "Nhà",
                    active = false,
                    compact = compact
                ) { DriverToolsUiHelper.launchMapsNavigation(this, homeDest, "Nhà") }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(if (compact) 4 else 6) }
                }
                container.addView(homePill)
            }
            val workDest = driverToolsRepo.getWorkDestination()
            if (workDest.isNotBlank()) {
                val workPill = DriverToolsUiHelper.makeActionPill(
                    context = this,
                    label = if (isEnglishUi()) "Work" else "Công ty",
                    active = false,
                    compact = compact
                ) { DriverToolsUiHelper.launchMapsNavigation(this, workDest, "Công ty") }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(if (compact) 4 else 6) }
                }
                container.addView(workPill)
            }
        }
        for (app in apps) {
            val iv = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    marginStart = iconMargin
                    marginEnd = iconMargin
                }
                setImageDrawable(app.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = app.label
                setOnClickListener { launchExternalApp(app) }
                setOnTouchListener { v, ev ->
                    when (ev.action) {
                        MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(80).start()
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                            v.animate().scaleX(1f).scaleY(1f).setDuration(130).start()
                    }
                    false
                }
            }
            container.addView(iv)
        }
        if (apps.size < AppShortcutRepository.MAX_SHORTCUTS) {
            val addBtn = ImageView(this).apply {
                val lp = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    marginStart = iconMargin
                    marginEnd = iconMargin
                }
                layoutParams = lp
                setImageResource(R.drawable.ic_add_plus)
                setBackgroundResource(R.drawable.bg_widget_sub_btn)
                val pad = dp(if (compact) 6 else 7)
                setPadding(pad, pad, pad, pad)
                contentDescription = "Thêm ứng dụng lái xe"
                setOnClickListener { showDriverAppsPickerDialog() }
            }
            container.addView(addBtn)
        }
        if (apps.isEmpty() && !compact) {
            val hint = TextView(this).apply {
                text = "Thêm app lái xe (tối đa 5)"
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(4); marginEnd = dp(8) }
                setOnClickListener { showDriverAppsPickerDialog() }
            }
            container.addView(hint)
        }
    }

    private fun launchExternalApp(app: DriverAppEntry) {
        if (currentDeviceEnvironment().mode == DeviceRunMode.ANDROID_AUTO_PROJECTION) {
            triggerDiscreteScenario("S044")
        }
        val launch = packageManager.getLaunchIntentForPackage(app.packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(launch)
            } catch (_: Exception) {
                Toast.makeText(this, "Không mở được ${app.label}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Ứng dụng ${app.label} không hỗ trợ mở trực tiếp", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showDriverAppsPickerDialog() {
        val selected = appShortcutRepo.getSelectedPackages().toMutableList()
        var onlyAuto = true

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(6))
        }
        val note = TextView(this).apply {
            text = "Hiện trên điện thoại & màn hình Android xe (chạy nền giữ Radio). Trên Android Auto Wi-Fi, Google khóa không cho app mở app khác."
            textSize = 11.5f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
        }
        val switchAutoOnly = com.google.android.material.materialswitch.MaterialSwitch(this).apply {
            text = "Ưu tiên ứng dụng hỗ trợ Android Auto"
            isChecked = true
            setPadding(0, dp(8), 0, dp(4))
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340))
        }
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listBox)
        root.addView(note)
        root.addView(switchAutoOnly)
        root.addView(scroll)

        fun reloadList() {
            val requestAuto = onlyAuto
            listBox.removeAllViews()
            val loading = TextView(this).apply {
                text = "Đang quét ứng dụng trên thiết bị..."
                textSize = 12.5f
                setPadding(0, dp(16), 0, dp(16))
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            }
            listBox.addView(loading)
            ioExecutor.execute {
                val apps = appShortcutRepo.scanInstalledApps(onlyAutoCapable = requestAuto)
                runOnUiThread {
                    if (isFinishing || isDestroyed || requestAuto != onlyAuto) return@runOnUiThread
                    listBox.removeAllViews()
                    if (apps.isEmpty()) {
                        val empty = TextView(this@MainActivity).apply {
                            text = if (requestAuto) {
                                "Chưa thấy app khai báo Android Auto — tắt công tắc trên để xem tất cả ứng dụng trên máy."
                            } else {
                                "Không tìm thấy ứng dụng nào."
                            }
                            textSize = 12.5f
                            setPadding(0, dp(16), 0, dp(16))
                            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
                        }
                        listBox.addView(empty)
                        return@runOnUiThread
                    }
                    for (app in apps) {
                        val row = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            setPadding(0, dp(6), 0, dp(6))
                        }
                        val iv = ImageView(this@MainActivity).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                            setImageDrawable(app.icon)
                        }
                        val titleCol = LinearLayout(this@MainActivity).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                marginStart = dp(12)
                            }
                        }
                        val tvName = TextView(this@MainActivity).apply {
                            text = app.label
                            textSize = 13.5f
                            maxLines = 1
                            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_primary))
                        }
                        titleCol.addView(tvName)
                        if (app.isAndroidAutoCapable) {
                            val tvBadge = TextView(this@MainActivity).apply {
                                text = "Android Auto"
                                textSize = 10.5f
                                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_accent_cyan))
                            }
                            titleCol.addView(tvBadge)
                        }
                        val cb = CheckBox(this@MainActivity).apply {
                            isChecked = app.packageName in selected
                        }
                        val toggle: () -> Unit = {
                            if (app.packageName in selected) {
                                selected.remove(app.packageName)
                                cb.isChecked = false
                            } else if (selected.size >= AppShortcutRepository.MAX_SHORTCUTS) {
                                cb.isChecked = false
                                Toast.makeText(this@MainActivity, "Chỉ chọn tối đa ${AppShortcutRepository.MAX_SHORTCUTS} ứng dụng", Toast.LENGTH_SHORT).show()
                            } else {
                                selected.add(app.packageName)
                                cb.isChecked = true
                            }
                        }
                        cb.setOnClickListener { toggle() }
                        row.setOnClickListener { toggle() }
                        row.addView(iv)
                        row.addView(titleCol)
                        row.addView(cb)
                        listBox.addView(row)
                    }
                }
            }
        }

        switchAutoOnly.setOnCheckedChangeListener { _, isChecked ->
            onlyAuto = isChecked
            reloadList()
        }
        reloadList()

        MaterialAlertDialogBuilder(this)
            .setTitle("Ứng dụng lái xe (tối đa ${AppShortcutRepository.MAX_SHORTCUTS})")
            .setView(root)
            .setNeutralButton("Xóa hết") { _, _ ->
                appShortcutRepo.saveSelectedPackages(emptyList())
                refreshDriverAppsDock()
            }
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                appShortcutRepo.saveSelectedPackages(selected)
                refreshDriverAppsDock()
            }
            .show()
    }

    private fun showPodcastSourceGuideDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cách tìm & thêm nguồn Podcast")
            .setMessage(
                "FM Connect tự động phân tích hầu hết định dạng bạn dán vào:\n\n" +
                    "1. Nhanh nhất — Gõ thẳng tên kênh:\n" +
                    "   Ví dụ: \"Vietcetera\", \"Hieu.TV\", \"Đắp Chăn Nằm Nghe\" → bấm Phân tích → app tự tìm kho Podcast công khai.\n\n" +
                    "2. Dán link Apple Podcasts (podcasts.apple.com/...):\n" +
                    "   App tự tách mã kênh & lấy nguồn RSS gốc.\n\n" +
                    "3. Dán link RSS / XML (.rss, SoundCloud, Anchor, báo điện tử):\n" +
                    "   Hoặc dán link website Podcast, app tự dò thẻ RSS audio bên trong.\n\n" +
                    "Lưu ý link Spotify / YouTube: Đây là nền tảng đóng không cấp RSS công khai. App sẽ tự gợi ý tên để bạn tìm bản RSS công khai chỉ với 1 chạm."
            )
            .setPositiveButton("Đã hiểu", null)
            .show()
    }

    private fun runPodcastSourceAnalyze(rawInput: String) {
        val sec = binding.podcastSourceSection
        sec.btnAnalyzePodcastSource.isEnabled = false
        sec.tvPodcastAnalyzeStatus.visibility = View.VISIBLE
        sec.tvPodcastAnalyzeStatus.setTextColor(ContextCompat.getColor(this, R.color.fm_accent_cyan))
        sec.tvPodcastAnalyzeStatus.text = "Đang phân tích nguồn Podcast..."
        sec.containerPodcastSearchResults.visibility = View.GONE
        sec.containerPodcastSearchResults.removeAllViews()

        ioExecutor.execute {
            val res = podcastRepository.analyzeAndResolveInput(rawInput)
            runOnUiThread {
                sec.btnAnalyzePodcastSource.isEnabled = true
                when (res) {
                    is PodcastResolveResult.Ready -> {
                        sec.tvPodcastAnalyzeStatus.text =
                            "Sẵn sàng: \"${res.channel.title}\" (${res.previewEpisodesCount} tập audio mới nhất)"
                        sec.containerPodcastSearchResults.visibility = View.VISIBLE
                        val card = MaterialCardView(this).apply {
                            radius = dp(12).toFloat()
                            setCardBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.fm_accent_soft_bg))
                            strokeWidth = 0
                            setOnClickListener {
                                addPodcastChannelAndNotify(res.channel)
                                sec.etPodcastSourceInput.setText("")
                                sec.containerPodcastSearchResults.visibility = View.GONE
                                sec.tvPodcastAnalyzeStatus.visibility = View.GONE
                            }
                        }
                        val col = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(dp(12), dp(10), dp(12), dp(10))
                        }
                        col.addView(TextView(this).apply {
                            text = "+ Thêm \"${res.channel.title}\""
                            textSize = 13f
                            setTypeface(null, Typeface.BOLD)
                            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_accent_soft_text))
                        })
                        col.addView(TextView(this).apply {
                            text = "Tập mới nhất: ${res.latestEpisodeTitle}"
                            textSize = 11.5f
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
                        })
                        card.addView(col)
                        sec.containerPodcastSearchResults.addView(card)
                    }
                    is PodcastResolveResult.SearchResults -> {
                        sec.tvPodcastAnalyzeStatus.text =
                            "Tìm thấy ${res.hits.size} kênh công khai — chạm để kiểm tra & thêm:"
                        sec.containerPodcastSearchResults.visibility = View.VISIBLE
                        res.hits.forEach { hit ->
                            val row = MaterialCardView(this).apply {
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { bottomMargin = dp(6) }
                                radius = dp(11).toFloat()
                                setCardBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.fm_seg_track))
                                strokeWidth = 0
                                setOnClickListener {
                                    verifyAndAddSearchHit(hit)
                                }
                            }
                            val box = LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(dp(11), dp(8), dp(11), dp(8))
                            }
                            box.addView(TextView(this).apply {
                                text = "+ ${hit.title}"
                                textSize = 12.5f
                                setTypeface(null, Typeface.BOLD)
                                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_primary))
                            })
                            if (hit.author.isNotBlank()) {
                                box.addView(TextView(this).apply {
                                    text = hit.author
                                    textSize = 11f
                                    setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
                                })
                            }
                            row.addView(box)
                            sec.containerPodcastSearchResults.addView(row)
                        }
                    }
                    is PodcastResolveResult.Guidance -> {
                        sec.tvPodcastAnalyzeStatus.setTextColor(Color.parseColor("#FBBF24"))
                        sec.tvPodcastAnalyzeStatus.text = "${res.title}: ${res.message}"
                        if (!res.suggestedSearchTerm.isNullOrBlank()) {
                            sec.containerPodcastSearchResults.visibility = View.VISIBLE
                            val btnFind = MaterialButton(this).apply {
                                text = "Tìm bản RSS công khai: \"${res.suggestedSearchTerm}\""
                                textSize = 11.5f
                                cornerRadius = dp(10)
                                setOnClickListener {
                                    sec.etPodcastSourceInput.setText(res.suggestedSearchTerm)
                                    runPodcastSourceAnalyze(res.suggestedSearchTerm)
                                }
                            }
                            sec.containerPodcastSearchResults.addView(btnFind)
                        }
                    }
                }
            }
        }
    }

    private fun verifyAndAddSearchHit(hit: PodcastSearchHit) {
        val sec = binding.podcastSourceSection
        sec.tvPodcastAnalyzeStatus.visibility = View.VISIBLE
        sec.tvPodcastAnalyzeStatus.setTextColor(ContextCompat.getColor(this, R.color.fm_accent_cyan))
        sec.tvPodcastAnalyzeStatus.text = "Đang kiểm tra luồng audio của \"${hit.title}\"..."
        ioExecutor.execute {
            val res = podcastRepository.verifyAndBuildChannelFromRss(hit.feedUrl, fallbackTitle = hit.title)
            runOnUiThread {
                when (res) {
                    is PodcastResolveResult.Ready -> {
                        addPodcastChannelAndNotify(res.channel)
                        sec.etPodcastSourceInput.setText("")
                        sec.containerPodcastSearchResults.visibility = View.GONE
                        sec.tvPodcastAnalyzeStatus.visibility = View.GONE
                    }
                    is PodcastResolveResult.Guidance -> {
                        sec.tvPodcastAnalyzeStatus.setTextColor(Color.parseColor("#FBBF24"))
                        sec.tvPodcastAnalyzeStatus.text = "${res.title}: ${res.message}"
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun addPodcastChannelAndNotify(ch: PodcastChannel) {
        podcastRepository.addOrUpdateCustomChannel(ch)
        val curLimit = podcastRepository.getHomeDisplayLimit()
        if (curLimit == 0 || (curLimit > 0 && podcastRepository.channels.size > curLimit)) {
            podcastRepository.setHomeDisplayLimit(-1)
        }
        renderPodcastChannelGrid()
        renderPodcastCatalogManager()
        syncSettingsControls()
        sendServiceCommand(RadioPlaybackService.CMD_REFRESH_PODCASTS)
        Toast.makeText(this, "Đã thêm & hiện ngoài trang chủ: ${ch.title}", Toast.LENGTH_SHORT).show()
    }

    private fun renderPodcastCatalogManager() {
        val sec = binding.podcastSourceSection
        val catalog = podcastRepository.getAllCatalogChannels()
        val enabledCount = podcastRepository.channels.size
        sec.tvPodcastCatalogHeader.text = "Danh sách nguồn kênh ($enabledCount/${catalog.size} đang bật)"
        sec.containerPodcastCatalogList.removeAllViews()

        for (ch in catalog) {
            val isEnabled = podcastRepository.isChannelEnabled(ch.id)
            val row = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                gravity = Gravity.CENTER_VERTICAL
                orientation = LinearLayout.HORIZONTAL
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_input_field)
                setPadding(dp(10), dp(7), dp(8), dp(7))
            }

            val badge = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
                gravity = Gravity.CENTER
                text = ch.badge.take(3)
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(try { Color.parseColor(ch.color) } catch (_: Exception) { Color.parseColor("#0284C7") })
                    cornerRadius = dp(8).toFloat()
                }
            }

            val col = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(10)
                    marginEnd = dp(6)
                }
                orientation = LinearLayout.VERTICAL
            }
            col.addView(TextView(this).apply {
                text = if (ch.isCustom) "${ch.title} · Tự thêm" else ch.title
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_primary))
            })
            col.addView(TextView(this).apply {
                text = ch.rssUrl
                textSize = 10f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            })

            row.addView(badge)
            row.addView(col)

            if (ch.isCustom) {
                val delBtn = TextView(this).apply {
                    text = "Xóa"
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor("#FF453A"))
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    setOnClickListener {
                        podcastRepository.removeCustomChannel(ch.id)
                        renderPodcastChannelGrid()
                        renderPodcastCatalogManager()
                        updateHubSummaries()
                        sendServiceCommand(RadioPlaybackService.CMD_REFRESH_PODCASTS)
                    }
                }
                row.addView(delBtn)
            }

            val toggle = com.google.android.material.materialswitch.MaterialSwitch(this).apply {
                isChecked = isEnabled
                setOnCheckedChangeListener { _, checked ->
                    podcastRepository.setChannelEnabled(ch.id, checked)
                    renderPodcastChannelGrid()
                    sec.tvPodcastCatalogHeader.text =
                        "Danh sách nguồn kênh (${podcastRepository.channels.size}/${catalog.size} đang bật)"
                    updateHubSummaries()
                    sendServiceCommand(RadioPlaybackService.CMD_REFRESH_PODCASTS)
                }
            }
            row.addView(toggle)
            sec.containerPodcastCatalogList.addView(row)
        }
    }

    private fun isEnglishUi(): Boolean {
        val pref = repository.getAppLanguage()
        if (pref == "en") return true
        if (pref == "vi") return false
        return resources.configuration.locales[0].language.equals("en", ignoreCase = true)
    }

    private fun applySavedAppLanguage(lang: String) {
        val desired = when (lang) {
            "vi" -> LocaleListCompat.forLanguageTags("vi")
            "en" -> LocaleListCompat.forLanguageTags("en")
            else -> LocaleListCompat.getEmptyLocaleList()
        }
        val current = AppCompatDelegate.getApplicationLocales()
        if (current.toLanguageTags() != desired.toLanguageTags()) {
            AppCompatDelegate.setApplicationLocales(desired)
        }
    }

    private fun selectAppLanguage(lang: String) {
        repository.setAppLanguage(lang)
        applySavedAppLanguage(lang)
        syncSettingsControls()
    }

    private fun setupSettingsSearch() {
        val bar = binding.settingsSearchBar
        bar.btnClearSettingsSearch.setOnClickListener {
            bar.etSettingsSearch.setText("")
        }
        bar.etSettingsSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString().orEmpty()
                bar.btnClearSettingsSearch.visibility = if (q.isBlank()) View.GONE else View.VISIBLE
                renderSettingsSearchResults(q)
            }
        })
    }

    private fun renderSettingsSearchResults(rawQuery: String) {
        val bar = binding.settingsSearchBar
        val q = rawQuery.trim()
        if (q.isEmpty()) {
            bar.cardSettingsSearchResults.visibility = View.GONE
            bar.containerSettingsSearchResults.removeAllViews()
            return
        }
        val en = isEnglishUi()
        val hits = SettingsSearchEngine.search(q, limit = 8)
        bar.cardSettingsSearchResults.visibility = View.VISIBLE
        bar.containerSettingsSearchResults.removeAllViews()
        if (hits.isEmpty()) {
            bar.containerSettingsSearchResults.addView(TextView(this).apply {
                text = getString(R.string.settings_search_empty)
                textSize = 12f
                setPadding(dp(12), dp(12), dp(12), dp(12))
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            })
            return
        }
        val rippleRes = resolveSelectableRipple()
        hits.forEachIndexed { idx, res ->
            val item = res.item
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                foreground = ContextCompat.getDrawable(this@MainActivity, rippleRes)
                setPadding(dp(12), dp(9), dp(10), dp(9))
                setOnClickListener { jumpToSettingsSearchResult(item) }
            }
            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(this).apply {
                text = if (en) item.titleEn else item.titleVi
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_primary))
            })
            textCol.addView(TextView(this).apply {
                text = if (en) item.descEn else item.descVi
                textSize = 11f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            })
            val chev = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15))
                setImageResource(R.drawable.ic_chevron_right)
                imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@MainActivity, R.color.fm_accent_cyan))
            }
            row.addView(textCol)
            row.addView(chev)
            bar.containerSettingsSearchResults.addView(row)
            if (idx < hits.lastIndex) {
                bar.containerSettingsSearchResults.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                        marginStart = dp(12)
                    }
                    setBackgroundColor(ContextCompat.getColor(this@MainActivity, R.color.fm_row_sep))
                })
            }
        }
    }

    private fun jumpToSettingsSearchResult(item: SettingsSearchItem) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(binding.settingsSearchBar.etSettingsSearch.windowToken, 0)

        if (item.subPage != SettingsSearchEngine.SUB_HUB) {
            showSettingsSubPage(item.subPage, animate = true)
        } else {
            showSettingsSubPage(SUB_HUB, animate = false)
        }

        val scrollView: ScrollView? = when (item.subPage) {
            SettingsSearchEngine.SUB_VOICE -> binding.subSettingsVoice
            SettingsSearchEngine.SUB_THEME -> binding.subSettingsTheme
            SettingsSearchEngine.SUB_ORDER -> binding.subSettingsOrder
            SettingsSearchEngine.SUB_PODCAST -> binding.subSettingsPodcast
            SettingsSearchEngine.SUB_PLAYBACK -> binding.subSettingsPlayback
            SettingsSearchEngine.SUB_GUIDE -> binding.subSettingsGuide
            else -> binding.settingsHub
        }

        mainHandler.postDelayed({
            @SuppressLint("DiscouragedApi")
            val viewId = resources.getIdentifier(item.targetViewKey, "id", packageName)
            val targetView = if (viewId != 0) findViewById<View>(viewId) else null
            if (scrollView != null && targetView != null && scrollView.childCount > 0) {
                val rootChild = scrollView.getChildAt(0)
                var y = 0
                var cur: View? = targetView
                while (cur != null && cur !== rootChild) {
                    y += cur.top
                    cur = cur.parent as? View
                }
                scrollView.smoothScrollTo(0, (y - dp(32)).coerceAtLeast(0))
                targetView.animate().alpha(0.35f).setDuration(140).withEndAction {
                    targetView.animate().alpha(1f).setDuration(240).withEndAction {
                        targetView.animate().alpha(0.45f).setDuration(140).withEndAction {
                            targetView.animate().alpha(1f).setDuration(240).start()
                        }.start()
                    }.start()
                }.start()
            }
        }, 210L)
    }

    private fun setupSmartScenarioBanner() {
        binding.smartScenarioBanner.btnScenarioDismiss.setOnClickListener {
            hideSmartScenarioBanner()
        }
    }

    private fun isScenarioOutOfCooldown(sc: SmartScenario, now: Long): Boolean {
        val lastThis = maxOf(scenarioCooldownMap[sc.id] ?: 0L, repository.getScenarioLastFiredMs(sc.id))
        if (now - lastThis < sc.cooldownMs) return false
        if (sc.priority < 90) {
            val lastAny = repository.getLastAnyScenarioBannerMs()
            if (lastAny > 0L && now - lastAny < 60_000L) return false
        }
        return true
    }

    private fun triggerDiscreteScenario(scenarioId: String) {
        if (!repository.isSmartScenariosEnabled()) return
        val hwSnap = drivingSensorFusion?.snapshot()
        val env = currentDeviceEnvironment(hwSnap)
        val inVehicleMoving = env.mode == DeviceRunMode.DIRECT_HEAD_UNIT && hwSnap?.vehicleMovingByAccel == true
        val now = System.currentTimeMillis()
        val chosen = SmartScenarioEngine.evaluateDiscreteEvent(
            scenarioId = scenarioId,
            deviceMode = env.mode,
            inVehicleMoving = inVehicleMoving
        ) { sc -> isScenarioOutOfCooldown(sc, now) } ?: return
        scenarioCooldownMap[chosen.id] = now
        repository.setScenarioLastFiredMs(chosen.id, now)
        showSmartScenarioBanner(chosen, autoHideMs = 5_500L, urgentHaptic = false)
    }

    private fun evaluateLiveScenariosNow() {
        if (!repository.isSmartScenariosEnabled()) return
        val now = System.currentTimeMillis()
        val hwSnap = drivingSensorFusion?.snapshot()
        val env = currentDeviceEnvironment(hwSnap)

        val isOnline = if (repository.isValidateRealInternetEnabled()) {
            env.hasValidatedInternet
        } else {
            env.hasRawNetworkTransport
        }

        if (isOnline) {
            offlineSinceMs = 0L
            phantomNetSinceMs = 0L
        } else {
            if (offlineSinceMs == 0L) {
                offlineSinceMs = now
                mainHandler.removeCallbacks(scenarioDelayedCheckRunnable)
                mainHandler.postDelayed(scenarioDelayedCheckRunnable, 6_500L)
            }
            if (env.isPhantomNetwork) {
                if (phantomNetSinceMs == 0L) {
                    phantomNetSinceMs = now
                    mainHandler.removeCallbacks(scenarioDelayedCheckRunnable)
                    mainHandler.postDelayed(scenarioDelayedCheckRunnable, 8_500L)
                }
            } else {
                phantomNetSinceMs = 0L
            }
        }

        val offlineSecs = if (isOnline || offlineSinceMs == 0L) 0 else ((now - offlineSinceMs) / 1000L).toInt()
        val phantomSecs = if (!env.isPhantomNetwork || phantomNetSinceMs == 0L) 0 else ((now - phantomNetSinceMs) / 1000L).toInt()

        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val info = VietnamCalendar.buildTodayInfo(repository.getUserName())
        val activeId = controller?.currentMediaItem?.mediaId.orEmpty()
        val remMin = ((repository.getRemainingSleepTimerMs() + 59_999L) / 60_000L).toInt()
        val movingFast = env.mode == DeviceRunMode.DIRECT_HEAD_UNIT && hwSnap?.vehicleMovingByAccel == true
        val uptimeSec = ((now - appLaunchMs) / 1000L).coerceAtLeast(0L)
        val missingBtPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        val isMediaLocal = activeId.startsWith("local_")
        val isMediaPodcast = PodcastRepository.isPodcastId(activeId)
        val ctrlPlaying = controller?.isPlaying == true

        val ctx = LiveScenarioContext(
            deviceMode = env.mode,
            isAutoWifiLink = env.isAutoWifiLink,
            isOnline = isOnline,
            hasRawNetworkTransport = env.hasRawNetworkTransport,
            isPhantomNetwork = env.isPhantomNetwork,
            isUnmeteredWifi = env.isTrueUnmeteredWifi,
            offlineSeconds = offlineSecs,
            phantomNetworkSeconds = phantomSecs,
            streamErrorCount = streamErrorCount,
            continuousDriveMinutes = RadioPlaybackService.liveContinuousDriveMinutes,
            restLimitMinutes = repository.getRestReminderMinutes(),
            isDarkAmbient = sensorDarkNow || StationRepository.isNightClockNow(cal),
            isDarkThemeEnabled = isNightActive(),
            hourOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY),
            isTetWindow = info.isTetWindow,
            isNewYearsEve = info.isLunarEve,
            isTetFirst3Days = info.lunarMonth == 1 && info.lunarDay in 1..3,
            isHolidayNow = info.holidayKey != null,
            isCarLandscape = isCarLandscape(),
            isWideScreen = isWideScreen(),
            isNativeCarUiMode = env.isNativeCarUiMode,
            carDockMode = repository.getCarDockSide(),
            batteryPercent = hwSnap?.batteryPercent ?: 80,
            batteryTempC = hwSnap?.batteryTempC ?: 32f,
            hasRealBattery = hwSnap?.hasRealBattery ?: true,
            isCharging = hwSnap?.isCharging ?: isDeviceChargingNow(),
            sensorVehicleMoving = hwSnap?.vehicleMovingByAccel == true,
            appUptimeSeconds = uptimeSec,
            hasMusicPermission = musicRepository.hasAudioPermission(),
            localTracksCount = allTracks.size,
            isEqManualOff = repository.getAudioEqPreset() == AudioEnhancerManager.PRESET_OFF,
            offlineFallbackEnabled = repository.isOfflineMusicFallbackEnabled(),
            switchedToOfflineByRescue = RadioPlaybackService.liveSwitchedToOfflineByRescue,
            radioBackMode = repository.getRadioBackMode(),
            bluetoothEnabled = repository.isBtAutoTriggerEnabled(),
            hasBluetoothDevice = !repository.getBtCarDeviceAddress().isNullOrBlank(),
            missingBluetoothConnectPermission = missingBtPerm,
            voicePromptsEnabled = repository.isVoiceAnnounceEnabled(),
            voiceVolumePercent = repository.getVoiceVolumePercent(),
            sleepTimerRemainingMin = remMin,
            podcastDisplayLimit = podcastRepository.getHomeDisplayLimit(),
            podcastChannelsCount = podcastRepository.channels.size,
            podcastCachedCount = podcastRepository.getCachedCount(),
            podcastCacheBytes = podcastRepository.getTotalCacheSizeBytes(),
            podcastWifiAutoCacheEnabled = repository.isPodcastWifiCacheEnabled(),
            hasUpdateAvailable = latestUpdateAvailableNow,
            isOnMusicTab = activeTabId == R.id.nav_music,
            wantsOnlinePlayback = RadioPlaybackService.liveUserWantsPlayback && !isMediaLocal,
            activeMediaIsPodcast = isMediaPodcast,
            isPlayingRadio = ctrlPlaying && !isMediaLocal && !isMediaPodcast,
            isPlayingLocalMusic = ctrlPlaying && isMediaLocal,
            isPlayingPodcast = ctrlPlaying && isMediaPodcast,
            currentStationId = activeId,
            isPausedByNavigationOrCall = RadioPlaybackService.liveFocusPausedForNavOrCall
        )

        val chosen = SmartScenarioEngine.evaluateLiveContext(ctx) { sc ->
            isScenarioOutOfCooldown(sc, now)
        } ?: return

        scenarioCooldownMap[chosen.id] = now
        repository.setScenarioLastFiredMs(chosen.id, now)
        val displayDuration = if (movingFast) 4_200L else 6_000L
        showSmartScenarioBanner(chosen, autoHideMs = displayDuration, urgentHaptic = movingFast && chosen.priority >= 90)
    }

    private fun showSmartScenarioBanner(
        sc: SmartScenario,
        autoHideMs: Long = 5_500L,
        urgentHaptic: Boolean = false
    ) {
        val banner = binding.smartScenarioBanner
        val en = isEnglishUi()
        banner.tvScenarioBannerTitle.text = if (en) sc.titleEn else sc.titleVi
        banner.tvScenarioBannerBody.text = if (en) sc.messageEn else sc.messageVi

        val actLabel = if (en) sc.actionLabelEn else sc.actionLabelVi
        if (sc.action != ScenarioAction.NONE && !actLabel.isNullOrBlank()) {
            banner.btnScenarioAction.visibility = View.VISIBLE
            banner.btnScenarioAction.text = actLabel
            banner.btnScenarioAction.setOnClickListener {
                hideSmartScenarioBanner()
                executeScenarioAction(sc.action)
            }
        } else {
            banner.btnScenarioAction.visibility = View.GONE
        }

        banner.cardScenarioAlert.visibility = View.VISIBLE
        banner.cardScenarioAlert.alpha = 0f
        banner.cardScenarioAlert.animate().alpha(1f).setDuration(180L).start()
        if (urgentHaptic) {
            banner.cardScenarioAlert.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }

        scenarioAutoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        val hideTask = Runnable { hideSmartScenarioBanner() }
        scenarioAutoHideRunnable = hideTask
        mainHandler.postDelayed(hideTask, autoHideMs)
    }

    private fun hideSmartScenarioBanner() {
        scenarioAutoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        binding.smartScenarioBanner.cardScenarioAlert.visibility = View.GONE
    }

    private fun executeScenarioAction(action: ScenarioAction) {
        when (action) {
            ScenarioAction.OPEN_MUSIC_PERMISSION -> {
                binding.bottomNav.selectedItemId = R.id.nav_music
                if (!musicRepository.hasAudioPermission()) {
                    audioPermissionLauncher.launch(musicRepository.requiredPermission())
                }
            }
            ScenarioAction.OPEN_BLUETOOTH_SETTINGS,
            ScenarioAction.OPEN_PLAYBACK_SETTINGS -> {
                binding.bottomNav.selectedItemId = R.id.nav_settings
                showSettingsSubPage(SUB_PLAYBACK, animate = true)
            }
            ScenarioAction.OPEN_PODCAST_SETTINGS -> {
                binding.bottomNav.selectedItemId = R.id.nav_settings
                showSettingsSubPage(SUB_PODCAST, animate = true)
            }
            ScenarioAction.OPEN_THEME_SETTINGS -> {
                binding.bottomNav.selectedItemId = R.id.nav_settings
                showSettingsSubPage(SUB_THEME, animate = true)
            }
            ScenarioAction.OPEN_VOICE_SETTINGS -> {
                binding.bottomNav.selectedItemId = R.id.nav_settings
                showSettingsSubPage(SUB_VOICE, animate = true)
            }
            ScenarioAction.SWITCH_TO_MUSIC -> binding.bottomNav.selectedItemId = R.id.nav_music
            ScenarioAction.SWITCH_TO_RADIO -> sendServiceCommand(RadioPlaybackService.CMD_JUMP_LAST_RADIO)
            ScenarioAction.TRIGGER_RECONNECT -> sendServiceCommand(RadioPlaybackService.CMD_RECONNECT)
            ScenarioAction.OPEN_UPDATE_CHECK -> checkAppUpdates(manual = true)
            ScenarioAction.NONE -> Unit
        }
    }

    /** Subtle iOS-style elastic edge bounce + haptic tick + cyan edge glow when scrolling past International channels */
    private fun attachIntlHorizontalBounceEffect() {
        val rv = binding.rvStationsIntl
        val cyanColor = ContextCompat.getColor(this, R.color.fm_accent_cyan)
        rv.edgeEffectFactory = object : androidx.recyclerview.widget.RecyclerView.EdgeEffectFactory() {
            override fun createEdgeEffect(view: androidx.recyclerview.widget.RecyclerView, direction: Int): android.widget.EdgeEffect {
                return object : android.widget.EdgeEffect(view.context) {
                    private var hapticFired = false

                    init {
                        color = cyanColor
                    }

                    override fun onPull(deltaDistance: Float) {
                        super.onPull(deltaDistance)
                        applyElasticShift(deltaDistance)
                    }

                    override fun onPull(deltaDistance: Float, displacement: Float) {
                        super.onPull(deltaDistance, displacement)
                        applyElasticShift(deltaDistance)
                    }

                    override fun onAbsorb(velocity: Int) {
                        super.onAbsorb(velocity)
                        if (direction != DIRECTION_LEFT && direction != DIRECTION_RIGHT) return
                        val sign = if (direction == DIRECTION_RIGHT) -1f else 1f
                        val kick = (sign * (velocity / 90f).coerceIn(6f, 20f))
                        rv.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        rv.animate().cancel()
                        rv.animate()
                            .translationX(kick * resources.displayMetrics.density)
                            .setDuration(110L)
                            .setInterpolator(DecelerateInterpolator())
                            .withEndAction {
                                rv.animate()
                                    .translationX(0f)
                                    .setDuration(260L)
                                    .setInterpolator(OvershootInterpolator(1.6f))
                                    .start()
                            }
                            .start()
                    }

                    override fun onRelease() {
                        super.onRelease()
                        hapticFired = false
                        if (rv.translationX != 0f) {
                            rv.animate()
                                .translationX(0f)
                                .setDuration(260L)
                                .setInterpolator(OvershootInterpolator(1.4f))
                                .start()
                        }
                    }

                    private fun applyElasticShift(delta: Float) {
                        if (direction != DIRECTION_LEFT && direction != DIRECTION_RIGHT) return
                        val sign = if (direction == DIRECTION_RIGHT) -1f else 1f
                        val maxShift = dp(26).toFloat()
                        val next = (rv.translationX + sign * delta * dp(54)).coerceIn(-maxShift, maxShift)
                        rv.translationX = next
                        if (!hapticFired && kotlin.math.abs(next) >= dp(10)) {
                            hapticFired = true
                            rv.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                }
            }
        }
    }

    private fun isCarClassicActive(): Boolean =
        isCarLandscape() && repository.isCarClassicLayoutEnabled()

    private fun renderPodcastResumeCard() {
        val activePodId = controller?.currentMediaItem?.mediaId
        val activePair = if (PodcastRepository.isPodcastId(activePodId)) {
            podcastRepository.channels.firstNotNullOfOrNull { ch ->
                val ep = podcastRepository.getCachedEpisodes(ch.id).firstOrNull { it.id == activePodId }
                if (ep != null) ch to ep else null
            }
        } else null
        val fallbackPair = activePair ?: podcastRepository.channels.firstNotNullOfOrNull { ch ->
            val ep = podcastRepository.getCachedEpisodes(ch.id).firstOrNull()
            if (ep != null) ch to ep else null
        }
        if (fallbackPair == null) {
            binding.pagePodcastInclude.cardPodcastResume.visibility = View.GONE
            return
        }
        val (ch, ep) = fallbackPair
        val isPlayingNow = activePair != null && controller?.isPlaying == true
        val (monogram, gradStart, gradEnd) = when (ch.id) {
            "vnexpress" -> Triple("VNE", "#BE123C", "#881337")
            "tuoitre" -> Triple("TT", "#0284C7", "#0C4A6E")
            "triky" -> Triple("TK", "#7C3AED", "#4C1D95")
            "diemtin" -> Triple("ĐT", "#E11D48", "#881337")
            "hopden" -> Triple("HĐ", "#475569", "#1E293B")
            "ntc" -> Triple("NTC", "#B45309", "#451A03")
            else -> Triple(ch.badge.take(3), ch.color, "#0F172A")
        }
        binding.pagePodcastInclude.tvPodResumeBadge.text = monogram
        binding.pagePodcastInclude.tvPodResumeBadge.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor(gradStart), Color.parseColor(gradEnd))
        ).apply { cornerRadius = dp(11).toFloat() }
        binding.pagePodcastInclude.tvPodResumeTitle.text = ep.title
        val speedStr = formatSpeedLabel(repository.getPodcastSpeed())
        binding.pagePodcastInclude.tvPodResumeMeta.text = listOfNotNull(ch.title, ep.dateLabel.takeIf { it.isNotBlank() }, speedStr).joinToString(" · ")
        binding.pagePodcastInclude.btnPodResumePlay.setImageResource(if (isPlayingNow) R.drawable.ic_pause else R.drawable.ic_play)
        val playAction = View.OnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            pulsePlayToggle(binding.pagePodcastInclude.btnPodResumePlay)
            if (activePair != null && controller?.isPlaying == true) {
                controller?.pause()
            } else {
                sendServiceCommand(
                    RadioPlaybackService.CMD_PLAY_PODCAST,
                    Bundle().apply {
                        putString(RadioPlaybackService.EXTRA_CHANNEL_ID, ch.id)
                        putString(RadioPlaybackService.EXTRA_EPISODE_ID, ep.id)
                    }
                )
            }
        }
        binding.pagePodcastInclude.cardPodcastResume.setOnClickListener(playAction)
        binding.pagePodcastInclude.btnPodResumePlay.setOnClickListener(playAction)
        binding.pagePodcastInclude.cardPodcastResume.visibility = View.VISIBLE
    }

    private fun isCaptionsDeviceEligibleNow(): Boolean =
        LiveCaptionPolicy.isDeviceEligibleForCaptions(
            currentDeviceEnvironment().mode,
            currentPostureSpec.mode,
            isCarLandscape()
        )

    private fun syncLiveCaptionsSettingsCard() {
        val eligible = isCaptionsDeviceEligibleNow()
        binding.cardLiveCaptionsSetting.visibility = if (eligible) View.VISIBLE else View.GONE
        if (!eligible) return

        val en = isEnglishUi()
        val hasAsr = liveCaptionRepo.isAsrModelDownloaded()
        val enabled = liveCaptionRepo.isCaptionsEnabled() && hasAsr
        val storageMb = liveCaptionRepo.getLocalStorageMb()
        binding.tvCaptionsPackStatus.text = when {
            LiveCaptionManager.isDownloading() -> if (en) "Downloading offline model…" else "Đang tải gói mô hình AI…"
            hasAsr && enabled -> if (en) "Ready & ON (~$storageMb MB offline)" else "Sẵn sàng & Đang BẬT (~$storageMb MB offline)"
            hasAsr -> if (en) "Downloaded (~$storageMb MB) · OFF" else "Đã tải (~$storageMb MB) · Đang TẮT"
            else -> if (en) "Not downloaded (~70 MB) · Default OFF" else "Chưa tải (~70 MB) · Mặc định TẮT"
        }
        binding.btnCaptionsSettingAction.setText(
            if (hasAsr) R.string.captions_action_manage else R.string.captions_action_download
        )
        val wantVi = liveCaptionRepo.isTranslateToViEnabled()
        if (binding.switchCaptionsViTranslate.isChecked != wantVi) {
            binding.switchCaptionsViTranslate.isChecked = wantVi
        }
        binding.switchCaptionsViTranslate.isEnabled = hasAsr
    }

    private fun syncLiveCaptionsForPlayback(stationId: String?, isPlaying: Boolean) {
        val deviceOk = isCaptionsDeviceEligibleNow()
        val stationOk = LiveCaptionPolicy.isStationEligibleForCaptions(stationId)
        val hasAsr = liveCaptionRepo.isAsrModelDownloaded()
        val captionsOn = deviceOk && stationOk && hasAsr && liveCaptionRepo.isCaptionsEnabled()

        val stage = binding.foldableStage
        val showBtn = deviceOk && stationOk
        binding.btnSheetCaptions.visibility = if (showBtn) View.VISIBLE else View.GONE
        stage.btnStudioCaptions.visibility = if (showBtn) View.VISIBLE else View.GONE

        val activeTint = ContextCompat.getColor(
            this,
            if (captionsOn) R.color.fm_accent_cyan else R.color.fm_text_secondary
        )
        binding.btnSheetCaptions.imageTintList = ColorStateList.valueOf(activeTint)
        stage.btnStudioCaptions.imageTintList = ColorStateList.valueOf(activeTint)

        val sheetWasGone = binding.cardSheetCaptions.visibility != View.VISIBLE
        val studioWasGone = stage.cardStudioCaptions.visibility != View.VISIBLE
        binding.cardSheetCaptions.visibility = if (captionsOn) View.VISIBLE else View.GONE
        stage.cardStudioCaptions.visibility = if (captionsOn) View.VISIBLE else View.GONE
        if (captionsOn) {
            if (sheetWasGone) revealCaptionCardSmooth(binding.cardSheetCaptions)
            if (studioWasGone) revealCaptionCardSmooth(stage.cardStudioCaptions)
        }

        if (captionsOn) {
            renderLiveCaptionsUi()
            if (isPlaying) {
                LiveCaptionManager.startIfReady(this, liveCaptionRepo.isTranslateToViEnabled())
            } else {
                LiveCaptionManager.stop()
            }
        } else {
            LiveCaptionManager.stop()
        }
    }

    private fun renderLiveCaptionsUi() {
        val enUi = isEnglishUi()
        val translateVi = liveCaptionRepo.isTranslateToViEnabled()
        val state = currentCaptionState

        binding.tvSheetCaptionModeBadge.setText(
            if (translateVi) R.string.captions_badge_en_vi else R.string.captions_badge_en_only
        )
        binding.btnSheetCaptionTranslate.setText(
            if (translateVi) R.string.captions_btn_translate_vi else R.string.captions_btn_en_only
        )

        val enDisplay = if (state.enText.isNotBlank()) {
            state.enText
        } else if (state.statusText.isNotBlank()) {
            state.statusText
        } else if (enUi) {
            "Listening to International English radio…"
        } else {
            "Đang lắng nghe tiếng Anh trực tiếp…"
        }

        binding.tvSheetCaptionEn.text = enDisplay
        binding.foldableStage.tvStudioCaptionEn.text = enDisplay

        if (translateVi) {
            val viDisplay = when {
                state.viText.isNotBlank() -> state.viText
                state.enText.isNotBlank() -> if (enUi) "Translating…" else "Đang dịch tiếng Việt…"
                else -> if (enUi) "Subtitles appear automatically when a host speaks English" else "Phụ đề tự hiện khi phát thanh viên nói tiếng Anh"
            }
            binding.tvSheetCaptionVi.visibility = View.VISIBLE
            binding.tvSheetCaptionVi.text = viDisplay
            binding.foldableStage.tvStudioCaptionVi.visibility = View.VISIBLE
            binding.foldableStage.tvStudioCaptionVi.text = viDisplay
        } else {
            binding.tvSheetCaptionVi.visibility = View.GONE
            binding.foldableStage.tvStudioCaptionVi.visibility = View.GONE
        }
    }

    private fun handleLiveCaptionsButtonTap() {
        if (!isCaptionsDeviceEligibleNow()) return
        if (!liveCaptionRepo.isAsrModelDownloaded()) {
            showLiveCaptionsManageDialog()
            return
        }
        val next = !liveCaptionRepo.isCaptionsEnabled()
        liveCaptionRepo.setCaptionsEnabled(next)
        controller?.let { syncUi(it) }
        syncLiveCaptionsSettingsCard()
        val msg = if (isEnglishUi()) {
            if (next) "Live Subtitles ON" else "Live Subtitles OFF"
        } else {
            if (next) "Đã bật phụ đề EN → VI" else "Đã tắt phụ đề trực tiếp"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun setSheetPlayButtonSize(sizePx: Int, padPx: Int) {
        val lp = binding.btnSheetPlayPause.layoutParams
        if (lp.width != sizePx || lp.height != sizePx) {
            lp.width = sizePx
            lp.height = sizePx
            binding.btnSheetPlayPause.layoutParams = lp
        }
        binding.btnSheetPlayPause.setPadding(padPx, padPx, padPx, padPx)
    }

    private fun applyCaptionCompactMode(compact: Boolean) {
        val lp = binding.cardSheetCaptions.layoutParams as? LinearLayout.LayoutParams
        if (lp != null) {
            val top = dp(if (compact) 4 else 10)
            if (lp.topMargin != top) {
                lp.topMargin = top
                binding.cardSheetCaptions.layoutParams = lp
            }
        }
        (binding.cardSheetCaptions.getChildAt(0) as? LinearLayout)?.setPadding(
            dp(if (compact) 10 else 12),
            dp(if (compact) 5 else 9),
            dp(if (compact) 10 else 12),
            dp(if (compact) 5 else 9)
        )
        binding.tvSheetCaptionEn.maxLines = if (compact) 1 else 2
        binding.tvSheetCaptionEn.textSize = if (compact) 11f else 12f
        binding.tvSheetCaptionVi.maxLines = if (compact) 2 else 3
        binding.tvSheetCaptionVi.textSize = if (compact) 12.5f else 14f
    }

    private fun pulsePlayToggle(view: View) {
        view.animate().cancel()
        view.scaleX = 0.85f
        view.scaleY = 0.85f
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(240L)
            .setInterpolator(OvershootInterpolator(1.9f))
            .start()
    }

    private fun animateTrackSwitchArt(direction: Int) {
        val shift = dp(16) * direction.toFloat()
        listOf(binding.ivSheetArt, binding.foldableStage.ivStudioArt).forEach { art ->
            if (art.visibility == View.VISIBLE) {
                art.animate().cancel()
                art.alpha = 0.82f
                art.translationX = shift
                art.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(220L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
    }

    private fun revealCaptionCardSmooth(card: View) {
        card.animate().cancel()
        card.alpha = 0f
        card.translationY = dp(8).toFloat()
        card.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(210L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun toggleCaptionTranslateQuick() {
        val next = !liveCaptionRepo.isTranslateToViEnabled()
        liveCaptionRepo.setTranslateToViEnabled(next)
        LiveCaptionManager.translateToVi = next
        syncLiveCaptionsSettingsCard()
        renderLiveCaptionsUi()
        if (next) {
            binding.tvSheetCaptionVi.alpha = 0f
            binding.tvSheetCaptionVi.animate().alpha(1f).setDuration(180L).start()
        }
    }

    private fun hideLiveCaptionsQuick() {
        liveCaptionRepo.setCaptionsEnabled(false)
        controller?.let { syncUi(it) }
        syncLiveCaptionsSettingsCard()
    }

    private fun showLiveCaptionsManageDialog() {
        if (!isCaptionsDeviceEligibleNow()) return
        val en = isEnglishUi()
        val hasAsr = liveCaptionRepo.isAsrModelDownloaded()
        val storageMb = liveCaptionRepo.getLocalStorageMb()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(14), dp(22), dp(6))
        }
        val tvInfo = TextView(this).apply {
            textSize = 13.5f
            setLineSpacing(dp(2).toFloat(), 1f)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_text_secondary))
            text = if (hasAsr) {
                if (en) {
                    "Offline AI Pack installed (~$storageMb MB: Vosk Small English + Google ML Kit EN → VI).\n\n100% phone-only, zero Microphone permission."
                } else {
                    "Đã cài bộ AI phụ đề offline (~$storageMb MB: Vosk Tiếng Anh + Dịch Tiếng Việt).\n\nChỉ chạy trên điện thoại, KHÔNG xin quyền Micro."
                }
            } else {
                if (en) {
                    "Optional offline download (~40 MB Vosk English + ~30 MB ML Kit Vietnamese).\n\n• 100% optional, only downloads when you tap Download\n• Runs locally on your phone when listening to BBC / International stations\n• Zero Microphone permission needed"
                } else {
                    "Tùy chọn tải bộ nhận diện & dịch offline (~40 MB Vosk Tiếng Anh + ~30 MB Dịch Việt).\n\n• Mặc định Tắt, chỉ tải khi bạn bấm Tải ngay\n• Chỉ chạy trên điện thoại khi nghe đài Quốc tế (BBC…)\n• Tuyệt đối KHÔNG xin quyền Micro (RECORD_AUDIO)"
                }
            }
        }
        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val tvProgress = TextView(this).apply {
            textSize = 12f
            visibility = View.GONE
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.fm_accent_cyan))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        }
        root.addView(tvInfo)
        root.addView(progressBar)
        root.addView(tvProgress)

        val title = if (en) "International Live Subtitles" else "Phụ đề trực tiếp Đài Quốc tế"
        val builder = com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(root)

        if (hasAsr) {
            val enabledNow = liveCaptionRepo.isCaptionsEnabled()
            builder.setPositiveButton(
                if (enabledNow) (if (en) "Turn OFF" else "Tắt phụ đề") else (if (en) "Turn ON" else "Bật phụ đề")
            ) { _, _ ->
                liveCaptionRepo.setCaptionsEnabled(!enabledNow)
                controller?.let { syncUi(it) }
                syncLiveCaptionsSettingsCard()
            }
            builder.setNeutralButton(if (en) "Delete (~$storageMb MB)" else "Xóa gói (~$storageMb MB)") { _, _ ->
                LiveCaptionManager.deleteAllModelsAsync(this) {
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        controller?.let { syncUi(it) }
                        syncLiveCaptionsSettingsCard()
                        Toast.makeText(
                            this,
                            if (en) "Subtitle pack deleted" else "Đã xóa gói phụ đề, giải phóng bộ nhớ",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            builder.setNegativeButton(if (en) "Close" else "Đóng", null)
            builder.show()
            return
        }

        builder.setPositiveButton(if (en) "Download (~70 MB)" else "Tải gói (~70 MB)", null)
        builder.setNegativeButton(if (en) "Later" else "Để sau", null)
        val dialog = builder.show()
        val btnPos = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
        val btnNeg = dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)

        btnPos.setOnClickListener {
            btnPos.isEnabled = false
            btnPos.text = if (en) "Downloading…" else "Đang tải…"
            btnNeg.text = if (en) "Cancel" else "Hủy"
            btnNeg.setOnClickListener {
                LiveCaptionManager.cancelDownload()
                dialog.dismiss()
                syncLiveCaptionsSettingsCard()
            }
            progressBar.visibility = View.VISIBLE
            tvProgress.visibility = View.VISIBLE
            tvProgress.text = "0%"
            syncLiveCaptionsSettingsCard()

            LiveCaptionManager.downloadPackAsync(
                context = this,
                onProgress = { pct, msg ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed || !dialog.isShowing) return@runOnUiThread
                        progressBar.progress = pct.coerceIn(0, 100)
                        tvProgress.text = "$pct% · $msg"
                    }
                },
                onComplete = { ok, msg ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (ok) {
                            liveCaptionRepo.setCaptionsEnabled(true)
                            if (dialog.isShowing) dialog.dismiss()
                            controller?.let { syncUi(it) }
                            syncLiveCaptionsSettingsCard()
                            Toast.makeText(
                                this,
                                if (en) "Live Subtitles ready & ON!" else "Đã tải xong & Bật phụ đề EN → VI!",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            btnPos.isEnabled = true
                            btnPos.text = if (en) "Retry" else "Thử lại"
                            btnNeg.text = if (en) "Close" else "Đóng"
                            btnNeg.setOnClickListener { dialog.dismiss() }
                            tvProgress.text = msg
                            syncLiveCaptionsSettingsCard()
                        }
                    }
                }
            )
        }
    }

    companion object {
        const val ACTION_OPEN_APP = "vn.personal.vohradio.OPEN_APP"
        const val ACTION_OPEN_PLAYER = "vn.personal.vohradio.OPEN_PLAYER"
        const val ACTION_SHORTCUT_PLAY_LAST = "vn.personal.vohradio.SHORTCUT_PLAY_LAST"
        const val ACTION_SHORTCUT_JUMP_910 = "vn.personal.vohradio.SHORTCUT_JUMP_910"
        const val ACTION_SHORTCUT_OPEN_MUSIC = "vn.personal.vohradio.SHORTCUT_OPEN_MUSIC"

        private const val SUB_HUB = "hub"
        private const val SUB_VOICE = "voice"
        private const val SUB_THEME = "theme"
        private const val SUB_ORDER = "order"
        private const val SUB_PODCAST = "podcast"
        private const val SUB_PLAYBACK = "playback"
        private const val SUB_GUIDE = "guide"

        private const val STATE_ACTIVE_TAB = "active_tab"
        private const val STATE_SETTINGS_SUB = "settings_sub"
        private const val STATE_SHEET_OPEN = "sheet_open"
        private const val STATE_GREETING_DONE = "greeting_done"
    }
}
