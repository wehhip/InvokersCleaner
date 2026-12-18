package com.invokers.cleaner

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class FilterProfile(
    val id: String,
    val name: String,
    val sourceUrlOrCode: String,
    val goldMaxStars: Int,
    val flatBottomToGold: Boolean,
    val minGoodSubsFor4Star: Int,
    val minGoodSubsFor5Star: Int,
    val minGoodSubsFor6Star: Int,
    val keepAnySpeedSub5Plus: Boolean
)

class FilterPresetManager(context: Context) {
    private val prefs = context.getSharedPreferences("invokers_filters", Context.MODE_PRIVATE)

    init {
        if (getAllProfiles().isEmpty()) {
            saveProfile(
                FilterProfile(
                    id = "gg_early",
                    name = "GGNoLuck: Early Game",
                    sourceUrlOrCode = "preset=officiel-debut",
                    goldMaxStars = 2,
                    flatBottomToGold = true,
                    minGoodSubsFor4Star = 1,
                    minGoodSubsFor5Star = 1,
                    minGoodSubsFor6Star = 0,
                    keepAnySpeedSub5Plus = true
                )
            )
            saveProfile(
                FilterProfile(
                    id = "gg_mid",
                    name = "GGNoLuck: Official Midgame",
                    sourceUrlOrCode = "preset=officiel-milieu",
                    goldMaxStars = 3,
                    flatBottomToGold = true,
                    minGoodSubsFor4Star = 3,
                    minGoodSubsFor5Star = 2,
                    minGoodSubsFor6Star = 1,
                    keepAnySpeedSub5Plus = true
                )
            )
            saveProfile(
                FilterProfile(
                    id = "gg_end",
                    name = "GGNoLuck: Endgame",
                    sourceUrlOrCode = "preset=officiel-fin",
                    goldMaxStars = 4,
                    flatBottomToGold = true,
                    minGoodSubsFor4Star = 4,
                    minGoodSubsFor5Star = 3,
                    minGoodSubsFor6Star = 2,
                    keepAnySpeedSub5Plus = false
                )
            )
            setActiveProfileId("gg_mid")
        }
    }

    fun importFromClipboardText(name: String, rawInput: String): FilterProfile {
        val clean = rawInput.trim()
        val profile = when {
            clean.contains("officiel-debut") -> getAllProfiles().first { it.id == "gg_early" }
                .copy(id = "custom_${System.currentTimeMillis()}", name = name, sourceUrlOrCode = clean)
            clean.contains("officiel-fin") -> getAllProfiles().first { it.id == "gg_end" }
                .copy(id = "custom_${System.currentTimeMillis()}", name = name, sourceUrlOrCode = clean)
            clean.startsWith("{") -> parseJsonRule(name, clean)
            else -> getAllProfiles().first { it.id == "gg_mid" }
                .copy(id = "custom_${System.currentTimeMillis()}", name = name, sourceUrlOrCode = clean)
        }
        saveProfile(profile)
        setActiveProfileId(profile.id)
        return profile
    }

    private fun parseJsonRule(name: String, jsonStr: String): FilterProfile {
        val obj = JSONObject(jsonStr)
        return FilterProfile(
            id = "custom_${System.currentTimeMillis()}",
            name = name.ifBlank { obj.optString("name", "Мой фильтр") },
            sourceUrlOrCode = jsonStr,
            goldMaxStars = obj.optInt("goldMaxStars", 3),
            flatBottomToGold = obj.optBoolean("flatBottomToGold", true),
            minGoodSubsFor4Star = obj.optInt("minGoodSubsFor4Star", 3),
            minGoodSubsFor5Star = obj.optInt("minGoodSubsFor5Star", 2),
            minGoodSubsFor6Star = obj.optInt("minGoodSubsFor6Star", 1),
            keepAnySpeedSub5Plus = obj.optBoolean("keepAnySpeedSub5Plus", true)
        )
    }

    fun saveProfile(profile: FilterProfile) {
        val list = getAllProfiles().filterNot { it.id == profile.id }.toMutableList()
        list.add(profile)
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("sourceUrlOrCode", p.sourceUrlOrCode)
                put("goldMaxStars", p.goldMaxStars)
                put("flatBottomToGold", p.flatBottomToGold)
                put("minGoodSubsFor4Star", p.minGoodSubsFor4Star)
                put("minGoodSubsFor5Star", p.minGoodSubsFor5Star)
                put("minGoodSubsFor6Star", p.minGoodSubsFor6Star)
                put("keepAnySpeedSub5Plus", p.keepAnySpeedSub5Plus)
            })
        }
        prefs.edit().putString("profiles_json", arr.toString()).apply()
    }

    fun getAllProfiles(): List<FilterProfile> {
        val raw = prefs.getString("profiles_json", null) ?: return emptyList()
        val arr = JSONArray(raw)
        val result = mutableListOf<FilterProfile>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            result.add(
                FilterProfile(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    sourceUrlOrCode = o.optString("sourceUrlOrCode", ""),
                    goldMaxStars = o.optInt("goldMaxStars", 3),
                    flatBottomToGold = o.optBoolean("flatBottomToGold", true),
                    minGoodSubsFor4Star = o.optInt("minGoodSubsFor4Star", 3),
                    minGoodSubsFor5Star = o.optInt("minGoodSubsFor5Star", 2),
                    minGoodSubsFor6Star = o.optInt("minGoodSubsFor6Star", 1),
                    keepAnySpeedSub5Plus = o.optBoolean("keepAnySpeedSub5Plus", true)
                )
            )
        }
        return result
    }

    fun setActiveProfileId(id: String) {
        prefs.edit().putString("active_id", id).apply()
    }

    fun getActiveProfile(): FilterProfile {
        val activeId = prefs.getString("active_id", "gg_mid")
        return getAllProfiles().firstOrNull { it.id == activeId } ?: getAllProfiles().first()
    }
}
