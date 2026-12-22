package lt.cekiukas.app.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fireplace
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import lt.cekiukas.app.data.model.CategoryCatalog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings

// ---------- 3D Giroskopo / Akcelerometro Parallax būsena ----------

@Immutable
data class ParallaxTilt(
    val x: Float = 0f, // [-1f..1f]
    val y: Float = 0f  // [-1f..1f]
)

val LocalParallaxTilt = compositionLocalOf { ParallaxTilt() }

/**
 * Lengvas 3D „plaukiojimo“ (Parallax) sensorių stebėtojas (`TYPE_GAME_ROTATION_VECTOR` su saugiu
 * `TYPE_ACCELEROMETER` arba `(0, 0)` atsarginiu keliu, jei sensoriaus nėra).
 */
@Composable
fun rememberParallaxTiltState(): ParallaxTilt {
    val context = LocalContext.current
    var rawX by remember { mutableFloatStateOf(0f) }
    var rawY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        val accelSensor = if (rotationSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else null
        val activeSensor = rotationSensor ?: accelSensor

        if (sensorManager == null || activeSensor == null) {
            return@DisposableEffect onDispose {}
        }

        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var basePitch: Float? = null
        var baseRoll: Float? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GAME_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        SensorManager.getOrientation(rotMatrix, orientation)
                        val pitch = orientation[1]
                        val roll = orientation[2]
                        if (basePitch == null) {
                            basePitch = pitch
                            baseRoll = roll
                        }
                        val dRoll = (roll - (baseRoll ?: roll))
                        val dPitch = (pitch - (basePitch ?: pitch))
                        rawX = (dRoll / 0.45f).coerceIn(-1f, 1f)
                        rawY = (dPitch / 0.45f).coerceIn(-1f, 1f)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        val ax = event.values.getOrNull(0) ?: 0f
                        val ay = event.values.getOrNull(1) ?: 0f
                        if (baseRoll == null) {
                            baseRoll = ax
                            basePitch = ay
                        }
                        rawX = (-(ax - (baseRoll ?: ax)) / 3.8f).coerceIn(-1f, 1f)
                        rawY = ((ay - (basePitch ?: ay)) / 3.8f).coerceIn(-1f, 1f)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        runCatching {
            sensorManager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            runCatching { sensorManager.unregisterListener(listener) }
        }
    }

    val smoothX by animateFloatAsState(
        targetValue = rawX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "parallaxX"
    )
    val smoothY by animateFloatAsState(
        targetValue = rawY,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "parallaxY"
    )

    return ParallaxTilt(x = smoothX, y = smoothY)
}

// ---------- Lytėjimo (Haptic) ir spyruoklinio įsispaudimo (Spring Scale) modifikatorius ----------

/**
 * Suteikia mygtukui ar kortelei gyvą `spring` įsispaudimo (`scale`) animaciją ir trumpą
 * taktilinį atsaką (`HapticFeedbackType.TextHandleMove` arba `LongPress`).
 */
fun Modifier.pressScaleClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    strongHaptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled
        ) {
            haptic.performHapticFeedback(
                if (strongHaptic) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
            onClick()
        }
}

// ---------- Gyvas plaukiojantis smaragdo ir šampaninio aukso „Aurora“ fonas ----------

private val CardShape = RoundedCornerShape(16.dp)

/**
 * Gilus obsidiano-smaragdo fonas (#040806) su 3 lėtai plaukiojančiais radialiniais šviesos šaltiniais
 * (smaragdas #10B981 / #34D399 ir šiltas šampaninis auksas #E6C27A, 8–12 s ciklai) bei 3D giroskopo Parallax (±18.dp).
 */
