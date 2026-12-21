package com.aura.phone.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
import android.content.pm.PackageManager.DONT_KILL_APP
import android.os.Build
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import com.aura.phone.R
import com.aura.phone.core.settings.AppIconShape
import com.aura.phone.core.designsystem.theme.ThemeMode

internal class LaunchAppearance(
    private val alias: String,
    @DrawableRes val mark: Int,
    @StyleRes val splash: Int
) {
    fun component(context: Context, shape: AppIconShape) =
        ComponentName(context, "com.aura.phone.launcher.$alias${shape.suffix}")
}

internal val ThemeMode.launchAppearance: LaunchAppearance get() = when (this) {
    ThemeMode.VICE_CITY -> LaunchAppearance("ViceCity", R.drawable.line_icon_foreground, 0)
    ThemeMode.OLED_GRADIENT -> LaunchAppearance("OledGradient", R.drawable.line_oled_gradient_mark, R.style.Theme_AURAPhone_OledGradient)
    ThemeMode.ARCTIC_GLOW -> LaunchAppearance("ArcticGlow", R.drawable.line_arctic_glow_mark, R.style.Theme_AURAPhone_ArcticGlow)
    ThemeMode.CHERRY_MIST -> LaunchAppearance("CherryMist", R.drawable.line_cherry_mist_mark, R.style.Theme_AURAPhone_CherryMist)
    ThemeMode.SUNSET_CORE -> LaunchAppearance("SunsetCore", R.drawable.line_sunset_core_mark, R.style.Theme_AURAPhone_SunsetCore)
    ThemeMode.VIOLET_HAZE -> LaunchAppearance("VioletHaze", R.drawable.line_violet_haze_mark, R.style.Theme_AURAPhone_VioletHaze)
    ThemeMode.MIDNIGHT_SHIFT -> LaunchAppearance("MidnightShift", R.drawable.line_midnight_shift_mark, R.style.Theme_AURAPhone_MidnightShift)
}

