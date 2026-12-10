package io.nekohasekai.sfa.compose.screen.key

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import io.nekohasekai.sfa.ash.AshKey

/**
 * Показывает ключ как ASH-XXXX-XXXX-XXXX, не меняя сам введённый текст.
 * Так курсор и удаление работают предсказуемо при любом способе ввода.
 */
class AshKeyVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val display = buildString {
            raw.forEachIndexed { index, char ->
                if (index == 3 || (index > 3 && (index - 3) % 4 == 0)) append('-')
                append(char)
            }
        }

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, raw.length)
                return clamped + AshKey.dashesBefore(clamped)
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, display.length)
                var dashes = 0
                for (index in 0 until clamped) {
                    if (display[index] == '-') dashes++
                }
                return (clamped - dashes).coerceIn(0, raw.length)
            }
        }

        return TransformedText(AnnotatedString(display), mapping)
    }
}