@Composable
fun EmeraldAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = ForestColors.Background
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint
    val gold = ForestColors.ChampagneGold
    val isDark = ForestColors.IsDark
    val tilt = LocalParallaxTilt.current
    val density = LocalDensity.current
    val maxBgShiftPx = with(density) { 18.dp.toPx() }

    val infiniteTransition = rememberInfiniteTransition(label = "auroraOrbs")

    // 1 burbulas (viršuje dešinėje – smaragdinis švytėjimas už 3D biudžeto rutulio), 9.6 s ciklas
    val orb1DriftX by infiniteTransition.animateFloat(
        initialValue = -0.08f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb1X"
    )
    val orb1DriftY by infiniteTransition.animateFloat(
        initialValue = -0.04f,
        targetValue = 0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb1Y"
    )
    val orb1RadiusScale by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb1R"
    )

    // 2 burbulas (viduryje kairėje – šiltas šampaninis auksas #E6C27A už plytelių), 11.4 s ciklas
    val orb2DriftX by infiniteTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = -0.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb2X"
    )
    val orb2DriftY by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = -0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb2Y"
    )
    val orb2RadiusScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb2R"
    )

    // 3 burbulas (apačioje – smaragdinė-mėtinė šviesa po paskutinėmis išlaidomis), 8.8 s ciklas
    val orb3DriftX by infiniteTransition.animateFloat(
        initialValue = -0.08f,
        targetValue = 0.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb3X"
    )
    val orb3DriftY by infiniteTransition.animateFloat(
        initialValue = -0.03f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb3Y"
    )
    val orb3RadiusScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb3R"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pxShiftX = tilt.x * maxBgShiftPx
            val pxShiftY = tilt.y * maxBgShiftPx

            if (isDark) {
                // Grynai šalti smaragdo ir tamsaus turkio radialiniai švytėjimai – jokių šiltų/auksinių fono dėmių
                val coldEmerald = Color(0xFF10B981)
                val deepEmerald = Color(0xFF059669)
                val darkTeal = Color(0xFF0D9488)

                // 1. Viršuje dešinėje – subtilus smaragdas (#10B981, alpha <= 0.14f)
                val c1 = Offset(
                    x = size.width * (0.76f + orb1DriftX) + pxShiftX,
                    y = size.height * (0.17f + orb1DriftY) + pxShiftY
                )
                val r1 = size.width * 0.72f * orb1RadiusScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            coldEmerald.copy(alpha = 0.14f),
                            deepEmerald.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = c1,
                        radius = r1
                    ),
                    radius = r1,
                    center = c1
                )

                // 2. Viduryje kairėje – gilus smaragdas (#059669, alpha <= 0.12f)
                val c2 = Offset(
                    x = size.width * (0.18f + orb2DriftX) + pxShiftX * 0.9f,
                    y = size.height * (0.48f + orb2DriftY) + pxShiftY * 0.9f
                )
                val r2 = size.width * 0.66f * orb2RadiusScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            deepEmerald.copy(alpha = 0.12f),
                            darkTeal.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = c2,
                        radius = r2
                    ),
                    radius = r2,
                    center = c2
                )

                // 3. Apačioje – šaltas tamsus turkis (#0D9488, alpha <= 0.08f)
                val c3 = Offset(
                    x = size.width * (0.64f + orb3DriftX) + pxShiftX * 0.85f,
                    y = size.height * (0.85f + orb3DriftY) + pxShiftY * 0.85f
                )
                val r3 = size.width * 0.70f * orb3RadiusScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            darkTeal.copy(alpha = 0.08f),
                            coldEmerald.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        center = c3,
                        radius = r3
                    ),
                    radius = r3,
                    center = c3
                )
            } else {
                val c1 = Offset(size.width * (0.78f + orb1DriftX), size.height * (0.14f + orb1DriftY))
                val r1 = size.width * 0.75f * orb1RadiusScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(emerald.copy(alpha = 0.12f), Color.Transparent),
                        center = c1,
                        radius = r1
                    ),
                    radius = r1,
                    center = c1
                )
                val c2 = Offset(size.width * (0.20f + orb2DriftX), size.height * (0.52f + orb2DriftY))
                val r2 = size.width * 0.65f * orb2RadiusScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(gold.copy(alpha = 0.12f), Color.Transparent),
                        center = c2,
                        radius = r2
                    ),
                    radius = r2,
                    center = c2
                )
            }
        }
        content()
    }
}

/**
 * Minimalistinė švytinti „Čekiuko“ emblema (lapelis-čekis) smaragdo ir šampaninio aukso rėmelyje.
 */
