package com.auralis.offlineplayer.core.media

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.auralis.offlineplayer.core.model.AudioRouteInfo
import com.auralis.offlineplayer.core.model.AudioTechInfo
import com.auralis.offlineplayer.core.model.Track

class AudioPathInspector(private val context: Context) {
    fun currentRoute(): AudioRouteInfo {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()

        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (usb != null) {
            return AudioRouteInfo(
                label = usb.productName?.toString()?.ifBlank { "USB Audio" } ?: "USB Audio",
                routeType = "USB DAC",
                exclusivePathVerified = false,
                honestyNote = "Standard Android audio path. Direct bit-perfect output is not verified on this device/route.",
            )
        }

        val bluetooth = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (bluetooth != null) {
            return AudioRouteInfo(
                label = bluetooth.productName?.toString()?.ifBlank { "Bluetooth" } ?: "Bluetooth",
                routeType = "Bluetooth",
                exclusivePathVerified = false,
                honestyNote = "Bluetooth may re-encode audio. Active codec is controlled by Android and the headset.",
            )
        }

        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        if (wired != null) {
            return AudioRouteInfo(
                label = "Wired audio",
                routeType = "Wired",
                exclusivePathVerified = false,
                honestyNote = "Standard Android mixer path. Source sample rate does not guarantee DAC rate.",
            )
        }

        return AudioRouteInfo(
            label = "Device speaker",
            routeType = "Speaker",
            exclusivePathVerified = false,
            honestyNote = "Standard Android audio output. Exclusive/bit-perfect path is not available.",
        )
    }

    fun inspectTrack(track: Track, dspActive: Boolean): AudioTechInfo = AudioTechInfo(
        containerOrCodec = track.codec ?: track.mimeType ?: "Unknown",
        sampleRateHz = track.sampleRateHz,
        bitDepth = track.bitDepth,
        channelCount = track.channelCount,
        bitrateKbps = track.bitrateKbps,
        durationMs = track.durationMs,
        sizeBytes = track.sizeBytes,
        sourceQuality = track.sourceQuality,
        route = currentRoute(),
        dspActive = dspActive,
    )
}
