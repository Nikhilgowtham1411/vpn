package com.nikhil.xmediavpn

import android.content.Context
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class Profile(val name: String, val country: String, val config: String)

private const val X_APP = "com.twitter.android"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { XMediaVpnScreen() }
    }
}

private fun loadProfiles(ctx: Context): List<Profile> {
    val raw = ctx.getSharedPreferences("vpn", Context.MODE_PRIVATE).getString("profiles", "[]") ?: "[]"
    val arr = JSONArray(raw)
    return (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        Profile(o.getString("name"), o.getString("country"), o.getString("config"))
    }
}

private fun saveProfiles(ctx: Context, list: List<Profile>) {
    val arr = JSONArray()
    list.forEach { arr.put(JSONObject().put("name", it.name).put("country", it.country).put("config", it.config)) }
    ctx.getSharedPreferences("vpn", Context.MODE_PRIVATE).edit().putString("profiles", arr.toString()).apply()
}

/** Registers a free Cloudflare WARP WireGuard account on-device and returns a wg config. */
private fun createWarpConfig(): String {
    val kp = KeyPair()
    val tos = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
    val body = JSONObject()
        .put("key", kp.publicKey.toBase64()).put("install_id", "").put("fcm_token", "")
        .put("tos", tos).put("type", "Android").put("model", "PC").put("locale", "en_US")
    val conn = URL("https://api.cloudflareclient.com/v0a2158/reg").openConnection() as HttpURLConnection
    conn.requestMethod = "POST"
    conn.connectTimeout = 15000; conn.readTimeout = 15000
    conn.setRequestProperty("Content-Type", "application/json")
    conn.setRequestProperty("User-Agent", "okhttp/3.12.1")
    conn.setRequestProperty("CF-Client-Version", "a-6.3-2158")
    conn.doOutput = true
    conn.outputStream.use { it.write(body.toString().toByteArray()) }
    if (conn.responseCode !in 200..299) error("WARP registration failed (${conn.responseCode})")
    val res = JSONObject(conn.inputStream.bufferedReader().readText())
    val cfg = res.getJSONObject("config")
    val addr = cfg.getJSONObject("interface").getJSONObject("addresses")
    val peerKey = cfg.getJSONArray("peers").getJSONObject(0).getString("public_key")
    return """
[Interface]
PrivateKey = ${kp.privateKey.toBase64()}
Address = ${addr.getString("v4")}/32, ${addr.getString("v6")}/128
DNS = 1.1.1.1, 1.0.0.1
MTU = 1280

[Peer]
PublicKey = $peerKey
AllowedIPs = 0.0.0.0/0, ::/0
Endpoint = engage.cloudflareclient.com:2408
""".trimIndent()
}

private class XTunnel(val onState: (Tunnel.State) -> Unit) : Tunnel {
    override fun getName() = "xvpn"
    override fun onStateChange(newState: Tunnel.State) = onState(newState)
}

