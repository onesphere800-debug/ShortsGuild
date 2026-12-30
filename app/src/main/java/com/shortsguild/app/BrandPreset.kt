package com.shortsguild.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class BrandPreset(
    val name: String,
    val palette: String,
    val tagline: String,
    val customBackgrounds: List<Int>? = null,
    val customAccent: Int? = null
)

object BrandPresetStore {
    private const val PREFS = "shortsguild_brands"
    private const val KEY = "presets"

    val palettes = listOf("Midnight Violet", "Ocean Blue", "Sunset", "Emerald")

    fun all(context: Context): List<BrandPreset> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val customArray = item.optJSONArray("customBackgrounds")
                val custom = customArray?.let { values ->
                    (0 until values.length()).map { values.optInt(it) }
                }?.takeIf { it.size == 4 }
                val accent = if (item.has("customAccent")) item.optInt("customAccent") else null
                BrandPreset(
                    item.optString("name").trim(),
                    item.optString("palette", palettes.first()),
                    item.optString("tagline", "Create. Grow. Repeat."),
                    custom,
                    accent
                ).takeIf { it.name.isNotBlank() }
            }
        } catch (_: Exception) { emptyList() }
    }

    fun save(context: Context, preset: BrandPreset) {
        val existing = all(context).filterNot { it.name.equals(preset.name, ignoreCase = true) }
        val updated = (existing + preset).takeLast(20)
        val array = JSONArray()
        updated.forEach {
            val item = JSONObject()
                .put("name", it.name)
                .put("palette", it.palette)
                .put("tagline", it.tagline)
            it.customBackgrounds?.let { colors ->
                val colorArray = JSONArray()
                colors.forEach(colorArray::put)
                item.put("customBackgrounds", colorArray)
            }
            it.customAccent?.let { accent -> item.put("customAccent", accent) }
            array.put(item)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }

    fun delete(context: Context, name: String) {
        val array = JSONArray()
        all(context).filterNot { it.name == name }.forEach {
            val item = JSONObject().put("name", it.name).put("palette", it.palette).put("tagline", it.tagline)
            it.customBackgrounds?.let { colors ->
                val colorArray = JSONArray()
                colors.forEach(colorArray::put)
                item.put("customBackgrounds", colorArray)
            }
            it.customAccent?.let { accent -> item.put("customAccent", accent) }
            array.put(item)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }

    fun colors(preset: BrandPreset): Pair<IntArray, Int> {
        val backgrounds = preset.customBackgrounds
        val accent = preset.customAccent
        return if (backgrounds != null && backgrounds.size == 4 && accent != null) {
            backgrounds.toIntArray() to accent
        } else colors(preset.palette)
    }

    fun colors(palette: String): Pair<IntArray, Int> = when (palette) {
        "Ocean Blue" -> intArrayOf(0xFF082F49.toInt(), 0xFF0C4A6E.toInt(), 0xFF164E63.toInt(), 0xFF172554.toInt()) to 0xFF38BDF8.toInt()
        "Sunset" -> intArrayOf(0xFF431407.toInt(), 0xFF7C2D12.toInt(), 0xFF581C35.toInt(), 0xFF3F1D2E.toInt()) to 0xFFFFB86B.toInt()
        "Emerald" -> intArrayOf(0xFF052E2B.toInt(), 0xFF064E3B.toInt(), 0xFF134E4A.toInt(), 0xFF1F2937.toInt()) to 0xFF6EE7B7.toInt()
        else -> intArrayOf(0xFF171B36.toInt(), 0xFF252044.toInt(), 0xFF173B45.toInt(), 0xFF402B36.toInt()) to 0xFFBDB4FF.toInt()
    }
}
