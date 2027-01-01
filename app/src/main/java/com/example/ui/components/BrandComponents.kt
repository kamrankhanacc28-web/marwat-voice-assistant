package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AppLanguage
import com.example.domain.VoiceStage
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ListeningCoral
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SaffronGoldBright
import kotlin.math.PI
import kotlin.math.sin

private val HEADER_GRADIENT = Brush.linearGradient(
    colors = listOf(Color(0xFF07423D), EmeraldDeep, EmeraldPrimary, Color(0xFF0F7F74))
)

private val WAVE_WEIGHTS = floatArrayOf(0.38f, 0.62f, 0.85f, 0.96f, 1.0f, 0.96f, 0.85f, 0.62f, 0.38f)

@Composable
fun MarwatGradientHeader(
    title: String,
    subtitle: String,
    isOnline: Boolean,
    language: AppLanguage,
    modifier: Modifier = Modifier,
    showBrandMark: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
            .background(HEADER_GRADIENT)
            .drawBehind {
                // Lightweight GPU decorative circles & warm gold ambient glow (no blur shader overhead)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SaffronGoldBright.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.18f),
                        radius = size.width * 0.48f
                    ),
                    radius = size.width * 0.48f,
                    center = Offset(size.width * 0.90f, size.height * 0.18f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.width * 0.30f,
                    center = Offset(size.width * 0.06f, size.height * 0.92f)
                )
                // Delicate golden bottom rim highlight
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            SaffronGoldBright.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.12f, size.height - 1.5.dp.toPx()),
                    end = Offset(size.width * 0.88f, size.height - 1.5.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (showBrandMark) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldDeep,
                    border = BorderStroke(1.5.dp, SaffronGoldBright.copy(alpha = 0.65f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(46.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_marwat_logo),
                        contentDescription = "Marwat Voice Assistant logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (trailingContent != null) {
                trailingContent()
            } else {
                StatusPill(isOnline = isOnline, language = language)
            }
        }
    }
}

