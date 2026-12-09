package io.github.unknownkade.notificationstorage.ui.history

import kotlin.math.abs

/**
 * True when every visible pixel of [argb] has the same color, give or take [tolerance] per
 * channel, as in a status-bar icon (one color on transparency). A contact photo or avatar has
 * more than one color. Nothing visible counts as monochrome.
 */
fun isMonochrome(argb: IntArray, tolerance: Int = 24): Boolean {
    var first = -1
    for (pixel in argb) {
        if ((pixel ushr 24) < 32) continue
        val rgb = pixel and 0xFFFFFF
        if (first == -1) {
            first = rgb
            continue
        }
        if (channelDiff(first, rgb, 16) > tolerance || channelDiff(first, rgb, 8) > tolerance || channelDiff(first, rgb, 0) > tolerance) {
            return false
        }
    }
    return true
}

private fun channelDiff(a: Int, b: Int, shift: Int) = abs(((a shr shift) and 0xFF) - ((b shr shift) and 0xFF))
