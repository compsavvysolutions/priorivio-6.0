package com.compsavvy.comprioz.ui

import android.util.Patterns
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compsavvy.comprioz.data.LOCK_NONE
import com.compsavvy.comprioz.data.LOCK_PATTERN
import com.compsavvy.comprioz.data.LOCK_PIN
import com.compsavvy.comprioz.data.Profile
import kotlinx.coroutines.delay

// ---------------- Root navigation ----------------

@Composable
fun AppRoot(
    vm: MainViewModel,
    profile: Profile?,
    locked: Boolean,
    sharedText: String?,
    onShareConsumed: () -> Unit,
    onUnlocked: () -> Unit,
    biometric: BiometricLauncher,
) {
    var splashDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1500)
        splashDone = true
    }
    when {
        !splashDone || profile == null -> SplashScreen()
        !profile.registered -> RegisterScreen(onSubmit = vm::register)
        !profile.securityDone -> SecuritySetupScreen(vm, biometric, onDone = onUnlocked)
        profile.lockType != LOCK_NONE && locked -> LockScreen(vm, profile, biometric, onUnlocked)
        else -> HomeScreen(vm, profile, biometric, sharedText, onShareConsumed)
    }
}

// ---------------- Splash ----------------

@Composable
fun SplashScreen() {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    val fade by animateFloatAsState(if (show) 1f else 0f, tween(700), label = "fade")
    val grow by animateFloatAsState(if (show) 1f else 0.85f, tween(700), label = "grow")
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, Color(0xFF0B2266))))
            .safeDrawingPadding()
    ) {
        Column(
            Modifier.align(Alignment.Center).graphicsLayer {
                alpha = fade
                scaleX = grow
                scaleY = grow
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandMark(104.dp)
            Spacer(Modifier.height(22.dp))
            Text("ComPrioZ", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Text("Speak. Prioritize. Achieve.", color = Color(0xFFB8C7EE), fontSize = 16.sp)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CompanyLogo(Modifier.width(210.dp))
            Spacer(Modifier.height(10.dp))
            Text("Developed by Compsavvy Solutions", color = Color(0xFFB8C7EE), fontSize = 12.sp)
        }
    }
}

// ---------------- Registration ----------------

private val ROLES = listOf("Business owner", "Professional", "Freelancer", "Student", "Other")

@Composable
fun RegisterScreen(onSubmit: (String, String, String, String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var business by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf(ROLES.first()) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf(false) }

    val nameErr = name.trim().length < 2
    val emailErr = !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val phoneErr = phone.count { it.isDigit() } !in 10..15

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(56.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Create your account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Your details stay on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Full name") },
            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
            isError = tried && nameErr, supportingText = supporting(tried && nameErr, "Enter your full name"),
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
        )
        OutlinedTextField(
            value = email, onValueChange = { email = it },
            label = { Text("Email") },
            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
            isError = tried && emailErr, supportingText = supporting(tried && emailErr, "Enter a valid email, like name@company.com"),
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
        )
        OutlinedTextField(
            value = phone, onValueChange = { v -> phone = v.filter { it.isDigit() || it == '+' || it == ' ' } },
            label = { Text("Mobile number") },
            leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
            isError = tried && phoneErr, supportingText = supporting(tried && phoneErr, "Enter 10 to 15 digits"),
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next)
        )
        OutlinedTextField(
            value = business, onValueChange = { business = it },
            label = { Text("Business or organisation (optional)") },
            leadingIcon = { Icon(Icons.Filled.Business, contentDescription = null) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done)
        )
        Text("I use ComPrioZ as", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ROLES.forEach { r -> FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = agreed, onCheckedChange = { agreed = it })
            Text(
                "I agree that my tasks and profile are stored privately on this device.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (tried && !agreed) {
            Text("Tick the box to continue.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                tried = true
                if (!nameErr && !emailErr && !phoneErr && agreed) {
                    onSubmit(name.trim(), email.trim(), phone.trim(), business.trim(), role)
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) { Text("Create account", fontWeight = FontWeight.SemiBold) }
        Text(
            "Developed by Compsavvy Solutions",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ---------------- Security setup ----------------

@Composable
fun SecuritySetupScreen(vm: MainViewModel, biometric: BiometricLauncher, onDone: () -> Unit) {
    val context = LocalContext.current
    val bioAvailable = remember { isBiometricAvailable(context) }
    var stage by rememberSaveable { mutableStateOf("choose") }
    val finish: () -> Unit = {
        vm.finishSecurity()
        onDone()
    }
    val afterLock: () -> Unit = {
        if (bioAvailable) {
            stage = "bio"
        } else {
            finish()
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        when (stage) {
            "pin" -> PinCreate(onCancel = { stage = "choose" }) { vm.savePin(it); afterLock() }
            "pattern" -> PatternCreate(onCancel = { stage = "choose" }) { vm.savePattern(it); afterLock() }
            "bio" -> {
                Spacer(Modifier.height(40.dp))
                Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(84.dp))
                Text("Turn on fingerprint or face unlock?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(
                    "ComPrioZ uses the biometrics already enrolled on this phone. Face unlock works only on phones that allow it for apps; otherwise your fingerprint is used.",
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { biometric { vm.setBiometric(true); finish() } }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("Turn on")
                }
                TextButton(onClick = finish) { Text("Not now") }
            }
            else -> {
                Spacer(Modifier.height(24.dp))
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
                Text("Secure your account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Choose how you unlock ComPrioZ.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                LockOption(Icons.Filled.Dialpad, "PIN", "A 4 to 6 digit code") { stage = "pin" }
                LockOption(Icons.Filled.Apps, "Pattern", "Connect at least 4 dots") { stage = "pattern" }
                Text(
                    "Fingerprint and face unlock are offered after you set a PIN or pattern, so you always have a backup.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = finish) { Text("Skip for now") }
            }
        }
    }
}

@Composable
private fun LockOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun PinCreate(onCancel: () -> Unit, onSet: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PinPad(title = if (first == null) "Create a 4 to 6 digit PIN" else "Enter the PIN again", error = error) { pin ->
            val f = first
            when {
                f == null -> { first = pin; error = null }
                f == pin -> onSet(pin)
                else -> { first = null; error = "The PINs didn't match. Create it again." }
            }
        }
        TextButton(onClick = onCancel) { Text("Back") }
    }
}

@Composable
fun PatternCreate(onCancel: () -> Unit, onSet: (List<Int>) -> Unit) {
    var first by remember { mutableStateOf<List<Int>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (first == null) "Draw an unlock pattern" else "Draw the pattern again", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(error ?: "Connect at least 4 dots.", color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        PatternLock(error = error != null) { p ->
            val f = first
            when {
                p.size < 4 -> { error = "Connect at least 4 dots." }
                f == null -> { first = p; error = null }
                f == p -> onSet(p)
                else -> { first = null; error = "The patterns didn't match. Draw it again." }
            }
        }
        TextButton(onClick = onCancel) { Text("Back") }
    }
}

// ---------------- Lock screen ----------------

@Composable
fun LockScreen(vm: MainViewModel, profile: Profile, biometric: BiometricLauncher, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val bioHardware = remember { isBiometricAvailable(context) }
    val bio = profile.biometric && bioHardware
    var error by remember { mutableStateOf<String?>(null) }
    var fails by remember { mutableIntStateOf(0) }
    var blockedUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showReset by remember { mutableStateOf(false) }

    LaunchedEffect(blockedUntil) {
        while (System.currentTimeMillis() < blockedUntil) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
    }
    LaunchedEffect(Unit) { if (bio) biometric(onUnlocked) }

    val check: (Boolean) -> Unit = { ok ->
        if (ok) {
            fails = 0
            onUnlocked()
        } else {
            fails += 1
            if (fails >= 5) {
                blockedUntil = System.currentTimeMillis() + 30_000L
                now = System.currentTimeMillis()
                fails = 0
                error = "Too many attempts. Try again in 30 seconds."
            } else {
                error = "That didn't match. ${5 - fails} attempts left."
            }
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        BrandMark(64.dp)
        Text("Welcome back, ${profile.firstName}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (now < blockedUntil) {
            Text("Try again in ${(blockedUntil - now) / 1000 + 1} seconds", color = MaterialTheme.colorScheme.error)
        } else if (profile.lockType == LOCK_PIN) {
            PinPad(title = "Enter your PIN", error = error) { check(vm.verifyPin(it)) }
        } else if (profile.lockType == LOCK_PATTERN) {
            Text(error ?: "Draw your pattern", color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            PatternLock(error = error != null) { check(vm.verifyPattern(it)) }
        }
        if (bio) {
            OutlinedButton(onClick = { biometric(onUnlocked) }) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Use fingerprint or face")
            }
        }
        TextButton(onClick = { showReset = true }) { Text("Forgot your PIN or pattern?") }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset ComPrioZ?") },
            text = { Text("To protect your data, the only way to recover access is to reset the app. This permanently deletes all tasks and settings on this phone.") },
            confirmButton = {
                TextButton(onClick = { showReset = false; vm.deleteEverything() }) {
                    Text("Reset and delete data", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } }
        )
    }
}

// ---------------- PIN pad ----------------

@Composable
fun PinPad(title: String, error: String?, onSubmit: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(maxOf(4, pin.length)) { i ->
                Box(
                    Modifier.size(14.dp).background(
                        if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    )
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(error ?: " ", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK").chunked(3).forEach { row ->
            Row {
                row.forEach { key ->
                    PadKey(key, highlighted = key == "OK" && pin.length >= 4) {
                        when (key) {
                            "⌫" -> {
                                pin = pin.dropLast(1)
                            }
                            "OK" -> {
                                if (pin.length >= 4) {
                                    onSubmit(pin)
                                    pin = ""
                                }
                            }
                            else -> {
                                if (pin.length < 6) pin += key
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PadKey(label: String, highlighted: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(8.dp).size(70.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = if (label.length > 1) 16.sp else 24.sp, fontWeight = FontWeight.Medium)
        }
    }
}

// ---------------- Pattern lock ----------------

@Composable
fun PatternLock(modifier: Modifier = Modifier, error: Boolean = false, onComplete: (List<Int>) -> Unit) {
    val selected = remember { mutableStateListOf<Int>() }
    var pointer by remember { mutableStateOf<Offset?>(null) }
    var side by remember { mutableStateOf(0f) }
    val latestOnComplete by rememberUpdatedState(onComplete)
    val active = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant

    fun dotCenter(i: Int): Offset {
        val cell = side / 3f
        return Offset(cell * (i % 3) + cell / 2f, cell * (i / 3) + cell / 2f)
    }

    fun hit(p: Offset): Int? {
        if (side == 0f) return null
        val radius = side / 3f * 0.36f
        return (0..8).firstOrNull { (dotCenter(it) - p).getDistance() < radius }
    }

    Canvas(
        modifier.size(280.dp)
            .onSizeChanged { side = it.width.toFloat() }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        selected.clear()
                        hit(start)?.let { selected.add(it) }
                        pointer = start
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        pointer = change.position
                        hit(change.position)?.let { if (it !in selected) selected.add(it) }
                    },
                    onDragEnd = {
                        val result = selected.toList()
                        selected.clear()
                        pointer = null
                        if (result.isNotEmpty()) latestOnComplete(result)
                    },
                    onDragCancel = {
                        selected.clear()
                        pointer = null
                    }
                )
            }
    ) {
        for (i in 0 until selected.size - 1) {
            drawLine(active, dotCenter(selected[i]), dotCenter(selected[i + 1]), strokeWidth = 10f, cap = StrokeCap.Round)
        }
        val p = pointer
        if (p != null && selected.isNotEmpty()) {
            drawLine(active.copy(alpha = 0.5f), dotCenter(selected.last()), p, strokeWidth = 10f, cap = StrokeCap.Round)
        }
        val cell = size.width / 3f
        for (i in 0..8) {
            if (i in selected) {
                drawCircle(active.copy(alpha = 0.18f), radius = cell * 0.26f, center = dotCenter(i))
                drawCircle(active, radius = cell * 0.10f, center = dotCenter(i))
            } else {
                drawCircle(idle.copy(alpha = 0.45f), radius = cell * 0.08f, center = dotCenter(i))
            }
        }
    }
}
