package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.data.local.AiProvider
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.theme.ForestColors

/**
 * 3 žingsnių pradinis vedlys (Onboarding), rodomas tik pirmą kartą paleidus „Čekiuką“.
 * Pilnai pritaikytas Edge-to-Edge sisteminėms juostoms (statusBarsPadding + navigationBarsPadding).
 */
@Composable
fun OnboardingScreen(
    selectedProvider: AiProvider,
    apiKeysByProvider: Map<AiProvider, String>,
    onSelectProvider: (AiProvider) -> Unit,
    onSaveApiKey: (AiProvider, String) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var keyInput by remember(selectedProvider, apiKeysByProvider[selectedProvider]) {
        mutableStateOf(apiKeysByProvider[selectedProvider].orEmpty())
    }
    var keyVisible by remember { mutableStateOf(false) }
    var keySavedNotice by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ForestColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Viršutinė eilutė: žingsnių taškeliai + Praleisti
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { idx ->
                    val isCurrent = idx == step
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (isCurrent) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (isCurrent) ForestColors.Mint else ForestColors.CardBorder)
                    )
                }
            }
            TextButton(onClick = onFinish) {
                Text(
                    text = "Praleisti",
                    color = ForestColors.TextSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Pagrindinis žingsnio turinys
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (step) {
                0 -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = ForestColors.Mint.copy(alpha = 0.16f),
                        modifier = Modifier.size(78.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = ForestColors.Mint,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Sveiki atvykę į „Čekiuką“",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Jūsų asmeninis šeimos biudžeto ir prekių kainų sekiklis.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ForestColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OnboardingFeatureRow(
                            icon = Icons.Default.CameraAlt,
                            title = "Fotografuokite arba įkelkite PDF",
                            desc = "DI per kelias sekundes atpažįsta parduotuvę, prekes, nuolaidas, tarą ir kategorijas."
                        )
                        OnboardingFeatureRow(
                            icon = Icons.Default.PieChart,
                            title = "Stebėkite išlaidas ir kainų kreives",
                            desc = "Matykite mėnesio biudžetą, infliaciją, parduotuvių krepšelį ir pigiausias prekių kainas."
                        )
                        OnboardingFeatureRow(
                            icon = Icons.Default.Lock,
                            title = "100 % privatu jūsų telefone",
                            desc = "Visi čekiai saugomi tik lokaliai jūsų įrenginyje su galimybe eksportuoti į JSON ir Excel (CSV)."
                        )
                    }
                }

                1 -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = ForestColors.Amber.copy(alpha = 0.16f),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = null,
                                tint = ForestColors.Amber,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Automatinis čekių nuskaitymas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pasirinkite DI tiekėją ir įklijuokite savo API raktą (galite praleisti ir įvesti vėliau Nustatymuose).",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    ForestCard(contentPadding = PaddingValues(14.dp)) {
                        // 3 tiekėjų piliulės
                        val pillShape = RoundedCornerShape(16.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(pillShape)
                                .background(ForestColors.Background)
                                .border(1.dp, ForestColors.CardBorder, pillShape)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AiProvider.entries.forEach { provider ->
                                val active = provider == selectedProvider
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) ForestColors.Mint else Color.Transparent)
                                        .clickable {
                                            onSelectProvider(provider)
                                            keySavedNotice = false
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = provider.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) ForestColors.OnAccent else ForestColors.TextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val (keyUrl, keyLinkLabel, keyFieldLabel) = when (selectedProvider) {
                            AiProvider.GEMINI -> Triple(
                                "https://aistudio.google.com/apikey",
                                "Gauti Gemini API raktą (Google AI Studio)",
                                "Gemini API raktas"
                            )
                            AiProvider.CHATGPT -> Triple(
                                "https://platform.openai.com/api-keys",
                                "Gauti OpenAI API raktą (platform.openai.com)",
                                "OpenAI API raktas"
                            )
                            AiProvider.CLAUDE -> Triple(
                                "https://console.anthropic.com/settings/keys",
                                "Gauti Claude API raktą (console.anthropic.com)",
                                "Anthropic (Claude) API raktas"
                            )
                        }

                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri(keyUrl) } },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = ForestColors.Mint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = keyLinkLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = ForestColors.Mint
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = keyInput,
                            onValueChange = {
                                keyInput = it
                                keySavedNotice = false
                            },
                            label = { Text(keyFieldLabel) },
                            singleLine = true,
                            visualTransformation = if (keyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { keyVisible = !keyVisible }) {
                                    Icon(
                                        imageVector = if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                if (keyInput.isNotBlank()) {
                                    onSaveApiKey(selectedProvider, keyInput.trim())
                                    keySavedNotice = true
                                }
                            },
                            enabled = keyInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestColors.Mint,
                                contentColor = ForestColors.OnAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Išsaugoti raktą", fontWeight = FontWeight.Bold)
                        }

                        if (keySavedNotice || apiKeysByProvider[selectedProvider]?.isNotBlank() == true) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = ForestColors.Mint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Raktas saugiai išsaugotas jūsų įrenginyje",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.Mint
                                )
                            }
                        }
                    }
                }

                else -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = ForestColors.Mint.copy(alpha = 0.16f),
                        modifier = Modifier.size(78.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = ForestColors.Mint,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Viskas paruošta!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = ForestColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Spauskite centrinį kameros mygtuką, kad nuskenuotumėte pirmąjį čekį, arba geltoną „+“ mygtuką greitam pajamų ir išlaidų įvedimui.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ForestColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Apatiniai navigacijos mygtukai
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (step) {
                0 -> {
                    Button(
                        onClick = { step = 1 },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Toliau", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                1 -> {
                    Button(
                        onClick = {
                            if (keyInput.isNotBlank()) {
                                onSaveApiKey(selectedProvider, keyInput.trim())
                            }
                            step = 2
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Toliau", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = onFinish,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Praleisti – vesiu ranka", color = ForestColors.TextPrimary)
                    }
                }
                else -> {
                    Button(
                        onClick = onFinish,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestColors.Mint,
                            contentColor = ForestColors.OnAccent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Pradėti naudotis", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onFinish,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Praleisti – vesiu ranka", color = ForestColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    desc: String
) {
    ForestCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ForestColors.Mint.copy(alpha = 0.14f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = ForestColors.Mint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
            }
        }
    }
}
