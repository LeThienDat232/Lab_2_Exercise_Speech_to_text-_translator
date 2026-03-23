package com.example.exercisespeechtotexttranslator23520252

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.exercisespeechtotexttranslator23520252.ui.theme.ExerciseSpeechToTextTranslator23520252Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val LIBRE_TRANSLATE_ENDPOINT = "https://libretranslate.com/translate"
private const val LIBRE_TRANSLATE_API_KEY = ""

data class TargetLanguage(
    val name: String,
    val code: String
)

private val supportedLanguages = listOf(
    TargetLanguage("English", "en"),
    TargetLanguage("Vietnamese", "vi"),
    TargetLanguage("Spanish", "es"),
    TargetLanguage("French", "fr"),
    TargetLanguage("German", "de"),
    TargetLanguage("Italian", "it"),
    TargetLanguage("Portuguese", "pt"),
    TargetLanguage("Russian", "ru"),
    TargetLanguage("Japanese", "ja"),
    TargetLanguage("Korean", "ko"),
    TargetLanguage("Chinese", "zh"),
    TargetLanguage("Thai", "th")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExerciseSpeechToTextTranslator23520252Theme {
                SpeechTranslatorScreen()
            }
        }
    }
}

@Composable
private fun SpeechTranslatorScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var sourceText by rememberSaveable { mutableStateOf("") }
    var translatedText by rememberSaveable { mutableStateOf("") }
    var statusText by rememberSaveable { mutableStateOf("Tap Start Recording to begin") }
    var isListening by rememberSaveable { mutableStateOf(false) }
    var selectedLanguageCode by rememberSaveable { mutableStateOf(supportedLanguages.first().code) }

    var translationJob by remember { mutableStateOf<Job?>(null) }

    val selectedLanguage = remember(selectedLanguageCode) {
        supportedLanguages.first { it.code == selectedLanguageCode }
    }

    fun requestTranslation(text: String, immediate: Boolean = false) {
        val normalizedText = text.trim()
        translationJob?.cancel()

        if (normalizedText.isEmpty()) {
            translatedText = ""
            return
        }

        translationJob = coroutineScope.launch {
            if (!immediate) {
                delay(350)
            }

            translatedText = "Translating..."

            val result = withContext(Dispatchers.IO) {
                LibreTranslateClient.translate(
                    text = normalizedText,
                    targetLanguage = selectedLanguage.code
                )
            }

            translatedText = result.getOrElse { error ->
                "Translation failed: ${error.message ?: "Unknown error"}"
            }
        }
    }

    val speechManager = remember {
        SpeechRecognizerManager(context.applicationContext)
    }

    speechManager.onStatus = { status ->
        statusText = status
    }

    speechManager.onListeningChanged = { listening ->
        isListening = listening
    }

    speechManager.onPartialResult = { partial ->
        sourceText = partial
        requestTranslation(partial)
    }

    speechManager.onFinalResult = { final ->
        sourceText = final
        requestTranslation(final, immediate = true)
    }

    DisposableEffect(Unit) {
        onDispose {
            translationJob?.cancel()
            speechManager.release()
        }
    }

    LaunchedEffect(selectedLanguageCode) {
        if (sourceText.isNotBlank()) {
            requestTranslation(sourceText, immediate = true)
        }
    }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (!speechManager.startListening()) {
                statusText = "Speech recognition is unavailable on this device"
            }
        } else {
            statusText = "Microphone permission denied"
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Speech To Text Translator",
                style = MaterialTheme.typography.headlineSmall
            )

            LanguageSelector(
                selectedLanguage = selectedLanguage,
                onLanguageSelected = { language ->
                    selectedLanguageCode = language.code
                },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (isListening) {
                        speechManager.stopListening()
                        statusText = "Recording stopped"
                        return@Button
                    }

                    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                        statusText = "Speech recognition is unavailable on this device"
                        return@Button
                    }

                    val hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasMicPermission) {
                        if (!speechManager.startListening()) {
                            statusText = "Unable to start speech recognition"
                        }
                    } else {
                        requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isListening) "Stop Recording" else "Start Recording"
                )
            }

            Text(
                text = "Status: $statusText",
                style = MaterialTheme.typography.bodyMedium
            )

            TextPanel(
                title = "Original Text",
                content = sourceText,
                placeholder = "Your recognized speech will appear here"
            )

            TextPanel(
                title = "Translated Text (${selectedLanguage.name})",
                content = translatedText,
                placeholder = "Translation output will appear here"
            )
        }
    }
}

