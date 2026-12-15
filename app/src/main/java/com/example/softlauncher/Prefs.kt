package com.example.softlauncher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class S(
    val skin: Int = 0, val corner: Int = 20, val margin: Int = 10, val opacity: Float = 0.75f,
    val deco: Boolean = true, val icon: Int = 56, val labels: Boolean = true,
    val rows: Int = 4, val cols: Int = 4, val locked: Boolean = false, val bg: Int = 0,
    val home: Map<String, Int> = emptyMap(), val dock: List<String> = emptyList()
)

fun S.toJson(): String {
    val o = JSONObject()
    o.put("skin", skin); o.put("corner", corner); o.put("margin", margin)
    o.put("opacity", opacity.toDouble()); o.put("deco", deco); o.put("icon", icon)
    o.put("labels", labels); o.put("rows", rows); o.put("cols", cols)
    o.put("locked", locked); o.put("bg", bg)
    val h = JSONObject(); home.forEach { (k, v) -> h.put(k, v) }
    o.put("home", h); o.put("dock", JSONArray(dock))
    return o.toString()
}

fun parseS(t: String): S? = try {
    val o = JSONObject(t); val d = S()
    val hm = mutableMapOf<String, Int>()
    o.optJSONObject("home")?.let { h -> h.keys().forEach { hm[it] = h.getInt(it) } }
    val da = o.optJSONArray("dock")
    val dl = if (da == null) emptyList() else (0 until da.length()).map { da.getString(it) }
    S(
        skin = o.optInt("skin", d.skin).coerceIn(0, 2),
        corner = o.optInt("corner", d.corner).coerceIn(12, 28),
        margin = o.optInt("margin", d.margin).coerceIn(0, 24),
        opacity = o.optDouble("opacity", d.opacity.toDouble()).toFloat().coerceIn(0.3f, 1f),
        deco = o.optBoolean("deco", d.deco), icon = o.optInt("icon", d.icon).coerceIn(40, 72),
        labels = o.optBoolean("labels", d.labels),
        rows = o.optInt("rows", d.rows).coerceIn(2, 6), cols = o.optInt("cols", d.cols).coerceIn(2, 6),
        locked = o.optBoolean("locked", d.locked), bg = o.optInt("bg", d.bg).coerceIn(0, 2),
        home = hm, dock = dl
    )
} catch (e: Exception) { null }

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    fun load(): S = sp.getString("s", null)?.let { parseS(it) } ?: S()
    fun save(s: S) { sp.edit().putString("s", s.toJson()).apply() }
}
