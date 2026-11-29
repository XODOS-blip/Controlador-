package com.example.btmando

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.hypot
import kotlin.math.min

/**
 * Convierte el teléfono en un mando Bluetooth (perfil HID) con:
 * stick izquierdo, A/B/X/Y, L1/R1, Select y Start.
 */
@SuppressLint("MissingPermission")
class MainActivity : Activity() {

    // Mando genérico: 16 botones (2 bytes) + 4 ejes de 8 bits (X, Y, Z, Rz) = 6 bytes
    private val descriptor = byteArrayOf(
        0x05, 0x01, 0x09, 0x05, 0xA1.toByte(), 0x01,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x10,
        0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95.toByte(), 0x10,
        0x81.toByte(), 0x02,
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x32, 0x09, 0x35,
        0x15, 0x81.toByte(), 0x25, 0x7F, 0x75, 0x08, 0x95.toByte(), 0x04,
        0x81.toByte(), 0x02,
        0xC0.toByte()
    )

    private var hid: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    private lateinit var status: TextView

    private var buttons = 0
    private var lx = 0
    private var ly = 0

    // Bits de botones (uso HID n -> bit n-1)
    private val BTN_A = 1 shl 0
    private val BTN_B = 1 shl 1
    private val BTN_X = 1 shl 3
    private val BTN_Y = 1 shl 4
    private val L1 = 1 shl 6
    private val R1 = 1 shl 7
    private val SELECT = 1 shl 10
    private val START = 1 shl 11

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildUi()
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE),
                1
            )
        } else {
            startHid()
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED) startHid()
        else status.text = "Falta el permiso de Bluetooth"
    }

    private fun startHid() {
        val adapter: BluetoothAdapter? =
            (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter == null || !adapter.isEnabled) {
            status.text = "Activa el Bluetooth y reabre la app"
            return
        }
        adapter.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile != BluetoothProfile.HID_DEVICE) return
                val h = proxy as BluetoothHidDevice
                hid = h
                val sdp = BluetoothHidDeviceAppSdpSettings(
                    "BT Mando", "Gamepad", "BTMando",
                    BluetoothHidDevice.SUBCLASS2_GAMEPAD, descriptor
                )
                val ok = h.registerApp(sdp, null, null, mainExecutor, callback)
                runOnUiThread {
                    status.text = if (ok) "Listo. Empareja con la tablet y pulsa Conectar"
                    else "Este teléfono no permite modo mando Bluetooth"
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                hid = null
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            runOnUiThread {
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        host = device
                        status.text = "Conectado a ${device.name ?: device.address}"
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        if (host == device) host = null
                        status.text = "Desconectado"
                    }
                    BluetoothProfile.STATE_CONNECTING -> status.text = "Conectando..."
                }
            }
        }
    }

    private fun send() {
        val d = host ?: return
        val r = byteArrayOf(
            (buttons and 0xFF).toByte(),
            ((buttons shr 8) and 0xFF).toByte(),
            lx.toByte(), ly.toByte(), 0, 0
        )
        hid?.sendReport(d, 0, r)
    }

    private fun setBit(bit: Int, down: Boolean) {
        buttons = if (down) buttons or bit else buttons and bit.inv()
        send()
    }

    private fun chooseHost() {
        val h = hid ?: return
        val devices = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager)
            .adapter.bondedDevices.toList()
        if (devices.isEmpty()) {
            status.text = "Primero empareja con la tablet (botón Visible)"
            return
        }
        val names = devices.map { it.name ?: it.address }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Elige la tablet")
            .setItems(names) { _, i -> h.connect(devices[i]) }
            .show()
    }

    private fun makeDiscoverable() {
        startActivity(
            Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
        )
    }

    // ---------- Interfaz ----------

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#1B1B22"))
            setPadding(24, 24, 24, 24)
        }

        val stick = StickView(this) { x, y ->
            lx = (x * 127).toInt()
            ly = (y * 127).toInt()
            send()
        }
        root.addView(stick, LinearLayout.LayoutParams(0, -1, 1f))

        val center = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "Iniciando..."
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textSize = 14f
        }
        center.addView(status, LinearLayout.LayoutParams(-1, -2))
        center.addView(simpleButton("Visible") { makeDiscoverable() })
        center.addView(simpleButton("Conectar") { chooseHost() })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(holdButton("Select", SELECT), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(holdButton("Start", START), LinearLayout.LayoutParams(0, -2, 1f))
        center.addView(row, LinearLayout.LayoutParams(-1, -2))
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(holdButton("L1", L1), LinearLayout.LayoutParams(0, -2, 1f))
        row2.addView(holdButton("R1", R1), LinearLayout.LayoutParams(0, -2, 1f))
        center.addView(row2, LinearLayout.LayoutParams(-1, -2))
        root.addView(center, LinearLayout.LayoutParams(0, -1, 1f))

        val face = FaceView(this) { mask ->
            val face = BTN_A or BTN_B or BTN_X or BTN_Y
            buttons = (buttons and face.inv()) or mask
            send()
        }
        root.addView(face, LinearLayout.LayoutParams(0, -1, 1f))

        setContentView(root)
    }

    private fun simpleButton(text: String, onClick: () -> Unit) =
        Button(this).apply {
            this.text = text
            setOnClickListener { onClick() }
        }

    private fun holdButton(text: String, bit: Int) =
        Button(this).apply {
            this.text = text
            setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> setBit(bit, true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> setBit(bit, false)
                }
                true
            }
        }

    // Stick analógico en pantalla
    inner class StickView(ctx: Context, val onMove: (Float, Float) -> Unit) : View(ctx) {
        private var kx = 0f
        private var ky = 0f
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44FFFFFF }
        private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }

        override fun onDraw(c: Canvas) {
            val r = min(width, height) / 2f
            val cx = width / 2f
            val cy = height / 2f
            c.drawCircle(cx, cy, r, bg)
            c.drawCircle(cx + kx * r * 0.6f, cy + ky * r * 0.6f, r * 0.4f, knob)
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) {
                kx = 0f; ky = 0f
            } else {
                val r = min(width, height) / 2f
                var dx = (e.x - width / 2f) / (r * 0.6f)
                var dy = (e.y - height / 2f) / (r * 0.6f)
                val len = hypot(dx, dy)
                if (len > 1f) { dx /= len; dy /= len }
                kx = dx; ky = dy
            }
            invalidate()
            onMove(kx, ky)
            return true
        }
    }

    // Botones A/B/X/Y en cruz, con multitoque
    inner class FaceView(ctx: Context, val onChange: (Int) -> Unit) : View(ctx) {
        private var pressed = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }

        private fun defs(): List<Triple<Int, Pair<Float, Float>, String>> = listOf(
            Triple(BTN_Y, 0.5f to 0.2f, "Y"),
            Triple(BTN_X, 0.2f to 0.5f, "X"),
            Triple(BTN_B, 0.8f to 0.5f, "B"),
            Triple(BTN_A, 0.5f to 0.8f, "A")
        )

        private fun colorOf(label: String) = when (label) {
            "A" -> 0xFF4CAF50.toInt()
            "B" -> 0xFFF44336.toInt()
            "X" -> 0xFF2196F3.toInt()
            else -> 0xFFFFC107.toInt()
        }

        override fun onDraw(c: Canvas) {
            val r = min(width, height) * 0.17f
            text.textSize = r
            for ((bit, pos, label) in defs()) {
                paint.color = colorOf(label)
                paint.alpha = if (pressed and bit != 0) 255 else 130
                val cx = pos.first * width
                val cy = pos.second * height
                c.drawCircle(cx, cy, r, paint)
                c.drawText(label, cx, cy + r * 0.35f, text)
            }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val end = e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL
            var mask = 0
            if (!end) {
                val r = min(width, height) * 0.17f * 1.3f
                for (i in 0 until e.pointerCount) {
                    if (e.actionMasked == MotionEvent.ACTION_POINTER_UP && i == e.actionIndex) continue
                    for ((bit, pos, _) in defs()) {
                        if (hypot(e.getX(i) - pos.first * width, e.getY(i) - pos.second * height) < r) {
                            mask = mask or bit
                        }
                    }
                }
            }
            if (mask != pressed) {
                pressed = mask
                invalidate()
                onChange(mask)
            }
            return true
        }
    }

    override fun onDestroy() {
        hid?.unregisterApp()
        super.onDestroy()
    }
}
