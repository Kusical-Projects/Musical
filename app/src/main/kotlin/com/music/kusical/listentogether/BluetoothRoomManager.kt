/*
 * Bluetooth proximity discovery + classic RFCOMM transport for Listen Together.
 *
 * Host: BLE-advertises the room code + username, and listens on an RFCOMM socket.
 * Guest: scans for the BLE service, then (optionally) opens an RFCOMM link to the host.
 *
 * The RFCOMM link carries:
 *   - hello/hello_ack (identity handshake used for physical auto-approval)
 *   - excuse  (pre-made college excuses sent from a guest who declines to join)
 *   - playback (host -> guests low-latency playback actions; WebSocket remains fallback)
 */
package iad1tya.kusical.music.listentogether

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.widget.Toast
import androidx.core.app.ActivityCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.kusical.music.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.BufferOverflow

enum class BtDiscoveryState {
    OFF,
    ADVERTISING,
    SCANNING,
    HOSTING,
    CLIENT_CONNECTED
}

data class NearbyRoom(
    val deviceAddress: String,
    val username: String,
    val roomCode: String,
    val rssi: Int
)

data class HostExcuse(
    val username: String,
    val excuse: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Singleton
class BluetoothRoomManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "BtRoomManager"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val json = Json { ignoreUnknownKeys = true }

    private val _nearbyRooms = MutableStateFlow<List<NearbyRoom>>(emptyList())
    val nearbyRooms: StateFlow<List<NearbyRoom>> = _nearbyRooms.asStateFlow()

    private val _discoveryState = MutableStateFlow(BtDiscoveryState.OFF)
    val discoveryState: StateFlow<BtDiscoveryState> = _discoveryState.asStateFlow()

    private val _excuses = MutableStateFlow<List<HostExcuse>>(emptyList())
    val excuses: StateFlow<List<HostExcuse>> = _excuses.asStateFlow()

    private val _playbackEvents = MutableSharedFlow<PlaybackActionPayload>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val playbackEvents: SharedFlow<PlaybackActionPayload> = _playbackEvents.asSharedFlow()

    private val _verifiedPeers = MutableStateFlow<Set<String>>(emptySet())
    val verifiedPeers: StateFlow<Set<String>> = _verifiedPeers.asStateFlow()

    private val adapter: BluetoothAdapter? by lazy {
        try {
            context.getSystemService(BluetoothManager::class.java)?.adapter
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to get Bluetooth adapter")
            null
        }
    }

    private val leAdvertiser: BluetoothLeAdvertiser? by lazy { adapter?.bluetoothLeAdvertiser }
    private val leScanner: BluetoothLeScanner? by lazy { adapter?.bluetoothLeScanner }

    private var enabled = false
    private var username: String? = null
    private var roomCode: String? = null
    private var isHost = false
    private var inRoom = false

    private val peerConnections = ConcurrentHashMap<String, BtPeerConnection>()
    private val deviceUsernames = ConcurrentHashMap<String, String>()

    private var serverSocket: BluetoothServerSocket? = null
    private var acceptThread: Thread? = null
    private var advertiseCallback: AdvertiseCallback? = null
    private var scanCallback: ScanCallback? = null
    private var foregroundActive = false

    val isBluetoothEnabled: Boolean
        get() = try {
            adapter?.isEnabled == true
        } catch (e: Exception) {
            false
        }

    val isBluetoothAvailable: Boolean
        get() = adapter != null

    fun isBluetoothSyncActive(): Boolean =
        _discoveryState.value == BtDiscoveryState.CLIENT_CONNECTED

    fun isVerifiedPeer(targetUsername: String): Boolean =
        targetUsername.isNotBlank() && targetUsername in _verifiedPeers.value

    fun clearExcuses() {
        _excuses.value = emptyList()
    }

    fun missingPermissions(): List<String> {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelf(Manifest.permission.BLUETOOTH_CONNECT)) needed += Manifest.permission.BLUETOOTH_CONNECT
            if (checkSelf(Manifest.permission.BLUETOOTH_SCAN)) needed += Manifest.permission.BLUETOOTH_SCAN
            if (checkSelf(Manifest.permission.BLUETOOTH_ADVERTISE)) needed += Manifest.permission.BLUETOOTH_ADVERTISE
        } else {
            if (checkSelf(Manifest.permission.BLUETOOTH)) needed += Manifest.permission.BLUETOOTH
            if (checkSelf(Manifest.permission.BLUETOOTH_ADMIN)) needed += Manifest.permission.BLUETOOTH_ADMIN
            if (checkSelf(Manifest.permission.ACCESS_FINE_LOCATION)) needed += Manifest.permission.ACCESS_FINE_LOCATION
        }
        return needed
    }

    private fun checkSelf(permission: String): Boolean =
        ActivityCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED

    /** Call when the Listen Together toggle changes. */
    fun setEnabled(value: Boolean) {
        enabled = value
        refresh()
    }

    /** Call whenever the room lifecycle changes (created / joined / left / kicked). */
    fun refreshRoomState(username: String?, roomCode: String?, isHost: Boolean, inRoom: Boolean) {
        this.username = username
        this.roomCode = roomCode
        this.isHost = isHost
        this.inRoom = inRoom
        if (!inRoom) {
            _verifiedPeers.value = emptySet()
        }
        refresh()
    }

    fun startDiscovery() {
        if (!enabled) enabled = true
        refresh()
    }

    fun stopDiscovery() {
        enabled = false
        refresh()
    }

    private fun refresh() {
        if (!enabled || !isBluetoothEnabled || missingPermissions().isNotEmpty()) {
            stopAll()
            return
        }
        if (!inRoom && (_discoveryState.value == BtDiscoveryState.CLIENT_CONNECTED || peerConnections.isNotEmpty())) {
            closePeerLinks()
        }
        when {
            inRoom && isHost -> startHostMode()
            inRoom && !isHost && _discoveryState.value == BtDiscoveryState.CLIENT_CONNECTED ->
                ensureForeground()
            inRoom && !isHost -> startScan()
            else -> startScan()
        }
    }

    private fun closePeerLinks() {
        peerConnections.values.forEach { it.close() }
        peerConnections.clear()
        if (_discoveryState.value == BtDiscoveryState.CLIENT_CONNECTED) {
            setState(BtDiscoveryState.OFF)
        }
    }

    private fun ensureForeground() {
        startForegroundService()
    }

    private fun startHostMode() {
        stopScan()
        startAdvertise()
        startAcceptLoop()
        setState(BtDiscoveryState.HOSTING)
        startForegroundService()
    }

    private fun startScan() {
        stopAdvertise()
        stopAcceptLoop()
        if (_discoveryState.value == BtDiscoveryState.CLIENT_CONNECTED) return
        if (scanCallback != null) return
        _nearbyRooms.value = emptyList()
        setState(BtDiscoveryState.SCANNING)
        startForegroundService()
        val callback = ScanCallbackImpl()
        scanCallback = callback
        try {
            // Scan WITHOUT a UUID filter and match service data in the callback.
            // Some OEM stacks fail to match 16-bit service UUID filters, which
            // silently hides every host; matching raw service data is the most
            // robust path across devices.
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            leScanner?.startScan(null, settings, callback)
        } catch (e: Exception) {
            scanCallback = null
            Timber.tag(TAG).e(e, "Failed to start BLE scan")
        }
    }

    private fun startAdvertise() {
        if (advertiseCallback != null) return
        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                Timber.tag(TAG).d("BLE advertising started")
            }

            override fun onStartFailure(errorCode: Int) {
                Timber.tag(TAG).w("BLE advertising failed: $errorCode")
                advertiseCallback = null
                // Fall back to non-connectable advertising with the room code in
                // the primary ADV packet only. Some stacks reject connectable +
                // scan-response advertising; the fallback still lets hosts be found.
                startAdvertiseFallback()
            }
        }
        advertiseCallback = callback
        try {
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(true)
                .build()
            val advertiseData = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .addServiceUuid(ParcelUuid(BluetoothProtocol.BLE_UUID_16))
                .addServiceData(
                    ParcelUuid(BluetoothProtocol.BLE_UUID_16),
                    BluetoothProtocol.encodeBleAdvPayload(roomCode ?: "")
                )
                .build()
            val scanResponse = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .addServiceData(
                    ParcelUuid(BluetoothProtocol.BLE_UUID_16),
                    BluetoothProtocol.encodeBlePayload(username ?: "", roomCode ?: "")
                )
                .build()
            leAdvertiser?.startAdvertising(settings, advertiseData, scanResponse, callback)
        } catch (e: Exception) {
            advertiseCallback = null
            Timber.tag(TAG).e(e, "Failed to start BLE advertising")
            startAdvertiseFallback()
        }
    }

    private fun startAdvertiseFallback() {
        if (advertiseCallback != null) return
        if (!enabled || !inRoom || !isHost || roomCode.isNullOrBlank()) return
        val callback = object : AdvertiseCallback() {
            override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
                Timber.tag(TAG).d("BLE fallback advertising started")
            }

            override fun onStartFailure(errorCode: Int) {
                Timber.tag(TAG).w("BLE fallback advertising failed: $errorCode")
                advertiseCallback = null
            }
        }
        advertiseCallback = callback
        try {
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(false)
                .build()
            val advertiseData = AdvertiseData.Builder()
                .setIncludeDeviceName(false)
                .addServiceUuid(ParcelUuid(BluetoothProtocol.BLE_UUID_16))
                .addServiceData(
                    ParcelUuid(BluetoothProtocol.BLE_UUID_16),
                    BluetoothProtocol.encodeBleAdvPayload(roomCode ?: "")
                )
                .build()
            leAdvertiser?.startAdvertising(settings, advertiseData, callback)
        } catch (e: Exception) {
            advertiseCallback = null
            Timber.tag(TAG).e(e, "Failed to start BLE fallback advertising")
        }
    }

    private fun stopAdvertise() {
        try {
            advertiseCallback?.let { leAdvertiser?.stopAdvertising(it) }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to stop BLE advertising")
        }
        advertiseCallback = null
    }

    private fun stopScan() {
        try {
            scanCallback?.let { leScanner?.stopScan(it) }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to stop BLE scan")
        }
        scanCallback = null
    }

    private fun setState(state: BtDiscoveryState) {
        if (_discoveryState.value != state) {
            _discoveryState.value = state
        }
    }

    private fun startAcceptLoop() {
        if (acceptThread?.isAlive == true) return
        try {
            if (serverSocket == null) {
                serverSocket = adapter?.listenUsingInsecureRfcommWithServiceRecord(
                    BluetoothProtocol.SPP_SERVICE_NAME,
                    BluetoothProtocol.SPP_UUID
                )
            }
            acceptThread = Thread {
                acceptLoop()
            }.apply { isDaemon = true; start() }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to start RFCOMM accept loop")
        }
    }

    private fun acceptLoop() {
        while (true) {
            val socket: BluetoothSocket
            try {
                socket = serverSocket?.accept() ?: break
            } catch (e: Exception) {
                Timber.tag(TAG).w("Accept loop ended: ${e.message}")
                break
            }
            if (peerConnections.size >= BluetoothProtocol.MAX_BT_PEERS) {
                try {
                    socket.close()
                } catch (e: Exception) {
                    // ignore
                }
                continue
            }
            val address = try {
                socket.remoteDevice.address
            } catch (e: Exception) {
                "unknown"
            }
            val connection = BtPeerConnection(socket, ::onHostFrame) {
                peerConnections.remove(address)
            }
            peerConnections[address] = connection
            connection.send(BtFrame(type = BluetoothProtocol.TYPE_HELLO_ACK, roomCode = roomCode ?: ""))
        }
    }

    private fun stopAcceptLoop() {
        try {
            serverSocket?.close()
        } catch (e: Exception) {
            // ignore
        }
        serverSocket = null
        acceptThread = null
    }

    private fun onHostFrame(connection: BtPeerConnection, frame: BtFrame) {
        when (frame.type) {
            BluetoothProtocol.TYPE_HELLO -> {
                val peerUsername = frame.username
                if (peerUsername.isNotBlank()) {
                    connection.peerUsername = peerUsername
                    _verifiedPeers.update { it + peerUsername }
                    Timber.tag(TAG).d("BT peer verified: $peerUsername")
                }
            }
            BluetoothProtocol.TYPE_EXCUSE -> {
                val peerUsername = frame.username.ifBlank { connection.peerUsername }
                val excuse = frame.excuse
                _excuses.update { it + HostExcuse(peerUsername, excuse) }
                Timber.tag(TAG).d("Excuse received from $peerUsername: $excuse")
                scope.launch {
                    try {
                        Toast.makeText(
                            context,
                            context.getString(R.string.listen_together_bt_excuse_toast, peerUsername, excuse),
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (e: Exception) {
                        // ignore
                    }
                }
            }
            BluetoothProtocol.TYPE_PLAYBACK -> {
                // Host receives playback frames back (e.g. from a promoted host); ignore.
            }
            BluetoothProtocol.TYPE_PING -> {
                connection.send(BtFrame(type = BluetoothProtocol.TYPE_PONG))
            }
            else -> {
                // ignore
            }
        }
    }

    private fun onClientFrame(connection: BtPeerConnection, frame: BtFrame) {
        when (frame.type) {
            BluetoothProtocol.TYPE_HELLO_ACK -> {
                Timber.tag(TAG).d("BT link established with host, room=${frame.roomCode}")
            }
            BluetoothProtocol.TYPE_PLAYBACK -> {
                val payload = frame.payload
                if (payload != null) {
                    scope.launch { _playbackEvents.emit(payload) }
                }
            }
            BluetoothProtocol.TYPE_PONG -> {
                // ignore
            }
            else -> {
                // ignore
            }
        }
    }

    /**
     * Connect an RFCOMM link to a discovered host. Used for one-tap join (identity
     * handshake makes the host auto-approve) and for playback/excuse transport.
     */
    fun connectToRoom(deviceAddress: String, roomCode: String, username: String) {
        scope.launch(Dispatchers.IO) {
            try {
                val device = adapter?.getRemoteDevice(deviceAddress) ?: return@launch
                val socket = device.createInsecureRfcommSocketToServiceRecord(BluetoothProtocol.SPP_UUID)
                socket.connect()
                val connection = BtPeerConnection(socket, ::onClientFrame) {
                    peerConnections.remove(deviceAddress)
                    if (peerConnections.isEmpty() && _discoveryState.value == BtDiscoveryState.CLIENT_CONNECTED) {
                        setState(if (inRoom && !isHost) BtDiscoveryState.SCANNING else BtDiscoveryState.OFF)
                    }
                }
                peerConnections[deviceAddress] = connection
                stopScan()
                stopAdvertise()
                setState(BtDiscoveryState.CLIENT_CONNECTED)
                ensureForeground()
                connection.send(
                    BtFrame(
                        type = BluetoothProtocol.TYPE_HELLO,
                        username = username,
                        roomCode = roomCode
                    )
                )
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to connect RFCOMM to $deviceAddress")
            }
        }
    }

    /** Send a pre-made excuse to a nearby host (one-shot link). */
    fun sendExcuse(deviceAddress: String, username: String, excuse: String) {
        scope.launch(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            try {
                val device = adapter?.getRemoteDevice(deviceAddress) ?: return@launch
                socket = device.createInsecureRfcommSocketToServiceRecord(BluetoothProtocol.SPP_UUID)
                socket?.connect()
                val connection = BtPeerConnection(socket!!, ::onClientFrame) {
                    peerConnections.remove(deviceAddress)
                }
                connection.send(
                    BtFrame(
                        type = BluetoothProtocol.TYPE_EXCUSE,
                        username = username,
                        excuse = excuse
                    )
                )
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to send excuse to $deviceAddress")
            } finally {
                try {
                    socket?.close()
                } catch (e: Exception) {
                    // ignore
                }
            }
        }
    }

    /** Host relays a playback action to all connected BT peers (low-latency path). */
    fun broadcastPlayback(payload: PlaybackActionPayload) {
        if (peerConnections.isEmpty()) return
        val frame = BtFrame(type = BluetoothProtocol.TYPE_PLAYBACK, payload = payload)
        peerConnections.values.forEach { connection ->
            connection.send(frame)
        }
    }

    private fun startForegroundService() {
        if (foregroundActive) return
        foregroundActive = true
        try {
            context.startForegroundService(Intent(context, BluetoothRoomService::class.java))
        } catch (e: Exception) {
            foregroundActive = false
            Timber.tag(TAG).e(e, "Failed to start BluetoothRoomService")
        }
    }

    private fun stopForegroundService() {
        foregroundActive = false
        try {
            context.stopService(Intent(context, BluetoothRoomService::class.java))
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to stop BluetoothRoomService")
        }
    }

    fun stopAll() {
        stopScan()
        stopAdvertise()
        stopAcceptLoop()
        peerConnections.values.forEach { it.close() }
        peerConnections.clear()
        deviceUsernames.clear()
        _nearbyRooms.value = emptyList()
        setState(BtDiscoveryState.OFF)
        stopForegroundService()
    }

    private inner class ScanCallbackImpl : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val record = result.scanRecord
            val data = record?.getServiceData(ParcelUuid(BluetoothProtocol.BLE_UUID_16))
                ?: return
            val decoded = BluetoothProtocol.decodeBlePayload(data) ?: return
            val (peerUsername, peerRoomCode) = decoded
            val room = NearbyRoom(
                deviceAddress = result.device.address,
                username = peerUsername,
                roomCode = peerRoomCode,
                rssi = result.rssi
            )
            _nearbyRooms.update { current ->
                val filtered = current.filterNot { it.deviceAddress == room.deviceAddress }
                (filtered + room).sortedByDescending { it.rssi }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Timber.tag(TAG).w("BLE scan failed: $errorCode")
            scanCallback = null
            if (errorCode == ScanCallback.SCAN_FAILED_APPLICATION_REGISTRATION_FAILED) {
                setState(BtDiscoveryState.OFF)
                return
            }
            if (enabled && isBluetoothEnabled && missingPermissions().isEmpty()) {
                // Transient failure (e.g. too many concurrent scans). Retry shortly.
                scope.launch {
                    kotlinx.coroutines.delay(3000)
                    if (enabled && scanCallback == null) {
                        refresh()
                    }
                }
            } else {
                setState(BtDiscoveryState.OFF)
            }
        }
    }

    private class BtPeerConnection(
        private val socket: BluetoothSocket,
        private val onMessage: (BtPeerConnection, BtFrame) -> Unit,
        private val onClosed: () -> Unit
    ) {
        @Volatile
        var peerUsername: String = ""
        private val json = Json { ignoreUnknownKeys = true }
        private val reader: BufferedReader? = try {
            BufferedReader(InputStreamReader(socket.inputStream))
        } catch (e: Exception) {
            null
        }
        private val readerThread: Thread? = reader?.let {
            Thread {
                try {
                    while (true) {
                        val line = it.readLine() ?: break
                        if (line.isBlank()) continue
                        try {
                            val frame = json.decodeFromString<BtFrame>(line)
                            onMessage(this, frame)
                        } catch (e: Exception) {
                            // skip malformed frames
                        }
                    }
                } catch (e: Exception) {
                    // socket closed
                } finally {
                    close()
                    onClosed()
                }
            }.apply { isDaemon = true; start() }
        }

        @Synchronized
        fun send(frame: BtFrame): Boolean {
            return try {
                val line = json.encodeToString(BtFrame.serializer(), frame)
                socket.outputStream.write((line + "\n").toByteArray(Charsets.UTF_8))
                socket.outputStream.flush()
                true
            } catch (e: Exception) {
                close()
                false
            }
        }

        fun close() {
            try {
                socket.close()
            } catch (e: Exception) {
                // ignore
            }
        }
    }
}
