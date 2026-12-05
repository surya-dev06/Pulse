package com.pulse.app

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pulse.app.data.repository.PulseRepository
import com.pulse.app.core.storage.SessionCache
import com.pulse.app.core.storage.SessionStore
import com.pulse.app.data.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val PulsePurple = Color(0xFF6C4DFF)
private val PulseInk = Color(0xFF17152B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SessionStore(this)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = PulsePurple, background = PulseInk, surface = Color(0xFF24213B))) { PulseApp(store) } }
    }
}

@Composable
private fun PulseApp(store: SessionStore) {
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf("splash") }
    var message by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+910000000001") }
    var regName by remember { mutableStateOf("Test Caller") }
    var email by remember { mutableStateOf("caller@pulse.test") }
    var photoUrl by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var devOtp by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var userName by remember { mutableStateOf("Pulse User") }
    var userEmail by remember { mutableStateOf("") }
    var userPhoto by remember { mutableStateOf<String?>(null) }
    var balance by remember { mutableStateOf(0.0) }
    var amount by remember { mutableStateOf("5") }
    var listeners by remember { mutableStateOf(emptyList<ListenerDto>()) }
    var callId by remember { mutableStateOf("") }
    var listenerName by remember { mutableStateOf("Asha") }
    var listenerPhoto by remember { mutableStateOf<String?>(null) }
    var serverElapsed by remember { mutableIntStateOf(0) }
    var elapsedAtReceipt by remember { mutableLongStateOf(0L) }
    var callStatus by remember { mutableStateOf("connected") }
    var finalMessage by remember { mutableStateOf("") }

    fun showError(t: Throwable) { message = t.message ?: "Something went wrong" }
    suspend fun refreshWallet() { balance = PulseRepository.getWallet().balance }
    suspend fun loadHome() {
        refreshWallet()
        listeners = PulseRepository.getListeners().listeners
    }
    suspend fun finishCall(result: CallStateDto) {
        callStatus = result.status
        balance = result.remaining_balance
        serverElapsed = result.elapsed_seconds
        finalMessage = if (result.reason == "insufficient_balance") "Your wallet balance is exhausted." else "Call ended successfully."
        screen = "finished"
        store.saveScreen("finished")
    }

    LaunchedEffect(Unit) {
        delay(650)
        val token = store.token()
        if (token.isNullOrBlank()) screen = "login" else {
            SessionCache.token = token
            val profile = store.user(); userName = profile["name"].orEmpty(); userEmail = profile["email"].orEmpty(); userPhoto = profile["photo"].orEmpty().ifBlank { null }
            try {
                loadHome()
                val active = PulseRepository.activeCall().call
                if (active != null && active.status == "connected") {
                    callId = active.call_id; serverElapsed = active.elapsed_seconds; elapsedAtReceipt = SystemClock.elapsedRealtime()
                    listenerName = listeners.firstOrNull { it.listener_id == active.listener_id }?.name ?: "Asha"
                    balance = active.remaining_balance; screen = "calling"
                } else {
                    val last = store.lastScreen()
                    screen = if (last == "wallet") "wallet" else "home"
                    if (screen == "home") loadHome() else refreshWallet()
                }
            } catch (_: Throwable) { screen = "home" }
        }
    }

    LaunchedEffect(screen, callId) {
        if (screen == "calling" && callId.isNotBlank()) {
            while (true) {
                delay(15_000)
                try {
                    val result = PulseRepository.heartbeat(callId).call
                    serverElapsed = result.elapsed_seconds
                    elapsedAtReceipt = SystemClock.elapsedRealtime()
                    balance = result.remaining_balance
                    if (result.status != "connected") { finishCall(result); break }
                } catch (t: Throwable) { message = "Connection issue: ${t.message ?: "retrying"}" }
            }
        }
    }

    val currentElapsed by produceState(initialValue = serverElapsed, key1 = screen, key2 = serverElapsed, key3 = elapsedAtReceipt) {
        if (screen == "calling") {
            while (true) {
                value = serverElapsed + ((SystemClock.elapsedRealtime() - elapsedAtReceipt) / 1000L).toInt().coerceAtLeast(0)
                delay(1000)
            }
        } else value = serverElapsed
    }

    Surface(modifier = Modifier.fillMaxSize(), color = PulseInk) {
        when (screen) {
            "splash" -> SplashScreen()
            "login", "register" -> AuthScreen(
                register = screen == "register", phone = phone, onPhone = { phone = it }, name = regName, onName = { regName = it },
                email = email, onEmail = { email = it }, photoUrl = photoUrl, onPhotoUrl = { photoUrl = it }, loading = loading,
                onSubmit = {
                    if (!loading) {
                        loading = true
                        scope.launch {
                            try {
                                val response = PulseRepository.requestOtp(OtpRequest(phone, if (screen == "register") regName else null, if (screen == "register") email else null, if (screen == "register") photoUrl.takeIf { it.isNotBlank() } else null))
                                devOtp = response.dev_otp.orEmpty(); message = if (devOtp.isNotBlank()) "Development OTP: $devOtp" else response.message
                                screen = "otp"
                                System.out.println("otp for request : " + devOtp);
                                System.out.printf("otp for request :: ", devOtp);
                            } catch (t: Throwable) { showError(t) } finally { loading = false }
                        }
                    }
                }, onSwitch = { screen = if (screen == "login") "register" else "login" }
            )
            "otp" -> OtpScreen(otp = otp, onOtp = { otp = it.take(6).filter(Char::isDigit) }, devOtp = devOtp, loading = loading, onVerify = {
                if (!loading) {
                    loading = true
                    scope.launch {
                        try {
                            val result = PulseRepository.verifyOtp(VerifyOtpRequest(phone, otp))
                            SessionCache.token = result.token
                            store.saveSession(result.token, result.user.user_id, result.user.name, result.user.email, result.user.phone, result.user.profile_photo)
                            userName = result.user.name; userEmail = result.user.email.orEmpty(); userPhoto = result.user.profile_photo
                            loadHome(); screen = "home"; store.saveScreen("home")
                        } catch (t: Throwable) { showError(t) } finally { loading = false }
                    }
                }
            })
            "home" -> HomeScreen(
                userName, userEmail, userPhoto, balance, listeners, message,
                onRefresh = {
                    scope.launch {
                        try {
                            loadHome(); message = ""
                        } catch (t: Throwable) {
                            showError(t)
                        }
                    }
                },
                onWallet = { screen = "wallet"; scope.launch { store.saveScreen("wallet") } },
                onLogout = { scope.launch { store.clear(); screen = "login" } },
                onCall = { listener ->
                    if (!loading) {
                        loading = true
                        scope.launch {
                            try {
                                val result =
                                    PulseRepository.startCall(StartCallRequest(listener.listener_id)).call
                                callId = result.call_id; listenerName =
                                    result.listener_name; listenerPhoto = listener.profile_photo
                                serverElapsed = result.elapsed_seconds; elapsedAtReceipt =
                                    SystemClock.elapsedRealtime(); balance = result.balance
                                screen = "calling"; store.saveScreen("calling")
                            } catch (t: Throwable) {
                                showError(t)
                            } finally {
                                loading = false
                            }
                        }
                    }
                })
            "wallet" -> WalletScreen(balance, amount, { amount = it }, loading, message, onBack = { screen = "home"; scope.launch { store.saveScreen("home"); try { loadHome() } catch (t: Throwable) { showError(t) } } }, onAdd = {
                if (!loading) {
                    loading = true
                    scope.launch {
                        try { balance = PulseRepository.topUp(TopUpRequest(amount.toDouble())).balance; message = "Wallet credited successfully"; loadHome(); screen = "home"; store.saveScreen("home") }
                        catch (t: Throwable) { showError(t) } finally { loading = false }
                    }
                }
            })
            "calling" -> CallingScreen(listenerName, listenerPhoto, currentElapsed, balance, message, loading, onEnd = {
                if (!loading) {
                    loading = true
                    scope.launch {
                        try { finishCall(PulseRepository.endCall(callId).call) }
                        catch (t: Throwable) { showError(t) } finally { loading = false }
                    }
                }
            })
            "finished" -> FinishedScreen(finalMessage, serverElapsed, balance, onHome = {
                scope.launch { try { loadHome() } catch (_: Throwable) {}; screen = "home"; store.saveScreen("home") }
            })
            else -> SplashScreen()
        }
        if (message.isNotBlank() && screen !in listOf("home", "wallet", "calling")) {
            // Screen-specific status text is shown by the screen when applicable.
        }
    }
}

