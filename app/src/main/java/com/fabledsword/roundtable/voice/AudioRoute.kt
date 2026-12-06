package com.fabledsword.roundtable.voice

import android.media.AudioDeviceInfo

/** Where call audio plays out (and, for a headset, captures from). */
enum class AudioRoute { Earpiece, Speaker, Bluetooth, Wired }

/** Map an [AudioDeviceInfo] type to a call [AudioRoute], or null for types we don't
 *  surface as a routing choice. */
internal fun routeForDeviceType(type: Int): AudioRoute? = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> AudioRoute.Earpiece
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioRoute.Speaker
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> AudioRoute.Bluetooth
    AudioDeviceInfo.TYPE_BLE_HEADSET -> AudioRoute.Bluetooth
    AudioDeviceInfo.TYPE_WIRED_HEADSET -> AudioRoute.Wired
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> AudioRoute.Wired
    AudioDeviceInfo.TYPE_USB_HEADSET -> AudioRoute.Wired
    else -> null
}
