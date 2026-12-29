package com.wifiautoconnect

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.MacAddress
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var wifi: WifiManager
    private lateinit var content: LinearLayout
    private lateinit var status: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val saved = mutableListOf<Pair<String, String>>()

    private val bg = 0xFF101820.toInt()
    private val panel = 0xFF1B2935.toInt()
    private val accent = 0xFF48B9E8.toInt()
    private val white = 0xFFF2F6F8.toInt()
    private val muted = 0xFFB0BEC8.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        loadSaved()
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(18), dp(22), dp(18), dp(12))
        }

        val title = TextView(this).apply {
            text = "WiFi AutoConnect"
            textSize = 25f
            setTextColor(white)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Redes conocidas, identificadas por nombre y BSSID"
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(5), 0, dp(16))
        }
        root.addView(subtitle)

        status = TextView(this).apply {
            text = "Preparado. Activá Wi-Fi y ubicación para escanear."
            textSize = 13f
            setTextColor(muted)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(panel)
        }
        root.addView(status)

        val scanButton = Button(this).apply {
            text = "BUSCAR REDES CERCANAS"
            setOnClickListener { checkPermissionsAndScan() }
        }
        root.addView(scanButton, matchWrap())

        val knownTitle = sectionTitle("REDES REGISTRADAS")
        root.addView(knownTitle)

        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)
        renderSaved()
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        setTextColor(accent)
        setPadding(0, dp(18), 0, dp(8))
        setTypeface(null, android.graphics.Typeface.BOLD)
    }

    private fun checkPermissionsAndScan() {
        val permissions = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) {
            permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        val missing = permissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 100)
            return
        }
        scan()
    }

    private fun scan() {
        if (!wifi.isWifiEnabled) {
            status.text = "Activá el Wi-Fi desde los ajustes rápidos y volvé a intentar."
            return
        }
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (Build.VERSION.SDK_INT >= 28 && !locationManager.isLocationEnabled) {
            status.text = "Para mostrar redes y BSSID, Android requiere activar Ubicación."
            return
        }
        status.text = "Buscando redes... Android puede limitar la frecuencia de escaneo."
        try {
            wifi.startScan()
            handler.postDelayed({
                try {
                    val results = wifi.scanResults.sortedByDescending { it.level }
                    showNetworks(results)
                } catch (e: SecurityException) {
                    status.text = "Permiso insuficiente para leer el resultado del escaneo."
                }
            }, 2500)
        } catch (e: SecurityException) {
            status.text = "Android no autorizó el escaneo. Revisá los permisos."
        }
    }

    private fun showNetworks(results: List<ScanResult>) {
        content.removeAllViews()
        if (results.isEmpty()) {
            status.text = "No se encontraron redes. Esperá unos segundos y volvé a escanear."
            return
        }
        status.text = "Se encontraron ${results.size} redes. Tocá una para registrarla."
        for (network in results) {
            val ssid = network.SSID?.takeIf { it.isNotBlank() } ?: "(SSID oculto)"
            val bssid = network.BSSID ?: "BSSID no disponible"
            val already = saved.any { it.first == ssid && it.second == bssid }
            val card = TextView(this).apply {
                text = "$ssid\n$bssid   •   ${network.level} dBm   •   ${securityName(network)}" +
                    if (already) "\n✓ Registrada" else "\nTocá para agregar"
                textSize = 14f
                setTextColor(if (already) accent else white)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                setBackgroundColor(panel)
                setOnClickListener {
                    if (!already && ssid != "(SSID oculto)" && bssid != "BSSID no disponible") {
                        askForPassword(network, ssid, bssid)
                    }
                }
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = dp(8)
            content.addView(card, params)
        }
    }

    private fun securityName(result: ScanResult): String {
        val caps = result.capabilities.uppercase()
        return when {
            caps.contains("EAP") -> "Empresa (no compatible en este prototipo)"
            caps.contains("WEP") -> "WEP (no compatible)"
            caps.contains("SAE") -> "WPA3"
            caps.contains("PSK") -> "WPA/WPA2"
            else -> "Abierta"
        }
    }

    private fun askForPassword(result: ScanResult, ssid: String, bssid: String) {
        val caps = result.capabilities.uppercase()
        if (caps.contains("EAP") || caps.contains("WEP")) {
            Toast.makeText(this, "Esta seguridad todavía no está soportada.", Toast.LENGTH_LONG).show()
            return
        }
        val needsPassword = caps.contains("PSK") || caps.contains("SAE")
        val field = EditText(this).apply {
            hint = if (needsPassword) "Contraseña de Wi-Fi" else "Red abierta: no requiere contraseña"
            inputType = 129
            isEnabled = needsPassword
        }
        AlertDialog.Builder(this)
            .setTitle("Registrar $ssid")
            .setMessage("BSSID: $bssid\nLa red se agregará a las sugerencias de Android.")
            .setView(field)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Registrar") { _, _ ->
                val password = field.text.toString()
                if (needsPassword && password.length < 8) {
                    Toast.makeText(this, "La contraseña debe tener al menos 8 caracteres.", Toast.LENGTH_LONG).show()
                } else {
                    addSuggestion(result, ssid, bssid, password)
                }
            }
            .show()
    }

    private fun addSuggestion(result: ScanResult, ssid: String, bssid: String, password: String) {
        try {
            val caps = result.capabilities.uppercase()
            val builder = WifiNetworkSuggestion.Builder()
                .setSsid(ssid)
                .setBssid(MacAddress.fromString(bssid))
                .setIsAppInteractionRequired(false)
                .setIsInitialAutojoinEnabled(true)

            if (caps.contains("SAE")) {
                builder.setWpa3Passphrase(password)
            } else if (caps.contains("PSK")) {
                builder.setWpa2Passphrase(password)
            }

            val suggestion = builder.build()
            val resultCode = wifi.addNetworkSuggestions(listOf(suggestion))
            when (resultCode) {
                WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS -> {
                    if (saved.none { it.first == ssid && it.second == bssid }) {
                        saved.add(ssid to bssid)
                        persistSaved()
                    }
                    status.text = "Red agregada. Android decidirá cuándo conectarse."
                    renderSaved()
                    AlertDialog.Builder(this)
                        .setTitle("Sugerencia agregada")
                        .setMessage(
                            "La red fue enviada a Android. Es posible que el sistema muestre una notificación para autorizar las sugerencias de Wi-Fi de esta app. La conexión automática no está garantizada: Android conserva el control."
                        )
                        .setPositiveButton("Entendido", null)
                        .show()
                }
                WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE ->
                    Toast.makeText(this, "Esa sugerencia ya estaba registrada en Android.", Toast.LENGTH_LONG).show()
                else ->
                    Toast.makeText(this, "Android rechazó la sugerencia. Código: $resultCode", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo registrar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderSaved() {
        if (!::content.isInitialized) return
        content.removeAllViews()
        if (saved.isEmpty()) {
            content.addView(TextView(this).apply {
                text = "Todavía no registraste redes. Buscá redes cercanas y tocá una para agregarla."
                textSize = 14f
                setTextColor(muted)
                setPadding(dp(12), dp(14), dp(12), dp(14))
            })
            return
        }
        saved.forEach { item ->
            content.addView(TextView(this).apply {
                text = "✓ ${item.first}\n${item.second}"
                textSize = 14f
                setTextColor(white)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                setBackgroundColor(panel)
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) })
        }
    }

    private fun loadSaved() {
        val raw = getSharedPreferences("wifi_auto", MODE_PRIVATE).getString("networks", "[]") ?: "[]"
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                saved.add(obj.getString("ssid") to obj.getString("bssid"))
            }
        } catch (_: Exception) { }
    }

    private fun persistSaved() {
        val array = JSONArray()
        saved.forEach {
            array.put(JSONObject().put("ssid", it.first).put("bssid", it.second))
        }
        getSharedPreferences("wifi_auto", MODE_PRIVATE).edit()
            .putString("networks", array.toString()).apply()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                scan()
            } else {
                status.text = "Necesitamos permisos de ubicación y dispositivos cercanos para escanear."
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    )
}