@DrawableRes
internal fun ThemeMode.launchIcon(shape: AppIconShape): Int = when (this) {
    ThemeMode.VICE_CITY -> when (shape) {
        AppIconShape.SYSTEM_DEFAULT -> R.mipmap.line_launcher
        AppIconShape.CIRCLE -> R.mipmap.line_launcher_circle
        AppIconShape.ROUNDED_SQUARE -> R.mipmap.line_launcher_rounded_square
        AppIconShape.SQUIRCLE -> R.mipmap.line_launcher_squircle
        AppIconShape.TEARDROP -> R.mipmap.line_launcher_teardrop
        AppIconShape.HEXAGON -> R.mipmap.line_launcher_hexagon
        AppIconShape.ROUNDED_HEXAGON -> R.mipmap.line_launcher_rounded_hexagon
    }
    ThemeMode.OLED_GRADIENT -> when (shape) {
        AppIconShape.SYSTEM_DEFAULT -> R.mipmap.line_oled_gradient
        AppIconShape.CIRCLE -> R.mipmap.line_oled_gradient_circle
        AppIconShape.ROUNDED_SQUARE -> R.mipmap.line_oled_gradient_rounded_square
        AppIconShape.SQUIRCLE -> R.mipmap.line_oled_gradient_squircle
        AppIconShape.TEARDROP -> R.mipmap.line_oled_gradient_teardrop
        AppIconShape.HEXAGON -> R.mipmap.line_oled_gradient_hexagon
        AppIconShape.ROUNDED_HEXAGON -> R.mipmap.line_oled_gradient_rounded_hexagon
    }
    ThemeMode.ARCTIC_GLOW -> when (shape) {
        AppIconShape.SYSTEM_DEFAULT -> R.mipmap.line_arctic_glow
        AppIconShape.CIRCLE -> R.mipmap.line_arctic_glow_circle
        AppIconShape.ROUNDED_SQUARE -> R.mipmap.line_arctic_glow_rounded_square
        AppIconShape.SQUIRCLE -> R.mipmap.line_arctic_glow_squircle
        AppIconShape.TEARDROP -> R.mipmap.line_arctic_glow_teardrop
        AppIconShape.HEXAGON -> R.mipmap.line_arctic_glow_hexagon
        AppIconShape.ROUNDED_HEXAGON -> R.mipmap.line_arctic_glow_rounded_hexagon
    }
    ThemeMode.CHERRY_MIST -> when (shape) {
        AppIconShape.SYSTEM_DEFAULT -> R.mipmap.line_cherry_mist
        AppIconShape.CIRCLE -> R.mipmap.line_cherry_mist_circle
        AppIconShape.ROUNDED_SQUARE -> R.mipmap.line_cherry_mist_rounded_square
        AppIconShape.SQUIRCLE -> R.mipmap.line_cherry_mist_squircle
        AppIconShape.TEARDROP -> R.mipmap.line_cherry_mist_teardrop
        AppIconShape.HEXAGON -> R.mipmap.line_cherry_mist_hexagon
        AppIconShape.ROUNDED_HEXAGON -> R.mipmap.line_cherry_mist_rounded_hexagon
    }
    ThemeMode.SUNSET_CORE -> when (shape) {
        AppIconShape.SYSTEM_DEFAULT -> R.mipmap.line_sunset_core
        AppIconShape.CIRCLE -> R.mipmap.line_sunset_core_circle
        AppIconShape.ROUNDED_SQUARE -> R.mipmap.line_sunset_core_rounded_square
        AppIconShape.SQUIRCLE -> R.mipmap.line_sunset_core_squircle
        AppIconShape.TEARDROP -> R.mipmap.line_sunset_core_teardrop
        AppIconShape.HEXAGON -> R.mipmap.line_sunset_core_hexagon
        AppIconShape.ROUNDED_HEXAGON -> R.mipmap.line_sunset_core_rounded_hexagon
    }
    ThemeMode.VIOLET_HAZE -> when (shape) {
        AppIconShape.SYSTEM_DEFAULT -> R.mipmap.line_violet_haze
        AppIconShape.CIRCLE -> R.mipmap.line_violet_haze_circle
        AppIconShape.ROUNDED_SQUARE -> R.mipmap.line_violet_haze_rounded_square
        AppIconShape.SQUIRCLE -> R.mipmap.line_violet_haze_squircle
        AppIconShape.TEARDROP -> R.mipmap.line_violet_haze_teardrop
        AppIconShape.HEXAGON -> R.mipmap.line_violet_haze_hexagon
        AppIconShape.ROUNDED_HEXAGON -> R.mipmap.line_violet_haze_rounded_hexagon
    }
    ThemeMode.MIDNIGHT_SHIFT -> when (shape) {
        AppIconShape.SYSTEM_DEFAULT -> R.mipmap.line_midnight_shift
        AppIconShape.CIRCLE -> R.mipmap.line_midnight_shift_circle
        AppIconShape.ROUNDED_SQUARE -> R.mipmap.line_midnight_shift_rounded_square
        AppIconShape.SQUIRCLE -> R.mipmap.line_midnight_shift_squircle
        AppIconShape.TEARDROP -> R.mipmap.line_midnight_shift_teardrop
        AppIconShape.HEXAGON -> R.mipmap.line_midnight_shift_hexagon
        AppIconShape.ROUNDED_HEXAGON -> R.mipmap.line_midnight_shift_rounded_hexagon
    }
}

internal fun Activity.applyLaunchAppearance(mode: ThemeMode, shape: AppIconShape) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching { splashScreen.setSplashScreenTheme(mode.launchAppearance.splash) }
            .onFailure { Log.w("LineLauncher", "Unable to update system splash", it) }
    }
    runCatching { selectLauncher(mode, shape) }
        .onFailure { Log.w("LineLauncher", "Unable to update launcher icon", it) }
}

// Serialize changes, including a restore or a quick sequence of theme selections.
@Synchronized
internal fun Context.selectLauncher(mode: ThemeMode, shape: AppIconShape) {
    val pm = packageManager
    val target = mode.launchAppearance.component(this, shape)
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
    val active = pm.queryIntentActivities(intent, 0)
        .map { ComponentName(packageName, it.activityInfo.name) }
        .filter { it.className.startsWith("com.aura.phone.launcher.") }
    if (active.singleOrNull() == target) return
    val changes = buildList {
        if (target !in active) add(target to COMPONENT_ENABLED_STATE_ENABLED)
        active.filter { it != target }.forEach { add(it to COMPONENT_ENABLED_STATE_DISABLED) }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.setComponentEnabledSettings(changes.map { (component, state) ->
            PackageManager.ComponentEnabledSetting(component, state, DONT_KILL_APP)
        })
    } else {
        // Never leave the user without a launchable entry if the second operation fails.
        changes.forEach { (component, state) ->
            pm.setComponentEnabledSetting(component, state, DONT_KILL_APP)
        }
    }
}
