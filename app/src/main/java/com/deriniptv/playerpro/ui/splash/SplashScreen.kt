package com.deriniptv.playerpro.ui.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ButterflyParticle(
    val fromLeft: Boolean,
    val startYRatio: Float,
    val endYRatio: Float,
    val speedFactor: Float,
    val sizeDp: Float,
    val color: Color,
    val waveAmplitude: Float,
    val phaseOffset: Float
)

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val butterflies = remember {
        val palette = listOf(
            Color(0xFF00D2FF), // Turkuaz
            Color(0xFF38BDF8), // Açık Mavi
            Color(0xFFF472B6), // Pembe
            Color(0xFFFBBF24), // Altın Sarısı
            Color(0xFFA78BFA), // Lavanta Moru
            Color(0xFFFFFFFF)  // Beyaz
        )
        List(26) { index ->
            ButterflyParticle(
                fromLeft = index % 2 == 0,
                startYRatio = Random.nextFloat() * 0.85f + 0.08f,
                endYRatio = Random.nextFloat() * 0.85f + 0.08f,
                speedFactor = 0.7f + Random.nextFloat() * 0.6f,
                sizeDp = 16f + Random.nextFloat() * 16f,
                color = palette[index % palette.size],
                waveAmplitude = 25f + Random.nextFloat() * 45f,
                phaseOffset = Random.nextFloat() * 6.28f
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "butterfly_anim")

    // Kanat çırpma animasyonu (0.25 ile 1.0 arası hızlı açılıp kapanma)
    val wingFlap by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wing"
    )

    // Uçuş ilerlemesi (0 -> 1)
    val flightProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flight"
    )

    // Yazı giriş animasyonu
    var textVisible by remember { mutableStateOf(false) }
    val textAlpha by animateFloatAsState(
        targetValue = if (textVisible) 1f else 0f,
        animationSpec = tween(900),
        label = "alpha"
    )
    val textScale by animateFloatAsState(
        targetValue = if (textVisible) 1f else 0.85f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "scale"
    )

    LaunchedEffect(Unit) {
        textVisible = true
        delay(3500)
        onFinished()
    }

    val blueGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF061539),
            Color(0xFF0D2B6B),
            Color(0xFF15459C),
            Color(0xFF071942)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(blueGradient),
        contentAlignment = Alignment.Center
    ) {
        // Sağdan ve soldan uçuşan kelebekler
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            butterflies.forEach { b ->
                val p = ((flightProgress * b.speedFactor + b.phaseOffset / 6.28f) % 1f)
                val x = if (b.fromLeft) {
                    -60f + p * (w + 120f)
                } else {
                    (w + 60f) - p * (w + 120f)
                }
                val baseY = h * (b.startYRatio + (b.endYRatio - b.startYRatio) * p)
                val y = baseY + sin(p * 12f + b.phaseOffset) * b.waveAmplitude

                val wingWidth = b.sizeDp.dp.toPx() * wingFlap
                val wingHeight = b.sizeDp.dp.toPx()
                val tiltAngle = if (b.fromLeft) 18f else -18f

                rotate(degrees = tiltAngle + cos(p * 10f) * 8f, pivot = Offset(x, y)) {
                    // Sol üst & alt kanat
                    val leftWing = Path().apply {
                        moveTo(x, y)
                        cubicTo(
                            x - wingWidth * 1.4f, y - wingHeight * 1.1f,
                            x - wingWidth * 1.6f, y + wingHeight * 0.2f,
                            x, y + wingHeight * 0.15f
                        )
                        cubicTo(
                            x - wingWidth * 1.2f, y + wingHeight * 0.4f,
                            x - wingWidth * 1.1f, y + wingHeight * 1.1f,
                            x, y + wingHeight * 0.6f
                        )
                        close()
                    }
                    // Sağ üst & alt kanat
                    val rightWing = Path().apply {
                        moveTo(x, y)
                        cubicTo(
                            x + wingWidth * 1.4f, y - wingHeight * 1.1f,
                            x + wingWidth * 1.6f, y + wingHeight * 0.2f,
                            x, y + wingHeight * 0.15f
                        )
                        cubicTo(
                            x + wingWidth * 1.2f, y + wingHeight * 0.4f,
                            x + wingWidth * 1.1f, y + wingHeight * 1.1f,
                            x, y + wingHeight * 0.6f
                        )
                        close()
                    }
                    drawPath(leftWing, color = b.color.copy(alpha = 0.88f))
                    drawPath(rightWing, color = b.color.copy(alpha = 0.88f))
                }
            }
        }

        // Ortadaki "Derin Iptv Pro 2026" Yazısı
        Column(
            modifier = Modifier
                .alpha(textAlpha)
                .scale(textScale)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Derin Iptv Pro 2026",
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Hoş Geldiniz...",
                color = Color(0xFF7DD3FC),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.sp
            )
        }
    }
}
