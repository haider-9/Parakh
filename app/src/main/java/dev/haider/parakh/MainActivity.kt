package dev.haider.parakh

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Pine = Color(0xFF215834)
val Ink = Color(0xFF191B19)
val Muted = Color(0xFF646864)
val Rust = Color(0xFFA63722)
val Ochre = Color(0xFF975300)

class MainActivity : ComponentActivity() {
    var volumeListener: ((Boolean) -> Unit)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        val listener = volumeListener
        if (listener != null && (up || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.action == KeyEvent.ACTION_DOWN) listener(up)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Pine, onPrimary = Color.White, onBackground = Ink,
                surface = Color.White, background = Color.White, onSurface = Ink, error = Rust
            )) {
                Surface(Modifier.fillMaxSize()) { Parakh(this) }
            }
        }
    }
}

@Composable
private fun Parakh(activity: MainActivity) {
    val archive = remember { Archive(activity) }
    var history by remember { mutableStateOf(archive.read()) }
    var page by rememberSaveable { mutableStateOf("home") }
    var origin by rememberSaveable { mutableStateOf("home") }
    var active by rememberSaveable { mutableStateOf(Test.DISPLAY) }
    var mode by rememberSaveable { mutableStateOf("single") }
    var raw by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val report = remember(raw) { if (raw.isEmpty()) null else Report.decode(raw) }

    fun start(test: Test, type: String) {
        if (type != "retry") {
            origin = "home"
            raw = Report(System.currentTimeMillis(), deviceName(), emptyList()).encode()
        }
        mode = type
        active = test
        page = "test"
    }
    fun finish(finding: Finding) {
        val current = requireNotNull(report)
        val updated = current.copy(results = (current.results.filterNot { it.test == active } + finding)
            .sortedBy { it.test.ordinal })
        raw = updated.encode()
        val next = Test.entries.getOrNull(active.ordinal + 1)
        if (mode == "all" && next != null) active = next
        else {
            archive.save(updated)
            history = archive.read()
            page = "report"
        }
    }
    fun back() {
        when (page) {
            "test" -> if (mode == "all") confirm = true else page = if (mode == "retry") "report" else "home"
            "report" -> page = origin
            else -> page = "home"
        }
    }
    BackHandler(page != "home") { back() }
    if (confirm) {
        val clearing = page == "history"
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Text(if (clearing) "Clear history?" else "End inspection?") },
            text = { Text(if (clearing) "All saved reports will be deleted." else "This unfinished inspection will be discarded.") },
            confirmButton = { TextButton(onClick = {
                confirm = false
                if (clearing) { archive.clear(); history = emptyList() } else page = "home"
            }) { Text(if (clearing) "Delete" else "End inspection", color = Rust) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
    key(page, active) {
        when (page) {
            "home" -> Home({ page = "history" }, { start(it, "single") }, { start(Test.DISPLAY, "all") })
            "history" -> Screen {
                Toolbar(back = ::back, action = {
                    if (history.isNotEmpty()) IconButton(onClick = { confirm = true }) {
                        Icon(Icons.Outlined.Delete, "Clear history")
                    }
                })
                Title("History", "Up to 30 reports on this phone")
                if (history.isEmpty()) Detail("Completed inspections will appear here.")
                history.forEach { item ->
                    Line(Icons.Outlined.Description, item.summary, item.date, click = {
                        raw = item.encode()
                        origin = "history"
                        page = "report"
                    })
                }
            }
            "report" -> Results(requireNotNull(report), ::back, { start(it, "retry") }) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report.text())
                activity.startActivity(Intent.createChooser(send, "Share report"))
            }
            "test" -> TestScreen(activity, active, mode == "all", ::back) { status, note ->
                finish(Finding(active, status, note))
            }
        }
    }
}

@Composable
fun Screen(footer: @Composable () -> Unit = {}, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp), content = body)
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { footer() }
    }
}

