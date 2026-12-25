package com.example.ui.components

import com.example.ai.LunariAnimationState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Six explicit behavioral states for Lunari's Living Aquarium on the Home screen.
 */
enum class LivingAquariumState(
    val statusLabel: String,
    val contentDescriptionLabel: String
) {
    IDLE(
        statusLabel = "Berenang",
        contentDescriptionLabel = "Lunari sedang berenang santai di dalam akuarium"
    ),
    BUBBLE_PLAY(
        statusLabel = "Main Gelembung",
        contentDescriptionLabel = "Lunari sedang mendekati dan bermain dengan gelembung"
    ),
    CURIOUS(
        statusLabel = "Penasaran",
        contentDescriptionLabel = "Lunari berhenti sejenak dan menatap dengan rasa penasaran"
    ),
    EXPLORE(
        statusLabel = "Menjelajah",
        contentDescriptionLabel = "Lunari berenang menjelajahi balik rumput laut"
    ),
    TAP_INTERACTION(
        statusLabel = "Senang",
        contentDescriptionLabel = "Lunari bereaksi senang setelah disentuh"
    ),
    SPECIAL_EVENT(
        statusLabel = "Istirahat",
        contentDescriptionLabel = "Lunari sedang beristirahat tenang di dasar akuarium"
    );

    /**
     * Maps the habitat behavior to the existing articulated LunariCharacterCanvas rig
     * without altering Lunari's silhouette, eyes, or species identity.
     */
    fun toCharacterState(stateElapsedSec: Float): LunariAnimationState = when (this) {
        IDLE -> LunariAnimationState.IDLE
        BUBBLE_PLAY -> if (stateElapsedSec >= 1.45f) LunariAnimationState.HAPPY else LunariAnimationState.IDLE
        CURIOUS -> LunariAnimationState.IDLE
        EXPLORE -> LunariAnimationState.IDLE
        TAP_INTERACTION -> LunariAnimationState.EXCITED
        SPECIAL_EVENT -> LunariAnimationState.SLEEP
    }
}

/**
 * Immutable ambient bubble trajectory specification.
 */
data class AquariumBubbleSpec(
    val baseXNorm: Float,
    val phaseOffset: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val wobbleAmpNorm: Float,
    val wobbleFreq: Float
)

/**
 * Dynamic short-lived bubble or splash droplet spawned by tap or bubble-play pops.
 */
data class DynamicBubbleParticle(
    val id: Long,
    val xNorm: Float,
    val yNorm: Float,
    val radiusDp: Float,
    val vxNormPerSec: Float,
    val vyNormPerSec: Float,
    val ageSec: Float = 0f,
    val lifeSec: Float = 1.6f
) {
    val progress: Float get() = (ageSec / lifeSec).coerceIn(0f, 1f)
    val isAlive: Boolean get() = ageSec < lifeSec && yNorm > 0.08f
}

/**
 * Expanding ring + sparkle pop effect shown when Lunari pops the play bubble.
 */
data class BubblePopEffect(
    val xNorm: Float,
    val yNorm: Float,
    val progress: Float
)

/**
 * Target pose computed smoothly for Lunari inside the tank at a given state elapsed time.
 */
data class LunariPoseTarget(
    val xNorm: Float,
    val yNorm: Float,
    val tiltDeg: Float,
    val scale: Float,
    val facingScaleX: Float
)

/**
 * Pure, deterministic state-machine helper governing transitions, durations,
 * and organic swimming trajectories for Lunari's Living Aquarium.
 */
object LunariAquariumStateMachine {
    const val IDLE_MIN_DURATION_SEC = 5.4f
    const val BUBBLE_PLAY_DURATION_SEC = 3.1f
    const val CURIOUS_DURATION_SEC = 2.9f
    const val EXPLORE_DURATION_SEC = 4.6f
    const val TAP_INTERACTION_DURATION_SEC = 2.3f
    const val SPECIAL_EVENT_DURATION_SEC = 5.8f

    const val BUBBLE_TARGET_X = 0.72f
    const val BUBBLE_TARGET_Y = 0.36f
    const val BUBBLE_POP_TIME_SEC = 1.45f

