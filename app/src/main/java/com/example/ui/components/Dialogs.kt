package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.network.DnsPacketCodec
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SlateElevated

@Composable
fun AddDnsDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, primaryIp: String, secondaryIp: String, dohUrl: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var primaryIp by remember { mutableStateOf("") }
    var secondaryIp by remember { mutableStateOf("") }
    var dohUrl by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateElevated,
        title = {
            Text(text = "افزودن DNS سفارشی", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("نام سرور") },
                    placeholder = { Text("مثلاً DNS خانگی") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_dns_name_input")
                )
                OutlinedTextField(
                    value = primaryIp,
                    onValueChange = { primaryIp = it; errorMsg = null },
                    label = { Text("IPv4 اصلی *") },
                    placeholder = { Text("1.1.1.1") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_dns_primary_input")
                )
                OutlinedTextField(
                    value = secondaryIp,
                    onValueChange = { secondaryIp = it; errorMsg = null },
                    label = { Text("IPv4 دوم (اختیاری)") },
                    placeholder = { Text("1.0.0.1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dohUrl,
                    onValueChange = { dohUrl = it; errorMsg = null },
                    label = { Text("آدرس DoH (اختیاری)") },
                    placeholder = { Text("https://dns.example.com/dns-query") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = SignalCoral,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = when {
                        name.trim().isEmpty() -> "نام سرور را وارد کنید."
                        !DnsPacketCodec.isValidIpv4(primaryIp) -> "آدرس IPv4 اصلی معتبر نیست."
                        secondaryIp.isNotBlank() && !DnsPacketCodec.isValidIpv4(secondaryIp) ->
                            "آدرس IPv4 دوم معتبر نیست."
                        dohUrl.isNotBlank() && !DnsPacketCodec.isValidDohUrl(dohUrl) ->
                            "آدرس DoH باید با https:// شروع شود."
                        else -> null
                    }
                    if (err != null) {
                        errorMsg = err
                    } else {
                        onConfirm(name, primaryIp, secondaryIp, dohUrl)
                    }
                },
                modifier = Modifier.testTag("save_custom_dns_button")
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun AddTunnelProfileDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        domain: String,
        publicKeyHex: String,
        resolverEndpoint: String,
        transport: String,
        mtu: Int
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }
    var publicKey by remember { mutableStateOf("") }
    var resolver by remember { mutableStateOf("https://cloudflare-dns.com/dns-query") }
    var transport by remember { mutableStateOf("DoH") }
    var mtuText by remember { mutableStateOf("1232") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateElevated,
        title = {
            Text(text = "پروفایل تونل DNS (dnstt)", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("نام پروفایل *") },
                    placeholder = { Text("سرور آلمان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it; errorMsg = null },
                    label = { Text("دامنه تونل (NS) *") },
                    placeholder = { Text("t.example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DoH", "UDP").forEach { option ->
                        FilterChip(
                            selected = transport == option,
                            onClick = {
                                transport = option
                                if (option == "UDP" && resolver.startsWith("https://")) {
                                    resolver = "1.1.1.1:53"
                                } else if (option == "DoH" && !resolver.startsWith("https://")) {
                                    resolver = "https://cloudflare-dns.com/dns-query"
                                }
                            },
                            label = { Text(option) }
                        )
                    }
                }
                OutlinedTextField(
                    value = resolver,
                    onValueChange = { resolver = it; errorMsg = null },
                    label = { Text("نشانی Resolver *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = publicKey,
                    onValueChange = { publicKey = it; errorMsg = null },
                    label = { Text("کلید عمومی (64 کاراکتر هگز) *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mtuText,
                    onValueChange = { mtuText = it.filter(Char::isDigit); errorMsg = null },
                    label = { Text("MTU (512 تا 1400)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = errorMsg.orEmpty(),
                        color = SignalCoral,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mtu = mtuText.toIntOrNull()
                    val resolverValid = if (transport == "DoH") {
                        DnsPacketCodec.isValidDohUrl(resolver)
                    } else {
                        DnsPacketCodec.isValidIpv4(resolver.substringBefore(':'))
                    }
                    val err = when {
                        name.trim().isEmpty() -> "نام پروفایل را وارد کنید."
                        !DnsPacketCodec.isValidDomain(domain) -> "دامنه تونل معتبر نیست."
                        !resolverValid -> "نشانی Resolver با پروتکل انتخابی همخوانی ندارد."
                        !DnsPacketCodec.isValidHexPublicKey(publicKey) ->
                            "کلید عمومی باید دقیقاً 64 کاراکتر هگز باشد."
                        mtu == null || mtu !in 512..1400 -> "مقدار MTU باید بین 512 تا 1400 باشد."
                        else -> null
                    }
                    if (err != null) {
                        errorMsg = err
                    } else {
                        onConfirm(name, domain, publicKey, resolver, transport, mtu!!)
                    }
                },
                modifier = Modifier.testTag("save_tunnel_profile_button")
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
