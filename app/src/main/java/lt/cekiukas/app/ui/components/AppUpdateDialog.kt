package lt.cekiukas.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import lt.cekiukas.app.ui.AppUpdateUiState
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import java.util.Locale

@Composable
fun AppUpdateDialog(
    state: AppUpdateUiState,
    onDismiss: () -> Unit,
    onUpdateClick: () -> Unit
) {
    val release = state.availableRelease ?: return
    val strings = LocalAppStrings.current

    Dialog(
        onDismissRequest = { if (!state.isDownloading) onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = !state.isDownloading)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ForestColors.Card,
            border = BorderStroke(1.dp, ForestColors.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = ForestColors.Mint,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Yra nauja versija v${release.versionName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = ForestColors.TextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ForestColors.TextSecondary
                    )
                }

                if (state.isDownloading) {
                    Spacer(modifier = Modifier.height(16.dp))
                    val progress = state.downloadProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = ForestColors.Mint,
                            trackColor = ForestColors.CardBorder,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = ForestColors.Mint,
                            trackColor = ForestColors.CardBorder
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val downloadedMb = state.downloadedBytes / (1024.0 * 1024.0)
                    val totalMb = state.totalBytes / (1024.0 * 1024.0)
                    val progressLabel = if (state.totalBytes > 0L) {
                        String.format(
                            Locale.forLanguageTag("lt-LT"),
                            "Siunčiama… %.1f / %.1f MB",
                            downloadedMb,
                            totalMb
                        )
                    } else {
                        String.format(Locale.forLanguageTag("lt-LT"), "Siunčiama… %.1f MB", downloadedMb)
                    }
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.Mint
                    )
                }

                if (state.needsInstallPermission) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Norint tęsti diegimą, suteikite leidimą diegti programėles iš šio šaltinio ir paspauskite „Atnaujinti“ dar kartą.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.Amber
                    )
                }

                state.errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.Coral
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !state.isDownloading
                    ) {
                        Text(strings.later, color = ForestColors.TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onUpdateClick,
                        enabled = !state.isDownloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.downloadedApkFile != null) strings.install else strings.update,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
