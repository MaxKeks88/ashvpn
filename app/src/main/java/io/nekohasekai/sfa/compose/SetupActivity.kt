package io.nekohasekai.sfa.compose

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon as AndroidIcon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.ash.AshActivation
import io.nekohasekai.sfa.ash.AshKeyApi
import io.nekohasekai.sfa.compose.screen.key.KeyOnboardingScreen
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.theme.Theme
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.database.ProfileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Первый запуск: пользователь вставляет ключ доступа или ссылку-подписку,
 * приложение создаёт два Remote-профиля — «В России» и «За границей» —
 * и предлагает добавить плитку VPN в шторку. Если профили уже есть, сразу
 * переходим в MainActivity.
 */
class SetupActivity : ComponentActivity() {

    private enum class SetupStage { Loading, Offer, Key, TrialUsed, Guide }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val existing = withContext(Dispatchers.IO) { ProfileManager.list() }
            if (existing.isNotEmpty()) {
                openMain()
                return@launch
            }
            setContent {
                Theme {
                    var stage by remember { mutableStateOf(SetupStage.Offer) }
                    var trialDays by remember { mutableIntStateOf(5) }
                    var busy by remember { mutableStateOf(false) }
                    var message by remember { mutableStateOf<String?>(null) }
                    var manualHint by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()
                    val context = this@SetupActivity

                    LaunchedEffect(Unit) {
                        // После переустановки подписка устройства восстанавливается
                        // без ключа; иначе предлагаем пробный период.
                        val restored = AshActivation.restoreDevice(context)
                        if (restored is AshActivation.Outcome.Success) {
                            stage = SetupStage.Guide
                        }
                        val config = AshKeyApi.trialConfig()
                        if (config != null) {
                            trialDays = config.days.coerceAtLeast(1)
                            if (!config.enabled && stage == SetupStage.Offer) {
                                stage = SetupStage.Key
                            }
                        }
                    }

                    when (stage) {
                        SetupStage.Loading -> LoadingScreen()

                        SetupStage.Offer -> TrialOfferScreen(
                            days = trialDays,
                            busy = busy,
                            message = message,
                            onStart = {
                                if (!busy) {
                                    busy = true
                                    message = null
                                    scope.launch {
                                        when (val outcome = AshActivation.startTrial(context)) {
                                            is AshActivation.Outcome.Success ->
                                                stage = SetupStage.Guide

                                            is AshActivation.Outcome.Failed -> {
                                                if (outcome.code == "trial_used") {
                                                    stage = SetupStage.TrialUsed
                                                } else {
                                                    message = outcome.message
                                                }
                                            }
                                        }
                                        busy = false
                                    }
                                }
                            },
                            onKey = { stage = SetupStage.Key },
                        )

                        SetupStage.Key -> KeyOnboardingScreen(
                            onActivated = { stage = SetupStage.Guide },
                        )

                        SetupStage.TrialUsed -> TrialUsedScreen(
                            onKey = { stage = SetupStage.Key },
                            onBot = { openSupportBot() },
                        )

                        SetupStage.Guide -> TileGuideScreen(
                            manualHint = manualHint,
                            onAdd = {
                                if (!requestAddTile()) manualHint = true
                            },
                            onSkip = ::openMain,
                        )
                    }
                }
            }
        }
    }

    private fun openSupportBot() {
        runCatching {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/LinkPath_Support_bot"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    /**
     * На Android 13+ показывает системный диалог «Добавить в панель быстрых настроек?».
     * На более старых версиях публичного API нет — возвращаем false и показываем подсказку.
     */
    private fun requestAddTile(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return runCatching {
            val statusBarManager = getSystemService(StatusBarManager::class.java)
            val component = ComponentName(this, io.nekohasekai.sfa.bg.TileService::class.java)
            val icon = AndroidIcon.createWithResource(this, R.drawable.ic_qs_shield)
            statusBarManager.requestAddTileService(
                component,
                "LinkPath",
                icon,
                mainExecutor,
            ) { openMain() }
        }.isSuccess
    }
}

@Composable
private fun LoadingScreen() {
    val palette = LocalAshPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.bgTop, palette.bgMid, palette.bgBottom)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = palette.accent)
    }
}