@Composable
fun CekiukasEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 34.dp
) {
    val emerald = ForestColors.Emerald
    val gold = ForestColors.ChampagneGold
    val isDark = ForestColors.IsDark
    val shape = RoundedCornerShape(11.dp)

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (isDark) 10.dp else 4.dp,
                shape = shape,
                ambientColor = emerald,
                spotColor = emerald
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        emerald.copy(alpha = if (isDark) 0.36f else 0.22f),
                        Color(0xFF064E3B).copy(alpha = if (isDark) 0.80f else 0.15f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(gold.copy(alpha = 0.75f), emerald.copy(alpha = 0.35f))
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.58f)) {
            val w = this.size.width
            val h = this.size.height
            val leafReceipt = Path().apply {
                moveTo(w * 0.20f, h * 0.10f)
                cubicTo(w * 0.58f, h * 0.04f, w * 0.88f, h * 0.24f, w * 0.84f, h * 0.62f)
                lineTo(w * 0.84f, h * 0.90f)
                lineTo(w * 0.68f, h * 0.80f)
                lineTo(w * 0.52f, h * 0.90f)
                lineTo(w * 0.36f, h * 0.80f)
                lineTo(w * 0.20f, h * 0.90f)
                close()
            }
            drawPath(
                path = leafReceipt,
                color = if (isDark) Color.White else Color(0xFF047857),
                style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
            )
            drawLine(
                color = if (isDark) gold else Color(0xFF047857),
                start = Offset(w * 0.34f, h * 0.38f),
                end = Offset(w * 0.66f, h * 0.38f),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF059669),
                start = Offset(w * 0.34f, h * 0.56f),
                end = Offset(w * 0.56f, h * 0.56f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Tikro „Smaragdas + šampaninis auksas“ skysto stiklo (Liquid Glass) kortelė:
 * - Pusiau permatomas tamsus gradientas su Android 12+ `.blur()` foniniu sluoksniu (tekstas lieka 100 % ryškus!)
 *   ir saugiu fallback senesnėms Android versijoms (`minSdk 26`).
 * - `1.dp` įstrižas šviesos atspindžio rėmelis nuo šviesaus šampaninio aukso / balto viršuje kairėje
 *   iki subtilaus krašto apačioje dešinėje.
 * - Jei perduotas `onClick`, automatiškai taiko `pressScaleClickable` (spring įsispaudimas + haptic).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 18.dp,
    glowBorder: Boolean = false,
    goldAccentBorder: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val isDark = ForestColors.IsDark
    val emerald = ForestColors.Emerald
    val gold = ForestColors.ChampagneGold

    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF173629).copy(alpha = 0.46f),
                Color(0xFF08140E).copy(alpha = 0.68f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xF5FFFFFF),
                Color(0xE8F3FAF6)
            )
        )
    }

    val specularBorderBrush = if (isDark) {
        Brush.linearGradient(
            colors = if (goldAccentBorder || glowBorder) {
                listOf(
                    Color(0xFFFFF3D6).copy(alpha = 0.38f),
                    gold.copy(alpha = 0.28f),
                    emerald.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.04f)
                )
            } else {
                listOf(
                    Color(0xFFF6E6C2).copy(alpha = 0.28f),
                    Color(0xFF34D399).copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.04f)
                )
            }
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                if (goldAccentBorder) gold.copy(alpha = 0.42f) else emerald.copy(alpha = 0.32f),
                emerald.copy(alpha = 0.10f)
            )
        )
    }

    val interactiveMod = if (onClick != null) {
        modifier.pressScaleClickable(onClick = onClick)
    } else {
        modifier
    }

    Box(
        modifier = interactiveMod
            .clip(shape)
            .border(1.dp, specularBorderBrush, shape)
    ) {
        // Saugus stiklo fono sluoksnis: Android 12+ naudoja `.blur()`, senesnėse – švarų permatomą gradientą
        val backdropMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier
                .matchParentSize()
                .background(bgBrush)
                .blur(radius = 16.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        } else {
            Modifier
                .matchParentSize()
                .background(bgBrush)
        }
        Box(modifier = backdropMod)
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** Bendroji programėlės stiklinė kortelė (deleguoja į Liquid Glass `GlassCard`). */
@Composable
fun ForestCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 16.dp,
    glowBorder: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        cornerRadius = cornerRadius,
        glowBorder = glowBorder,
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Spalvota vektorinė kategorijos / komunalinių ikona tamsiame stikliniame apskritime
 * (vietoje pirmųjų raidžių „E“, „D“ pagrindinio ekrano paskutinėse išlaidose).
 */
@Composable
fun CategoryGlassIconCircle(
    storeName: String,
    primaryCategory: String,
    isWithoutReceipt: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val lower = storeName.trim().lowercase()
    val isDark = ForestColors.IsDark

    val (icon, tint) = when {
        lower.contains("elektr") || lower.contains("ignit") || lower.contains("eso") || lower.contains("enefit") ->
            Icons.Default.Bolt to Color(0xFFF5B74F)
        lower.contains("vand") ->
            Icons.Default.WaterDrop to Color(0xFF42A5F5)
        lower.contains("duj") ->
            Icons.Default.LocalFireDepartment to Color(0xFFFF7043)
        lower.contains("malk") ->
            Icons.Default.Forest to Color(0xFFD49B54)
        lower.contains("briket") || lower.contains("durp") || lower.contains("angli") || lower.contains("granul") ->
            Icons.Default.Fireplace to Color(0xFFE67E22)
        lower.contains("šild") || lower.contains("sild") || lower.contains("centrin") ->
            Icons.Default.Thermostat to Color(0xFFFF8A65)
        lower.contains("internet") || lower.contains("wi-fi") || lower.contains("wifi") || lower.contains(" tv") || lower.contains("/tv") || lower.contains("telia") || lower.contains("cgates") ->
            Icons.Default.Wifi to Color(0xFF26A69A)
        lower.contains("atliek") || lower.contains("šiukšl") || lower.contains("siuksl") || lower.contains("ekonovu") ->
            Icons.Default.DeleteOutline to Color(0xFF90A4AE)
        lower.contains("bendrij") || lower.contains("namas") || lower.contains("administ") || lower.contains("nuom") ->
            Icons.Default.Apartment to Color(0xFFA1887F)
        lower.contains("telefon") || lower.contains("tele2") || lower.contains("bitė") || lower.contains("bite") ->
            Icons.Default.Phone to Color(0xFF26A69A)
        lower.contains("kavin") || lower.contains("restoran") || lower.contains("kava") ->
            Icons.Default.LocalCafe to Color(0xFFFF7043)
        else -> {
            val def = CategoryCatalog.definitionFor(primaryCategory)
            val resolvedIcon = if (def.name == CategoryCatalog.KITA && !isWithoutReceipt) {
                Icons.Default.ShoppingBag
            } else {
                def.icon
            }
            resolvedIcon to def.color
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(
                            tint.copy(alpha = 0.22f),
                            Color(0xFF0B1912).copy(alpha = 0.72f)
                        )
                    } else {
                        listOf(tint.copy(alpha = 0.18f), tint.copy(alpha = 0.10f))
                    }
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.26f else 0.50f),
                        tint.copy(alpha = 0.40f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = storeName,
            tint = tint,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(top = 8.dp, bottom = 2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = ForestColors.TextPrimary
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = ForestColors.TextSecondary
            )
        }
    }
}

