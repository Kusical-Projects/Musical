
/*
 * Bluetooth proximity + transport protocol for Listen Together.
 *
 * Discovery uses BLE:
 *   - The host advertises a service with the room code + (short) username in service data.
 *   - Nearby app users scan for the service and surface a Join / Excuse popup.
 *
 * Once a peer wants to talk to the host it opens a classic Bluetooth (RFCOMM) socket.
 * Messages are newline-delimited JSON over the socket.
 */
package iad1tya.kusical.music.listentogether

import kotlinx.serialization.Serializable
import java.util.UUID

object BluetoothProtocol {
    /**
     * 128-bit service UUID used for BLE advertising and scanning.
     * [Kusical] Listen Together proximity service.
     */
    val SERVICE_UUID: UUID = UUID.fromString("4d57a21e-9c3e-4b3e-9e2a-7f2c1a6d8e01")

    /**
     * 16-bit BLE service UUID used for advertising/scannable service data.
     * Legacy BLE advertisements are capped at 31 bytes per packet, so a 128-bit
     * UUID + service-data payload overflows and the host never shows up in scans.
     * Advertising a 16-bit UUID (as service data) keeps every packet small enough
     * for legacy (non-extended) advertising on all devices.
     */
    val BLE_UUID_16: UUID = UUID.fromString("0000e51b-0000-1000-8000-00805f9b34fb")

    /**
     * SPP UUID used for the classic RFCOMM transport channel.
     */
    val SPP_UUID: UUID = UUID.fromString("4d57a21e-9c3e-4b3e-9e2a-7f2c1a6d8e02")

    const val SPP_SERVICE_NAME = "Kusical Listen Together"

    /**
     * Encode the BLE service-data payload for the PRIMARY advertisement as just
     * the room code. Keeping discovery-critical data in the ADV packet means a
     * room is found even on devices that drop scan responses. Budget:
     * 1 len + 1 type + 2 uuid + N data <= 31, room codes fit comfortably.
     */
    fun encodeBleAdvPayload(roomCode: String): ByteArray =
        roomCode.trim().uppercase().take(16).toByteArray(Charsets.UTF_8)

    /**
     * Encode the BLE service-data payload for the SCAN RESPONSE as
     * `ROOMCODE\nusername`. Room code is placed first so a truncated payload
     * still carries the code; the username is trimmed so the whole scan-response
     * service data stays within 31 bytes.
     */
    fun encodeBlePayload(username: String, roomCode: String): ByteArray {
        val code = roomCode.trim().uppercase().take(16)
        val maxUsername = (27 - (1 + code.length)).coerceAtLeast(0)
        val shortName = username.trim().take(maxUsername)
        return (code + "\n" + shortName).toByteArray(Charsets.UTF_8)
    }

    /** Decode a BLE service-data payload. Returns (username, roomCode) or null. */
    fun decodeBlePayload(data: ByteArray?): Pair<String, String>? {
        if (data == null) return null
        return try {
            val text = data.toString(Charsets.UTF_8)
            val parts = text.split("\n", limit = 2)
            val roomCode = parts[0].trim().uppercase()
            if (roomCode.length !in 4..16) return null
            val username = if (parts.size >= 2) parts[1].trim() else ""
            username to roomCode
        } catch (e: Exception) {
            null
        }
    }

    /** Frame types for the RFCOMM JSON protocol. */
    const val TYPE_HELLO = "hello"
    const val TYPE_HELLO_ACK = "hello_ack"
    const val TYPE_EXCUSE = "excuse"
    const val TYPE_PLAYBACK = "playback"
    const val TYPE_PING = "ping"
    const val TYPE_PONG = "pong"
    const val TYPE_BYE = "bye"

    /** Maximum number of classic Bluetooth peers the host will accept. */
    const val MAX_BT_PEERS = 8
}

@Serializable
data class BtFrame(
    val type: String,
    val username: String = "",
    val roomCode: String = "",
    val excuse: String = "",
    val payload: PlaybackActionPayload? = null
)

/** Pre-made college excuses shown to users who decline a nearby room. */
object BluetoothExcusePresets {
    val excuses: List<String> = listOf(
        "Sorry, doing an assignment",
        "Gotta go to class",
        "In the library studying",
        "Professor called, brb",
        "Taking a quiz right now",
        "My roommate's asleep",
        "Charging my phone, it's at 2%",
        "On the bus, headphones broke"
    )
}
