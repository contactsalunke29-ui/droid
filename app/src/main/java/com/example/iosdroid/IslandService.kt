package com.example.iosdroid

import android.app.*
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.*
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager

class IslandService : Service() {
    private lateinit var wm: WindowManager
    private var view: IslandView? = null
    private var statusView: StatusBarView? = null
    private var lastBt = "" to 0L
    private var homeVisible = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_POWER_CONNECTED -> charging()
                Intent.ACTION_POWER_DISCONNECTED -> unplugged()
                BluetoothDevice.ACTION_ACL_CONNECTED -> earbuds(i)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val ch = "island"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Dynamic Island", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, ch).setContentTitle("Dynamic Island active")
            .setSmallIcon(android.R.drawable.stat_notify_more).build())
        syncOverlays()
        registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        })
    }

    private fun statusBarHeightPx(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (26 * resources.displayMetrics.density).toInt()
    }

    private fun flags() = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

    /** Adds / removes the iOS status bar and the island, depending on permission and the user's toggle. */
    private fun syncOverlays() {
        if (!Settings.canDrawOverlays(this)) return
        val wantStatus = getSharedPreferences("prefs", MODE_PRIVATE).getBoolean("ios_status", true)

        if (wantStatus && statusView == null) {
            val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, statusBarHeightPx(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags(), PixelFormat.TRANSLUCENT)
                .apply { gravity = Gravity.TOP }
            statusView = StatusBarView(this).also { it.transparentBg = homeVisible; wm.addView(it, lp) }
        } else if (!wantStatus && statusView != null) {
            wm.removeView(statusView); statusView = null
        }

        if (view == null) {
            val d = resources.displayMetrics.density
            val lp = WindowManager.LayoutParams((360 * d).toInt(), (100 * d).toInt(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags(), PixelFormat.TRANSLUCENT)
                .apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL }
            view = IslandView(this).also { wm.addView(it, lp) } // added last = drawn above the status bar
        }
    }

    private fun batteryPct(): Int {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return (l * 100f / s).toInt()
    }

    private fun charging() {
        val p = batteryPct()
        view?.show(IslandView.Kind.CHARGING, "Charging", "Power connected", "$p%", p / 100f)
        SoundFx.play(this, "charge")
    }

    private fun unplugged() {
        val p = batteryPct()
        view?.show(IslandView.Kind.UNPLUGGED, "Unplugged", "Running on battery", "$p%", p / 100f, 2800)
        SoundFx.play(this, "unplug")
    }

    private fun earbuds(i: Intent, demo: Boolean = false) {
        var name = "Earbuds"
        if (!demo) {
            val dev = if (Build.VERSION.SDK_INT >= 33)
                i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            else @Suppress("DEPRECATION") i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            dev ?: return
            try {
                if (dev.bluetoothClass?.majorDeviceClass != BluetoothClass.Device.Major.AUDIO_VIDEO) return
                name = dev.name ?: "Earbuds"
            } catch (_: SecurityException) { return }
            val now = System.currentTimeMillis()
            if (lastBt.first == name && now - lastBt.second < 4000) return
            lastBt = name to now
        }
        view?.show(IslandView.Kind.EARBUDS, name, "Connected", "", 1f)
        SoundFx.play(this, "earbuds")
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            "home" -> { homeVisible = i.getBooleanExtra("visible", false); statusView?.transparentBg = homeVisible }
            "demo_charge" -> charging()
            "demo_earbuds" -> earbuds(Intent(), demo = true)
            "demo_unplug" -> unplugged()
        }
        syncOverlays()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        view?.let { wm.removeView(it) }
        statusView?.let { wm.removeView(it) }
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
