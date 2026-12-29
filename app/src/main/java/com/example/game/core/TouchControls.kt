package com.example.game.core

import android.content.Context
import kotlin.math.sqrt

enum class ControlMode(val label: String, val subtitle: String) {
    JOYSTICK_CROSSHAIR(
        label = "Joystick & Crosshair",
        subtitle = "360° analog stick, fixed center crosshair, dedicated action buttons",
    ),
    JOYSTICK_TAP(
        label = "Joystick & Tap",
        subtitle = "360° analog stick + tap anywhere to place/attack, hold to mine",
    ),
    DPAD_TAP(
        label = "D-Pad & Tap",
        subtitle = "Classic 4-way arrows + direct tap-to-interact",
    ),
}

enum class HudElementId(val label: String) {
    MOVEMENT("Move Pad"),
    SNEAK("Sneak"),
    SPRINT("Sprint"),
    JUMP("Jump"),
    MINE("Mine"),
    PLACE("Place"),
    ATTACK("Attack"),
    HOTBAR("Hotbar"),
}

data class HudElementPlacement(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val opacity: Float = 1f,
)

data class TouchSettings(
    val controlMode: ControlMode = ControlMode.JOYSTICK_CROSSHAIR,
    val splitControls: Boolean = false,
    val sensitivity: Int = 45, // 0..100 Bedrock scale
    val autoJump: Boolean = true,
    val sprintUsingJoystick: Boolean = true,
    val staticJoystick: Boolean = true,
    val toggleCrouch: Boolean = true,
    val invertYAxis: Boolean = false,
    val leftyMode: Boolean = false,
    val globalScale: Float = 1.0f, // 0.70f..1.50f
    val globalOpacity: Float = 0.92f, // 0.25f..1.00f
    val placements: Map<HudElementId, HudElementPlacement> = emptyMap(),
) {
    fun placementFor(id: HudElementId): HudElementPlacement =
        placements[id] ?: HudElementPlacement()

    fun effectiveScale(id: HudElementId): Float =
        (globalScale * placementFor(id).scale).coerceIn(0.60f, 1.80f)

    fun effectiveOpacity(id: HudElementId): Float =
        (globalOpacity * placementFor(id).opacity).coerceIn(0.20f, 1.00f)

    fun lookSensitivityMultiplier(): Float = sensitivityToMultiplier(sensitivity)

    fun shouldShowCrosshair(): Boolean =
        controlMode == ControlMode.JOYSTICK_CROSSHAIR ||
            (controlMode == ControlMode.DPAD_TAP && splitControls)

    fun isTapToInteract(): Boolean = controlMode != ControlMode.JOYSTICK_CROSSHAIR

    companion object {
        fun sensitivityToMultiplier(sens: Int): Float =
            0.06f + (sens.coerceIn(0, 100) / 100f) * 0.54f

        fun multiplierToSensitivity(mult: Float): Int =
            (((mult - 0.06f) / 0.54f) * 100f).toInt().coerceIn(0, 100)
    }
}

enum class ContextActionKind {
    NONE,
    FEED_ANIMAL,
    MILK_COW,
    SHEAR_SHEEP,
    SUMMON_ALTAR,
    SOCKET_EYE,
    ENTER_PORTAL,
    PLACE_ON_FACE,
    REEL_FISHING,
    OPEN_CHEST,
    EDIT_SIGN,
    TOGGLE_DOOR,
    TOGGLE_LEVER,
    CYCLE_JUKEBOX,
    USE_COMPOSTER,
    FORAGE_BUSH,
    PICK_LOCK,
    CRACK_SAFE,
    DISARM_TRAP,
    HACK_TERMINAL,
    COLLECT_WATER,
    PULP_CORPSE,
    BUILD_GHOST,
    SLEEP_COT,
    USE_WORKBENCH,
    USE_STOVE,
    TOGGLE_MANHOLE,
    TOGGLE_CURTAIN,
    BUTCHER_ANIMAL_CORPSE,
    INTERACT_BUTCHER_RACK,
    CLIMB_FENCE,
    THIRD_RAIL_TAP,
    WATER_CROP,
    DRAW_WATER_FIXTURE,
    SIPHON_FUEL_FIXTURE,
    REFUEL_FUEL_BARREL,
    GATHER_BRASS,
    CLEAN_BLOOD,
    LISTEN_DOOR,
    RETRIEVE_PACK,
    PLANT_C4,
}

