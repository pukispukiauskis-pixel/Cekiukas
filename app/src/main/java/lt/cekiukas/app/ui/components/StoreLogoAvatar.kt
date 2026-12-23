package lt.cekiukas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.CachePolicy
import coil.request.ImageRequest
import lt.cekiukas.app.data.model.StoreBrand
import lt.cekiukas.app.data.model.StoreBrandResolver
import lt.cekiukas.app.ui.theme.ForestColors
import kotlin.math.abs

private val COLD_UNKNOWN_STORE_COLORS = listOf(
    Color(0xFF0E3A2F),
    Color(0xFF0B423D),
    Color(0xFF10493B),
    Color(0xFF0F3B47),
    Color(0xFF134734),
    Color(0xFF0D4D4A)
)

/**
 * Daugkartinio naudojimo parduotuvės logotipo avataras su Coil kešavimu ir offline monogramos atsarga:
 * - Atpažintam Lietuvos tinklui (`StoreBrandResolver.resolve`) parsiunčia ir diske kešuoja
 *   didelės raiškos favicon logotipą (`https://www.google.com/s2/favicons?domain=...&sz=128`).
 * - Užkrautas logotipas rodomas švelniame šviesiame matiniame apvaliame rėmelyje (`#F3F6F4`)
 *   su `4.dp` vidiniu `padding` ir subtiliu smaragdo apvadu, kad tamsūs logotipai neišnyktų tamsioje temoje.
 * - Offline / krovimosi / klaidos atveju akimirksniu rodo firminės spalvos monogramą (pvz. `M`, `IKI`, `CK`).
 * - Nežinomai parduotuvei rodo kategorijos ikoną (jei perduota) arba deterministinę smaragdo/turkio raidę.
 */
@Composable
fun StoreLogoAvatar(
    storeName: String,
    categoryIcon: ImageVector? = null,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val brand = remember(storeName) { StoreBrandResolver.resolve(storeName) }

    if (brand != null) {
        val logoUrl = remember(brand.domain) {
            "https://www.google.com/s2/favicons?domain=${brand.domain}&sz=128"
        }
        val imageRequest = remember(logoUrl, context) {
            ImageRequest.Builder(context)
                .data(logoUrl)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCacheKey("store_logo_${brand.domain}")
                .memoryCacheKey("store_logo_${brand.domain}")
                .crossfade(true)
                .build()
        }

        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = brand.canonicalName,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
            loading = {
                BrandMonogramAvatar(brand = brand, size = size)
            },
            error = {
                BrandMonogramAvatar(brand = brand, size = size)
            },
            success = {
                val scope = this
                val innerPad = if (size <= 32.dp) 3.dp else 4.dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color(0xFFF3F6F4))
                        .border(
                            width = 1.dp,
                            color = Color(0xFF10B981).copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .padding(innerPad),
                    contentAlignment = Alignment.Center
                ) {
                    scope.SubcomposeAsyncImageContent(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        )
    } else if (categoryIcon != null) {
        val isDark = ForestColors.IsDark
        val mint = ForestColors.Mint
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFF103025), Color(0xFF071610))
                        } else {
                            listOf(mint.copy(alpha = 0.16f), mint.copy(alpha = 0.08f))
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color(0xFF10B981).copy(alpha = if (isDark) 0.34f else 0.26f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIcon,
                contentDescription = storeName,
                tint = mint,
                modifier = Modifier.size(size * 0.50f)
            )
        }
    } else {
        UnknownStoreMonogramAvatar(
            storeName = storeName,
            size = size,
            modifier = modifier
        )
    }
}

@Composable
private fun BrandMonogramAvatar(
    brand: StoreBrand,
    size: Dp
) {
    val bgColor = Color(brand.brandColorHex)
    val fgColor = Color(brand.onBrandColorHex)
    val fontScale = when (brand.monogram.length) {
        1 -> 0.44f
        2 -> 0.35f
        else -> 0.28f
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.16f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.22f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = brand.monogram,
            color = fgColor,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * fontScale).sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun UnknownStoreMonogramAvatar(
    storeName: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val cleaned = storeName.trim()
    val letter = cleaned.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
    val bg = COLD_UNKNOWN_STORE_COLORS[abs(cleaned.lowercase().hashCode()) % COLD_UNKNOWN_STORE_COLORS.size]

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF34D399).copy(alpha = 0.20f),
                        Color.Transparent
                    )
                )
            )
            .border(
                width = 1.dp,
                color = Color(0xFF10B981).copy(alpha = 0.38f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = Color(0xFFECFDF5),
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
        )
    }
}
