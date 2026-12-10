package io.nekohasekai.sfa.compose

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import io.nekohasekai.sfa.compose.screen.key.KeyOnboardingScreen
import io.nekohasekai.sfa.compose.theme.Theme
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
                    var showTileGuide by remember { mutableStateOf(false) }
                    var manualHint by remember { mutableStateOf(false) }

                    if (!showTileGuide) {
                        KeyOnboardingScreen(onActivated = { showTileGuide = true })
                    } else {
                        TileGuideScreen(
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