// ---------- Parduotuvės ženkliukas ----------

/**
 * Apvalus parduotuvės arba išlaidos be čekio avataras (38 dp) čekių sąrašui:
 * - Atpažinti tinklai (Norfa, Lidl, Iki, Maxima, Rimi, Aibė/Šilas/Express) gauna savo spalvą ir raidę.
 * - Kiti čekiai – pirmoji raidė neutraliame temos fone.
 * - Išlaidos be čekio – Material piktograma pagal pavadinimą arba kategoriją.
 */
@Composable
fun ReceiptStoreAvatar(
    storeName: String,
    primaryCategory: String,
    isWithoutReceipt: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val lower = storeName.trim().lowercase()
    if (isWithoutReceipt) {
        val (icon, tint) = when {
            lower.contains("elektr") || lower.contains("ignit") || lower.contains("eso") || lower.contains("enefit") ->
                Icons.Default.Bolt to Color(0xFFEBB44B)
            lower.contains("vand") ->
                Icons.Default.WaterDrop to Color(0xFF42A5F5)
            lower.contains("duj") ->
                Icons.Default.LocalFireDepartment to Color(0xFFFF7043)
            lower.contains("malk") ->
                Icons.Default.Forest to Color(0xFF8D6E63)
            lower.contains("briket") || lower.contains("durp") || lower.contains("angli") || lower.contains("granul") ->
                Icons.Default.Fireplace to Color(0xFFE67E22)
            lower.contains("šild") || lower.contains("sild") || lower.contains("centrin") ->
                Icons.Default.Thermostat to Color(0xFFFF8A65)
            lower.contains("internet") || lower.contains("wi-fi") || lower.contains("wifi") || lower.contains(" tv") || lower.contains("/tv") || lower.contains("telia") || lower.contains("cgates") ->
                Icons.Default.Wifi to Color(0xFF26A69A)
            lower.contains("atliek") || lower.contains("šiukšl") || lower.contains("siuksl") || lower.contains("ekonovu") ->
                Icons.Default.DeleteOutline to Color(0xFF78909C)
            lower.contains("bendrij") || lower.contains("namas") || lower.contains("administ") || lower.contains("nuom") ->
                Icons.Default.Apartment to Color(0xFFA1887F)
            lower.contains("telefon") || lower.contains("tele2") || lower.contains("bitė") || lower.contains("bite") ->
                Icons.Default.Phone to Color(0xFF26A69A)
            lower.contains("kavin") || lower.contains("restoran") || lower.contains("kava") ->
                Icons.Default.LocalCafe to Color(0xFFAB47BC)
            else -> {
                val def = CategoryCatalog.definitionFor(primaryCategory)
                def.icon to def.color
            }
        }
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.20f))
                .border(1.dp, tint.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = storeName,
                tint = tint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
        return
    }

    data class StoreStyle(
        val letter: String,
        val bg: Color,
        val fg: Color,
        val border: Color? = null
    )

    val style = when {
        lower.contains("norfa") -> StoreStyle("N", Color(0xFF2E9E5B), Color.White)
        lower.contains("lidl") -> StoreStyle("L", Color(0xFFFFD600), Color(0xFF0050AA), Color(0xFF0050AA))
        lower == "iki" || lower.startsWith("iki ") || lower.contains(" iki") || lower.contains("iki express") ->
            StoreStyle("I", Color(0xFF7CB342), Color.White)
        lower.contains("maxima") -> StoreStyle("M", Color(0xFFD32F2F), Color.White)
        lower.contains("rimi") -> StoreStyle("R", Color(0xFF9B1B30), Color.White)
        lower.contains("aibė") || lower.contains("aibe") ->
            StoreStyle("A", ForestColors.Mint.copy(alpha = 0.22f), ForestColors.Mint, ForestColors.Mint.copy(alpha = 0.45f))
        lower.contains("šilas") || lower.contains("silas") ->
            StoreStyle("Š", ForestColors.Mint.copy(alpha = 0.22f), ForestColors.Mint, ForestColors.Mint.copy(alpha = 0.45f))
        lower.contains("express") ->
            StoreStyle("E", ForestColors.Mint.copy(alpha = 0.22f), ForestColors.Mint, ForestColors.Mint.copy(alpha = 0.45f))
        else -> {
            val ch = storeName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
            StoreStyle(ch, ForestColors.CardBorder, ForestColors.TextPrimary, ForestColors.TextSecondary.copy(alpha = 0.25f))
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(style.bg)
            .then(
                if (style.border != null) Modifier.border(1.5.dp, style.border, CircleShape) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = style.letter,
            color = style.fg,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.44f).sp
        )
    }
}

