package com.batvpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF101426)
private val Panel = Color(0xFF1A2138)
private val Purple = Color(0xFF7C5CFC)
private val Muted = Color(0xFFAAB2CA)

private data class ServerCountry(val flag: String, val name: String, val count: Int)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BatVpnApp() }
    }
}

@Composable
private fun BatVpnApp() {
    var connected by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) }
    val countries = listOf(
        ServerCountry("🇳🇱", "Netherlands", 4),
        ServerCountry("🇨🇭", "Switzerland", 1),
        ServerCountry("🇵🇱", "Poland", 2),
        ServerCountry("🇷🇴", "Romania", 4),
        ServerCountry("🇸🇬", "Singapore", 3)
    )
    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Purple,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(
            containerColor = Night,
            bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = Muted) {
                    NavigationBarItem(selectedTab == 0, { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                    NavigationBarItem(selectedTab == 1, { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Public, null) }, label = { Text("Countries") })
                    NavigationBarItem(selectedTab == 2, { selectedTab = 2 },
                        icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Settings") })
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding)
                    .background(Brush.verticalGradient(listOf(Color(0xFF171D35), Night)))
                    .padding(horizontal = 20.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(Purple, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Shield, null, tint = Color.White, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("BatVPN", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("PRIVATE. FAST. SECURE.", fontSize = 10.sp, color = Muted, letterSpacing = 1.4.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(color = Color(0xFF183B35), shape = CircleShape) {
                        Text(if (connected) "●  CONNECTED" else "●  NOT CONNECTED",
                            Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            color = Color(0xFF65D6A4), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (selectedTab == 0) {
                    Text("Your connection", color = Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(116.dp).background(Color(0xFF29244A), CircleShape),
                                contentAlignment = Alignment.Center) {
                                Box(Modifier.size(88.dp).background(Purple.copy(alpha = .18f), CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Shield, null, tint = Color(0xFFB8A8FF),
                                        modifier = Modifier.size(48.dp))
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(if (connected) "Connection active" else "You are not connected",
                                fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Text(if (connected) "Demo state — VPN tunnel not started" else "Choose a location to get started",
                                color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(22.dp))
                            Button(onClick = { connected = !connected },
                                colors = ButtonDefaults.buttonColors(containerColor = Purple),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(54.dp)) {
                                Icon(Icons.Default.Bolt, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (connected) "DISCONNECT" else "QUICK CONNECT",
                                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Fastest locations", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("See all", color = Color(0xFFB8A8FF), fontSize = 12.sp,
                            modifier = Modifier.clickable { selectedTab = 1 })
                    }
                    Spacer(Modifier.height(10.dp))
                } else {
                    Text(if (selectedTab == 1) "Countries" else "Settings",
                        fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(if (selectedTab == 1) "Choose your preferred location" else "BatVPN preferences",
                        color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp, bottom = 18.dp))
                }
                if (selectedTab != 2) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(countries) { country ->
                            Card(colors = CardDefaults.cardColors(containerColor = Panel),
                                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().clickable { }.padding(15.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(country.flag, fontSize = 25.sp)
                                    Spacer(Modifier.width(13.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(country.name, fontWeight = FontWeight.SemiBold)
                                        Text("${country.count} configuration(s) available",
                                            color = Muted, fontSize = 11.sp)
                                    }
                                    Icon(Icons.Default.ExpandMore, null, tint = Muted)
                                }
                            }
                        }
                    }
                } else {
                    Text("VPN protocol", color = Muted)
                    Spacer(Modifier.height(10.dp))
                    listOf("WireGuard", "OpenVPN").forEach { protocol ->
                        Card(colors = CardDefaults.cardColors(containerColor = Panel),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Text(protocol, Modifier.padding(18.dp), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text("Keep configuration files and private keys on-device; never commit them to GitHub.",
                        color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
}
