package lt.cekiukas.app.ui.components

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
 * - Visada 1 eilutėje (`maxLines = 1`, `softWrap = false`, `overflow = TextOverflow.Visible`, `tnum`).
 * - Jei `didOverflowWidth == true`, automatiškai mažina šriftą po `0.9f` iki `minFontSize` (`10.sp`),
 *   kol tekstas idealiai telpa į jam skirtą plotį be nukirpimo ir lūžimo.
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
    var currentFontSize by remember(text, maxFontSize) { mutableStateOf(maxFontSize) }
    var readyToDraw by remember(text, maxFontSize) { mutableStateOf(false) }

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
        overflow = TextOverflow.Visible,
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
        modifier = modifier.drawWithContent {
            if (readyToDraw) {
                drawContent()
            }
        }
    )
}
