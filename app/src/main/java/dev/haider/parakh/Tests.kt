package dev.haider.parakh

import android.content.*
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

typealias Complete = (Status, String) -> Unit

@Composable
fun TestScreen(activity: MainActivity, test: Test, all: Boolean, back: () -> Unit, done: Complete) {
    var immersive by rememberSaveable { mutableStateOf(false) }
    var colorsDone by rememberSaveable { mutableStateOf(false) }
    var cells by rememberSaveable { mutableStateOf(BooleanArray(98)) }
    val covered = cells.count { it }
    if (immersive) {
        Fullscreen(activity) { immersive = false }
        if (test == Test.DISPLAY) Colors { colorsDone = true; immersive = false }
        else {
            Grid(cells) { cells = it }
            LaunchedEffect(covered) {
                if (covered == cells.size) { delay(350); immersive = false }
            }
        }
        return
    }
    Screen {
        Toolbar(back, if (all) "Test ${test.ordinal + 1} of ${Test.entries.size}" else "Quick test") {
            TextButton(onClick = {
                if (test == Test.PTA) done(Status.REVIEW, "Manual check required")
                else done(Status.SKIP, "Skipped")
            }) { Text("Skip") }
        }
        Title(test.label, when (test) {
            Test.DISPLAY -> "Check for stuck pixels, lines and discoloration."
            Test.TOUCH -> "Swipe over every square, including the edges."
            Test.BUTTONS -> "Press both volume keys, one at a time."
            Test.CAMERA -> "Check the front and rear cameras."
            Test.AUDIO -> "Disconnect headphones and Bluetooth audio first."
            Test.BATTERY -> "Connect a working charger and watch the status."
            Test.SYSTEM -> "Check the software and mobile signal."
            Test.PTA -> "Verify each IMEI with Pakistan’s PTA."
        })
        when (test) {
            Test.DISPLAY -> {
                Detail("Tap anywhere to cycle through white, black, red, green, blue and grey. Look closely at each colour.")
                Action(if (colorsDone) "Show colours again" else "Show colours") { immersive = true }
                Choices(colorsDone, done, "All six colours looked normal", "Visible display defect")
            }
            Test.TOUCH -> {
                Detail("Squares turn green on contact. Use Android Back to return if any stay blank. The test closes when all squares respond.")
                Section("$covered of ${cells.size} squares")
                Action(if (covered == 0) "Start touch test" else "Continue testing") { immersive = true }
                if (covered > 0) TextButton(onClick = { cells = BooleanArray(cells.size) }) { Text("Reset grid") }
                Choices(covered == cells.size, done, "All squares responded", "$covered of ${cells.size} squares reached")
            }
            Test.BUTTONS -> Buttons(activity, done)
            Test.CAMERA -> Cameras(done)
            Test.AUDIO -> AudioTest(activity, done)
            Test.BATTERY -> Battery(activity, done)
            Test.SYSTEM -> Software(activity, done)
            Test.PTA -> Pta(activity, done)
        }
    }
}

@Composable
fun Action(label: String, enabled: Boolean = true, click: () -> Unit) {
    OutlinedButton(onClick = click, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(label)
    }
}

@Composable
fun Choices(canPass: Boolean, done: Complete, pass: String, fail: String, label: String = "Pass") {
    Spacer(Modifier.height(24.dp))
    Primary(label, canPass) { done(Status.PASS, pass) }
    TextButton(onClick = { done(Status.FAIL, fail) }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Text("Report a problem", color = Rust)
    }
}

@Composable
fun Tick(text: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { change(!checked) }.padding(vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Checkbox(checked, null)
        Spacer(Modifier.width(14.dp))
        Text(text)
    }
}