@Composable
fun StatusPill(
    isOnline: Boolean,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val label = if (isOnline) {
        if (language == AppLanguage.ROMAN_URDU) "Online" else "Online"
    } else {
        if (language == AppLanguage.ROMAN_URDU) "Offline" else "Offline"
    }
    val dotColor = if (isOnline) Color(0xFF4ADE80) else SaffronGoldBright
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = label,
                tint = dotColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PremiumMicStage(
    voiceStage: VoiceStage,
    rmsLevel: Float,
    language: AppLanguage,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_phase"
    )

    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0.965f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idle_breath"
    )

    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thinking_spin"
    )

    val smoothedRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 340f),
        label = "smoothed_rms"
    )

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "mic_press_scale"
    )

    val coreColor by animateColorAsState(
        targetValue = when (voiceStage) {
            VoiceStage.LISTENING -> EmeraldBright
            VoiceStage.THINKING -> EmeraldDeep
            VoiceStage.SPEAKING -> SaffronGold
            VoiceStage.ERROR -> ListeningCoral
            VoiceStage.IDLE -> EmeraldPrimary
        },
        animationSpec = tween(240),
        label = "mic_core_color"
    )

    val orbElevation by animateDpAsState(
        targetValue = when {
            isPressed -> 4.dp
            voiceStage == VoiceStage.LISTENING || voiceStage == VoiceStage.SPEAKING -> 14.dp
            else -> 10.dp
        },
        animationSpec = tween(180),
        label = "orb_elevation"
    )

    val ringColor = when (voiceStage) {
        VoiceStage.LISTENING -> EmeraldBright
        VoiceStage.SPEAKING -> SaffronGoldBright
        VoiceStage.ERROR -> ListeningCoral
        else -> SaffronGold
    }

    val stageLabel = when (voiceStage) {
        VoiceStage.IDLE -> if (language == AppLanguage.ROMAN_URDU) "Bolne ke liye Mic dabayein" else "Tap the mic to speak"
        VoiceStage.LISTENING -> if (language == AppLanguage.ROMAN_URDU) "Sun raha hoon... boliye" else "Listening... go ahead"
        VoiceStage.THINKING -> if (language == AppLanguage.ROMAN_URDU) "Soch raha hoon..." else "Thinking..."
        VoiceStage.SPEAKING -> if (language == AppLanguage.ROMAN_URDU) "Bol raha hoon..." else "Speaking..."
        VoiceStage.ERROR -> if (language == AppLanguage.ROMAN_URDU) "Dobara koshish karein" else "Tap to try again"
    }

    val micContentDesc = when (voiceStage) {
        VoiceStage.LISTENING -> if (language == AppLanguage.ROMAN_URDU) "Sunna band karein" else "Stop listening"
        VoiceStage.SPEAKING -> if (language == AppLanguage.ROMAN_URDU) "Bolna band karein" else "Stop speaking"
        else -> if (language == AppLanguage.ROMAN_URDU) "Bolne ke liye microphone dabayein" else "Tap microphone to speak"
    }

    val iconVector = when (voiceStage) {
        VoiceStage.LISTENING -> Icons.Rounded.Stop
        VoiceStage.SPEAKING -> Icons.Rounded.VolumeUp
        VoiceStage.THINKING -> Icons.Rounded.GraphicEq
        else -> Icons.Rounded.Mic
    }

    val isWaveActive = voiceStage == VoiceStage.LISTENING || voiceStage == VoiceStage.SPEAKING

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(182.dp),
            contentAlignment = Alignment.Center
        ) {
            // Pure GPU Canvas: 3 staggered pulsing rings while listening/speaking, smooth arc while thinking
            Canvas(modifier = Modifier.size(182.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.minDimension * 0.29f

                if (isWaveActive) {
                    val rmsBoost = if (voiceStage == VoiceStage.LISTENING) smoothedRms * 16.dp.toPx() else 6.dp.toPx()
                    for (i in 0 until 3) {
                        val phase = (pulsePhase + i * 0.333f) % 1f
                        val radius = baseRadius + phase * 38.dp.toPx() + (rmsBoost * (1f - phase * 0.5f))
                        val alpha = (1f - phase) * (1f - phase) * 0.48f
                        drawCircle(
                            color = ringColor.copy(alpha = alpha),
                            radius = radius,
                            center = center
                        )
                        drawCircle(
                            color = ringColor.copy(alpha = alpha * 0.9f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                } else if (voiceStage == VoiceStage.THINKING) {
                    drawCircle(
                        color = EmeraldPrimary.copy(alpha = 0.14f),
                        radius = baseRadius + 16.dp.toPx(),
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawArc(
                        color = SaffronGoldBright,
                        startAngle = spinAngle,
                        sweepAngle = 115f,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset(center.x - (baseRadius + 16.dp.toPx()), center.y - (baseRadius + 16.dp.toPx())),
                        size = androidx.compose.ui.geometry.Size(
                            (baseRadius + 16.dp.toPx()) * 2f,
                            (baseRadius + 16.dp.toPx()) * 2f
                        )
                    )
                    drawArc(
                        color = EmeraldBright.copy(alpha = 0.72f),
                        startAngle = (spinAngle + 190f) % 360f,
                        sweepAngle = 72f,
                        useCenter = false,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset(center.x - (baseRadius + 24.dp.toPx()), center.y - (baseRadius + 24.dp.toPx())),
                        size = androidx.compose.ui.geometry.Size(
                            (baseRadius + 24.dp.toPx()) * 2f,
                            (baseRadius + 24.dp.toPx()) * 2f
                        )
                    )
                } else {
                    drawCircle(
                        color = ringColor.copy(alpha = 0.14f),
                        radius = (baseRadius + 16.dp.toPx()) * idleBreath,
                        center = center
                    )
                    drawCircle(
                        color = EmeraldPrimary.copy(alpha = 0.08f),
                        radius = (baseRadius + 28.dp.toPx()) * idleBreath,
                        center = center
                    )
                    drawCircle(
                        color = SaffronGold.copy(alpha = 0.24f),
                        radius = (baseRadius + 11.dp.toPx()) * idleBreath,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }

            // Central huge tactile Mic orb (108.dp diameter) with subtle radial specular gloss
            Surface(
                modifier = Modifier
                    .size(108.dp)
                    .graphicsLayer {
                        val stageScale = when (voiceStage) {
                            VoiceStage.LISTENING -> 1f + smoothedRms * 0.09f
                            VoiceStage.IDLE -> idleBreath
                            else -> 1f
                        }
                        val finalScale = stageScale * pressScale
                        scaleX = finalScale
                        scaleY = finalScale
                    }
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onMicClick
                    )
                    .semantics { contentDescription = micContentDesc }
                    .testTag("mic_button"),
                shape = CircleShape,
                color = coreColor,
                shadowElevation = orbElevation,
                border = BorderStroke(3.dp, Color.White.copy(alpha = 0.72f))
            ) {
                Box(
                    modifier = Modifier.drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
                                center = Offset(size.width * 0.34f, size.height * 0.28f),
                                radius = size.minDimension * 0.65f
                            )
                        )
                    },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = iconVector,
                        transitionSpec = {
                            (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f, animationSpec = tween(180))) togetherWith
                                fadeOut(tween(110))
                        },
                        label = "mic_icon_swap"
                    ) { icon ->
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Symmetrical 9-bar audio-reactive sound-wave visualizer (active on listening/speaking)
        if (isWaveActive) {
            SoundWaveBars(
                level = if (voiceStage == VoiceStage.LISTENING) smoothedRms else 0.58f,
                phase = pulsePhase,
                barColor = ringColor
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Crisp animated status pill badge
        val badgeBg by animateColorAsState(
            targetValue = when (voiceStage) {
                VoiceStage.LISTENING -> EmeraldBright.copy(alpha = 0.14f)
                VoiceStage.THINKING -> SaffronGold.copy(alpha = 0.16f)
                VoiceStage.SPEAKING -> SaffronGoldBright.copy(alpha = 0.24f)
                VoiceStage.ERROR -> ListeningCoral.copy(alpha = 0.14f)
                VoiceStage.IDLE -> MaterialTheme.colorScheme.surfaceVariant
            },
            animationSpec = tween(220),
            label = "badge_bg"
        )
        val badgeInk = when (voiceStage) {
            VoiceStage.LISTENING -> EmeraldDeep
            VoiceStage.ERROR -> ListeningCoral
            else -> MaterialTheme.colorScheme.onBackground
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = badgeBg,
            border = BorderStroke(
                width = 1.dp,
                color = if (voiceStage == VoiceStage.IDLE) MaterialTheme.colorScheme.outlineVariant else ringColor.copy(alpha = 0.45f)
            )
        ) {
            AnimatedContent(
                targetState = stageLabel,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "stage_label_anim"
            ) { label ->
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (voiceStage != VoiceStage.IDLE) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(ringColor)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        color = badgeInk,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SoundWaveBars(
    level: Float,
    phase: Float,
    barColor: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(30.dp)
    ) {
        WAVE_WEIGHTS.forEachIndexed { idx, mult ->
            val waveOffset = sin((phase * 2f * PI.toFloat()) + idx * 0.72f)
            val dynamic = (waveOffset + 1f) * 0.5f
            val amplitude = maxOf(level, dynamic * 0.72f)
            val h = (6f + (22f * mult * (0.28f + 0.72f * amplitude))).dp
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(h)
                    .clip(RoundedCornerShape(50))
                    .background(barColor.copy(alpha = 0.65f + 0.35f * mult))
            )
        }
    }
}

@Composable
fun LargeQuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "quick_card_scale"
    )
    val cardBg by animateColorAsState(
        targetValue = if (highlighted) SaffronGoldBright.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(220),
        label = "quick_card_bg"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) SaffronGold else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = if (highlighted) 6.dp else 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(if (highlighted) SaffronGold else iconBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (highlighted) Color.White else iconTint,
                    modifier = Modifier.size(27.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (highlighted) Color(0xFF7C4A03) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
