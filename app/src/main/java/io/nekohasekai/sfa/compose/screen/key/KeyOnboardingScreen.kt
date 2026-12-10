package io.nekohasekai.sfa.compose.screen.key

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.ash.AshActivation
import io.nekohasekai.sfa.ash.AshKey
import io.nekohasekai.sfa.compose.component.qr.QRScanSheet
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanResult
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val SUPPORT_BOT_URL = "https://t.me/ashvpn_support_bot"
private const val ACTIVATION_TIMEOUT_MS = 45_000L

/**
 * Первый запуск без ключа: вместо кнопки подключения показываем ввод ключа.
 */
@Composable
fun KeyOnboardingScreen(
    onActivated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAshPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val insets = LocalScaffoldPadding.current

    var manual by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var clipboardValue by remember { mutableStateOf<String?>(null) }
    var pendingKey by remember { mutableStateOf<String?>(null) }
    var pendingLink by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }

    fun startActivation(action: suspend () -> AshActivation.Outcome) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val outcome = withTimeoutOrNull(ACTIVATION_TIMEOUT_MS) { action() }
                    ?: AshActivation.Outcome.Failed(
                        "Сервер не отвечает. Проверьте интернет и повторите.",
                    )
                when (outcome) {
                    is AshActivation.Outcome.Success -> onActivated()
                    is AshActivation.Outcome.Failed -> error = outcome.message
                }
            } catch (e: Throwable) {
                android.util.Log.e("AshKeyUi", "activation failed", e)
                error = e.message ?: "Не удалось активировать ключ."
            } finally {
                busy = false
            }
        }
    }

    fun readClipboard() {
        error = null
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = manager?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()

        val key = AshKey.parse(text)
        when {
            key != null -> {
                clipboardValue = key
                pendingKey = key
                pendingLink = null
                manual = false
            }

            AshKey.isSubscriptionLink(text) -> {
                clipboardValue = text?.trim()
                pendingLink = text?.trim()
                pendingKey = null
                manual = false
            }

            else -> {
                clipboardValue = null
                pendingKey = null
                pendingLink = null
                manual = true
                error = "Не удалось распознать ключ в буфере. Вставьте его вручную."
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.bgTop, palette.bgMid, palette.bgBottom),
                ),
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
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .background(palette.accentContainer.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.VpnKey,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(62.dp),
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "Ключ доступа",
                color = palette.textPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Вставьте ключ доступа, который выдал бот LinkPath " +
                    "(ASH-XXXX-XXXX-XXXX), или ссылку-подписку.",
                color = palette.textMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(26.dp))

            val foundKey = pendingKey
            val foundLink = pendingLink
            if (foundKey != null || foundLink != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = if (foundKey != null) "Найден ключ" else "Найдена ссылка-подписка",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = foundKey ?: foundLink.orEmpty(),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                android.util.Log.d(
                                    "AshKeyUi",
                                    "card connect: key=${foundKey != null} link=${foundLink != null}",
                                )
                                if (foundKey != null) {
                                    startActivation {
                                        AshActivation.activateWithKey(context, foundKey)
                                    }
                                } else {
                                    startActivation {
                                        AshActivation.connectWithLink(context, foundLink.orEmpty())
                                    }
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.onAccent,
                                )
                            } else {
                                Text("Подключить", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (!manual) {
                Button(
                    onClick = { readClipboard() },
                    enabled = !busy && foundKey == null && foundLink == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null)
                    Spacer(Modifier.size(10.dp))
                    Text("Вставить из буфера", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        error = null
                        showScanner = true
                    },
                    enabled = !busy,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(
                        Icons.Filled.QrCodeScanner,
                        contentDescription = null,
                        tint = palette.textPrimary,
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        "Сканировать QR",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(8.dp))

                TextButton(
                    onClick = {
                        manual = true
                        error = null
                    },
                    enabled = !busy,
                ) {
                    Text("Ввести вручную", color = palette.textMuted)
                }
            } else {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { value ->
                        typed = if (AshKey.isSubscriptionLink(value)) {
                            value
                        } else {
                            AshKey.filterRaw(value)
                        }
                        error = null
                    },
                    label = { Text("Ключ или ссылка") },
                    placeholder = { Text("ASH-XXXX-XXXX-XXXX") },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = if (AshKey.isSubscriptionLink(typed)) {
                        VisualTransformation.None
                    } else {
                        AshKeyVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.outline,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = palette.textMuted,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            manual = false
                            typed = ""
                            error = null
                        },
                        enabled = !busy,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) {
                        Text("Назад", color = palette.textMuted)
                    }
                    Button(
                        onClick = {
                            val key = AshKey.parse(typed)
                            when {
                                key != null -> startActivation {
                                    AshActivation.activateWithKey(context, key)
                                }

                                AshKey.isSubscriptionLink(typed) -> startActivation {
                                    AshActivation.connectWithLink(context, typed)
                                }

                                else -> error =
                                    "Нужен ключ ASH-XXXX-XXXX-XXXX или ссылка-подписка."
                            }
                        },
                        enabled = !busy &&
                            (AshKey.isComplete(typed) || AshKey.isSubscriptionLink(typed)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        modifier = Modifier.weight(1.4f).height(52.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.onAccent,
                            )
                        } else {
                            Text("Активировать", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            error?.let { message ->
                Spacer(Modifier.height(14.dp))
                Text(
                    text = message,
                    color = palette.error,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(24.dp))

            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_BOT_URL))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            ) {
                Text(
                    "Нет ключа? Напишите в поддержку в Telegram",
                    color = palette.gold,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (showScanner) {
            QRScanSheet(
                onDismiss = { showScanner = false },
                onScanResult = { result ->
                    showScanner = false
                    when (result) {
                        is QRScanResult.RemoteProfile -> {
                            val link = result.uri.toString()
                            val key = AshKey.parse(link)
                            when {
                                key != null -> {
                                    pendingKey = key
                                    pendingLink = null
                                    clipboardValue = key
                                    manual = false
                                    startActivation {
                                        AshActivation.activateWithKey(context, key)
                                    }
                                }

                                AshKey.isSubscriptionLink(link) -> {
                                    pendingKey = null
                                    pendingLink = link
                                    clipboardValue = link
                                    manual = false
                                    startActivation {
                                        AshActivation.connectWithLink(context, link)
                                    }
                                }

                                else -> error =
                                    "В QR-коде нет ключа или ссылки-подписки."
                            }
                        }

                        is QRScanResult.QRSData -> error =
                            "Этот QR-код не подходит. Нужен ключ или ссылка-подписка."
                    }
                },
            )
        }
    }
}
