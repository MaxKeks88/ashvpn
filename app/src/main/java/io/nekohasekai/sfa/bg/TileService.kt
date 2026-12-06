package io.nekohasekai.sfa.bg

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.EXTRA_START_VPN
import io.nekohasekai.sfa.compose.MainActivity
import io.nekohasekai.sfa.constant.Status

@RequiresApi(24)
class TileService :
    TileService(),
    ServiceConnection.Callback {
    private val connection = ServiceConnection(this, this)

    override fun onServiceStatusChanged(status: Status) {
        updateTile(status)
    }

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.label = getString(R.string.app_name)
        connection.connect()
        updateTile(connection.status)
    }

    override fun onStopListening() {
        connection.disconnect()
        super.onStopListening()
    }

    private fun updateTile(status: Status) {
        qsTile?.apply {
            state =
                when (status) {
                    Status.Started -> Tile.STATE_ACTIVE
                    Status.Stopped -> Tile.STATE_INACTIVE
                    else -> Tile.STATE_UNAVAILABLE
                }
            icon =
                Icon.createWithResource(
                    this@TileService,
                    if (status == Status.Started) {
                        R.drawable.ic_qs_shield_on
                    } else {
                        R.drawable.ic_qs_shield
                    },
                )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle =
                    when (status) {
                        Status.Started -> "Включено"
                        Status.Stopped -> "Отключено"
                        else -> "Подключение…"
                    }
            }
            updateTile()
        }
    }

    override fun onClick() {
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (keyguardManager.isKeyguardLocked) {
            unlockAndRun {
                toggleService()
            }
        } else {
            toggleService()
        }
    }

    private fun toggleService() {
        // Без разрешения VPN плитка не может запустить сервис — открываем приложение,
        // оно покажет системный запрос согласия и сразу начнёт подключение.
        if (runCatching { VpnService.prepare(this) }.getOrNull() != null) {
            openAppForConsent()
            return
        }
        when (connection.status) {
            Status.Stopped -> BoxService.start()
            Status.Started -> BoxService.stop()
            else -> {}
        }
    }

    /**
     * Запуск Activity из плитки. Обычный startActivity на Android 14+ блокируется
     * (background activity launch), поэтому используем startActivityAndCollapse.
     */
    private fun openAppForConsent() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_START_VPN, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