@Composable
private fun Fullscreen(activity: MainActivity, close: () -> Unit) {
    BackHandler(onBack = close)
    DisposableEffect(activity) {
        val window = activity.window
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val previous = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = previous
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
private fun Colors(finish: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val colors = listOf(Color.White, Color.Black, Color.Red, Color.Green, Color.Blue, Color.Gray)
    Box(Modifier.fillMaxSize().background(colors[index]).clickable(
        interactionSource = null, indication = null, onClickLabel = "Next colour"
    ) { if (index == colors.lastIndex) finish() else index++ })
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Grid(cells: BooleanArray, update: (BooleanArray) -> Unit) {
    var width by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    val current by rememberUpdatedState(cells)
    val buffer = remember { cells.copyOf() }
    Canvas(Modifier.fillMaxSize().background(Color.White).onSizeChanged {
        width = it.width; height = it.height
    }.pointerInteropFilter { event ->
        if (event.actionMasked != MotionEvent.ACTION_CANCEL) {
            var changed = false
            fun hit(x: Float, y: Float) {
                val i = Checks.cell(x, y, width, height, 7, 14)
                if (i in buffer.indices && !buffer[i]) { buffer[i] = true; changed = true }
            }
            for (p in 0 until event.pointerCount) {
                for (h in 0 until event.historySize) hit(event.getHistoricalX(p, h), event.getHistoricalY(p, h))
                hit(event.getX(p), event.getY(p))
            }
            if (changed) update(buffer.copyOf())
        }
        true
    }) {
        val w = size.width / 7
        val h = size.height / 14
        val gap = 1.dp.toPx()
        current.forEachIndexed { i, on ->
            drawRect(if (on) Pine else Color(0xFFE2E9E3), Offset(i % 7 * w + gap, i / 7 * h + gap),
                Size(w - 2 * gap, h - 2 * gap))
        }
    }
}

@Composable
private fun Buttons(activity: MainActivity, done: Complete) {
    var up by rememberSaveable { mutableStateOf(false) }
    var down by rememberSaveable { mutableStateOf(false) }
    var power by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(activity) {
        activity.volumeListener = { if (it) up = true else down = true }
        onDispose { activity.volumeListener = null }
    }
    listOf("Volume up" to up, "Volume down" to down).forEach { (label, detected) ->
        Line(if (detected) Icons.Outlined.Check else Icons.Outlined.Schedule, label,
            if (detected) "Detected" else "Waiting for a press", if (detected) Pine else Muted)
    }
    Rule()
    Detail("Press the power button to lock the screen. Wake and unlock the phone, then confirm below.")
    Tick("The power button worked", power) { power = it }
    Choices(up && down && power, done, "Volume keys detected, power confirmed manually",
        Checks.buttons(up, down).ifEmpty { "Power button issue reported" })
}

@Composable
private fun Battery(activity: MainActivity, done: Complete) {
    var state by remember { mutableStateOf<Intent?>(null) }
    LifecycleResumeEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { state = intent }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        state = activity.registerReceiver(receiver, filter)
        onPauseOrDispose { activity.unregisterReceiver(receiver) }
    }
    fun read(key: String) = state?.getIntExtra(key, -1) ?: -1
    val pct = Checks.percent(read(BatteryManager.EXTRA_LEVEL), read(BatteryManager.EXTRA_SCALE))
    val temp = read(BatteryManager.EXTRA_TEMPERATURE)
    val warning = Checks.batteryWarning(read(BatteryManager.EXTRA_HEALTH))
    val plugged = read(BatteryManager.EXTRA_PLUGGED) > 0
    val charging = read(BatteryManager.EXTRA_STATUS) in listOf(BatteryManager.BATTERY_STATUS_CHARGING, BatteryManager.BATTERY_STATUS_FULL)
    val status = when {
        state == null -> "Unavailable"
        plugged && charging -> "Charging or full"
        plugged -> "Connected, not charging"
        else -> "Unplugged"
    }
    Line(Icons.Outlined.BatteryChargingFull, if (pct >= 0) "$pct%" else "Level unavailable", status)
    Line(Icons.Outlined.MonitorHeart, "Android battery status", warning.ifEmpty { "Good" })
    if (temp != -1) Line(Icons.Outlined.Thermostat, "Temperature", "${temp / 10f} °C")
    Rule()
    Detail("Android reports the current condition. This does not measure remaining capacity or battery wear.")
    Choices(plugged && charging && warning.isEmpty(), done, "Charging detected, Android reports good condition",
        warning.ifEmpty { "Charging problem reported · $status" })
}

private fun MainActivity.open(intent: Intent) {
    runCatching { startActivity(intent) }.onFailure {
        Toast.makeText(this, "No compatible app found. Follow the steps manually.", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun Software(activity: MainActivity, done: Complete) {
    val warning = Checks.buildWarning(Build.TAGS, Build.TYPE)
    var signal by rememberSaveable { mutableStateOf(false) }
    var matches by rememberSaveable { mutableStateOf(false) }
    Section("Android security update")
    Detail(Build.VERSION.SECURITY_PATCH.ifBlank { "Unavailable" })
    Section("Build")
    Detail("${Build.DISPLAY} · ${Build.TYPE} · ${Build.TAGS}")
    if (warning.isNotEmpty()) Text(warning, color = Ochre)
    Detail("Build labels can be changed. They cannot prove that a phone is unmodified or that an IMEI patch will survive a reset.")
    Action("Open phone settings") { activity.open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }
    Tick("The model and build match the expected software", matches) { matches = it }
    Tick("I tested a local SIM call and mobile data with Wi-Fi off", signal) { signal = it }
    if (warning.isEmpty()) Choices(signal && matches, done, "Basic build checks and manual SIM test passed · ${Build.VERSION.SECURITY_PATCH}",
        "Software or mobile signal issue reported")
    else {
        Primary("Flag for review") { done(Status.REVIEW, warning) }
        TextButton(onClick = { done(Status.FAIL, "Software or SIM issue reported · $warning") }) { Text("Report a problem", color = Rust) }
    }
}

@Composable
private fun Pta(activity: MainActivity, done: Complete) {
    var verified by rememberSaveable { mutableStateOf(false) }
    Detail("1. Dial *#06# in the Phone app. Note every IMEI, including the second SIM slot if present.")
    Detail("2. Send each IMEI separately by SMS to 8484. Your messaging app will open with the number only. Carrier charges may apply.")
    Action("Open SMS to 8484") { activity.open(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:8484"))) }
    Spacer(Modifier.height(18.dp))
    Detail("3. Check each PTA reply for compliance and compare the reported model with this phone. Parakh cannot read your IMEIs or replies.")
    Tick("All IMEIs are compliant and the model matches", verified) { verified = it }
    Choices(verified, done, "PTA replies confirmed manually", "IMEI or PTA compliance issue reported", "Confirm manually")
    TextButton(onClick = { done(Status.REVIEW, "Manual check required") }) { Text("Verify later") }
}
