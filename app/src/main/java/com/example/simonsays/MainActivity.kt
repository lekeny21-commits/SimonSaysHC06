package com.example.simonsays

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val adapter: BluetoothAdapter? get() = BluetoothAdapter.getDefaultAdapter()
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val executor = Executors.newCachedThreadPool()
    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var output: OutputStream? = null
    @Volatile private var connecting = false

    private lateinit var status: TextView
    private lateinit var deviceText: TextView
    private lateinit var scoreText: TextView
    private lateinit var comboText: TextView
    private lateinit var multiplierText: TextView
    private lateinit var console: TextView
    private lateinit var connectButton: Button
    private lateinit var startButton: Button
    private lateinit var modeButtons: List<Button>

    private val bg = Color.rgb(16, 21, 34)
    private val panel = Color.rgb(29, 37, 55)
    private val white = Color.WHITE
    private val muted = Color.rgb(174, 185, 204)
    private val blue = Color.rgb(83, 109, 254)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        requestBluetoothPermissionIfNeeded()
        if (adapter == null) setStatus("Bluetooth is not supported on this phone")
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(18))
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        content.addView(text("SIMON SAYS", 28, white, true).apply { letterSpacing = .08f })
        content.addView(text("ARDUINO BLUETOOTH CONTROLLER", 11, muted, true).apply {
            setPadding(0, dp(4), 0, dp(18)); letterSpacing = .08f
        })

        val connectionPanel = panel()
        connectionPanel.addView(text("BLUETOOTH DEVICE", 11, muted, true))
        deviceText = text("HC-06 · Not connected", 17, white, true).apply { setPadding(0, dp(8), 0, dp(10)) }
        connectionPanel.addView(deviceText)
        connectButton = button("SELECT PAIRED DEVICE & CONNECT", blue)
        connectButton.setOnClickListener { showPairedDevices() }
        connectionPanel.addView(connectButton)
        content.addView(connectionPanel)

        content.addView(text("SELECT DIFFICULTY", 13, muted, true).apply { setPadding(0, dp(22), 0, dp(10)) })
        val modes = listOf("A  EASY", "B  MEDIUM", "C  HARD", "D  AUTO")
        val colors = listOf(Color.rgb(35,122,70), Color.rgb(35,102,181), Color.rgb(179,60,60), Color.rgb(130,84,181))
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val buttons = mutableListOf<Button>()
        for (r in 0..1) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in 0..1) {
                val i = r * 2 + c
                val b = button(modes[i], colors[i])
                b.setOnClickListener { sendCommand(('A'.code + i).toChar().toString(), "Selected ${modes[i]}") }
                row.addView(b, LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                    if (c == 0) rightMargin = dp(7) else leftMargin = dp(7)
                    bottomMargin = dp(10)
                })
                buttons.add(b)
            }
            grid.addView(row)
        }
        modeButtons = buttons
        content.addView(grid)
        startButton = button("▶   START GAME", blue)
        startButton.setOnClickListener { sendCommand("S", "Start command sent") }
        content.addView(startButton)

        content.addView(text("LIVE GAME STATISTICS", 13, muted, true).apply { setPadding(0, dp(22), 0, dp(10)) })
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scoreText = statCard(stats, "0", "SCORE")
        comboText = statCard(stats, "0", "COMBO")
        multiplierText = statCard(stats, "x1", "MULTIPLIER")
        content.addView(stats)

        content.addView(text("GAME CONSOLE", 13, muted, true).apply { setPadding(0, dp(22), 0, dp(10)) })
        val consolePanel = panel()
        console = text("Waiting for Arduino connection…", 12, Color.rgb(101,217,138), false).apply {
            typeface = Typeface.MONOSPACE
            minHeight = dp(110)
        }
        consolePanel.addView(console)
        content.addView(consolePanel)

        status = text("● DISCONNECTED", 12, Color.rgb(255,190,90), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0)
        }
        root.addView(status)
        setContentView(root)
    }

    private fun panel(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(15), dp(15), dp(15))
        setBackgroundColor(panel)
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun button(label: String, color: Int): Button = Button(this).apply {
        text = label; textSize = 13f; setTextColor(white)
        setBackgroundColor(color); isAllCaps = false
    }

    private fun statCard(parent: LinearLayout, initial: String, label: String): TextView {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(5), dp(13), dp(5), dp(13)); setBackgroundColor(panel)
        }
        val value = text(initial, 25, white, true).apply { gravity = Gravity.CENTER }
        card.addView(value)
        card.addView(text(label, 10, muted, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0) })
        parent.addView(card, LinearLayout.LayoutParams(0, dp(78), 1f).apply {
            if (label != "SCORE") leftMargin = dp(6)
            if (label != "MULTIPLIER") rightMargin = dp(6)
        })
        return value
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun hasConnectPermission(): Boolean = Build.VERSION.SDK_INT < 31 ||
        checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 31 && !hasConnectPermission()) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 100)
        }
    }

    private fun showPairedDevices() {
        if (!hasConnectPermission()) { requestBluetoothPermissionIfNeeded(); return }
        val bt = adapter ?: run { toast("Bluetooth is unavailable"); return }
        if (!bt.isEnabled) { toast("Please turn on Bluetooth first"); return }
        val devices = try { bt.bondedDevices?.toList().orEmpty() } catch (_: SecurityException) { emptyList() }
        if (devices.isEmpty()) {
            AlertDialog.Builder(this).setTitle("No paired devices")
                .setMessage("Pair your HC-06 in Android Settings → Bluetooth first. Its default PIN is usually 1234 or 0000.")
                .setPositiveButton("OK", null).show()
            return
        }
        val labels = devices.map { "${it.name ?: "Unknown device"}\n${it.address}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose your HC-06")
            .setItems(labels) { _, which -> connect(devices[which]) }.setNegativeButton("Cancel", null).show()
    }

    private fun connect(device: BluetoothDevice) {
        if (connecting) return
        connecting = true
        setStatus("Connecting to ${device.name ?: "Bluetooth device"}…")
        appendConsole("Connecting to ${device.name ?: "device"} (${device.address})")
        executor.execute {
            try {
                try { adapter?.cancelDiscovery() } catch (_: Exception) { }
                val candidate = device.createRfcommSocketToServiceRecord(sppUuid)
                candidate.connect()
                socket = candidate
                output = candidate.outputStream
                runOnUiThread {
                    connecting = false
                    deviceText.text = "${device.name ?: "HC-06"} · Connected"
                    connectButton.text = "DISCONNECT"
                    connectButton.setOnClickListener { disconnect() }
                    setStatus("● CONNECTED", true)
                    appendConsole("Bluetooth connected. Ready to play.")
                }
                readLoop(candidate)
            } catch (e: Exception) {
                closeConnection()
                runOnUiThread {
                    connecting = false
                    deviceText.text = "HC-06 · Not connected"
                    setStatus("● CONNECTION FAILED")
                    appendConsole("Connection error: ${e.message ?: e.javaClass.simpleName}")
                    toast("Could not connect. Check pairing and try again.")
                }
            }
        }
    }

    private fun readLoop(active: BluetoothSocket) {
        try {
            val reader = BufferedReader(InputStreamReader(active.inputStream))
            while (active.isConnected) {
                val line = reader.readLine() ?: break
                runOnUiThread { handleIncoming(line) }
            }
        } catch (e: Exception) {
            runOnUiThread { appendConsole("Bluetooth read ended: ${e.message ?: "connection closed"}") }
        } finally {
            closeConnection()
            runOnUiThread {
                deviceText.text = "HC-06 · Not connected"
                connectButton.text = "SELECT PAIRED DEVICE & CONNECT"
                connectButton.setOnClickListener { showPairedDevices() }
                setStatus("● DISCONNECTED")
            }
        }
    }

    private fun handleIncoming(line: String) {
        if (line.startsWith("#S,")) {
            val parts = line.split(',')
            if (parts.size >= 4) {
                comboText.text = parts[1]
                multiplierText.text = "x${parts[2]}"
                scoreText.text = parts[3]
            }
        }
        appendConsole(line)
    }

    private fun sendCommand(command: String, description: String) {
        val stream = output
        if (stream == null || socket?.isConnected != true) {
            toast("Connect to HC-06 first")
            return
        }
        executor.execute {
            try {
                stream.write(command.toByteArray(Charsets.US_ASCII))
                stream.flush()
                runOnUiThread { appendConsole("PHONE → $command  ($description)") }
            } catch (e: Exception) {
                runOnUiThread { appendConsole("Send failed: ${e.message}") }
                disconnect()
            }
        }
    }

    private fun disconnect() {
        executor.execute { closeConnection() }
        deviceText.text = "HC-06 · Not connected"
        connectButton.text = "SELECT PAIRED DEVICE & CONNECT"
        connectButton.setOnClickListener { showPairedDevices() }
        setStatus("● DISCONNECTED")
    }

    private fun closeConnection() {
        try { output?.close() } catch (_: Exception) { }
        try { socket?.close() } catch (_: Exception) { }
        output = null; socket = null
    }

    private fun appendConsole(line: String) {
        val old = console.text.toString().lines().takeLast(11)
        console.text = (old + line).joinToString("\n")
    }

    private fun setStatus(value: String, connected: Boolean = false) {
        status.text = value
        status.setTextColor(if (connected) Color.rgb(101,217,138) else Color.rgb(255,190,90))
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            toast("Bluetooth permission granted. Tap Connect.")
        } else if (requestCode == 100) toast("Bluetooth permission is required to connect.")
    }

    override fun onDestroy() {
        closeConnection()
        executor.shutdownNow()
        super.onDestroy()
    }
}
