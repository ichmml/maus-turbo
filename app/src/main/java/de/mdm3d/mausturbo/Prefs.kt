package de.mdm3d.mausturbo

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val FILE = "maus_turbo"
    const val KEY_ENABLED = "enabled"
    const val KEY_SPEED = "speed"
    const val KEY_SIZE = "size"

    const val SPEED_MIN = 1.0f
    const val SPEED_MAX = 8.0f
    const val SPEED_DEFAULT = 2.5f

    fun get(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun enabled(ctx: Context) = get(ctx).getBoolean(KEY_ENABLED, true)
    fun setEnabled(ctx: Context, v: Boolean) = get(ctx).edit().putBoolean(KEY_ENABLED, v).apply()

    fun speed(ctx: Context) = get(ctx).getFloat(KEY_SPEED, SPEED_DEFAULT)
    fun setSpeed(ctx: Context, v: Float) = get(ctx).edit().putFloat(KEY_SPEED, v).apply()

    fun consent(ctx: Context) = get(ctx).getBoolean("consent", false)
    fun setConsent(ctx: Context) = get(ctx).edit().putBoolean("consent", true).apply()

    fun edgeGuard(ctx: Context) = get(ctx).getBoolean("edge", true)
    fun setEdgeGuard(ctx: Context, v: Boolean) = get(ctx).edit().putBoolean("edge", v).apply()

    fun floatButton(ctx: Context) = get(ctx).getBoolean("float", true)
    fun setFloatButton(ctx: Context, v: Boolean) = get(ctx).edit().putBoolean("float", v).apply()

    fun floatX(ctx: Context) = get(ctx).getInt("fx", -1)
    fun floatY(ctx: Context) = get(ctx).getInt("fy", -1)
    fun setFloatPos(ctx: Context, x: Int, y: Int) = get(ctx).edit().putInt("fx", x).putInt("fy", y).apply()

    /** Zeigergröße als Faktor 1.0 bis 3.0 */
    fun size(ctx: Context) = get(ctx).getFloat(KEY_SIZE, 1.5f)
    fun setSize(ctx: Context, v: Float) = get(ctx).edit().putFloat(KEY_SIZE, v).apply()
}
