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
 * Bendras automatiškai prisitaikantis skaičių / sumų / procentų komponentas:
 * - Visada vienoje eilutėje (`maxLines = 1`, `softWrap = false`) su `fontFeatureSettings = "tnum"`.
 * - Jei tekstas netelpa į plotį (`didOverflowWidth`), automatiškai mažina šriftą po `0.9f`
 *   iki saugios `minFontSize = 11.sp` ribos, kol idealiai telpa be nukirpimo ir lūžimo.
 */
@Composable
fun AutoResizeAmountText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    minFontSize: TextUnit = 11.sp
) {
    val initialFontSize = remember(style.fontSize) {
        if (style.fontSize.isSpecified) style.fontSize else 14.sp
    }
    var scaledFontSize by remember(text, initialFontSize) { mutableStateOf(initialFontSize) }
    var readyToDraw by remember(text, initialFontSize) { mutableStateOf(false) }

    val effectiveStyle = style.copy(
        fontSize = scaledFontSize,
        fontFeatureSettings = "tnum"
    )

    Text(
        text = text,
        color = color,
        style = effectiveStyle,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if (result.didOverflowWidth && scaledFontSize > minFontSize) {
                val nextValue = (scaledFontSize.value * 0.9f).coerceAtLeast(minFontSize.value)
                if (nextValue < scaledFontSize.value - 0.05f) {
                    scaledFontSize = nextValue.sp
                } else {
                    scaledFontSize = minFontSize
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
