package lt.cekiukas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings

/**
 * Paprastas, aiškus analizės progresas be techninių modelių kodų:
 * „Analizuojamas čekis… 3 s“ arba „Dar akimirką, tikslinami duomenys…“.
 */
@Composable
fun AnalyzingOverlay(
    stageMessage: String = "Analizuojamas čekis…",
    elapsedSeconds: Int = 0
) {
    val strings = LocalAppStrings.current
    val isRetryNote = stageMessage.startsWith("Dar akimirką")
    val headline = when {
        isRetryNote -> stageMessage
        elapsedSeconds > 0 -> "${strings.analyzingTitle} $elapsedSeconds s"
        else -> strings.analyzingTitle
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        ForestCard(modifier = Modifier.width(280.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = ForestColors.Mint)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.analyzingDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary,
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
                    Icon(Icons.Default.ScheduleSend, contentDescription = null, modifier = Modifier.size(18.dp))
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
