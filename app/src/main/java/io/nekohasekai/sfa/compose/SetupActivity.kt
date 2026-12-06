package io.nekohasekai.sfa.compose

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.Theme
import io.nekohasekai.sfa.database.Profile
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.TypedProfile
import io.nekohasekai.sfa.utils.HTTPClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

/**
 * Первый запуск: пользователь вставляет ссылку-подписку, приложение создаёт
 * два Remote-профиля — «В России» и «За границей» — и открывает главный экран.
 * Если профили уже есть, сразу переходим в MainActivity.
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
                    SetupScreen(onSubmit = { token -> createProfiles(token) }, onDone = ::openMain)
                }
            }
        }
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private suspend fun createProfiles(token: String) = withContext(Dispatchers.IO) {
        val base = BuildConfig.SUB_BASE.trimEnd('/')
        // world создаём первым, ru — последним, чтобы выбранным остался «В России»
        val modes = listOf("world" to "За границей", "ru" to "В России")

        for ((mode, name) in modes) {
            val url = "$base/mode/$mode/$token"
            val content = HTTPClient().use { it.getString(url) }
            Libbox.checkConfig(content)

            val typed = TypedProfile().apply {
                type = TypedProfile.Type.Remote
                remoteURL = url
                autoUpdate = true
                autoUpdateInterval = 720
                lastUpdated = Date()
            }
            val profile = Profile(name = name, typed = typed).apply {
                userOrder = ProfileManager.nextOrder()
            }
            val fileId = ProfileManager.nextFileID()
            val dir = File(filesDir, "configs").also { it.mkdirs() }
            val file = File(dir, "$fileId.json")
            typed.path = file.path
            file.writeText(content)
            ProfileManager.create(profile, andSelect = true)
        }
    }

    companion object {
        /** Достаёт токен из ссылки вида /sub/<token>, /mode/ru/<token> или голого токена. */
        fun parseToken(input: String): String? {
            val cleaned = input.trim().trim('"').trim()
            if (cleaned.isEmpty()) return null
            if (!cleaned.contains('/')) return cleaned.takeIf { it.length >= 8 }

            val path = cleaned.substringBefore('?').substringBefore('#').trimEnd('/')
            val segments = path.split('/').filter { it.isNotBlank() }
            val index = segments.indexOfLast { it == "sub" || it == "mode" }
            if (index >= 0) {
                val next = segments.getOrNull(index + 1)
                if (next != null && next != "ru" && next != "world") return next
                return segments.getOrNull(index + 2)
            }
            return segments.lastOrNull()?.takeIf { it != "sing-box" }
        }
    }
}

@androidx.compose.runtime.Composable
private fun SetupScreen(
    onSubmit: suspend (String) -> Unit,
    onDone: () -> Unit,
) {
    var link by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val teal = Color(0xFF35E0C0)
    val gold = Color(0xFFE9C46A)
    val muted = Color(0xFF9FC4B8)
    val fieldBackground = Color(0xFF0A241E)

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
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(112.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "AshVPN",
                color = gold,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 6.sp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Вставьте ссылку-подписку, которую вам выдали",
                color = muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))
            OutlinedTextField(
                value = link,
                onValueChange = {
                    link = it
                    error = null
                },
                label = { Text("Ссылка-подписка") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = teal,
                    unfocusedBorderColor = teal.copy(alpha = 0.35f),
                    focusedLabelColor = teal,
                    unfocusedLabelColor = muted,
                    cursorColor = teal,
                    focusedContainerColor = fieldBackground,
                    unfocusedContainerColor = fieldBackground,
                ),
            )
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Color(0xFFFF7A86), fontSize = 13.sp)
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val token = SetupActivity.parseToken(link)
                    if (token == null) {
                        error = "Ссылка выглядит неверно"
                        return@Button
                    }
                    loading = true
                    scope.launch {
                        try {
                            onSubmit(token)
                            onDone()
                        } catch (e: Exception) {
                            error = e.message ?: "Не удалось подключиться"
                            loading = false
                        }
                    }
                },
                enabled = !loading,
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
                    text = if (loading) "Подключаем…" else "Подключить",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Подписка выдаётся индивидуально. Данные не передаются третьим лицам.",
                color = Color(0xFF6F8F85),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