/** Užapvalintas spalvotas kvadratas su pirmąja pavadinimo raide. */
@Composable
fun StoreBadge(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    color: Color = ForestColors.Coral,
    textColor: Color = ForestColors.OnAccent,
    overrideText: String? = null
) {
    val letter = overrideText
        ?: name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
        ?: "?"
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.42f).sp
        )
    }
}

// ---------- Smėlio laikrodis ----------

/**
 * Stilizuotas smėlio laikrodis: baltas kontūras, gintarinis smėlis.
 * Viršutinėje dalyje – likusi biudžeto dalis, apatinėje – išleista.
 */
@Composable
fun Hourglass(remainingFraction: Float, modifier: Modifier = Modifier) {
    val sandTop = remainingFraction.coerceIn(0f, 1f)
    val sandBottom = 1f - sandTop
    val outline = ForestColors.TextPrimary
    val sand = ForestColors.Amber

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.4.dp.toPx()
        val capH = 5.dp.toPx()
        val capRadius = CornerRadius(capH / 2f, capH / 2f)

        val left = w * 0.14f
        val right = w * 0.86f
        val cx = w / 2f
        val neck = w * 0.07f
        val top = capH + stroke
        val bottom = h - capH - stroke
        val mid = (top + bottom) / 2f
        val bulbH = mid - top

        val glass = Path().apply {
            moveTo(left, top)
            cubicTo(left, top + bulbH * 0.55f, cx - neck, mid - bulbH * 0.28f, cx - neck, mid)
            cubicTo(cx - neck, mid + bulbH * 0.28f, left, bottom - bulbH * 0.55f, left, bottom)
            lineTo(right, bottom)
            cubicTo(right, bottom - bulbH * 0.55f, cx + neck, mid + bulbH * 0.28f, cx + neck, mid)
            cubicTo(cx + neck, mid - bulbH * 0.28f, right, top + bulbH * 0.55f, right, top)
            close()
        }

        clipPath(glass) {
            val topSandHeight = bulbH * 0.90f * sandTop
            val bottomSandHeight = bulbH * 0.88f * sandBottom
            if (topSandHeight > 0f) {
                drawRect(
                    color = sand,
                    topLeft = Offset(0f, mid - topSandHeight),
                    size = Size(w, topSandHeight)
                )
            }
            if (bottomSandHeight > 0f) {
                // Gintarinio smėlio kauburėlis apačioje
                val baseHeight = bottomSandHeight * 0.48f
                val peakY = bottom - bottomSandHeight
                val mound = Path().apply {
                    moveTo(0f, bottom)
                    lineTo(0f, bottom - baseHeight)
                    quadraticTo(cx, peakY - 4.dp.toPx(), w, bottom - baseHeight)
                    lineTo(w, bottom)
                    close()
                }
                drawPath(mound, color = sand)
            }
            if (sandTop > 0f) {
                // Krintanti smėlio srovelė
                val streamEnd = (bottom - bottomSandHeight * 0.85f).coerceAtLeast(mid + 4.dp.toPx())
                drawLine(
                    color = sand,
                    start = Offset(cx, mid),
                    end = Offset(cx, streamEnd),
                    strokeWidth = 1.8.dp.toPx()
                )
            }
        }

        drawPath(glass, color = outline, style = Stroke(width = stroke, join = StrokeJoin.Round))
        drawRoundRect(outline, topLeft = Offset(0f, 0f), size = Size(w, capH), cornerRadius = capRadius)
        drawRoundRect(outline, topLeft = Offset(0f, h - capH), size = Size(w, capH), cornerRadius = capRadius)
    }
}

