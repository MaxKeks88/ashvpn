package io.nekohasekai.sfa.compose.screen.home

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.ash.AshSubscriptionReminder
import io.nekohasekai.sfa.compose.screen.dashboard.DashboardViewModel
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.constant.Profiles
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Settings as AppSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// Р‘РѕС‚ РїРѕРґРґРµСЂР¶РєРё. РџРѕСЃР»Рµ СЃРјРµРЅС‹ username РІ BotFather Р·Р°РјРµРЅРёС‚СЊ РЅР° @LinkPath_Support_bot.
private const val TELEGRAM_SUPPORT_URL = "https://t.me/LinkPath_Support_bot"

private val BgTop: Color
    @Composable get() = LocalAshPalette.current.bgTop
private val BgMid: Color
    @Composable get() = LocalAshPalette.current.bgMid
private val BgBottom: Color
    @Composable get() = LocalAshPalette.current.bgBottom
private val Gold: Color
    @Composable get() = LocalAshPalette.current.gold
private val Teal: Color
    @Composable get() = LocalAshPalette.current.accent
private val Cyan: Color
    @Composable get() = LocalAshPalette.current.cyan
private val RedGlow: Color
    @Composable get() = LocalAshPalette.current.glowRed
private val AmberGlow: Color
    @Composable get() = LocalAshPalette.current.glowAmber
private val GreenGlow: Color
    @Composable get() = LocalAshPalette.current.glowGreen
private val TextMuted: Color
    @Composable get() = LocalAshPalette.current.textMuted
private val SurfaceTone: Color
    @Composable get() = LocalAshPalette.current.surface
private val SurfaceVariantTone: Color
    @Composable get() = LocalAshPalette.current.surfaceVariant
private val TextPrimary: Color
    @Composable get() = LocalAshPalette.current.textPrimary