@Composable
fun Toolbar(back: (() -> Unit)? = null, label: String = "", action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(onClick = back, modifier = Modifier.offset(x = (-12).dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
        }
        Text(label, Modifier.weight(1f), fontSize = if (back == null) 21.sp else 14.sp,
            color = if (back == null) Ink else Muted, fontWeight = FontWeight.Medium)
        action()
    }
}

@Composable
fun Title(title: String, subtitle: String) {
    Spacer(Modifier.height(12.dp))
    Text(title, fontSize = 29.sp, lineHeight = 35.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(6.dp))
    Text(subtitle, color = Muted, fontSize = 16.sp)
    Rule()
}

@Composable
fun Rule() = HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Color(0xFFDDDFDD))

@Composable
fun Section(title: String) = Text(title, Modifier.padding(bottom = 9.dp),
    fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Pine)

@Composable
fun Detail(text: String) = Text(text, Modifier.padding(bottom = 14.dp), color = Muted,
    fontSize = 16.sp, lineHeight = 23.sp)

@Composable
fun Primary(text: String, enabled: Boolean = true, click: () -> Unit) {
    Button(onClick = click, enabled = enabled, shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(text, fontSize = 17.sp) }
}

@Composable
fun Line(icon: ImageVector, title: String, note: String = "", tint: Color = Ink,
         action: String? = null, click: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (click == null) Modifier else Modifier.clickable(onClick = click))
        .heightIn(min = 49.dp).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp)
            if (note.isNotEmpty()) Text(note, fontSize = 14.sp, lineHeight = 19.sp, color = Muted)
        }
        if (action != null) Text(action, Modifier.padding(start = 8.dp), color = Pine, fontWeight = FontWeight.Medium)
        else if (click != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Muted)
    }
}

private fun Test.icon() = when (this) {
    Test.DISPLAY -> Icons.Outlined.Smartphone
    Test.TOUCH -> Icons.Outlined.TouchApp
    Test.BUTTONS -> Icons.Outlined.Tune
    Test.CAMERA -> Icons.Outlined.PhotoCamera
    Test.AUDIO -> Icons.AutoMirrored.Outlined.VolumeUp
    Test.BATTERY -> Icons.Outlined.BatteryChargingFull
    Test.SYSTEM -> Icons.Outlined.VerifiedUser
    Test.PTA -> Icons.Outlined.SimCard
}

@Composable
private fun Home(history: () -> Unit, test: (Test) -> Unit, all: () -> Unit) {
    Screen(footer = { Primary("Run all tests", click = all) }) {
        Toolbar(label = "Parakh") {
            IconButton(onClick = history) { Icon(Icons.Outlined.History, "History") }
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        Title(remember { deviceName() }, remember { deviceDetails(context) })
        Section("Hardware")
        Test.entries.forEach {
            if (it == Test.SYSTEM) { Rule(); Section("Device checks") }
            Line(it.icon(), it.label, click = { test(it) })
        }
    }
}

@Composable
private fun Results(report: Report, back: () -> Unit, retry: (Test) -> Unit, share: () -> Unit) {
    Screen {
        Toolbar(back, action = { IconButton(onClick = share) { Icon(Icons.Outlined.Share, "Share report") } })
        Title("Test results", "${report.device}  ·  ${report.summary}")
        val (passed, other) = report.results.partition { it.status == Status.PASS }
        if (other.isNotEmpty()) {
            Section("Needs attention")
            other.forEach {
                val failed = it.status == Status.FAIL
                Line(if (failed) Icons.Outlined.HighlightOff else Icons.Outlined.Schedule, it.test.label,
                    it.note, if (failed) Rust else Ochre, if (failed) "Retry" else "Check") { retry(it.test) }
            }
            Rule()
        }
        if (passed.isNotEmpty()) {
            Section("Passed")
            passed.forEach {
                var expanded by remember { mutableStateOf(false) }
                Line(Icons.Outlined.Check, it.test.label, if (expanded) it.note else "", Pine,
                    if (expanded) "Retest" else "") {
                    if (expanded) retry(it.test) else expanded = true
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Detail(report.date)
    }
}