// ---------- Laikotarpio perjungiklis ----------

@Composable
fun PeriodSwitcher(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    onDateClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(swipeThresholdPx) {
                var totalDragX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDragX = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalDragX += dragAmount },
                    onDragEnd = {
                        when {
                            totalDragX > swipeThresholdPx -> currentOnPrevious()
                            totalDragX < -swipeThresholdPx -> currentOnNext()
                        }
                        totalDragX = 0f
                    },
                    onDragCancel = { totalDragX = 0f }
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Ankstesnis laikotarpis",
                tint = ForestColors.TextPrimary
            )
        }
        val centerMod = if (onDateClick != null) {
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onDateClick)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        } else {
            Modifier
                .weight(1f)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        }
        Row(
            modifier = centerMod,
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onDateClick != null) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Pasirinkti laikotarpį kalendoriuje",
                    tint = ForestColors.Mint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = ForestColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Kitas laikotarpis",
                tint = ForestColors.TextPrimary
            )
        }
        trailing?.invoke()
    }
}

// ---------- Apatinė navigacija ----------

data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
)

/**
 * Tikrai plūduriuojanti stiklinė 4 skilčių apatinė kapsulė (Floating Glass Pill Dock):
 * - Atkelta nuo kraštų: `navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)`
 * - Pilna kapsulės forma `RoundedCornerShape(28.dp)`, pusiau permatomas stiklas `0.82f`,
 *   šviesą atspindintis stiklo rėmelis ir `shadowElevation = 12.dp`.
 */
