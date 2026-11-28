package com.atv.adbcommander.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atv.adbcommander.adb.AdbManager
import com.atv.adbcommander.discovery.TvDiscoveryScanner
import com.atv.adbcommander.model.ConnectionState
import com.atv.adbcommander.model.DiscoveredDevice
import com.atv.adbcommander.ui.theme.*
import com.atv.adbcommander.util.NetworkUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TvDiscoveryDialog(
    onDeviceSelected: (String, Int) -> Unit,
    onDismiss: () -> Unit,
    adbManager: AdbManager? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scanner = remember { TvDiscoveryScanner(context) }
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val discoveredDevices = remember { mutableStateListOf<DiscoveredDevice>() }
    val savedDevices by (adbManager?.savedDevices?.collectAsState() ?: remember { mutableStateOf(emptyList()) })
    val connectionState by (adbManager?.connectionState?.collectAsState() ?: remember { mutableStateOf<ConnectionState>(ConnectionState.Disconnected) })
    val activeConn = connectionState as? ConnectionState.Connected

    var isScanning by remember { mutableStateOf(true) }
    var showManualEntry by remember { mutableStateOf(false) }

    // Direct Manual IP Connection Input (Supports IPv4 and IPv6)
    var manualIpInput by remember { mutableStateOf("") }
    var manualPortInput by remember { mutableStateOf("5555") }

    fun startScan() {
        discoveredDevices.clear()
        isScanning = true
        coroutineScope.launch {
            try {
                scanner.scanSubnet(port = 5555).collect { device ->
                    if (discoveredDevices.none { it.ip == device.ip }) {
                        discoveredDevices.add(device)
                    }
                }
            } finally {
                isScanning = false
            }
        }
    }

    LaunchedEffect(Unit) {
        startScan()
    }

    fun submitManualConnection() {
        val raw = manualIpInput.trim()
        if (raw.isEmpty()) {
            Toast.makeText(context, "Please enter an IPv4 or IPv6 address", Toast.LENGTH_SHORT).show()
            return
        }
        val defaultPort = manualPortInput.trim().toIntOrNull() ?: 5555
        val (parsedHost, parsedPort) = NetworkUtils.parseHostAndPort(raw, defaultPort)
        if (parsedHost.isEmpty()) {
            Toast.makeText(context, "Invalid address format", Toast.LENGTH_SHORT).show()
            return
        }
        onDeviceSelected(parsedHost, parsedPort)
        onDismiss()
    }

    // Deduplicate saved devices that were already discovered on the network
    val discoveredIpSet = discoveredDevices.map { it.ip }.toSet()
    val offlineSavedDevices = savedDevices.filter { it.ip !in discoveredIpSet && (it.ipv6.isBlank() || it.ipv6 !in discoveredIpSet) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TellySurfaceContainer,
        contentColor = TellyOnSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = TellyOutline)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            // ==========================================
            // 1. Clean Header Row
            // ==========================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(TellySurfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiFind,
                            contentDescription = "Scan",
                            tint = TellyTealPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Connect to TV",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TellyOnSurface
                        )
                        Text(
                            text = if (isScanning) "Scanning Wi-Fi (IPv4 & IPv6)..." else "Tap any TV to connect or switch",
                            fontSize = 12.sp,
                            color = if (isScanning) TellyTealGlow else TellyOnSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (!isScanning) startScan() },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(TellySurfaceContainerHigh)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = TellyTealPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Rescan",
                                tint = TellyOnSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(TellySurfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TellyOnSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (isScanning) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = TellyTealPrimary,
                    trackColor = TellySurfaceContainerHigh
                )
            } else {
                Spacer(Modifier.height(14.dp))
            }

            // ==========================================
            // 2. Scrollable TV List & Manual IP Section
            // ==========================================
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Section A: Discovered TVs on Network
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Nearby TVs (${discoveredDevices.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TellyOnSurfaceVariant
                        )
                    }
                }

                if (discoveredDevices.isEmpty() && isScanning) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = TellySurfaceContainerLow,
                            border = BorderStroke(1.dp, TellyOutlineSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = TellyTealPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "Probing local network for ADB-enabled TVs...",
                                    fontSize = 12.5.sp,
                                    color = TellyOnSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (discoveredDevices.isEmpty() && !isScanning) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = TellySurfaceContainerLow,
                            border = BorderStroke(1.dp, TellyOutlineSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WifiOff,
                                    contentDescription = null,
                                    tint = TellyOnSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "No TVs found on port 5555. Ensure ADB Debugging is enabled or enter IP manually below.",
                                    fontSize = 12.sp,
                                    color = TellyOnSurfaceVariant,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                } else {
                    items(discoveredDevices, key = { it.ip }) { device ->
                        val matchedSaved = savedDevices.find { it.ip == device.ip || it.ipv6 == device.ip }
                        val displayName = matchedSaved?.name?.takeIf { it.isNotBlank() } ?: device.name
                        val isActive = activeConn != null && (activeConn.host == device.ip || activeConn.host == matchedSaved?.ipv6)
                        val isIpv6 = device.isIpv6

                        TvTargetCard(
                            name = displayName,
                            address = device.formattedAddress,
                            isIpv6 = isIpv6,
                            isActive = isActive,
                            isSaved = matchedSaved != null,
                            onConnect = {
                                if (!isActive) {
                                    onDeviceSelected(device.ip, device.port)
                                }
                                onDismiss()
                            },
                            onRemove = null
                        )
                    }
                }

                // Section B: Saved TVs (Offline / Not in Discovered)
                if (offlineSavedDevices.isNotEmpty()) {
                    item {
                        Text(
                            text = "Saved TVs",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TellyOnSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }

                    items(offlineSavedDevices, key = { "saved_${it.ip}" }) { device ->
                        val isActive = activeConn != null && (activeConn.host == device.ip || (device.ipv6.isNotBlank() && activeConn.host == device.ipv6))

                        TvTargetCard(
                            name = device.name.ifBlank { device.model.ifBlank { "Android TV" } },
                            address = device.formattedAddress,
                            isIpv6 = device.isIpv6,
                            isActive = isActive,
                            isSaved = true,
                            onConnect = {
                                if (!isActive) {
                                    onDeviceSelected(device.ip, device.port)
                                }
                                onDismiss()
                            },
                            onRemove = if (adbManager != null) {
                                { adbManager.removeSavedDevice(device.ip) }
                            } else null
                        )
                    }
                }

                // Section C: Collapsible Manual IP / Host Entry
                item {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = TellySurfaceContainerHigh,
                        border = BorderStroke(1.dp, if (showManualEntry) TellyOutline else TellyOutlineSubtle)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showManualEntry = !showManualEntry }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Dns,
                                        contentDescription = null,
                                        tint = TellyOnSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Connect by IP or hostname",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TellyOnSurface
                                    )
                                }
                                Icon(
                                    imageVector = if (showManualEntry) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showManualEntry) "Collapse" else "Expand",
                                    tint = TellyOnSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            AnimatedVisibility(
                                visible = showManualEntry,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                                ) {
                                    OutlinedTextField(
                                        value = manualIpInput,
                                        onValueChange = { manualIpInput = it },
                                        placeholder = {
                                            Text(
                                                "192.168.1.37 or fe80::...",
                                                fontSize = 12.sp,
                                                color = TextMuted
                                            )
                                        },
                                        singleLine = true,
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    val clip = clipboardManager.getText()?.text?.trim()
                                                    if (!clip.isNullOrEmpty()) {
                                                        manualIpInput = clip
                                                        Toast.makeText(context, "Pasted", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ContentPaste,
                                                    contentDescription = "Paste",
                                                    tint = TellyOnSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = TellyTealPrimary,
                                            unfocusedBorderColor = TellyOutline,
                                            focusedContainerColor = TellyDarkBackground,
                                            unfocusedContainerColor = TellyDarkBackground,
                                            focusedTextColor = TellyOnSurface,
                                            unfocusedTextColor = TellyOnSurface
                                        ),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Ascii,
                                            imeAction = ImeAction.Next
                                        )
                                    )

                                    Spacer(Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = manualPortInput,
                                            onValueChange = { manualPortInput = it },
                                            label = { Text("Port", fontSize = 11.sp) },
                                            singleLine = true,
                                            modifier = Modifier.weight(0.36f),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = TellyTealPrimary,
                                                unfocusedBorderColor = TellyOutline,
                                                focusedContainerColor = TellyDarkBackground,
                                                unfocusedContainerColor = TellyDarkBackground,
                                                focusedTextColor = TellyOnSurface,
                                                unfocusedTextColor = TellyOnSurface
                                            ),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(onDone = { submitManualConnection() })
                                        )

                                        Button(
                                            onClick = { submitManualConnection() },
                                            modifier = Modifier
                                                .weight(0.64f)
                                                .height(54.dp)
                                                .padding(top = 4.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = TellyTealPrimary,
                                                contentColor = Color(0xFF0A0C0E)
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Connect",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvTargetCard(
    name: String,
    address: String,
    isIpv6: Boolean,
    isActive: Boolean,
    isSaved: Boolean,
    onConnect: () -> Unit,
    onRemove: (() -> Unit)?
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onConnect),
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) TellyTealDark else TellySurfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) TellySuccess.copy(alpha = 0.55f) else TellyOutlineSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) TellySuccessContainer
                            else TellySurfaceContainerHighest
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = "TV",
                        tint = if (isActive) TellySuccess else TellyOnSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TellyOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TellySurfaceContainerHighest
                        ) {
                            Text(
                                text = if (isIpv6) "IPv6" else "IPv4",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TellyOnSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(TellySuccess)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = if (isActive) "Active • $address" else address,
                            fontSize = 11.5.sp,
                            color = if (isActive) TellySuccess else TellyOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TellySuccessContainer
                    ) {
                        Text(
                            text = "Connected",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TellySuccess,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = onConnect,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TellyTealPrimary,
                            contentColor = Color(0xFF0A0C0E)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = if (isSaved) "Switch" else "Connect",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (onRemove != null && !isActive) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove saved TV",
                            tint = TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