@Composable
private fun TrialOfferScreen(
    days: Int,
    busy: Boolean,
    message: String?,
    onStart: () -> Unit,
    onKey: () -> Unit,
) {
    val palette = LocalAshPalette.current
    val insets = LocalScaffoldPadding.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.bgTop, palette.bgMid, palette.bgBottom)),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = insets.calculateTopPadding() + 28.dp)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .size(128.dp)
                    .background(palette.accentContainer.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$days",
                        color = palette.accent,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "дней",
                        color = palette.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "$days дней бесплатно",
                color = palette.textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Полный доступ к VPN без карты и регистрации. " +
                    "Пробный период даётся один раз на устройство.",
                color = palette.textMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            TrialBullet("Работает на мобильном интернете")
            TrialBullet("Без ограничений по сайтам")
            TrialBullet("После окончания — ключ из бота")
            message?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = it,
                    color = palette.gold,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onStart,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = palette.onAccent,
                    )
                } else {
                    Text(
                        "Попробовать бесплатно",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onKey, enabled = !busy) {
                Text("У меня есть ключ", color = palette.textMuted)
            }
        }
    }
}

@Composable
private fun TrialBullet(text: String) {
    val palette = LocalAshPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(palette.accent),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = palette.textPrimary, fontSize = 13.sp)
    }
}

@Composable
private fun TrialUsedScreen(
    onKey: () -> Unit,
    onBot: () -> Unit,
) {
    val palette = LocalAshPalette.current
    val insets = LocalScaffoldPadding.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.bgTop, palette.bgMid, palette.bgBottom)),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = insets.calculateTopPadding() + 28.dp)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .background(palette.accentContainer.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.VpnKey,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(52.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Пробный период уже использован",
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "На этом устройстве бесплатный период уже был. " +
                    "Оформите подписку в боте — ключ активируется здесь.",
                color = palette.textMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onKey,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                Text("Ввести ключ", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onBot) {
                Text("Получить ключ в боте", color = palette.textMuted)
            }
        }
    }
}

@Composable
private fun TileGuideScreen(
    manualHint: Boolean,
    onAdd: () -> Unit,
    onSkip: () -> Unit,
) {
    val teal = Color(0xFF35E0C0)
    val gold = Color(0xFFE9C46A)
    val muted = Color(0xFF9FC4B8)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF031C18), Color(0xFF07362B), Color(0xFF020D0B)),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_qs_shield_on),
                contentDescription = null,
                tint = teal,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "Добавить в шторку?",
                color = gold,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Плитка LinkPath в панели быстрых настроек — включайте и выключайте VPN одним касанием, не открывая приложение.",
                color = muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            QuickSettingsPreview()
            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GuideBullet("Включение и выключение одним касанием")
                GuideBullet("Видно состояние: включено или отключено")
                GuideBullet("Долгое нажатие открывает приложение")
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (manualHint) {
                    "Откройте шторку, нажмите «Изменить» и перетащите LinkPath в панель."
                } else {
                    "Android покажет системное подтверждение — приложение не может добавить плитку без вашего согласия."
                },
                color = if (manualHint) gold else Color(0xFF6F8F85),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = if (manualHint) onSkip else onAdd,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = teal,
                    contentColor = Color(0xFF04120F),
                ),
            ) {
                Text(
                    if (manualHint) "Понятно" else "Добавить в шторку",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onSkip) {
                Text("Не сейчас", color = muted)
            }
        }
    }
}

@Composable
private fun GuideBullet(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Color(0xFF35E0C0)),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color(0xFFCFE9E0), fontSize = 13.sp)
    }
}

/** Мини-макет панели быстрых настроек с подсвеченной плиткой LinkPath. */
@Composable
private fun QuickSettingsPreview() {
    val teal = Color(0xFF35E0C0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0B1F1B), RoundedCornerShape(22.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { col ->
                    val isVpn = row == 0 && col == 0
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isVpn) Color(0xFF12483C) else Color(0xFF14211D))
                            .then(
                                if (isVpn) {
                                    Modifier.border(
                                        1.dp,
                                        teal.copy(alpha = 0.8f),
                                        RoundedCornerShape(14.dp),
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isVpn) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_qs_shield_on),
                                    contentDescription = null,
                                    tint = teal,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    "LinkPath",
                                    color = teal,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF26332E)),
                            )
                        }
                    }
                }
            }
        }
    }
}
