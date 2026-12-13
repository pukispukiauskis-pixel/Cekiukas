package lt.cekiukas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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

/** Uždengia visą programėlę, kol „Gemini“ analizuoja čekį, rodydamas etapą ir sekundžių laikmatį. */
@Composable
fun AnalyzingOverlay(
    stageMessage: String = "Ruošiama nuotrauka…",
    elapsedSeconds: Int = 0
) {
    val strings = LocalAppStrings.current
    val headline = if (elapsedSeconds > 0 && stageMessage.startsWith("Analizuoja")) {
        "$stageMessage $elapsedSeconds s"
    } else {
        stageMessage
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
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ForestColors.Mint.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${strings.elapsedTimePrefix} $elapsedSeconds s",
                        style = MaterialTheme.typography.labelMedium,
                        color = ForestColors.Mint,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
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

/** Aiškus klaidos langas su HTTP kodu, modelio ID ir klaidos tekstu. */
@Composable
fun ScanErrorDialog(
    message: String,
    isMissingApiKey: Boolean,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onManualEntry: () -> Unit
) {
    val strings = LocalAppStrings.current
    val suggestSettings = isMissingApiKey ||
        message.contains("HTTP 401") ||
        message.contains("HTTP 403") ||
        message.contains("HTTP 404")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.scanErrorTitle) },
        text = { Text(message) },
        confirmButton = {
            if (suggestSettings) {
                Button(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.openSettingsBtn)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(strings.ok)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onManualEntry) {
                Text(strings.enterManually)
            }
        }
    )
}