    val ambientBubbles: List<AquariumBubbleSpec> = listOf(
        AquariumBubbleSpec(0.11f, 0.08f, 3.2f, 0.78f, 0.012f, 2.2f),
        AquariumBubbleSpec(0.16f, 0.56f, 5.4f, 0.62f, 0.015f, 1.8f),
        AquariumBubbleSpec(0.24f, 0.25f, 2.6f, 0.92f, 0.010f, 2.6f),
        AquariumBubbleSpec(0.32f, 0.72f, 4.2f, 0.70f, 0.014f, 2.0f),
        AquariumBubbleSpec(0.41f, 0.38f, 3.0f, 0.85f, 0.011f, 2.4f),
        AquariumBubbleSpec(0.56f, 0.14f, 4.8f, 0.64f, 0.015f, 1.9f),
        AquariumBubbleSpec(0.63f, 0.61f, 2.8f, 0.95f, 0.012f, 2.7f),
        AquariumBubbleSpec(0.70f, 0.86f, 5.0f, 0.58f, 0.014f, 1.7f),
        AquariumBubbleSpec(0.77f, 0.32f, 3.6f, 0.80f, 0.012f, 2.3f),
        AquariumBubbleSpec(0.84f, 0.69f, 4.5f, 0.67f, 0.013f, 2.1f),
        AquariumBubbleSpec(0.90f, 0.19f, 2.7f, 0.88f, 0.009f, 2.5f)
    )

    fun durationFor(state: LivingAquariumState): Float = when (state) {
        LivingAquariumState.IDLE -> IDLE_MIN_DURATION_SEC
        LivingAquariumState.BUBBLE_PLAY -> BUBBLE_PLAY_DURATION_SEC
        LivingAquariumState.CURIOUS -> CURIOUS_DURATION_SEC
        LivingAquariumState.EXPLORE -> EXPLORE_DURATION_SEC
        LivingAquariumState.TAP_INTERACTION -> TAP_INTERACTION_DURATION_SEC
        LivingAquariumState.SPECIAL_EVENT -> SPECIAL_EVENT_DURATION_SEC
    }

    /**
     * Picks the next autonomous state after finishing the current one.
     * Special sleep event occurs infrequently (every ~5 idle cycles) so it feels magical.
     */
    fun nextAutonomousState(
        current: LivingAquariumState,
        completedIdleCycles: Int,
        random: Random = Random.Default
    ): LivingAquariumState {
        if (current != LivingAquariumState.IDLE) {
            return LivingAquariumState.IDLE
        }
        if (completedIdleCycles > 0 && completedIdleCycles % 5 == 0) {
            return LivingAquariumState.SPECIAL_EVENT
        }
        val roll = random.nextFloat()
        return when {
            roll < 0.34f -> LivingAquariumState.EXPLORE
            roll < 0.67f -> LivingAquariumState.CURIOUS
            else -> LivingAquariumState.BUBBLE_PLAY
        }
    }

