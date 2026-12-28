package app.tarn.core

import kotlin.math.pow

private fun linear(grey: Float): Double =
    if (grey <= 0.04045f) grey / 12.92 else ((grey + 0.055) / 1.055).pow(2.4)

/** WCAG contrast between two greys, each from 0 (black) to 1 (white) as stored in an image. */
fun contrast(a: Float, b: Float): Double {
    val (dark, light) = listOf(linear(a), linear(b)).sorted()
    return (light + 0.05) / (dark + 0.05)
}

/**
 * How strongly to lay the [ground] shade over a picture so [text] stays readable on the part of the
 * picture closest to it in brightness. Never less than [least], and only as much as is needed.
 */
fun scrimFor(ground: Float, text: Float, darkest: Float, brightest: Float, least: Float, wanted: Double = 5.0): Float {
    val worst = if (text > ground) brightest else darkest
    for (percent in (least * 100).toInt()..100) {
        val strength = percent / 100f
        if (contrast(text, worst * (1 - strength) + ground * strength) >= wanted) return strength
    }
    return 1f
}