@Composable
private fun LanguageSelector(
    selectedLanguage: TargetLanguage,
    onLanguageSelected: (TargetLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Target Language: ${selectedLanguage.name}")
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth()
        ) {
            supportedLanguages.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language.name) },
                    onClick = {
                        onLanguageSelected(language)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TextPanel(
    title: String,
    content: String,
    placeholder: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = if (content.isBlank()) placeholder else content,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

private class SpeechRecognizerManager(
    context: Context
) : RecognitionListener {
    var onPartialResult: (String) -> Unit = {}
    var onFinalResult: (String) -> Unit = {}
    var onStatus: (String) -> Unit = {}
    var onListeningChanged: (Boolean) -> Unit = {}

    private val handler = Handler(Looper.getMainLooper())
    private val speechRecognizer: SpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)

    private val recognitionIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    private var keepListening = false
    private var released = false

    init {
        speechRecognizer.setRecognitionListener(this)
    }

    fun startListening(): Boolean {
        if (released) {
            return false
        }

        keepListening = true
        onListeningChanged(true)
        onStatus("Listening...")

        return runCatching {
            speechRecognizer.startListening(recognitionIntent)
            true
        }.getOrElse { error ->
            keepListening = false
            onListeningChanged(false)
            onStatus("Unable to start speech recognizer: ${error.message ?: "Unknown error"}")
            false
        }
    }

    fun stopListening() {
        keepListening = false
        onListeningChanged(false)
        handler.removeCallbacksAndMessages(null)
        runCatching { speechRecognizer.stopListening() }
    }

    fun release() {
        if (released) {
            return
        }

        keepListening = false
        onListeningChanged(false)
        handler.removeCallbacksAndMessages(null)
        runCatching { speechRecognizer.cancel() }
        speechRecognizer.destroy()
        released = true
    }

    override fun onReadyForSpeech(params: Bundle?) {
        onStatus("Speak now")
    }

    override fun onBeginningOfSpeech() {
        onStatus("Listening...")
    }

    override fun onRmsChanged(rmsdB: Float) {
        // No-op
    }

    override fun onBufferReceived(buffer: ByteArray?) {
        // No-op
    }

    override fun onEndOfSpeech() {
        onStatus("Processing...")
    }

    override fun onError(error: Int) {
        if (!keepListening && error == SpeechRecognizer.ERROR_CLIENT) {
            return
        }

        if (keepListening && shouldAutoRestart(error)) {
            onStatus("Listening...")
            restartListening()
            return
        }

        keepListening = false
        onListeningChanged(false)
        onStatus(mapSpeechError(error))
    }

    override fun onResults(results: Bundle?) {
        val bestResult = extractBestResult(results)
        if (bestResult.isNotBlank()) {
            onFinalResult(bestResult)
        }

        if (keepListening) {
            restartListening()
        }
    }

    override fun onPartialResults(partialResults: Bundle?) {
        val partial = extractBestResult(partialResults)
        if (partial.isNotBlank()) {
            onPartialResult(partial)
        }
    }

    override fun onEvent(eventType: Int, params: Bundle?) {
        // No-op
    }

    private fun restartListening(delayMs: Long = 250L) {
        handler.postDelayed({
            if (!keepListening || released) {
                return@postDelayed
            }

            runCatching {
                speechRecognizer.startListening(recognitionIntent)
            }.onFailure { error ->
                keepListening = false
                onListeningChanged(false)
                onStatus("Unable to restart speech recognizer: ${error.message ?: "Unknown error"}")
            }
        }, delayMs)
    }

    private fun extractBestResult(bundle: Bundle?): String {
        val values = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        return values.firstOrNull().orEmpty()
    }

    private fun shouldAutoRestart(error: Int): Boolean {
        return error == SpeechRecognizer.ERROR_NO_MATCH ||
            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
            error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
    }

    private fun mapSpeechError(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Speech client error"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Missing microphone permission"
            SpeechRecognizer.ERROR_NETWORK -> "Speech service network error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service network timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy"
            SpeechRecognizer.ERROR_SERVER -> "Speech service server error"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input detected"
            else -> "Unknown speech recognition error"
        }
    }
}

private object LibreTranslateClient {
    fun translate(text: String, targetLanguage: String): Result<String> {
        return runCatching {
            val payload = JSONObject().apply {
                put("q", text)
                put("source", "auto")
                put("target", targetLanguage)
                put("format", "text")
                if (LIBRE_TRANSLATE_API_KEY.isNotBlank()) {
                    put("api_key", LIBRE_TRANSLATE_API_KEY)
                }
            }

            val connection = (URL(LIBRE_TRANSLATE_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            try {
                connection.outputStream.use { stream ->
                    stream.write(payload.toString().toByteArray(Charsets.UTF_8))
                }

                val statusCode = connection.responseCode
                val responseText = (
                    if (statusCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }
                    )?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (statusCode !in 200..299) {
                    throw IOException("HTTP $statusCode: ${responseText.take(180)}")
                }

                val responseJson = JSONObject(responseText)
                val translatedText = responseJson.optString("translatedText")

                if (translatedText.isBlank()) {
                    throw IOException("Invalid translation response")
                }

                translatedText
            } finally {
                connection.disconnect()
            }
        }
    }
}
