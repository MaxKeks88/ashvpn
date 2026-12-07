package io.nekohasekai.sfa.compose.screen.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Общее состояние обновления: главный экран и настройки показывают одно и то же.
 */
object AshUpdateState {
    var available: AshUpdate? by mutableStateOf(null)
}