@Composable private fun SplashScreen() {
    Column(Modifier.fillMaxSize().background(PulseInk), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Headphones, null, tint = PulsePurple, modifier = Modifier.size(76.dp))
        Text("PULSE", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text("Connect through meaningful conversations.", color = Color.LightGray)
        Spacer(Modifier.height(24.dp)); CircularProgressIndicator(color = PulsePurple)
    }
}

@Composable private fun AuthScreen(register: Boolean, phone: String, onPhone: (String) -> Unit, name: String, onName: (String) -> Unit, email: String, onEmail: (String) -> Unit, photoUrl: String, onPhotoUrl: (String) -> Unit, loading: Boolean, onSubmit: () -> Unit, onSwitch: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(if (register) "Create your account" else "Welcome to Pulse", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Sign in with your mobile number", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
        if (register) {
            OutlinedTextField(name, onName, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(email, onEmail, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(photoUrl, onPhotoUrl, label = { Text("Profile photo URL (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(10.dp))
        }
        OutlinedTextField(phone, onPhone, label = { Text("Mobile number with country code") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        Spacer(Modifier.height(20.dp))
        Button(onClick = onSubmit, enabled = !loading, modifier = Modifier.fillMaxWidth().height(52.dp)) { if (loading) CircularProgressIndicator(Modifier.size(20.dp)) else Text(if (register) "Register and continue" else "Continue") }
        TextButton(onClick = onSwitch, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(if (register) "Already registered? Login" else "New to Pulse? Register") }
        Text("Seed account: +910000000001", color = Color.Gray, fontSize = 12.sp)
    }
}

@Composable private fun OtpScreen(otp: String, onOtp: (String) -> Unit, devOtp: String, loading: Boolean, onVerify: () -> Unit) {
    val focusers = remember { List(6) { FocusRequester() } }
    val focusManager = LocalFocusManager.current
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Verify OTP", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Enter the six-digit code", color = Color.LightGray, modifier = Modifier.padding(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(6) { index ->
                OutlinedTextField(
                    value = otp.getOrNull(index)?.toString() ?: "",
                    onValueChange = { value ->
                        val digit = value.filter(Char::isDigit).takeLast(1)
                        val chars = otp.padEnd(6, ' ').toCharArray()
                        if (digit.isNotEmpty()) chars[index] = digit[0] else chars[index] = ' '
                        onOtp(String(chars).trimEnd())
                        if (digit.isNotEmpty() && index < 5) focusers[index + 1].requestFocus()
                        if (digit.isEmpty() && index > 0) focusers[index - 1].requestFocus()
                    },
                    modifier = Modifier.width(48.dp).focusRequester(focusers[index]),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            }
        }
        if (devOtp.isNotBlank()) Text("Development OTP: $devOtp", color = Color(0xFFB7A9FF), modifier = Modifier.padding(12.dp))
        Button(onClick = { focusManager.clearFocus(); onVerify() }, enabled = otp.length == 6 && !loading, modifier = Modifier.fillMaxWidth().padding(top = 18.dp).height(52.dp)) { Text(if (loading) "Verifying…" else "Verify OTP") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun HomeScreen(userName: String, email: String, photo: String?, balance: Double, listeners: List<ListenerDto>, message: String, onRefresh: () -> Unit, onWallet: () -> Unit, onLogout: () -> Unit, onCall: (ListenerDto) -> Unit) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Color(0xFF24213B)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    if (!photo.isNullOrBlank()) AsyncImage(model = photo, contentDescription = "Profile photo", modifier = Modifier.size(72.dp).background(Color.DarkGray, CircleShape))
                    else Icon(Icons.Default.AccountCircle, null, tint = Color.LightGray, modifier = Modifier.size(72.dp))
                    Text(userName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 10.dp))
                    Text(email, color = Color.LightGray, fontSize = 12.sp)
                }
                HorizontalDivider(color = Color.DarkGray)
                NavigationDrawerItem(label = { Text("Home") }, selected = true, onClick = { scope.launch { drawerState.close() } })
                NavigationDrawerItem(label = { Text("Add amount to wallet") }, selected = false, icon = { Icon(Icons.Default.AccountBalanceWallet, null) }, onClick = { scope.launch { drawerState.close(); onWallet() } })
                NavigationDrawerItem(label = { Text("Call history") }, selected = false, icon = { Icon(Icons.Default.History, null) }, onClick = { scope.launch { drawerState.close() }; onRefresh() })
                NavigationDrawerItem(label = { Text("Settings") }, selected = false, icon = { Icon(Icons.Default.Settings, null) }, onClick = { scope.launch { drawerState.close() } })
                NavigationDrawerItem(label = { Text("Logout") }, selected = false, icon = { Icon(Icons.AutoMirrored.Filled.Logout, null) }, onClick = { scope.launch { drawerState.close(); onLogout() } })
            }
        }
    ) {
        Scaffold(containerColor = PulseInk, topBar = {
            TopAppBar(title = { Text("Pulse", color = Color.White, fontWeight = FontWeight.Bold) }, navigationIcon = { IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Default.Menu, "Menu", tint = Color.White) } }, actions = {
                TextButton(onClick = onWallet) { Icon(Icons.Default.AccountBalanceWallet, null); Text("₹${String.format(Locale.US, "%.2f", balance)}") }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = PulseInk))
        }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                Text("Hello, $userName", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Choose someone to start a conversation", color = Color.LightGray, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
                if (message.isNotBlank()) Text(message, color = Color(0xFFFFC078))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) { Text("Available listeners", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold); TextButton(onClick = onRefresh) { Text("Refresh") } }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(listeners) { listener ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF292641)), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (!listener.profile_photo.isNullOrBlank()) AsyncImage(model = listener.profile_photo, contentDescription = listener.name, modifier = Modifier.size(58.dp).background(Color.DarkGray, CircleShape)) else Icon(Icons.Default.AccountCircle, null, tint = Color.LightGray, modifier = Modifier.size(58.dp))
                                Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(listener.name, color = Color.White, fontWeight = FontWeight.Bold); Text("Available · ₹${listener.rate_per_minute}/minute", color = Color.LightGray, fontSize = 12.sp) }
                                Button(onClick = { onCall(listener) }) { Icon(Icons.Default.Headphones, null); Text("Call") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun WalletScreen(balance: Double, amount: String, onAmount: (String) -> Unit, loading: Boolean, message: String, onBack: () -> Unit, onAdd: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        TextButton(onClick = onBack) { Text("← Back") }
        Text("Add money to wallet", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 28.dp))
        Card(Modifier.fillMaxWidth().padding(vertical = 24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF302957))) {
            Column(Modifier.padding(20.dp)) { Text("Available balance", color = Color.LightGray); Text("₹${String.format(Locale.US, "%.2f", balance)}", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold) }
        }
        OutlinedTextField(amount, onAmount, label = { Text("Amount in ₹") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Text("Mock top-up for assignment testing only.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        if (message.isNotBlank()) Text(message, color = Color(0xFFFFC078), modifier = Modifier.padding(top = 8.dp))
        Button(onClick = onAdd, enabled = !loading && (amount.toDoubleOrNull() ?: 0.0) > 0, modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(52.dp)) { Text(if (loading) "Adding…" else "Add More") }
    }
}

@Composable private fun CallingScreen(name: String, photo: String?, elapsed: Int, balance: Double, message: String, loading: Boolean, onEnd: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("PULSE · MOCK AUDIO CALL", color = Color.LightGray, fontSize = 12.sp)
        Spacer(Modifier.height(30.dp))
        if (!photo.isNullOrBlank()) AsyncImage(model = photo, contentDescription = name, modifier = Modifier.size(132.dp).background(Color(0xFF302957), CircleShape)) else Icon(Icons.Default.AccountCircle, null, tint = PulsePurple, modifier = Modifier.size(132.dp))
        Text(name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
        Text("Connected · Audio is simulated", color = Color(0xFF75D99B), modifier = Modifier.padding(top = 6.dp))
        Text(formatTime(elapsed), color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(28.dp))
        Text("Remaining wallet", color = Color.LightGray)
        Text("₹${String.format(Locale.US, "%.2f", balance)}", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Balance and billing are controlled by the server.", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
        if (message.isNotBlank()) Text(message, color = Color(0xFFFFC078))
        Button(onClick = onEnd, enabled = !loading, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDB3D59)), modifier = Modifier.padding(top = 40.dp).fillMaxWidth().height(54.dp)) { Icon(Icons.Default.CallEnd, null); Text(" End Call") }
    }
}

@Composable private fun FinishedScreen(message: String, elapsed: Int, balance: Double, onHome: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.CallEnd, null, tint = PulsePurple, modifier = Modifier.size(60.dp))
        Text("Call finished", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Text(message, color = Color.LightGray, modifier = Modifier.padding(12.dp))
        Text("Duration: ${formatTime(elapsed)}", color = Color.White)
        Text("Remaining balance: ₹${String.format(Locale.US, "%.2f", balance)}", color = Color.White)
        Button(onClick = onHome, modifier = Modifier.fillMaxWidth().padding(top = 28.dp)) { Text("Back to Home") }
    }
}

private fun formatTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d:%02d", safe / 3600, (safe % 3600) / 60, safe % 60)
}

