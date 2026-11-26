package com.example.ui.entry

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.R
import java.util.Locale

@Stable
class SpeechDictationController internal constructor(
    private val onToggleClick: () -> Unit,
    private val onCancelClick: () -> Unit,
    private val onDismissError: () -> Unit,
    private val onOpenSettings: () -> Unit,
) {
    var isListening: Boolean by mutableStateOf(false)
        internal set
    var partialText: String by mutableStateOf("")
        internal set
    var rmsLevel: Float by mutableFloatStateOf(0f)
        internal set
    var errorMessage: String? by mutableStateOf(null)
        internal set
    var permissionDeniedPermanently: Boolean by mutableStateOf(false)
        internal set

    fun toggleDictation() = onToggleClick()

    fun cancelDictation() = onCancelClick()

    fun dismissError() = onDismissError()

    fun openAppSettings() = onOpenSettings()
}

@Composable
fun rememberSpeechDictationController(
    onFinalResult: (String) -> Unit,
): SpeechDictationController {
    val context = LocalContext.current
    val currentOnFinalResult by rememberUpdatedState(onFinalResult)

    val speechPrompt = context.getString(R.string.data_entry_speech_prompt)
    val permissionDeniedMsg = context.getString(R.string.data_entry_speech_permission_denied)
    val unavailableMsg = context.getString(R.string.data_entry_speech_unavailable)
    val noMatchMsg = context.getString(R.string.data_entry_speech_no_match)
    val networkErrorMsg = context.getString(R.string.data_entry_speech_network_error)
    val audioErrorMsg = context.getString(R.string.data_entry_speech_audio_error)
    val genericErrorMsg = context.getString(R.string.data_entry_speech_generic_error)

    val recognizerHolder = remember { arrayOfNulls<SpeechRecognizer>(1) }
    val controllerHolder = remember { arrayOfNulls<SpeechDictationController>(1) }

    val buildRecognizerIntent = remember(speechPrompt) {
        {
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toString())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PROMPT, speechPrompt)
                // Allow natural pauses when dictating multi-sentence sanitation descriptions
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
            }
        }
    }

    val activitySpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val controller = controllerHolder[0] ?: return@rememberLauncherForActivityResult
        controller.isListening = false
        controller.partialText = ""
        controller.rmsLevel = 0f
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                currentOnFinalResult(spoken)
            }
        }
    }

    val startListeningInternal = remember(context) {
        {
            val controller = controllerHolder[0]
            if (controller != null) {
                controller.errorMessage = null
                controller.permissionDeniedPermanently = false
                controller.partialText = ""
                controller.rmsLevel = 0f

                if (SpeechRecognizer.isRecognitionAvailable(context)) {
                    try {
                        val recognizer = recognizerHolder[0]
                            ?: SpeechRecognizer.createSpeechRecognizer(context).also { instance ->
                                instance.setRecognitionListener(
                                    object : RecognitionListener {
                                        override fun onReadyForSpeech(params: Bundle?) {
                                            controller.isListening = true
                                            controller.errorMessage = null
                                        }

                                        override fun onBeginningOfSpeech() = Unit

                                        override fun onRmsChanged(rmsdB: Float) {
                                            controller.rmsLevel = ((rmsdB + 2f) / 10f).coerceIn(0.08f, 1f)
                                        }

                                        override fun onBufferReceived(buffer: ByteArray?) = Unit

                                        override fun onEndOfSpeech() {
                                            controller.rmsLevel = 0f
                                        }

                                        override fun onError(error: Int) {
                                            controller.isListening = false
                                            controller.partialText = ""
                                            controller.rmsLevel = 0f
                                            if (error == SpeechRecognizer.ERROR_CLIENT) {
                                                return
                                            }
                                            controller.errorMessage = when (error) {
                                                SpeechRecognizer.ERROR_NO_MATCH,
                                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                                                -> noMatchMsg
                                                SpeechRecognizer.ERROR_NETWORK,
                                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                                                -> networkErrorMsg
                                                SpeechRecognizer.ERROR_AUDIO -> audioErrorMsg
                                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> permissionDeniedMsg
                                                else -> genericErrorMsg
                                            }
                                        }

                                        override fun onResults(results: Bundle?) {
                                            val spoken = results
                                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                                ?.firstOrNull()
                                                ?.trim()
                                            controller.isListening = false
                                            controller.partialText = ""
                                            controller.rmsLevel = 0f
                                            if (!spoken.isNullOrEmpty()) {
                                                currentOnFinalResult(spoken)
                                            }
                                        }

                                        override fun onPartialResults(partialResults: Bundle?) {
                                            val partial = partialResults
                                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                                ?.firstOrNull()
                                                ?.trim()
                                            if (!partial.isNullOrEmpty()) {
                                                controller.partialText = partial
                                            }
                                        }

                                        override fun onEvent(eventType: Int, params: Bundle?) = Unit
                                    }
                                )
                                recognizerHolder[0] = instance
                            }

                        controller.isListening = true
                        recognizer.startListening(buildRecognizerIntent())
                    } catch (_: Exception) {
                        controller.isListening = false
                        controller.errorMessage = unavailableMsg
                    }
                } else {
                    try {
                        activitySpeechLauncher.launch(buildRecognizerIntent())
                    } catch (_: ActivityNotFoundException) {
                        controller.isListening = false
                        controller.errorMessage = unavailableMsg
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val controller = controllerHolder[0] ?: return@rememberLauncherForActivityResult
        if (granted) {
            controller.permissionDeniedPermanently = false
            controller.errorMessage = null
            startListeningInternal()
        } else {
            val activity = context.findActivity()
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO,
                )
            controller.permissionDeniedPermanently = !canShowRationale
            controller.errorMessage = permissionDeniedMsg
        }
    }

    val controller = remember(context) {
        SpeechDictationController(
            onToggleClick = {
                val active = controllerHolder[0] ?: return@SpeechDictationController
                if (active.isListening) {
                    // Stop listening so SpeechRecognizer finalizes partial speech via onResults
                    val partialFallback = active.partialText.trim()
                    val recognizer = recognizerHolder[0]
                    if (recognizer != null) {
                        recognizer.stopListening()
                    } else {
                        active.isListening = false
                    }
                    if (partialFallback.isNotEmpty() && recognizer == null) {
                        currentOnFinalResult(partialFallback)
                    }
                } else {
                    val hasAudioPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasAudioPermission) {
                        startListeningInternal()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onCancelClick = {
                val active = controllerHolder[0] ?: return@SpeechDictationController
                recognizerHolder[0]?.cancel()
                active.isListening = false
                active.partialText = ""
                active.rmsLevel = 0f
            },
            onDismissError = {
                controllerHolder[0]?.let {
                    it.errorMessage = null
                    it.permissionDeniedPermanently = false
                }
            },
            onOpenSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(intent) }
            },
        ).also { controllerHolder[0] = it }
    }

    DisposableEffect(Unit) {
        onDispose {
            recognizerHolder[0]?.destroy()
            recognizerHolder[0] = null
        }
    }

    return controller
}

fun appendDictatedText(existing: String, dictated: String, maxChars: Int = 2000): String {
    val clean = dictated.trim()
    if (clean.isEmpty()) return existing
    val formatted = clean.replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
    }
    val combined = when {
        existing.isBlank() -> formatted
        existing.endsWith("\n") || existing.endsWith(" ") -> "$existing$formatted"
        existing.last() in charArrayOf('.', '!', '?', ':', ';') -> "$existing $formatted"
        else -> "$existing. $formatted"
    }
    return combined.take(maxChars)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
