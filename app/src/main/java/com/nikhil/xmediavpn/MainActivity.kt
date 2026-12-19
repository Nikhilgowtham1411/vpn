package com.nikhil.xmediavpn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class Region(val name: String, val city: String, val note: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { XMediaVpnScreen() }
    }
}

@Composable
private fun XMediaVpnScreen() {
    val regions = listOf(
        Region("Singapore", "Singapore", "Asia • planned endpoint"),
        Region("Japan", "Tokyo", "Asia • planned endpoint"),
        Region("Netherlands", "Amsterdam", "Europe • planned endpoint"),
        Region("Germany", "Frankfurt", "Europe • planned endpoint"),
        Region("United Kingdom", "London", "Europe • planned endpoint"),
        Region("United States", "New York", "North America • planned endpoint"),
        Region("United States", "Los Angeles", "North America • planned endpoint"),
        Region("Canada", "Toronto", "North America • planned endpoint"),
        Region("Ireland", "Dublin", "Europe • planned endpoint"),
        Region("France", "Paris", "Europe • planned endpoint"),
        Region("Sweden", "Stockholm", "Europe • planned endpoint"),
        Region("South Korea", "Seoul", "Asia • planned endpoint"),
        Region("Australia", "Sydney", "Oceania • planned endpoint"),
        Region("Brazil", "São Paulo", "South America • planned endpoint")
    )
    var selected by remember { mutableStateOf(regions.first()) }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF8B9CFF), background = Color(0xFF090D18), surface = Color(0xFF151C2D)
    )) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF090D18)) {
            Column(Modifier.fillMaxSize().padding(22.dp)) {
                Text("X MEDIA VPN", color = Color(0xFF8B9CFF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(26.dp))
                Text("Private. Fast. In control.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("WireGuard-powered connection", color = Color(0xFF9AA6BD), fontSize = 14.sp)
                Spacer(Modifier.height(28.dp))
                Box(Modifier.fillMaxWidth().background(Color(0xFF151C2D), RoundedCornerShape(22.dp)).padding(22.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text("NOT CONNECTED", color = Color(0xFFFFC66D), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("VPN server setup required", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text("No live servers are configured yet. The app will not pretend to connect.", color = Color(0xFF9AA6BD), fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text("CHOOSE A REGION", color = Color(0xFF9AA6BD), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(10.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(regions) { region ->
                        val active = selected == region
                        Surface(onClick = { selected = region }, color = if (active) Color(0xFF202C4A) else Color(0xFF121827), shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(region.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(region.note, color = Color(0xFF9AA6BD), fontSize = 12.sp)
                                }
                                Text(if (active) "SELECTED" else "PLANNED", color = if (active) Color(0xFF9BAAFF) else Color(0xFF77839A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text("Selected: ${selected.city}  •  Live latency appears after server deployment", color = Color(0xFF9AA6BD), fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                Text("Security first: WireGuard • no activity logging • X-only routing planned", color = Color(0xFF71809B), fontSize = 11.sp)
            }
        }
    }
}
