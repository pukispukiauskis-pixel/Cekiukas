package lt.cekiukas.app.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * Garantuotai prisitaikantis skaičių, sumų ir procentų komponentas:
 * - Visada 1 eilutėje (`maxLines = 1`, `softWrap = false`, `tnum`).
 * - Jei `didOverflowWidth == true`, automatiškai mažina šriftą po `0.9f` iki `minFontSize` (`10.sp`),
 *   perskaičiuodamas pasikeitus tekstui ar prieinamam pločiui (`maxWidth`).
 * - Pasiekus `minFontSize`, naudoja `TextOverflow.Ellipsis`, kad niekada neužlietų gretimų elementų.
 */
@Composable
fun AutoResizeAmountText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxFontSize: TextUnit = if (style.fontSize.isSpecified) style.fontSize else 14.sp,
    minFontSize: TextUnit = 10.sp
) {
    BoxWithConstraints(modifier = modifier) {
        val availableWidth = maxWidth
        var currentFontSize by remember(text, maxFontSize, availableWidth) { mutableStateOf(maxFontSize) }
        var readyToDraw by remember(text, maxFontSize, availableWidth) { mutableStateOf(false) }
        val atMinSize = currentFontSize <= minFontSize

        Text(
            text = text,
            color = color,
            style = style.copy(
                fontSize = currentFontSize,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = fontWeight,
            textAlign = textAlign,
            maxLines = 1,
            softWrap = false,
            overflow = if (atMinSize) TextOverflow.Ellipsis else TextOverflow.Clip,
            onTextLayout = { result ->
                if (result.didOverflowWidth && currentFontSize > minFontSize) {
                    val nextValue = (currentFontSize.value * 0.9f).coerceAtLeast(minFontSize.value)
                    if (nextValue < currentFontSize.value - 0.05f) {
                        currentFontSize = nextValue.sp
                    } else {
                        currentFontSize = minFontSize
                        readyToDraw = true
                    }
                } else {
                    readyToDraw = true
                }
            },
            modifier = (if (constraints.hasFixedWidth && (textAlign == TextAlign.Center || textAlign == TextAlign.End)) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
            }).drawWithContent {
                if (readyToDraw) {
                    drawContent()
                }
            }
        )
    }
}
