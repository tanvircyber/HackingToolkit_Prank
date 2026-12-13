package com.tanvircyber.phantom

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult as BleResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import org.json.JSONObject
import android.net.wifi.ScanResult as WifiResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val ui = Handler(Looper.getMainLooper())
    private var custom: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null
    private var busy = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        web = WebView(this).apply { setBackgroundColor(Color.BLACK) }
        setContentView(web)
        hideBars()
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
        }
        web.webViewClient = object : WebViewClient() {
            // local files stay in the app; any web link (portfolio, YouTube fallback) opens in the browser
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.scheme == "file") return false
                startActivity(Intent(Intent.ACTION_VIEW, r.url))
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(v: View, cb: CustomViewCallback) {
                if (custom != null) { cb.onCustomViewHidden(); return }
                custom = v; customCb = cb
                setContentView(v)
            }
            override fun onHideCustomView() {
                if (custom == null) return
                custom = null
                customCb?.onCustomViewHidden()
                setContentView(web)
            }
        }
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
    }

    // ---------- permissions (asked on first launch so scans are instant later) ----------
    private fun perms(): Array<String> {
        val l = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 31) {
            l += Manifest.permission.BLUETOOTH_SCAN
            l += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (Build.VERSION.SDK_INT >= 33) l += Manifest.permission.NEARBY_WIFI_DEVICES
        return l.toTypedArray()
    }
    private fun askPerms() {
        val missing = perms().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 1)
    }

    // ---------- bridge used by the page: Android.scan('wifi'|'bt') and Android.gifs() ----------
    inner class Bridge {
        @JavascriptInterface
        fun scan(kind: String) {
            runOnUiThread {
                if (busy) return@runOnUiThread
                busy = true
                try {
                    if (kind == "wifi") scanWifi() else scanBt()
                } catch (e: Exception) {
                    done(JSONArray())
                }
            }
        }

        @JavascriptInterface
        fun status(): String {
            val perm = perms().all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val on = if (Build.VERSION.SDK_INT >= 28) lm.isLocationEnabled else true
            return JSONObject().put("perm", perm).put("on", on).toString()
        }

        @JavascriptInterface
        fun grant() {
            runOnUiThread {
                val missing = perms().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
                val prefs = getSharedPreferences("p", MODE_PRIVATE)
                if (missing.isEmpty()) {
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                } else if (prefs.getBoolean("asked", false) && missing.none { shouldShowRequestPermissionRationale(it) }) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                } else {
                    prefs.edit().putBoolean("asked", true).apply()
                    requestPermissions(missing.toTypedArray(), 1)
                }
            }
        }

        @JavascriptInterface
        fun gifs(): String {
            val list = (assets.list("gifs") ?: emptyArray())
                .filter { it.endsWith(".gif", true) }
                .map { "gifs/$it" }
            return JSONArray(list).toString()
        }
    }

    private fun done(a: JSONArray) {
        busy = false
        web.evaluateJavascript("window.__scan&&window.__scan($a)", null)
    }

    // ---------- WiFi ----------
    @Suppress("DEPRECATION")
    private fun ssid(r: WifiResult): String = (r.SSID ?: "").trim('"')
    private fun sec(c: String): String {
        val base = when {
            c.contains("SAE") -> "WPA3"
            c.contains("WPA2") -> "WPA2"
            c.contains("WPA") -> "WPA"
            c.contains("WEP") -> "WEP"
            else -> "OPEN"
        }
        return if (c.contains("WPS")) "$base/WPS" else base
    }
    private fun chan(f: Int): Int = if (f in 2412..2484) (f - 2407) / 5 else (f - 5000) / 5

    @Suppress("DEPRECATION")
    private fun scanWifi() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        var fin = false
        lateinit var rcv: BroadcastReceiver
        fun finish() {
            if (fin) return
            fin = true
            try { unregisterReceiver(rcv) } catch (_: Exception) {}
            val out = JSONArray()
            try {
                wm.scanResults.sortedByDescending { it.level }.distinctBy { ssid(it) }.forEach { r ->
                    val s = ssid(r)
                    if (s.isNotBlank()) out.put(JSONArray().put(s).put("${sec(r.capabilities)} · ch${chan(r.frequency)}").put("${r.level}"))
                }
            } catch (_: SecurityException) {}
            done(out)
        }
        rcv = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) = finish()
        }
        val f = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rcv, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(rcv, f)
        // startScan() is throttled by Android; if refused we just use the cached results
        if (!wm.startScan()) finish() else ui.postDelayed({ finish() }, 8000)
    }

    // ---------- Bluetooth (BLE + classic discovery) ----------
    private fun kind(d: BluetoothDevice): String = try {
        when (d.bluetoothClass?.majorDeviceClass) {
            BluetoothClass.Device.Major.AUDIO_VIDEO -> "Audio"
            BluetoothClass.Device.Major.PHONE -> "Phone"
            BluetoothClass.Device.Major.COMPUTER -> "Computer"
            BluetoothClass.Device.Major.WEARABLE -> "Wearable"
            else -> "Bluetooth"
        }
    } catch (_: SecurityException) { "Bluetooth" }

    private fun scanBt() {
        val ad = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (ad == null || !ad.isEnabled) { done(JSONArray()); return }
        val found = LinkedHashMap<String, Triple<String, String, Int>>()
        val le = object : ScanCallback() {
            override fun onScanResult(t: Int, r: BleResult) {
                val n = r.scanRecord?.deviceName ?: (try { r.device.name } catch (_: SecurityException) { null })
                if (!n.isNullOrBlank()) found[r.device.address] = Triple(n, "BLE", r.rssi)
            }
        }
        val cl = object : BroadcastReceiver() {
            @Suppress("DEPRECATION")
            override fun onReceive(c: Context?, i: Intent?) {
                if (i == null) return
                val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
                val n = (try { d.name } catch (_: SecurityException) { null }) ?: return
                val rssi = i.getShortExtra(BluetoothDevice.EXTRA_RSSI, -70).toInt()
                found[d.address] = Triple(n, kind(d), rssi)
            }
        }
        val f = IntentFilter(BluetoothDevice.ACTION_FOUND)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(cl, f, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(cl, f)
        ad.bluetoothLeScanner?.startScan(le)
        ad.startDiscovery()
        ui.postDelayed({
            try { ad.bluetoothLeScanner?.stopScan(le); ad.cancelDiscovery() } catch (_: SecurityException) {}
            try { unregisterReceiver(cl) } catch (_: Exception) {}
            val out = JSONArray()
            found.values.sortedByDescending { it.third }.forEach {
                out.put(JSONArray().put(it.first).put(it.second).put("${it.third}"))
            }
            done(out)
        }, 9000)
    }

    // ---------- window / lifecycle ----------
    private fun hideBars() {
        try {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
        } catch (_: Exception) {}
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (custom != null) web.webChromeClient?.onHideCustomView() else super.onBackPressed()
    }
    override fun onPause() { super.onPause(); web.onPause() }
    override fun onResume() { super.onResume(); web.onResume(); hideBars() }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
}