    /**
     * Computes target normalized tank coordinates (0..1) and gentle rotation for Lunari
     * across each of the six habitat states.
     */
    fun targetPose(
        state: LivingAquariumState,
        globalTimeSec: Float,
        stateElapsedSec: Float,
        hasNewNotificationCue: Boolean = false
    ): LunariPoseTarget {
        val gentleWave = sin(globalTimeSec * 1.15f)
        val verticalBob = sin(globalTimeSec * 1.65f)
        return when (state) {
            LivingAquariumState.IDLE -> {
                val x = 0.50f + sin(globalTimeSec * 0.42f) * 0.11f
                val y = 0.49f + verticalBob * 0.036f
                val tilt = cos(globalTimeSec * 0.42f) * 4.5f + gentleWave * 1.6f
                LunariPoseTarget(
                    xNorm = x,
                    yNorm = y,
                    tiltDeg = tilt,
                    scale = 1.0f,
                    facingScaleX = 1f
                )
            }

            LivingAquariumState.BUBBLE_PLAY -> {
                val t = (stateElapsedSec / BUBBLE_PLAY_DURATION_SEC).coerceIn(0f, 1f)
                val approach = if (t < 0.48f) {
                    smoothStep(t / 0.48f)
                } else {
                    1f - smoothStep(((t - 0.56f) / 0.44f).coerceIn(0f, 1f))
                }
                val burstHop = if (t in 0.46f..0.68f) {
                    sin(((t - 0.46f) / 0.22f) * PI.toFloat()) * 0.045f
                } else {
                    0f
                }
                LunariPoseTarget(
                    xNorm = lerp(0.50f, 0.61f, approach),
                    yNorm = lerp(0.51f, 0.41f, approach) - burstHop,
                    tiltDeg = lerp(0f, -12f, approach) + sin(stateElapsedSec * 5f) * 2.2f,
                    scale = lerp(1.0f, 1.04f, approach),
                    facingScaleX = 1f
                )
            }

            LivingAquariumState.CURIOUS -> {
                val t = (stateElapsedSec / CURIOUS_DURATION_SEC).coerceIn(0f, 1f)
                val focus = when {
                    t < 0.2f -> smoothStep(t / 0.2f)
                    t > 0.8f -> 1f - smoothStep((t - 0.8f) / 0.2f)
                    else -> 1f
                }
                val tiltPulse = sin(stateElapsedSec * 1.7f) * 3.5f
                LunariPoseTarget(
                    xNorm = 0.50f,
                    yNorm = 0.47f + sin(globalTimeSec * 1.2f) * 0.015f,
                    tiltDeg = (-7.5f + tiltPulse) * focus,
                    scale = lerp(1.0f, 1.07f, focus),
                    facingScaleX = 1f
                )
            }

            LivingAquariumState.EXPLORE -> {
                val t = (stateElapsedSec / EXPLORE_DURATION_SEC).coerceIn(0f, 1f)
                val x = when {
                    t < 0.34f -> lerp(0.50f, 0.19f, smoothStep(t / 0.34f))
                    t < 0.54f -> 0.19f + sin((t - 0.34f) * 14f) * 0.015f
                    t < 0.84f -> lerp(0.19f, 0.58f, smoothStep((t - 0.54f) / 0.30f))
                    else -> lerp(0.58f, 0.50f, smoothStep((t - 0.84f) / 0.16f))
                }
                val y = when {
                    t < 0.34f -> lerp(0.49f, 0.55f, smoothStep(t / 0.34f))
                    t < 0.54f -> 0.54f + sin(stateElapsedSec * 2.1f) * 0.02f
                    else -> lerp(0.54f, 0.48f, smoothStep((t - 0.54f) / 0.46f))
                }
                val tilt = when {
                    t < 0.34f -> -7f
                    t < 0.54f -> 3.5f
                    t < 0.84f -> 7.5f
                    else -> -2f
                }
                val scale = if (t in 0.28f..0.58f) 0.94f else 1.0f
                LunariPoseTarget(
                    xNorm = x,
                    yNorm = y,
                    tiltDeg = tilt,
                    scale = scale,
                    facingScaleX = 1f
                )
            }

            LivingAquariumState.TAP_INTERACTION -> {
                val t = (stateElapsedSec / TAP_INTERACTION_DURATION_SEC).coerceIn(0f, 1f)
                val hopEnvelope = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                val wiggle = sin(t * PI.toFloat() * 4f) * 5.5f * (1f - t)
                LunariPoseTarget(
                    xNorm = 0.50f + sin(t * PI.toFloat() * 2f) * 0.025f,
                    yNorm = 0.49f - hopEnvelope * 0.095f,
                    tiltDeg = wiggle - hopEnvelope * 4f,
                    scale = 1.0f + hopEnvelope * 0.09f,
                    facingScaleX = 1f
                )
            }

            LivingAquariumState.SPECIAL_EVENT -> {
                val t = (stateElapsedSec / SPECIAL_EVENT_DURATION_SEC).coerceIn(0f, 1f)
                val restDepth = when {
                    t < 0.20f -> smoothStep(t / 0.20f)
                    t > 0.82f -> 1f - smoothStep((t - 0.82f) / 0.18f)
                    else -> 1f
                }
                val cueLift = if (hasNewNotificationCue) -0.05f else 0f
                LunariPoseTarget(
                    xNorm = 0.49f,
                    yNorm = lerp(0.50f, 0.59f + cueLift, restDepth) + sin(globalTimeSec * 0.9f) * 0.012f,
                    tiltDeg = lerp(0f, -3.5f, restDepth),
                    scale = lerp(1.0f, 0.98f, restDepth),
                    facingScaleX = 1f
                )
            }
        }
    }

    private fun smoothStep(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float {
        return start + (end - start) * fraction.coerceIn(0f, 1f)
    }
}
