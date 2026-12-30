package dev.haider.parakh

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.*
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import kotlin.math.abs

@Composable
fun Cameras(done: Complete) {
    var rear by rememberSaveable { mutableStateOf(false) }
    var front by rememberSaveable { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var message by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) {
        preview = it
        message = if (it == null) "No picture returned. Try again or skip this test." else ""
    }
    Detail("Use the camera switch in your camera app. Take one picture with each side and check focus before accepting it. Parakh keeps only a temporary preview.")
    Section(when {
        !rear -> "1. Rear camera"
        !front -> "2. Front camera"
        else -> "Both cameras checked"
    })
    if (!rear || !front) {
        preview?.let { picture ->
            Image(picture.asImageBitmap(), "Camera preview", Modifier.fillMaxWidth().height(180.dp))
            Spacer(Modifier.height(8.dp))
            Primary("Picture looks clear") {
                if (!rear) rear = true else front = true
                preview = null
            }
        }
        if (message.isNotEmpty()) Detail(message)
        Action(if (preview == null) "Open camera" else "Retake") {
            runCatching { launcher.launch(null) }.onFailure { message = "No camera app available. Skip or report a problem." }
        }
    } else Action("Check again") { rear = false; front = false }
    Choices(rear && front, done, "Front and rear pictures confirmed manually", when {
        !rear -> "Rear camera issue reported"
        !front -> "Front camera issue reported"
        else -> "Camera issue reported"
    })
}

private const val RATE = 16000
private const val PCM = AudioFormat.ENCODING_PCM_16BIT

@SuppressLint("MissingPermission")
private suspend fun record(): ShortArray = withContext(Dispatchers.IO) {
    val channel = AudioFormat.CHANNEL_IN_MONO
    val size = AudioRecord.getMinBufferSize(RATE, channel, PCM)
    check(size > 0)
    val mic = AudioRecord(MediaRecorder.AudioSource.MIC, RATE, channel, PCM, maxOf(size, RATE))
    try {
        mic.startRecording()
        check(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING)
        val data = ShortArray(RATE * 3)
        var offset = 0
        val end = SystemClock.elapsedRealtime() + 5000
        while (offset < data.size && SystemClock.elapsedRealtime() < end) {
            ensureActive()
            val n = mic.read(data, offset, data.size - offset, AudioRecord.READ_NON_BLOCKING)
            check(n >= 0)
            if (n == 0) delay(20) else offset += n
        }
        check(offset == data.size)
        data
    } finally {
        runCatching { mic.stop() }
        mic.release()
    }
}

private suspend fun play(data: ShortArray) = withContext(Dispatchers.IO) {
    val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(PCM).setSampleRate(RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(data.size * 2).build()
    try {
        check(track.write(data, 0, data.size) == data.size)
        track.play()
        val end = SystemClock.elapsedRealtime() + 5000
        while (track.playbackHeadPosition < data.size && SystemClock.elapsedRealtime() < end) delay(40)
        check(track.playbackHeadPosition >= data.size)
    } finally {
        runCatching { track.stop() }
        track.release()
    }
}

@Composable
fun AudioTest(activity: MainActivity, done: Complete) {
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var sample by remember { mutableStateOf<ShortArray?>(null) }
    var played by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun runAudio(recording: Boolean) {
        if (busy) return
        busy = true
        played = false
        if (recording) sample = null
        message = if (recording) "Recording… speak now." else "Playing your recording…"
        job = scope.launch {
            try {
                if (recording) {
                    val audio = record()
                    if (audio.none { abs(it.toInt()) > 16 }) message = "No sound detected. Check microphone access and try again."
                    else { sample = audio; message = "Recording ready." }
                } else {
                    play(requireNotNull(sample))
                    played = true
                    message = "Did you hear your voice clearly through the phone speaker?"
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = "Audio unavailable. Check microphone access and media volume, then retry."
            } finally { busy = false }
        }
    }
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose {
            if (busy) { job?.cancel(); message = "Audio interrupted. Try again." }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        message = if (it) "Microphone ready. Tap Record to start." else "Microphone permission denied. Enable it in app settings or skip."
    }
    Detail("Record three seconds of speech, then play it back at a comfortable volume. Your recording stays in memory and is discarded when you leave this test.")
    Action(if (sample == null) "Record 3 seconds" else "Record again", !busy) {
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            runAudio(true)
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    Action("Play recording", !busy && sample != null) { runAudio(false) }
    Spacer(Modifier.height(14.dp))
    Detail(message)
    if (!busy) Choices(played, done, "Recorded speech and confirmed playback", "Speaker or microphone issue reported", "I heard my voice clearly")
}
