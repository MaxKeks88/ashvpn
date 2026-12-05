package io.nekohasekai.sfa.compose

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.BuildConfig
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

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("AshVPN", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                "Вставьте ссылку-подписку, которую вам выдали",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = link,
                onValueChange = {
                    link = it
                    error = null
                },
                label = { Text("Ссылка-подписка") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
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
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (loading) "Подключаем…" else "Подключить")
            }
        }
    }
}
