package com.totaow.nativeclient.ui.design.liquid

import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.colorControls

/**
 * iOS 26 液态玻璃的「鲜艳度」：把身后内容饱和度提升到 1.5，
 * 让玻璃后的颜色更饱和、更有玻璃质感（区别于灰蒙蒙的纯毛玻璃）。
 */
fun BackdropEffectScope.vibrancy() {
    colorControls(
        brightness = 0f,
        contrast = 1f,
        saturation = 1.5f,
    )
}