data class ContextActionPrompt(
    val kind: ContextActionKind,
    val text: UiText,
) {
    constructor(kind: ContextActionKind, label: String) : this(kind, UiText.Literal(label))
    val label: String get() = text.fallbackText()
}

/**
 * Pure JVM-safe string codec for storing TouchSettings & per-element layouts inside
 * SharedPreferences with zero external JSON libraries.
 */
object TouchSettingsCodec {
    fun serialize(s: TouchSettings): String {
        val sb = StringBuilder()
        sb.append("mode=").append(s.controlMode.name).append(';')
        sb.append("split=").append(s.splitControls).append(';')
        sb.append("sens=").append(s.sensitivity).append(';')
        sb.append("autoJump=").append(s.autoJump).append(';')
        sb.append("sprintStick=").append(s.sprintUsingJoystick).append(';')
        sb.append("staticStick=").append(s.staticJoystick).append(';')
        sb.append("toggleCrouch=").append(s.toggleCrouch).append(';')
        sb.append("invertY=").append(s.invertYAxis).append(';')
        sb.append("lefty=").append(s.leftyMode).append(';')
        sb.append("gScale=").append(s.globalScale).append(';')
        sb.append("gAlpha=").append(s.globalOpacity).append(';')
        for ((id, p) in s.placements) {
            sb.append("el_").append(id.name).append('=')
                .append(p.offsetX).append(',')
                .append(p.offsetY).append(',')
                .append(p.scale).append(',')
                .append(p.opacity).append(';')
        }
        return sb.toString()
    }

    fun deserialize(raw: String?): TouchSettings {
        if (raw.isNullOrBlank()) return TouchSettings()
        var mode = ControlMode.JOYSTICK_CROSSHAIR
        var split = false
        var sens = 45
        var autoJump = true
        var sprintStick = true
        var staticStick = true
        var toggleCrouch = true
        var invertY = false
        var lefty = false
        var gScale = 1.0f
        var gAlpha = 0.92f
        val placements = mutableMapOf<HudElementId, HudElementPlacement>()

        for (token in raw.split(';')) {
            val eq = token.indexOf('=')
            if (eq <= 0) continue
            val k = token.substring(0, eq)
            val v = token.substring(eq + 1)
            when {
                k == "mode" -> mode = runCatching { ControlMode.valueOf(v) }.getOrDefault(mode)
                k == "split" -> split = v.toBooleanStrictOrNull() ?: split
                k == "sens" -> sens = v.toIntOrNull()?.coerceIn(0, 100) ?: sens
                k == "autoJump" -> autoJump = v.toBooleanStrictOrNull() ?: autoJump
                k == "sprintStick" -> sprintStick = v.toBooleanStrictOrNull() ?: sprintStick
                k == "staticStick" -> staticStick = v.toBooleanStrictOrNull() ?: staticStick
                k == "toggleCrouch" -> toggleCrouch = v.toBooleanStrictOrNull() ?: toggleCrouch
                k == "invertY" -> invertY = v.toBooleanStrictOrNull() ?: invertY
                k == "lefty" -> lefty = v.toBooleanStrictOrNull() ?: lefty
                k == "gScale" -> gScale = v.toFloatOrNull()?.coerceIn(0.70f, 1.50f) ?: gScale
                k == "gAlpha" -> gAlpha = v.toFloatOrNull()?.coerceIn(0.25f, 1.00f) ?: gAlpha
                k.startsWith("el_") -> {
                    val id = runCatching { HudElementId.valueOf(k.removePrefix("el_")) }.getOrNull() ?: continue
                    val parts = v.split(',')
                    if (parts.size == 4) {
                        val ox = parts[0].toFloatOrNull()?.coerceIn(-480f, 480f) ?: 0f
                        val oy = parts[1].toFloatOrNull()?.coerceIn(-280f, 280f) ?: 0f
                        val sc = parts[2].toFloatOrNull()?.coerceIn(0.65f, 1.65f) ?: 1f
                        val op = parts[3].toFloatOrNull()?.coerceIn(0.25f, 1.0f) ?: 1f
                        placements[id] = HudElementPlacement(ox, oy, sc, op)
                    }
                }
            }
        }
        return TouchSettings(
            controlMode = mode,
            splitControls = split,
            sensitivity = sens,
            autoJump = autoJump,
            sprintUsingJoystick = sprintStick,
            staticJoystick = staticStick,
            toggleCrouch = toggleCrouch,
            invertYAxis = invertY,
            leftyMode = lefty,
            globalScale = gScale,
            globalOpacity = gAlpha,
            placements = placements,
        )
    }
}

class TouchSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("voidcraft_touch_prefs", Context.MODE_PRIVATE)

    fun load(): TouchSettings = TouchSettingsCodec.deserialize(prefs.getString(KEY_SETTINGS, null))

    fun save(settings: TouchSettings) {
        prefs.edit().putString(KEY_SETTINGS, TouchSettingsCodec.serialize(settings)).apply()
    }

    private companion object {
        const val KEY_SETTINGS = "touch_settings_v1"
    }
}

/**
 * Pure JVM math helpers for classic D-Pad diagonal sliding and NDC screen-tap ray unprojection.
 */
object TouchInputMath {
    /**
     * Converts a touch offset relative to the D-Pad center (normalized to -1..1)
     * into a normalized movement vector supporting seamless diagonal sliding.
     */
    fun dpadDirectionForOffset(nx: Float, ny: Float, deadzone: Float = 0.22f): Pair<Float, Float> {
        val len = sqrt(nx * nx + ny * ny)
        if (len < deadzone) return 0f to 0f
        val sx = when {
            nx > 0.34f -> 1f
            nx < -0.34f -> -1f
            else -> 0f
        }
        val sy = when {
            ny > 0.34f -> 1f
            ny < -0.34f -> -1f
            else -> 0f
        }
        val mag = sqrt(sx * sx + sy * sy)
        return if (mag > 0f) (sx / mag) to (sy / mag) else 0f to 0f
    }

    /**
     * Pure column-major 4x4 matrix-vector multiply + perspective divide to unproject
     * an NDC screen point (x, y in -1..1) using an inverse view-projection matrix.
     * Works identically on Android GLThread and headless JVM unit tests.
     */
    fun unprojectNdcRay(
        invViewProj: FloatArray,
        ndcX: Float,
        ndcY: Float,
    ): Pair<FloatArray, FloatArray> {
        val near = mulMat4Vec4(invViewProj, ndcX, ndcY, -1f, 1f)
        val far = mulMat4Vec4(invViewProj, ndcX, ndcY, 1f, 1f)
        val nw = if (kotlin.math.abs(near[3]) > 1e-6f) near[3] else 1f
        val fw = if (kotlin.math.abs(far[3]) > 1e-6f) far[3] else 1f
        val ox = near[0] / nw
        val oy = near[1] / nw
        val oz = near[2] / nw
        var dx = (far[0] / fw) - ox
        var dy = (far[1] / fw) - oy
        var dz = (far[2] / fw) - oz
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f)
        dx /= len; dy /= len; dz /= len
        return floatArrayOf(ox, oy, oz) to floatArrayOf(dx, dy, dz)
    }

    private fun mulMat4Vec4(m: FloatArray, x: Float, y: Float, z: Float, w: Float): FloatArray = floatArrayOf(
        m[0] * x + m[4] * y + m[8] * z + m[12] * w,
        m[1] * x + m[5] * y + m[9] * z + m[13] * w,
        m[2] * x + m[6] * y + m[10] * z + m[14] * w,
        m[3] * x + m[7] * y + m[11] * z + m[15] * w,
    )
}