@Composable
private fun XMediaVpnScreen() {
    val ctx = LocalContext.current
    val scope = remember { CoroutineScope(Dispatchers.Main) }
    var profiles by remember { mutableStateOf(loadProfiles(ctx)) }
    var selected by remember { mutableStateOf<Profile?>(profiles.firstOrNull()) }
    var state by remember { mutableStateOf(Tunnel.State.DOWN) }
    var status by remember { mutableStateOf("") }
    var xOnly by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Profile?>(null) }
    val backend = remember { GoBackend(ctx.applicationContext) }
    val tunnel = remember { XTunnel { state = it } }

    fun doConnect(p: Profile) {
        scope.launch {
            status = "Connecting…"
            try {
                withContext(Dispatchers.IO) {
                    var text = p.config
                    if (xOnly && !text.contains("IncludedApplications", true)) {
                        text = text.replaceFirst(Regex("\\[Interface\\]", RegexOption.IGNORE_CASE), "[Interface]\nIncludedApplications = $X_APP")
                    }
                    val cfg = Config.parse(ByteArrayInputStream(text.toByteArray()))
                    backend.setState(tunnel, Tunnel.State.UP, cfg)
                }
                status = ""
            } catch (e: Exception) {
                state = Tunnel.State.DOWN
                status = "Failed: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val p = pending
        if (p != null && VpnService.prepare(ctx) == null) doConnect(p) else status = "VPN permission denied"
        pending = null
    }

    fun connect(p: Profile) {
        val intent = VpnService.prepare(ctx)
        if (intent != null) { pending = p; permLauncher.launch(intent) } else doConnect(p)
    }

    fun disconnect() {
        scope.launch {
            try { withContext(Dispatchers.IO) { backend.setState(tunnel, Tunnel.State.DOWN, null) } } catch (e: Exception) { status = "Failed: ${e.message}" }
        }
    }

    fun addProfile(p: Profile) {
        profiles = profiles.filterNot { it.name == p.name } + p
        saveProfiles(ctx, profiles)
        selected = p
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().readText()
                Config.parse(ByteArrayInputStream(text.toByteArray()))
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported"
                addProfile(Profile(name, name, text))
                status = "Imported $name"
            } catch (e: Exception) { status = "Invalid config: ${e.message}" }
        }
    }

    val connected = state == Tunnel.State.UP
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF8B9CFF), background = Color(0xFF090D18), surface = Color(0xFF151C2D))) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF090D18)) {
            Column(Modifier.fillMaxSize().padding(22.dp)) {
                Text("X MEDIA VPN", color = Color(0xFF8B9CFF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().background(Color(0xFF151C2D), RoundedCornerShape(22.dp)).padding(22.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(if (connected) "CONNECTED" else "NOT CONNECTED", color = if (connected) Color(0xFF6EE7A0) else Color(0xFFFFC66D), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(selected?.name ?: "No server added", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        if (status.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text(status, color = Color(0xFF9AA6BD), fontSize = 12.sp) }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            enabled = connected || selected != null,
                            onClick = { if (connected) disconnect() else selected?.let { connect(it) } }
                        ) { Text(if (connected) "Disconnect" else "Connect") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = xOnly, onCheckedChange = { xOnly = it }, enabled = !connected)
                    Spacer(Modifier.width(10.dp))
                    Text("Only X app through VPN", color = Color(0xFF9AA6BD), fontSize = 13.sp)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            status = "Creating free WARP server…"
                            try {
                                val cfg = withContext(Dispatchers.IO) { createWarpConfig() }
                                addProfile(Profile("Cloudflare WARP", "Auto", cfg)); status = "WARP added"
                            } catch (e: Exception) { status = "WARP failed: ${e.message}" }
                        }
                    }) { Text("+ WARP (free)", fontSize = 12.sp) }
                    OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }) { Text("Import .conf", fontSize = 12.sp) }
                    OutlinedButton(onClick = { showImport = true }) { Text("Paste", fontSize = 12.sp) }
                }
                Spacer(Modifier.height(16.dp))
                Text("YOUR SERVERS", color = Color(0xFF9AA6BD), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(profiles) { p ->
                        val active = selected == p
                        Surface(onClick = { if (!connected) selected = p }, color = if (active) Color(0xFF202C4A) else Color(0xFF121827), shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(p.country, color = Color(0xFF9AA6BD), fontSize = 12.sp)
                                }
                                if (!connected) TextButton(onClick = {
                                    profiles = profiles - p; saveProfiles(ctx, profiles)
                                    if (selected == p) selected = profiles.firstOrNull()
                                }) { Text("Delete", fontSize = 11.sp) }
                            }
                        }
                    }
                }
                Text("Countries: add WireGuard configs for Japan, Singapore, US, Netherlands, Canada, etc.", color = Color(0xFF71809B), fontSize = 11.sp)
            }
        }
        if (showImport) PasteDialog(onDismiss = { showImport = false }) { name, country, text ->
            try {
                Config.parse(ByteArrayInputStream(text.toByteArray()))
                addProfile(Profile(name, country, text)); status = "Added $name"; showImport = false
            } catch (e: Exception) { status = "Invalid config: ${e.message}" }
        }
    }
}

@Composable
private fun PasteDialog(onDismiss: () -> Unit, onAdd: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add WireGuard server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name (e.g. Japan 1)") }, singleLine = true)
                OutlinedTextField(country, { country = it }, label = { Text("Country") }, singleLine = true)
                OutlinedTextField(text, { text = it }, label = { Text("Paste .conf contents") }, minLines = 4, maxLines = 6)
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && text.isNotBlank(), onClick = { onAdd(name.trim(), country.trim().ifEmpty { name.trim() }, text) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