@Composable
fun HomeScreen(
    serviceStatus: Status,
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val view = LocalView.current
    DisposableEffect(view) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null) {
                previousStatus?.let { controller.isAppearanceLightStatusBars = it }
                previousNavigation?.let { controller.isAppearanceLightNavigationBars = it }
            }
        }
    }

    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp
    val emblemSize = minOf(screenWidth * 0.82f, 340.dp, screenHeight * 0.40f).coerceAtLeast(200.dp)

    val update = AshUpdateState.available
    var checkingUpdate by remember { mutableStateOf(false) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var pendingInstall by remember { mutableStateOf<File?>(null) }
    var showProblemReport by remember { mutableStateOf(false) }
    var showSupportMenu by remember { mutableStateOf(false) }
    var showExpiredDialog by remember { mutableStateOf(false) }
    var subscription by remember { mutableStateOf<AshSubscriptionReminder.State?>(null) }

    val refreshSubscription: () -> Unit = {
        val state = AshSubscriptionReminder.current()
        subscription = state
        if (state != null && state.expired && AshSubscriptionReminder.shouldShowExpiredDialog()) {
            AshSubscriptionReminder.markExpiredDialogShown()
            showExpiredDialog = true
        }
    }

    LaunchedEffect(Unit) {
        refreshSubscription()
    }

    LaunchedEffect(Unit) {
        delay(2_000L)
        while (true) {
            if (AppSettings.checkUpdateEnabled) {
                val result = AshUpdateChecker.check()
                if (result.isSuccess) {
                    AshUpdateState.available = result.getOrNull()
                }
            }
            delay(6 * 60 * 60 * 1000L)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStaleProfiles(60 * 60 * 1000L)
    }

    val openRelease: (String) -> Unit = { url ->
        AshUpdater.openRelease(context, url)
    }

    val launchInstaller: (File) -> Boolean = { file ->
        val ok = AshUpdater.launchInstaller(context, file)
        if (!ok) {
            Toast.makeText(context, "РќРµ СѓРґР°Р»РѕСЃСЊ РѕС‚РєСЂС‹С‚СЊ СѓСЃС‚Р°РЅРѕРІС‰РёРє", Toast.LENGTH_LONG).show()
        }
        ok
    }

    val installApk: (File) -> Unit = { file ->
        if (AshUpdater.canInstall(context)) {
            launchInstaller(file)
        } else {
            pendingInstall = file
            Toast.makeText(
                context,
                "Р Р°Р·СЂРµС€РёС‚Рµ СѓСЃС‚Р°РЅРѕРІРєСѓ РїСЂРёР»РѕР¶РµРЅРёР№ РґР»СЏ LinkPath",
                Toast.LENGTH_LONG,
            ).show()
            if (!AshUpdater.openInstallPermission(context)) {
                pendingInstall = null
                Toast.makeText(
                    context,
                    "РћС‚РєСЂРѕР№С‚Рµ РЅР°СЃС‚СЂРѕР№РєРё в†’ РЈСЃС‚Р°РЅРѕРІРєР° РЅРµРёР·РІРµСЃС‚РЅС‹С… РїСЂРёР»РѕР¶РµРЅРёР№",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    // Р•СЃР»Рё РїРѕР»СЊР·РѕРІР°С‚РµР»СЊ СѓС€С‘Р» РІС‹РґР°РІР°С‚СЊ СЂР°Р·СЂРµС€РµРЅРёРµ РЅР° СѓСЃС‚Р°РЅРѕРІРєСѓ, РїРѕСЃР»Рµ РІРѕР·РІСЂР°С‚Р°
    // Р°РІС‚РѕРјР°С‚РёС‡РµСЃРєРё РѕС‚РєСЂС‹РІР°РµРј СѓСЃС‚Р°РЅРѕРІС‰РёРє, С‡С‚РѕР±С‹ РЅРµ РЅР°Р¶РёРјР°С‚СЊ В«РћР±РЅРѕРІРёС‚СЊВ» РµС‰С‘ СЂР°Р·.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    refreshSubscription()
                    val pending = pendingInstall
                    if (pending != null &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        context.packageManager.canRequestPackageInstalls()
                    ) {
                        pendingInstall = null
                        scope.launch {
                            delay(350)
                            launchInstaller(pending)
                        }
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val checkUpdate: () -> Unit = {
        if (!checkingUpdate && !downloadingUpdate) {
            checkingUpdate = true
            scope.launch {
                val result = AshUpdateChecker.check()
                val available = result.getOrNull()
                checkingUpdate = false
                if (result.isSuccess) {
                    AshUpdateState.available = available
                    if (available == null) {
                        downloadedFile = null
                    }
                }
                val message =
                    when {
                        result.isFailure -> "РќРµ СѓРґР°Р»РѕСЃСЊ РїСЂРѕРІРµСЂРёС‚СЊ РѕР±РЅРѕРІР»РµРЅРёСЏ"
                        available != null -> "Р”РѕСЃС‚СѓРїРЅРѕ РѕР±РЅРѕРІР»РµРЅРёРµ"
                        else -> "РЈ РІР°СЃ РїРѕСЃР»РµРґРЅСЏСЏ РІРµСЂСЃРёСЏ"
                    }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val startUpdate: () -> Unit = {
        val available = update
        if (available == null) {
            checkUpdate()
        } else if (!downloadingUpdate && !checkingUpdate) {
            val cached = downloadedFile
            if (cached != null && cached.exists() && cached.length() > 0) {
                installApk(cached)
            } else if (available.downloadUrls.isEmpty()) {
                openRelease(available.releaseUrl)
            } else {
                downloadingUpdate = true
                downloadProgress = null
                scope.launch {
                    try {
                        val file =
                            AshUpdater.download(context, available) { progress ->
                                downloadProgress = progress
                            }
                        downloadedFile = file
                        downloadingUpdate = false
                        // Р”Р°С‘Рј РёРЅС‚РµСЂС„РµР№СЃСѓ СЃРєСЂС‹С‚СЊ РїСЂРѕРіСЂРµСЃСЃ Рё С‚РѕР»СЊРєРѕ РїРѕС‚РѕРј
                        // РѕС‚РєСЂС‹РІР°РµРј СЃРёСЃС‚РµРјРЅС‹Р№ СѓСЃС‚Р°РЅРѕРІС‰РёРє.
                        delay(350)
                        installApk(file)
                    } catch (e: Exception) {
                        downloadingUpdate = false
                        downloadedFile = null
                        Toast.makeText(
                            context,
                            "РќРµ СѓРґР°Р»РѕСЃСЊ СЃРєР°С‡Р°С‚СЊ РѕР±РЅРѕРІР»РµРЅРёРµ, РѕС‚РєСЂРѕРµРј СЃС‚СЂР°РЅРёС†Сѓ Р·Р°РіСЂСѓР·РєРё",
                            Toast.LENGTH_LONG,
                        ).show()
                        if (available.releaseUrl.isNotBlank()) {
                            openRelease(available.releaseUrl)
                        }
                    }
                }
            }
        }
    }

    val toggleService: () -> Unit = {
        when (serviceStatus) {
            Status.Stopped, Status.Started -> viewModel.toggleService()
            else -> Unit
        }
    }

    val glow = statusColor(serviceStatus)

    OverrideTopBar { }

    BoxWithConstraints(
        modifier =
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BgTop, BgMid, BgBottom),
                ),
            ),
    ) {
        AnimatedBackground()

        val scaffoldPadding = LocalScaffoldPadding.current
        val verticalInsets =
            scaffoldPadding.calculateTopPadding() + scaffoldPadding.calculateBottomPadding()

        Column(
            modifier =
            Modifier
                .fillMaxWidth()
                .padding(scaffoldPadding)
                .heightIn(min = (maxHeight - verticalInsets).coerceAtLeast(0.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (update != null) {
                    val blink = rememberInfiniteTransition(label = "updateBlink")
                    val blinkAlpha by blink.animateFloat(
                        initialValue = 0.35f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
                        label = "updateBlinkAlpha",
                    )
                    Surface(
                        onClick = { startUpdate() },
                        shape = RoundedCornerShape(50),
                        color = Gold.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Gold.copy(alpha = 0.55f * blinkAlpha)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdateAlt,
                                contentDescription = null,
                                tint = Gold.copy(alpha = blinkAlpha),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "РћР±РЅРѕРІРёС‚СЊ",
                                color = Gold.copy(alpha = blinkAlpha),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "РќР°СЃС‚СЂРѕР№РєРё",
                        tint = TextMuted,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(10.dp))

                Emblem(
                    size = emblemSize,
                    status = serviceStatus,
                    onClick = toggleService,
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = statusLabel(serviceStatus),
                    color = TextPrimary,
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                    textAlign = TextAlign.Center,
                    style =
                    MaterialTheme.typography.headlineMedium.copy(
                        shadow = Shadow(color = glow.copy(alpha = 0.85f), blurRadius = 24f),
                    ),
                )

                AnimatedVisibility(
                    visible = update != null,
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(300)),
                ) {
                    update?.let { available ->
                        Surface(
                            onClick = { startUpdate() },
                            shape = RoundedCornerShape(50),
                            color = SurfaceVariantTone,
                            border = BorderStroke(1.dp, Gold.copy(alpha = 0.35f)),
                            modifier = Modifier.padding(top = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    tint = Gold,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "Р”РѕСЃС‚СѓРїРЅРѕ РѕР±РЅРѕРІР»РµРЅРёРµ",
                                    color = Gold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                val subscriptionBanner = subscription
                if (subscriptionBanner != null &&
                    (subscriptionBanner.expired || subscriptionBanner.expiringSoon)
                ) {
                    val expired = subscriptionBanner.expired
                    val accent = if (expired) RedGlow else AmberGlow
                    Surface(
                        onClick = { openRelease(TELEGRAM_SUPPORT_URL) },
                        shape = RoundedCornerShape(50),
                        color = SurfaceVariantTone,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.padding(top = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector =
                                if (expired) {
                                    Icons.Outlined.ErrorOutline
                                } else {
                                    Icons.Outlined.HourglassBottom
                                },
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text =
                                if (expired) {
                                    "РџРѕРґРїРёСЃРєР° Р·Р°РєРѕРЅС‡РёР»Р°СЃСЊ вЂ” РїСЂРѕРґР»РёС‚СЊ"
                                } else {
                                    "РџРѕРґРїРёСЃРєР° Р·Р°РєРѕРЅС‡РёС‚СЃСЏ С‡РµСЂРµР· ${subscriptionBanner.daysLeft} РґРЅ. вЂ” РїСЂРѕРґР»РёС‚СЊ"
                                },
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(16.dp))

                if (downloadingUpdate) {
                    LinearProgressIndicator(
                        progress = { downloadProgress ?: 0f },
                        modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = Teal,
                        trackColor = SurfaceVariantTone,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "РЎРєР°С‡РёРІР°РЅРёРµ РѕР±РЅРѕРІР»РµРЅРёСЏ ${((downloadProgress ?: 0f) * 100).toInt()}%",
                        color = TextMuted,
                        fontSize = 11.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                Spacer(Modifier.height(8.dp))
            }
        }

        SupportTicker(
            onClick = { showSupportMenu = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = scaffoldPadding.calculateBottomPadding() + 6.dp),
        )
    }

    if (showProblemReport) {
        ProblemReportDialog(
            status = serviceStatus,
            profileName = uiState.selectedProfileName,
            onDismiss = { showProblemReport = false },
        )
    }

    if (showSupportMenu) {
        AlertDialog(
            onDismissRequest = { showSupportMenu = false },
            title = { Text("РџРѕРґРґРµСЂР¶РєР° LinkPath") },
            text = { Text("РљСѓРґР° РѕР±СЂР°С‚РёС‚СЊСЃСЏ?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSupportMenu = false
                        openRelease(TELEGRAM_SUPPORT_URL)
                    },
                ) {
                    Text("РќР°РїРёСЃР°С‚СЊ РІ Telegram")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSupportMenu = false
                        showProblemReport = true
                    },
                ) {
                    Text("РЎРѕРѕР±С‰РёС‚СЊ Рѕ РїСЂРѕР±Р»РµРјРµ")
                }
            },
        )
    }

    val expiredSubscription = subscription
    if (showExpiredDialog && expiredSubscription != null && expiredSubscription.expired) {
        AlertDialog(
            onDismissRequest = { showExpiredDialog = false },
            title = { Text("РџРѕРґРїРёСЃРєР° Р·Р°РєРѕРЅС‡РёР»Р°СЃСЊ") },
            text = {
                Text(
                    "РЎСЂРѕРє РґРµР№СЃС‚РІРёСЏ РёСЃС‚С‘Рє ${formatExpiryDate(expiredSubscription.expiresAt)}.\n\n" +
                        "РџСЂРѕРґР»РёС‚Рµ РїРѕРґРїРёСЃРєСѓ РІ Р±РѕС‚Рµ вЂ” РЅРѕРІС‹Р№ РєР»СЋС‡ Рё QR-РєРѕРґ РїСЂРёРґСѓС‚ РІ С‡Р°С‚. " +
                        "РџРѕСЃР»Рµ РїСЂРѕРґР»РµРЅРёСЏ РѕС‚РєСЂРѕР№С‚Рµ В«РњРѕР№ РєР»СЋС‡В» Рё РѕР±РЅРѕРІРёС‚Рµ СЃС‚Р°С‚СѓСЃ.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExpiredDialog = false
                        openRelease(TELEGRAM_SUPPORT_URL)
                    },
                ) {
                    Text("РџСЂРѕРґР»РёС‚СЊ РІ Р±РѕС‚Рµ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExpiredDialog = false }) {
                    Text("РџРѕР·Р¶Рµ")
                }
            },
        )
    }
}

@Composable
private fun statusColor(status: Status): Color = when (status) {
    Status.Starting, Status.Stopping -> AmberGlow
    Status.Started -> GreenGlow
    else -> RedGlow
}

private fun statusLabel(status: Status): String = when (status) {
    Status.Starting -> "РџРћР”РљР›Р®Р§РђР•РўРЎРЇ"
    Status.Started -> "РџРћР”РљР›Р®Р§Р•РќРћ"
    Status.Stopping -> "РћРўРљР›Р®Р§РђР•РўРЎРЇ"
    else -> "РћРўРљР›Р®Р§Р•РќРћ"
}

/**
 * Р‘РµРіСѓС‰Р°СЏ СЃС‚СЂРѕРєР° РІРѕ РІСЃСЋ С€РёСЂРёРЅСѓ: С‚РµРєСЃС‚ РІС…РѕРґРёС‚ СЃРїСЂР°РІР° Рё СѓС…РѕРґРёС‚ Р·Р° Р»РµРІС‹Р№ РєСЂР°Р№.
 * Р‘РµР· С„РѕРЅР° Рё СЂР°РјРєРё вЂ” СЌС‚Рѕ РЅРµ РєРЅРѕРїРєР°, РЅРѕ РЅР°Р¶Р°С‚РёРµ РѕС‚РєСЂС‹РІР°РµС‚ С„РѕСЂРјСѓ РѕС‚С‡С‘С‚Р°.
 */
@Composable
private fun SupportTicker(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = "Р•СЃР»Рё Сѓ РІР°СЃ РїРѕСЏРІРёР»РёСЃСЊ РїСЂРѕР±Р»РµРјС‹ вЂ” СЃРѕРѕР±С‰РёС‚Рµ Рѕ РЅРёС…. " +
        "РџРѕРґРґРµСЂР¶РєР° LinkPath РІСЃРµРіРґР° РЅР° СЃРІСЏР·Рё."
    val style = TextStyle(fontSize = 12.sp, color = TextMuted)
    val lineColor = Teal.copy(alpha = 0.35f)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textLayout = remember(text, style, density) {
        measurer.measure(AnnotatedString(text), style = style)
    }
    val textWidthPx = textLayout.size.width.toFloat()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(lineColor, Offset(0f, 0f), Offset(size.width, 0f), stroke)
                drawLine(
                    lineColor,
                    Offset(0f, size.height),
                    Offset(size.width, size.height),
                    stroke,
                )
            }
            .clipToBounds()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val transition = rememberInfiniteTransition(label = "supportTicker")
        val shift = transition.animateFloat(
            initialValue = containerWidthPx,
            targetValue = -textWidthPx,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 30_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "supportTickerOffset",
        )
        Text(
            text = text,
            style = style,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .width(with(density) { textWidthPx.toDp() })
                .graphicsLayer { translationX = shift.value },
        )
    }
}

@Composable
private fun OutlinedActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val infinite = rememberInfiniteTransition(label = "updateGlow")
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "updateGlowAlpha",
    )
    val borderColor =
        if (highlighted) {
            Gold.copy(alpha = 0.45f + 0.55f * glowAlpha)
        } else {
            Teal.copy(alpha = 0.45f)
        }
    val contentColor = if (highlighted) Gold else TextPrimary

    OutlinedButton(
        onClick = onClick,
        enabled = !busy,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, borderColor),
        colors =
        ButtonDefaults.outlinedButtonColors(
            contentColor = contentColor,
            containerColor = if (highlighted) Gold.copy(alpha = 0.05f + 0.07f * glowAlpha) else Color.Transparent,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = if (highlighted) Gold else Teal,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (highlighted) Gold else Teal,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModeButton(
    selectedIsRu: Boolean,
    ready: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val title =
        when {
            !ready -> "Р РµР¶РёРј РЅРµ РІС‹Р±СЂР°РЅ"
            selectedIsRu -> "Р’РєР»СЋС‡С‘РЅ СЂРµР¶РёРј В«Р’ Р РѕСЃСЃРёРёВ»"
            else -> "Р’РєР»СЋС‡С‘РЅ СЂРµР¶РёРј В«Р—Р° РіСЂР°РЅРёС†РµР№В»"
        }
    val subtitle =
        when {
            !ready -> "РџСЂРѕС„РёР»Рё РЅРµ РЅР°СЃС‚СЂРѕРµРЅС‹. РћС‚РєСЂРѕР№С‚Рµ РЅР°СЃС‚СЂРѕР№РєРё."
            selectedIsRu -> "Р’С‹ Р·Р° РіСЂР°РЅРёС†РµР№? РџРµСЂРµРєР»СЋС‡РёС‚Рµ СЂРµР¶РёРј"
            else -> "Р’С‹ СЃРµР№С‡Р°СЃ РІ Р РѕСЃСЃРёРё? Р’РєР»СЋС‡РёС‚Рµ СЌС‚РѕС‚ СЂРµР¶РёРј"
        }
    val borderColor = if (selectedIsRu) Gold.copy(alpha = 0.55f) else Cyan.copy(alpha = 0.5f)

    Surface(
        onClick = onClick,
        enabled = ready && !loading,
        shape = RoundedCornerShape(18.dp),
        color = SurfaceTone,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (selectedIsRu) Gold.copy(alpha = 0.16f) else Cyan.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    tint = if (selectedIsRu) Gold else Cyan,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Teal,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun Emblem(
    size: Dp,
    status: Status,
    onClick: () -> Unit,
) {
    val glow by animateColorAsState(
        targetValue = statusColor(status),
        animationSpec = tween(550),
        label = "emblemGlow",
    )
    val speed = if (status == Status.Starting || status == Status.Stopping) 2.2f else 1f
    val clock = rememberAnimationClock { speed }
    val selectedAlpha = if (status == Status.Started) 1f else 0.72f
    val Gold = LocalAshPalette.current.gold
    val Teal = LocalAshPalette.current.accent
    val Cyan = LocalAshPalette.current.cyan
    val SurfaceVariantTone = LocalAshPalette.current.surfaceVariant
    val BgBottom = LocalAshPalette.current.bgBottom

    Canvas(
        modifier =
        Modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val base = min(this.size.width, this.size.height) / 2f
        val t = clock.value

        // Outer atmosphere
        drawCircle(
            brush =
            Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.18f * selectedAlpha), Color.Transparent),
                center = center,
                radius = base * 0.99f,
            ),
            radius = base * 0.99f,
            center = center,
        )

        // Outer dashed gold ring
        val dashRadius = base * 0.97f
        for (i in 0 until 24) {
            drawArc(
                color = Gold.copy(alpha = 0.55f),
                startAngle = i * 15f + t * 4f,
                sweepAngle = 8f,
                useCenter = false,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                topLeft = Offset(center.x - dashRadius, center.y - dashRadius),
                size = Size(dashRadius * 2, dashRadius * 2),
            )
        }

        // Thin teal ring
        drawCircle(
            color = Teal.copy(alpha = 0.28f),
            radius = base * 0.91f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        // Tick ring
        for (i in 0 until 60) {
            val angle = (i * 6f + t * 2f) * PI.toFloat() / 180f
            val long = i % 5 == 0
            val inner = base * if (long) 0.855f else 0.87f
            val outer = base * 0.905f
            drawLine(
                color = if (long) Gold.copy(alpha = 0.7f) else Teal.copy(alpha = 0.35f),
                start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                strokeWidth = if (long) 1.6.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Circuit ring (counter rotation)
        rotate(degrees = -t * 9f, pivot = center) {
            val circuitRadius = base * 0.79f
            for (i in 0 until 16) {
                val angle = i * 22.5f * PI.toFloat() / 180f
                val inner = circuitRadius * 0.9f
                val outer = circuitRadius
                val start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner)
                val end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer)
                drawLine(
                    color = Teal.copy(alpha = 0.45f),
                    start = start,
                    end = end,
                    strokeWidth = 1.2.dp.toPx(),
                )
                drawCircle(
                    color = Teal.copy(alpha = 0.8f),
                    radius = 1.8.dp.toPx(),
                    center = end,
                )
            }
            drawCircle(
                color = Gold.copy(alpha = 0.35f),
                radius = circuitRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        // Ornamental star ring
        rotate(degrees = t * 5f, pivot = center) {
            val starRadius = base * 0.7f
            drawPath(
                path = starPath(center, starRadius, starRadius * 0.84f, 8),
                color = Gold.copy(alpha = 0.4f),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            drawCircle(
                color = Teal.copy(alpha = 0.4f),
                radius = starRadius * 0.92f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        // Inner decorative ring
        drawCircle(
            color = Teal.copy(alpha = 0.45f),
            radius = base * 0.56f,
            center = center,
            style = Stroke(width = 1.3.dp.toPx()),
        )
        for (i in 0 until 12) {
            val angle = (i * 30f - t * 7f) * PI.toFloat() / 180f
            drawCircle(
                color = Gold.copy(alpha = 0.45f),
                radius = 2.dp.toPx(),
                center = Offset(
                    center.x + cos(angle) * base * 0.56f,
                    center.y + sin(angle) * base * 0.56f,
                ),
            )
        }

        // Core halo вЂ” state color spills outside the button, 2x larger
        val coreRadius = base * 0.4f
        drawCircle(
            brush =
            Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.5f), glow.copy(alpha = 0.2f), Color.Transparent),
                center = center,
                radius = coreRadius * 1.8f,
            ),
            radius = coreRadius * 1.8f,
            center = center,
        )

        // Core base
        drawCircle(
            brush =
            Brush.radialGradient(
                colors = listOf(SurfaceVariantTone, BgBottom),
                center = Offset(center.x, center.y - coreRadius * 0.35f),
                radius = coreRadius * 1.3f,
            ),
            radius = coreRadius,
            center = center,
        )

        // State sphere вЂ” fills the whole button so on/off is clearly visible
        drawCircle(
            brush =
            Brush.radialGradient(
                0f to glow.copy(alpha = 0.95f),
                0.55f to glow.copy(alpha = 0.55f),
                1f to glow.copy(alpha = 0.16f),
                center = Offset(center.x, center.y - coreRadius * 0.2f),
                radius = coreRadius * 1.05f,
            ),
            radius = coreRadius,
            center = center,
        )

        // Gold border
        drawCircle(
            brush =
            Brush.sweepGradient(
                colors = listOf(Gold, Teal.copy(alpha = 0.8f), Gold),
            ),
            radius = coreRadius,
            center = center,
            style = Stroke(width = 2.5.dp.toPx()),
        )

        // Orbits around the core
        drawOrbit(center, base, t, angle = 18f, aFactor = 0.52f, bFactor = 0.2f, speed = 1.1f, color = Cyan)
        drawOrbit(center, base, t, angle = -24f, aFactor = 0.46f, bFactor = 0.17f, speed = -1.5f, color = Teal)
        drawOrbit(center, base, t, angle = 6f, aFactor = 0.38f, bFactor = 0.13f, speed = 2.0f, color = Cyan)

        // Power icon
        drawPowerIcon(center, base * 0.16f, glow)
    }
}

private fun DrawScope.drawOrbit(
    center: Offset,
    base: Float,
    t: Float,
    angle: Float,
    aFactor: Float,
    bFactor: Float,
    speed: Float,
    color: Color,
) {
    val a = base * aFactor
    val b = base * bFactor
    val rad = angle * PI.toFloat() / 180f

    rotate(degrees = angle, pivot = center) {
        drawOval(
            color = color.copy(alpha = 0.35f),
            topLeft = Offset(center.x - a, center.y - b),
            size = Size(a * 2, b * 2),
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }

    for (i in 0 until 2) {
        val theta = t * speed + i * PI.toFloat()
        val px = a * cos(theta)
        val py = b * sin(theta)
        val x = center.x + px * cos(rad) - py * sin(rad)
        val y = center.y + px * sin(rad) + py * cos(rad)
        val dot = Offset(x, y)
        drawCircle(
            brush =
            Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.8f), Color.Transparent),
                center = dot,
                radius = 9.dp.toPx(),
            ),
            radius = 9.dp.toPx(),
            center = dot,
        )
        drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 1.8.dp.toPx(), center = dot)
    }
}

private fun DrawScope.drawPowerIcon(center: Offset, radius: Float, glow: Color) {
    drawCircle(
        brush =
        Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.35f), Color.Transparent),
            center = center,
            radius = radius * 2.1f,
        ),
        radius = radius * 2.1f,
        center = center,
    )
    drawArc(
        color = Color.White.copy(alpha = 0.95f),
        startAngle = -58f,
        sweepAngle = 296f,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(width = radius * 0.22f, cap = StrokeCap.Round),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.95f),
        start = Offset(center.x, center.y - radius * 1.28f),
        end = Offset(center.x, center.y - radius * 0.12f),
        strokeWidth = radius * 0.22f,
        cap = StrokeCap.Round,
    )
}

private fun starPath(center: Offset, outer: Float, inner: Float, points: Int): Path {
    val path = Path()
    val step = PI.toFloat() / points
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outer else inner
        val angle = -PI.toFloat() / 2f + i * step
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private data class Particle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
)

@Composable
private fun AnimatedBackground() {
    val clock = rememberAnimationClock { 1f }
    val Gold = LocalAshPalette.current.gold
    val Teal = LocalAshPalette.current.accent
    val Cyan = LocalAshPalette.current.cyan
    val particles = remember {
        val random = Random(17)
        List(52) {
            Particle(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radius = 0.7f + random.nextFloat() * 2.1f,
                speed = 0.15f + random.nextFloat() * 0.5f,
                phase = random.nextFloat() * 6.28f,
            )
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = clock.value
        val step = 54.dp.toPx()

        // Faint technical grid
        var x = 0f
        while (x < size.width) {
            drawLine(
                color = Teal.copy(alpha = 0.035f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f,
            )
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = Teal.copy(alpha = 0.03f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
            y += step
        }

        // Soft color clouds
        drawCircle(
            brush =
            Brush.radialGradient(
                colors = listOf(Teal.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.9f, size.height * 0.12f),
                radius = size.width * 0.75f,
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * 0.9f, size.height * 0.12f),
        )
        drawCircle(
            brush =
            Brush.radialGradient(
                colors = listOf(Gold.copy(alpha = 0.06f), Color.Transparent),
                center = Offset(size.width * 0.1f, size.height * 0.55f),
                radius = size.width * 0.7f,
            ),
            radius = size.width * 0.7f,
            center = Offset(size.width * 0.1f, size.height * 0.55f),
        )
        drawCircle(
            brush =
            Brush.radialGradient(
                colors = listOf(Cyan.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.95f),
                radius = size.width * 0.65f,
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.15f, size.height * 0.95f),
        )

        // Twinkling dots / snow
        particles.forEach { particle ->
            val drift = sin(t * 0.35f + particle.phase) * 9.dp.toPx()
            val px = particle.x * size.width + drift
            val py = ((particle.y + t * particle.speed * 0.006f) % 1f) * size.height
            val twinkle = 0.35f + 0.4f * (0.5f + 0.5f * sin(t * 1.7f + particle.phase))
            drawCircle(
                color = Teal.copy(alpha = twinkle * 0.5f),
                radius = particle.radius.dp.toPx(),
                center = Offset(px, py),
            )
            if (particle.radius > 2.2f) {
                drawCircle(
                    brush =
                    Brush.radialGradient(
                        colors = listOf(Teal.copy(alpha = twinkle * 0.22f), Color.Transparent),
                        center = Offset(px, py),
                        radius = 7.dp.toPx(),
                    ),
                    radius = 7.dp.toPx(),
                    center = Offset(px, py),
                )
            }
        }
    }
}

@Composable
private fun rememberAnimationClock(speed: () -> Float): State<Float> {
    val state = remember { mutableFloatStateOf(0f) }
    val currentSpeed by rememberUpdatedState(speed)
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    state.floatValue += dt * currentSpeed()
                }
                last = now
            }
        }
    }
    return state
}

/** Р”Р°С‚Р° РѕРєРѕРЅС‡Р°РЅРёСЏ РїРѕРґРїРёСЃРєРё РґР»СЏ РЅР°РїРѕРјРёРЅР°РЅРёР№. */
private fun formatExpiryDate(timestampSeconds: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(timestampSeconds * 1000))