@Composable
fun EmeraldFloatingBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = ForestColors.IsDark
    val emerald = ForestColors.Emerald
    val gold = ForestColors.ChampagneGold
    val pillShape = CircleShape

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = pillShape,
            color = Color.Transparent,
            shadowElevation = 12.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(pillShape)
                    .background(
                        if (isDark) {
                            Color(0xFF0A1711).copy(alpha = 0.92f)
                        } else {
                            Color(0xF5FFFFFF)
                        }
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = if (isDark) {
                                listOf(
                                    Color(0xFFFFF3D6).copy(alpha = 0.30f),
                                    gold.copy(alpha = 0.24f),
                                    emerald.copy(alpha = 0.20f),
                                    Color.White.copy(alpha = 0.06f)
                                )
                            } else {
                                listOf(
                                    emerald.copy(alpha = 0.35f),
                                    emerald.copy(alpha = 0.12f)
                                )
                            }
                        ),
                        shape = pillShape
                    )
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    EmeraldBottomBarItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        onClick = { onTabSelected(tab.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmeraldBottomBarItem(
    tab: BottomTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emerald = ForestColors.Emerald
    val mint = ForestColors.Mint
    val gold = ForestColors.ChampagneGold
    val isDark = ForestColors.IsDark
    val activePillBg by animateColorAsState(
        targetValue = if (selected) emerald.copy(alpha = if (isDark) 0.24f else 0.16f) else Color.Transparent,
        label = "emeraldTabPill"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) mint else ForestColors.TextSecondary,
        label = "emeraldTabContent"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .pressScaleClickable(pressedScale = 0.92f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 54.dp, height = 30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(activePillBg)
                .then(
                    if (selected) {
                        Modifier.border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    gold.copy(alpha = 0.55f),
                                    emerald.copy(alpha = 0.45f)
                                )
                            ),
                            shape = RoundedCornerShape(15.dp)
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = tab.label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tamsiai žalia juosta (#16211B): 2 skiltys kairėje, 2 dešinėje,
 * centre – iškilęs mėtinis kameros mygtukas.
 */
@Composable
fun ForestBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String?,
    onTabSelected: (String) -> Unit,
    onCameraClick: () -> Unit
) {
    val cameraShape = RoundedCornerShape(18.dp)
    val strings = LocalAppStrings.current
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(top = 20.dp)
                .fillMaxWidth()
                .background(ForestColors.BottomBar)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ForestColors.CardBorder)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(70.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.take(2).forEach { tab ->
                    BottomBarItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        onClick = { onTabSelected(tab.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.width(80.dp))
                tabs.drop(2).forEach { tab ->
                    BottomBarItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        onClick = { onTabSelected(tab.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(64.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = cameraShape,
                    ambientColor = ForestColors.Mint,
                    spotColor = ForestColors.Mint
                )
                .clip(cameraShape)
                .background(ForestColors.Mint)
                .clickable(onClick = onCameraClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PhotoCamera,
                contentDescription = strings.takePhotoDesc,
                tint = ForestColors.OnAccent,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun BottomBarItem(
    tab: BottomTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor by animateColorAsState(
        targetValue = if (selected) ForestColors.AmberDark else Color.Transparent,
        label = "bottomPill"
    )
    val contentColor = if (selected) ForestColors.TextPrimary else ForestColors.TextSecondary

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 58.dp, height = 30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(pillColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = tab.label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------- Speed-Dial „+“ mygtukas ----------

data class SpeedDialAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/** Gintarinis „+“ mygtukas, kuris virsta „ד ir į viršų išskleidžia veiksmus. */
@Composable
fun SpeedDialFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<SpeedDialAction>,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        label = "fabRotation"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
        ) {
            Column(
                modifier = Modifier.padding(end = 5.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                actions.forEach { action ->
                    val labelShape = RoundedCornerShape(10.dp)
                    Row(
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            onExpandedChange(false)
                            action.onClick()
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(labelShape)
                                .background(ForestColors.Card)
                                .border(1.dp, ForestColors.CardBorder, labelShape)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = ForestColors.TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(ForestColors.AmberDark),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.label,
                                tint = ForestColors.Amber,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { onExpandedChange(!expanded) },
            containerColor = ForestColors.Amber,
            contentColor = ForestColors.OnAccent,
            shape = RoundedCornerShape(18.dp),
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = if (expanded) "Uždaryti meniu" else "Pridėti",
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
}
