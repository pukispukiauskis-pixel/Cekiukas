package lt.cekiukas.app.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings

private val LIVE_SCAN_PHRASES = listOf(
    "Nuskaitomas čekis…",
    "Atpažįstamos prekės ir nuolaidos…",
    "Tikrinama tara ir sumos…"
)

/**
 * „Gyvas“ skenavimo ekranas:
 * - Centre rodoma lengvai pritemdyta čekio miniatiūra (arba PDF dokumento piktograma),
 *   per kurią sklandžiai aukštyn-žemyn slenka mėtinė skenavimo linija.
 * - Apačioje kas ~1,5 s sklandžiai keičiasi būsenos frazės.
 */
@Composable
fun AnalyzingOverlay(
    stageMessage: String = "Analizuojamas čekis…",
    elapsedSeconds: Int = 0,
    previewUri: Uri? = null,
    isPdf: Boolean = false
) {
    val isRetryNote = stageMessage.startsWith("Dar akimirką")
    var phraseIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_500L)
            phraseIndex = (phraseIndex + 1) % LIVE_SCAN_PHRASES.size
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "liveReceiptScan")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanLineProgress"
    )

    val mintColor = ForestColors.Mint
    val currentPhrase = if (isRetryNote) stageMessage else LIVE_SCAN_PHRASES[phraseIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        ForestCard(
            modifier = Modifier.width(292.dp),
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Miniatiūra / PDF dokumentas su slenkančia mėtine skenavimo linija
                val previewShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .width(164.dp)
                        .height(206.dp)
                        .clip(previewShape)
                        .background(ForestColors.Background)
                        .border(1.5.dp, ForestColors.Mint.copy(alpha = 0.55f), previewShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isPdf && previewUri != null) {
                        AsyncImage(
                            model = previewUri,
                            contentDescription = "Skenuojamas čekis",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.34f))
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "PDF čekis",
                                tint = ForestColors.Mint.copy(alpha = 0.85f),
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "PDF čekis",
                                style = MaterialTheme.typography.labelMedium,
                                color = ForestColors.TextSecondary
                            )
                        }
                    }

                    // Slenkanti mėtinė lazerio skenavimo linija su švytėjimo šleifu
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val padY = 12.dp.toPx()
                        val lineY = padY + (size.height - padY * 2f) * scanProgress
                        val glowH = 26.dp.toPx()

                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    mintColor.copy(alpha = 0.32f),
                                    Color.Transparent
                                ),
                                startY = (lineY - glowH / 2f).coerceAtLeast(0f),
                                endY = (lineY + glowH / 2f).coerceAtMost(size.height)
                            ),
                            topLeft = Offset(0f, (lineY - glowH / 2f).coerceAtLeast(0f)),
                            size = Size(size.width, glowH)
                        )

                        drawLine(
                            color = mintColor,
                            start = Offset(6.dp.toPx(), lineY),
                            end = Offset(size.width - 6.dp.toPx(), lineY),
                            strokeWidth = 2.6.dp.toPx()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                AnimatedContent(
                    targetState = currentPhrase,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(220)) },
                    label = "liveScanPhrase"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ForestColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (elapsedSeconds > 0) "Analizuojama · $elapsedSeconds s" else "Ruošiami duomenys…",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.Mint,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Aiškus žmogiškas klaidos langas su mygtuku „Bandyti dar kartą“, kad nereikėtų vėl fotografuoti čekio. */
@Composable
fun ScanErrorDialog(
    message: String,
    isMissingApiKey: Boolean,
    isNetworkError: Boolean,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onSaveToQueue: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onManualEntry: () -> Unit
) {
    val strings = LocalAppStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.scanErrorTitle) },
        text = { Text(message) },
        confirmButton = {
            if (isMissingApiKey) {
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Mint,
                        contentColor = ForestColors.OnAccent
                    )
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.openSettingsBtn)
                }
            } else if (isNetworkError && canRetry) {
                Button(
                    onClick = onSaveToQueue,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Amber,
                        contentColor = ForestColors.OnAccent
                    )
                ) {
                    Icon(Icons.AutoMirrored.Filled.ScheduleSend, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Išsaugoti į eilę")
                }
            } else if (canRetry) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestColors.Mint,
                        contentColor = ForestColors.OnAccent
                    )
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.retryBtn)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(strings.ok)
                }
            }
        },
        dismissButton = {
            if (isNetworkError && canRetry) {
                TextButton(onClick = onRetry) {
                    Text(strings.retryBtn)
                }
            } else {
                TextButton(onClick = onManualEntry) {
                    Text(strings.enterManually)
                }
            }
        }
    )
}
