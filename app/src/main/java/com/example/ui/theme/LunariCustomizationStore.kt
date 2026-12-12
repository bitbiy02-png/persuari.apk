package com.example.ui.theme

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object LunariCustomizationStore {
    private const val PREFS_NAME = "persuari_lunari_customization_prefs"
    private const val KEY_CONFIG_JSON = "lunari_customization_json"

    fun load(context: Context): LunariCustomizationConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return LunariCustomizationConfig()
        return deserialize(raw)
    }

    fun save(context: Context, config: LunariCustomizationConfig): LunariCustomizationConfig {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG_JSON, serialize(config))
            .apply()
        return config
    }

    fun reset(context: Context): LunariCustomizationConfig {
        val defaults = LunariCustomizationConfig()
        return save(context, defaults)
    }

    fun serialize(config: LunariCustomizationConfig): String {
        val propsArr = JSONArray()
        config.aquariumProps.forEach { prop ->
            propsArr.put(
                JSONObject().apply {
                    put("type", prop.type.id)
                    put("xNorm", prop.xNorm.toDouble())
                    put("yNorm", prop.yNorm.toDouble())
                    put("scale", prop.scale.toDouble())
                }
            )
        }
        return JSONObject().apply {
            put("outfit", config.outfit.id)
            put("hat", config.hat.id)
            put("headAccessory", config.headAccessory.id)
            put("bodyAccessory", config.bodyAccessory.id)
            put("ornament", config.ornament.id)
            put("mantlePalette", config.mantlePalette.id)
            put("expressionPreset", config.expressionPreset.id)
            put("aquariumTint", config.aquariumTint.id)
            put("aquariumProps", propsArr)
            put("syncWithActiveTheme", config.syncWithActiveTheme)
        }.toString()
    }

    fun deserialize(raw: String): LunariCustomizationConfig = runCatching {
        val o = JSONObject(raw)
        val propsArr = o.optJSONArray("aquariumProps")
        val props = if (propsArr != null) {
            buildList {
                for (i in 0 until propsArr.length()) {
                    val item = propsArr.optJSONObject(i) ?: continue
                    val type = AquariumPropType.fromId(item.optString("type")) ?: continue
                    add(
                        PlacedAquariumProp(
                            type = type,
                            xNorm = item.optDouble("xNorm", type.defaultX.toDouble()).toFloat().coerceIn(0.10f, 0.90f),
                            yNorm = item.optDouble("yNorm", type.defaultY.toDouble()).toFloat().coerceIn(0.22f, 0.90f),
                            scale = item.optDouble("scale", 1.0).toFloat().coerceIn(0.6f, 1.6f)
                        )
                    )
                }
            }
        } else {
            LunariCustomizationConfig.defaultAquariumProps()
        }

        LunariCustomizationConfig(
            outfit = LunariOutfit.fromId(o.optString("outfit")),
            hat = LunariHat.fromId(o.optString("hat")),
            headAccessory = LunariHeadAccessory.fromId(o.optString("headAccessory")),
            bodyAccessory = LunariBodyAccessory.fromId(o.optString("bodyAccessory")),
            ornament = LunariOrnament.fromId(o.optString("ornament")),
            mantlePalette = LunariMantlePalette.fromId(o.optString("mantlePalette")),
            expressionPreset = LunariExpressionPreset.fromId(o.optString("expressionPreset")),
            aquariumTint = AquariumTintPreset.fromId(o.optString("aquariumTint")),
            aquariumProps = props,
            syncWithActiveTheme = o.optBoolean("syncWithActiveTheme", false)
        )
    }.getOrDefault(LunariCustomizationConfig())
}
