package me.rerere.rikkahub.ui.pages.setting.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.asr.ASRProviderSetting
import me.rerere.asr.WhisperLiteRTModelCatalog
import me.rerere.asr.NemotronGgufModel
import me.rerere.asr.ParakeetMediaPipeModel
import me.rerere.asr.providers.MicroVadModel
import me.rerere.asr.WhisperLiteRTModelEntry
import me.rerere.asr.describeWhisperLiteRTModelError
import me.rerere.asr.resolveWhisperLiteRTModel
import me.rerere.rikkahub.R
import me.rerere.rikkahub.ui.components.ui.FormItem
import me.rerere.rikkahub.ui.components.ui.OutlinedNumberInput
import java.io.File
import okhttp3.OkHttpClient
import org.koin.compose.koinInject

@Composable
fun ASRProviderConfigure(
    setting: ASRProviderSetting,
    modifier: Modifier = Modifier,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.verticalScroll(rememberScrollState())
    ) {
        FormItem(
            label = { Text(stringResource(R.string.setting_asr_configure_provider_type)) },
            description = { Text(stringResource(R.string.setting_asr_configure_provider_type_desc)) }
        ) {
            OutlinedTextField(
                value = when (setting) {
                    is ASRProviderSetting.OpenAIRealtime -> "OpenAI Realtime"
                    is ASRProviderSetting.DashScope -> "DashScope"
                    is ASRProviderSetting.Volcengine -> "Volcengine"
                    is ASRProviderSetting.MiMo -> "MiMo"
                    is ASRProviderSetting.Step -> "Step"
                    is ASRProviderSetting.WhisperAsr -> "Whisper (Local)"
                    is ASRProviderSetting.WhisperLiteRT -> "Whisper LiteRT"
                    is ASRProviderSetting.NemotronGguf -> "Nemotron 3.5 (GGUF)"
                    is ASRProviderSetting.ParakeetMediaPipe -> "Parakeet (MediaPipe)"
                    is ASRProviderSetting.LocalAudioClassifier -> "Local Audio Classifier"
                },
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        FormItem(
            label = { Text(stringResource(R.string.setting_asr_configure_name)) },
            description = { Text(stringResource(R.string.setting_asr_configure_name_desc)) }
        ) {
            OutlinedTextField(
                value = setting.name,
                onValueChange = { onValueChange(setting.copyProvider(name = it)) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("OpenAI Realtime") }
            )
        }

        when (setting) {
            is ASRProviderSetting.OpenAIRealtime -> OpenAIRealtimeASRConfiguration(setting, onValueChange)
            is ASRProviderSetting.DashScope -> DashScopeASRConfiguration(setting, onValueChange)
            is ASRProviderSetting.Volcengine -> VolcengineASRConfiguration(setting, onValueChange)
            is ASRProviderSetting.MiMo -> MiMoASRConfiguration(setting, onValueChange)
            is ASRProviderSetting.Step -> StepASRConfiguration(setting, onValueChange)
            is ASRProviderSetting.WhisperAsr -> WhisperASRConfiguration(setting, onValueChange)
            is ASRProviderSetting.WhisperLiteRT -> WhisperLiteRTConfiguration(setting, onValueChange)
            is ASRProviderSetting.NemotronGguf -> NemotronGgufConfiguration(setting, onValueChange)
            is ASRProviderSetting.ParakeetMediaPipe -> ParakeetMediaPipeConfiguration(setting, onValueChange)
            is ASRProviderSetting.LocalAudioClassifier -> LocalAudioClassifierConfiguration(setting, onValueChange)
        }
    }
}

@Composable
private fun OpenAIRealtimeASRConfiguration(
    setting: ASRProviderSetting.OpenAIRealtime,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        description = { Text(stringResource(R.string.setting_asr_configure_openai_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-...") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_websocket_url)) },
        description = { Text(stringResource(R.string.setting_asr_configure_openai_websocket_desc)) }
    ) {
        OutlinedTextField(
            value = setting.websocketUrl,
            onValueChange = { onValueChange(setting.copy(websocketUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("wss://api.openai.com/v1/realtime?intent=transcription") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_model)) },
        description = { Text(stringResource(R.string.setting_asr_configure_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("gpt-4o-transcribe") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_language)) },
        description = { Text(stringResource(R.string.setting_asr_configure_language_iso_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_prompt)) },
        description = { Text(stringResource(R.string.setting_asr_configure_prompt_desc)) }
    ) {
        OutlinedTextField(
            value = setting.prompt,
            onValueChange = { onValueChange(setting.copy(prompt = it)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            placeholder = { Text("Optional") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_vad_threshold)) },
        description = { Text(stringResource(R.string.setting_asr_configure_vad_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.vadThreshold,
            onValueChange = { value ->
                if (value in 0.0f..1.0f) {
                    onValueChange(setting.copy(vadThreshold = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "VAD Threshold"
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_prefix_padding)) },
        description = { Text(stringResource(R.string.setting_asr_configure_prefix_padding_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.prefixPaddingMs,
            onValueChange = { value ->
                if (value in 0..2000) {
                    onValueChange(setting.copy(prefixPaddingMs = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Prefix Padding"
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_silence_duration)) },
        description = { Text(stringResource(R.string.setting_asr_configure_silence_duration_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.silenceDurationMs,
            onValueChange = { value ->
                if (value in 100..5000) {
                    onValueChange(setting.copy(silenceDurationMs = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Silence Duration"
        )
    }
}

@Composable
private fun DashScopeASRConfiguration(
    setting: ASRProviderSetting.DashScope,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        description = { Text(stringResource(R.string.setting_asr_configure_dashscope_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-...") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_websocket_url)) },
        description = { Text(stringResource(R.string.setting_asr_configure_dashscope_websocket_desc)) }
    ) {
        OutlinedTextField(
            value = setting.websocketUrl,
            onValueChange = { onValueChange(setting.copy(websocketUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("wss://dashscope.aliyuncs.com/api-ws/v1/realtime") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_model)) },
        description = { Text(stringResource(R.string.setting_asr_configure_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("qwen3-asr-flash-realtime-2026-02-10") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_language)) },
        description = { Text(stringResource(R.string.setting_asr_configure_language_iso_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("zh") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_vad_threshold)) },
        description = { Text(stringResource(R.string.setting_asr_configure_dashscope_vad_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.vadThreshold,
            onValueChange = { value ->
                if (value in 0.0f..1.0f) {
                    onValueChange(setting.copy(vadThreshold = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "VAD Threshold"
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_silence_duration)) },
        description = { Text(stringResource(R.string.setting_asr_configure_silence_duration_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.silenceDurationMs,
            onValueChange = { value ->
                if (value in 100..5000) {
                    onValueChange(setting.copy(silenceDurationMs = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Silence Duration"
        )
    }
}

@Composable
private fun VolcengineASRConfiguration(
    setting: ASRProviderSetting.Volcengine,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        description = { Text(stringResource(R.string.setting_asr_configure_volcengine_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("your-api-key") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_websocket_url)) },
        description = { Text(stringResource(R.string.setting_asr_configure_volcengine_websocket_desc)) }
    ) {
        OutlinedTextField(
            value = setting.websocketUrl,
            onValueChange = { onValueChange(setting.copy(websocketUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("wss://openspeech.bytedance.com/api/v3/sauc/bigmodel") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_resource_id)) },
        description = { Text(stringResource(R.string.setting_asr_configure_resource_id_desc)) }
    ) {
        OutlinedTextField(
            value = setting.resourceId,
            onValueChange = { onValueChange(setting.copy(resourceId = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("volc.bigasr.sauc.duration") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_language)) },
        description = { Text(stringResource(R.string.setting_asr_configure_language_code_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }
}

@Composable
private fun MiMoASRConfiguration(
    setting: ASRProviderSetting.MiMo,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        description = { Text(stringResource(R.string.setting_asr_configure_mimo_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("sk-... or tp-...") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_base_url)) },
        description = { Text(stringResource(R.string.setting_asr_configure_mimo_base_url_desc)) }
    ) {
        OutlinedTextField(
            value = setting.baseUrl,
            onValueChange = { onValueChange(setting.copy(baseUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://api.xiaomimimo.com/v1") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_model)) },
        description = { Text(stringResource(R.string.setting_asr_configure_mimo_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("mimo-v2.5-asr") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_language)) },
        description = { Text(stringResource(R.string.setting_asr_configure_mimo_language_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_sample_rate)) },
        description = { Text(stringResource(R.string.setting_asr_configure_mimo_sample_rate_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.sampleRate,
            onValueChange = { value ->
                if (value in 8000..48000) {
                    onValueChange(setting.copy(sampleRate = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Sample Rate"
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_segment_duration)) },
        description = { Text(stringResource(R.string.setting_asr_configure_mimo_segment_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.segmentDurationSec,
            onValueChange = { value ->
                if (value in 0..300) {
                    onValueChange(setting.copy(segmentDurationSec = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Segment Duration (s)"
        )
    }
}

@Composable
private fun StepASRConfiguration(
    setting: ASRProviderSetting.Step,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_api_key)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_api_key_desc)) }
    ) {
        OutlinedTextField(
            value = setting.apiKey,
            onValueChange = { onValueChange(setting.copy(apiKey = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("your-stepfun-api-key") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_base_url)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_base_url_desc)) }
    ) {
        OutlinedTextField(
            value = setting.baseUrl,
            onValueChange = { onValueChange(setting.copy(baseUrl = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("https://api.stepfun.com") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_model)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_model_desc)) }
    ) {
        OutlinedTextField(
            value = setting.model,
            onValueChange = { onValueChange(setting.copy(model = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("stepaudio-2.5-asr") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_language)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_language_desc)) }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_sample_rate)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_sample_rate_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.sampleRate,
            onValueChange = { value ->
                if (value in 8000..48000) {
                    onValueChange(setting.copy(sampleRate = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Sample Rate"
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_segment_duration)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_segment_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.segmentDurationSec,
            onValueChange = { value ->
                if (value in 0..300) {
                    onValueChange(setting.copy(segmentDurationSec = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Segment Duration (s)"
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_step_itn)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_itn_desc)) }
    ) {
        androidx.compose.material3.Switch(
            checked = setting.enableItn,
            onCheckedChange = { onValueChange(setting.copy(enableItn = it)) }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_step_timestamp)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_timestamp_desc)) }
    ) {
        androidx.compose.material3.Switch(
            checked = setting.enableTimestamp,
            onCheckedChange = { onValueChange(setting.copy(enableTimestamp = it)) }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_step_hotwords)) },
        description = { Text(stringResource(R.string.setting_asr_configure_step_hotwords_desc)) }
    ) {
        OutlinedTextField(
            // 用逗号分隔展示, 输入时按逗号 split 回 List
            value = setting.hotwords.joinToString(","),
            onValueChange = { text ->
                val list = text.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                onValueChange(setting.copy(hotwords = list))
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Hotword1, Hotword2, Hotword3") }
        )
    }
}

@Composable
private fun WhisperASRConfiguration(
    setting: ASRProviderSetting.WhisperAsr,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var discoveredModels by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "models/whisper")
            if (!dir.isDirectory) return@withContext
            val models = dir.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".bin") || it.name.endsWith(".gguf")) }
                ?.map { it.absolutePath to "${it.name} (${it.length() / 1024 / 1024} MB)" }
                ?: emptyList()
            discoveredModels = models
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val dest = copyModelToAppDir(context, uri, "whisper")
            if (dest != null) {
                onValueChange(setting.copy(modelPath = dest.absolutePath))
            }
        }
    }

    FormItem(
        label = { Text("Model Path") },
        description = { Text("Path to whisper.cpp model file (.bin or .gguf)") }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = setting.modelPath,
                    onValueChange = { onValueChange(setting.copy(modelPath = it)) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("ggml-base.bin") },
                    singleLine = true,
                )
                Button(onClick = { filePickerLauncher.launch(arrayOf("*/*")) }) {
                    Text("Browse")
                }
            }

            if (discoveredModels.isNotEmpty()) {
                Text(
                    "Found in app storage:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    discoveredModels.forEach { (path, label) ->
                        Text(
                            label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { onValueChange(setting.copy(modelPath = path)) }
                                .padding(vertical = 2.dp),
                        )
                    }
                }
            }

            if (setting.modelPath.isNotBlank() && !File(setting.modelPath).exists()) {
                Text(
                    "⚠ Model file not found",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    Text(
        text = "Download models via Settings → Manage Providers → Local. " +
            "Recommended: ggml-tiny.en.bin (75 MB, English only, fastest) or " +
            "ggml-small.bin (466 MB, multilingual, good quality).\n" +
            "Sources: https://huggingface.co/ggerganov/whisper.cpp",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    )

    FormItem(
        label = { Text("Language") },
        description = { Text("Language code (auto = detect)") }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("auto") }
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_sample_rate)) },
        description = { Text(stringResource(R.string.setting_asr_configure_whisper_sample_rate_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.sampleRate,
            onValueChange = { value ->
                if (value in 8000..48000) {
                    onValueChange(setting.copy(sampleRate = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Sample Rate"
        )
    }

    FormItem(
        label = { Text(stringResource(R.string.setting_asr_configure_vad_threshold)) },
        description = { Text(stringResource(R.string.setting_asr_configure_vad_desc)) }
    ) {
        OutlinedNumberInput(
            value = setting.vadThreshold,
            onValueChange = { value ->
                if (value in 0.0f..1.0f) {
                    onValueChange(setting.copy(vadThreshold = value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "VAD Threshold"
        )
    }
}

@Composable
private fun WhisperLiteRTConfiguration(
    setting: ASRProviderSetting.WhisperLiteRT,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val httpClient = koinInject<OkHttpClient>()
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    val modelFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val dest = copyModelToAppDir(context, uri, "whisper-litert")
            if (dest != null) {
                val importedId = WhisperLiteRTModelCatalog.findByFilename(dest.name)?.id
                    ?: WhisperLiteRTModelCatalog.CUSTOM_ID
                onValueChange(setting.copy(modelPath = dest.absolutePath, modelId = importedId))
            }
        }
    }

    val selectedModel = WhisperLiteRTModelCatalog.findById(setting.modelId)
    val modelStatus = resolveWhisperLiteRTModel(setting)

    FormItem(
        label = { Text("Model") },
        description = { Text("Choose Whisper Base, Tiny, quantized, or device-optimized Tiny.") },
    ) {
        ExposedDropdownMenuBox(
            expanded = modelMenuExpanded,
            onExpandedChange = { modelMenuExpanded = !modelMenuExpanded },
        ) {
            OutlinedTextField(
                value = selectedModel?.displayName ?: "Custom model",
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuExpanded)
                },
            )
            ExposedDropdownMenu(
                expanded = modelMenuExpanded,
                onDismissRequest = { modelMenuExpanded = false },
            ) {
                WhisperLiteRTModelCatalog.entries.forEach { entry ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(entry.displayName)
                                Text(
                                    "${entry.sizeBytes?.let { it / 1_000_000 } ?: "Size unknown"} MB · " +
                                        (entry.targetHardware ?: "Portable"),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        },
                        onClick = {
                            modelMenuExpanded = false
                            onValueChange(setting.copy(modelId = entry.id))
                        },
                    )
                }
            }
        }
    }

    FormItem(
        label = { Text("Model Path") },
        description = { Text("Path to the selected Whisper LiteRT model (.tflite)") }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = setting.modelPath,
                    onValueChange = { onValueChange(setting.copy(modelPath = it)) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(selectedModel?.filename ?: "custom_whisper.tflite") },
                    singleLine = true,
                )
                Button(onClick = { modelFilePickerLauncher.launch(arrayOf("*/*")) }) {
                    Text("Browse")
                }
            }

            if (setting.modelPath.isNotBlank() && !File(setting.modelPath).exists()) {
                Text(
                    "Model file not found",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            enabled = selectedModel != null && !downloading,
            onClick = {
                val entry = selectedModel ?: return@Button
                scope.launch {
                    downloading = true
                    progress = 0
                    downloadError = null
                    runCatching {
                        LocalAsrModelManager.downloadModel(
                            context,
                            httpClient,
                            entry,
                            onProgress = { progress = it },
                        )
                    }.onSuccess { file ->
                        onValueChange(setting.copy(modelPath = file.absolutePath, modelId = entry.id))
                    }.onFailure { cause ->
                        downloadError = cause.message ?: "Whisper model download failed"
                    }
                    downloading = false
                }
            },
        ) {
            Text("Download selected model")
        }
        Text(
            text = if (modelStatus.exists && !modelStatus.empty) "Installed" else "Not installed",
            color = if (modelStatus.exists && !modelStatus.empty) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.alignByBaseline(),
        )
    }
    if (downloading) {
        LinearProgressIndicator(
            progress = { progress / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    downloadError?.let { message ->
        Text(message, color = MaterialTheme.colorScheme.error)
    }
    modelStatus.warning?.let { warning ->
        Text(warning, color = MaterialTheme.colorScheme.error)
    }

    FormItem(
        label = { Text("Language") },
        description = { Text("Language code (en, zh, de, es, ru, ko, fr, ja, ...)") }
    ) {
        OutlinedTextField(
            value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("en") }
        )
    }

    Text(
        text = "Place vocab.json next to the model for full text decoding. " +
            "Whisper LiteRT uses standard TFLite Interpreter inference with " +
            "30-second audio windows.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LocalAudioClassifierConfiguration(
    setting: ASRProviderSetting.LocalAudioClassifier,
    onValueChange: (ASRProviderSetting) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val dest = copyModelToAppDir(context, uri, "audio-classifier")
            if (dest != null) {
                onValueChange(setting.copy(modelPath = dest.absolutePath))
            }
        }
    }
    val labelsFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val dest = copyModelToAppDir(context, uri, "audio-classifier")
            if (dest != null) {
                onValueChange(setting.copy(labelsPath = dest.absolutePath))
            }
        }
    }

    FormItem(
        label = { Text("Model file") },
        description = { Text("Path to cnn14_audioset_fp16.tflite or w2v2 model") }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = setting.modelPath,
                onValueChange = { onValueChange(setting.copy(modelPath = it)) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("cnn14_audioset_fp16.tflite") },
            )
            Button(onClick = { modelFilePickerLauncher.launch(arrayOf("*/*")) }) {
                Text("Browse")
            }
        }
    }
    FormItem(
        label = { Text("Labels file (optional)") },
        description = { Text("audioset_labels.txt for human-readable class names") }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = setting.labelsPath,
                onValueChange = { onValueChange(setting.copy(labelsPath = it)) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("audioset_labels.txt") },
            )
            Button(onClick = { labelsFilePickerLauncher.launch(arrayOf("*/*")) }) {
                Text("Browse")
            }
        }
    }
    Text(
        text = "On-device sound classification with TFLite Task Library. Copy the model URL from Local Task Library models in Settings → Providers, import the file via the LiteRT import picker, then set the path here. Audio never leaves the device.",
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ParakeetMediaPipeConfiguration(
    setting: ASRProviderSetting.ParakeetMediaPipe,
    onValueChange: (ASRProviderSetting) -> Unit,
) {
    val context = LocalContext.current
    val client = koinInject<OkHttpClient>()
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var downloadError by remember { mutableStateOf<String?>(null) }

    FormItem(
        label = { Text("Parakeet TDT 0.6B v3 · MediaPipe") },
        description = {
            Text("614.6 MB INT8 LiteRT-LM · local CPU speech recognition. " +
                "Explicit download only; no cloud fallback. Requires ~256 MB extra free-space reserve.")
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = setting.modelPath,
                onValueChange = { onValueChange(setting.copy(modelPath = it)) },
                label = { Text("Local .litertlm model path") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Button(enabled = !downloading, onClick = {
                downloading = true
                progress = 0
                downloadError = null
                scope.launch {
                    runCatching {
                        LocalAsrModelManager.downloadParakeet(context, client) { progress = it }
                    }.onSuccess { model ->
                        onValueChange(setting.copy(modelPath = model.absolutePath))
                    }.onFailure { cause ->
                        downloadError = cause.message ?: "Parakeet download failed"
                    }
                    downloading = false
                }
            }) { Text("Download verified model") }
            if (downloading) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            downloadError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (setting.modelPath.isNotBlank() && !File(setting.modelPath).isFile) {
                Text("Selected model file not found", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    var vadError by remember { mutableStateOf<String?>(null) }
    var importingVad by remember { mutableStateOf(false) }
    val vadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        importingVad = true
        vadError = null
        scope.launch {
            try {
                val path = withContext(Dispatchers.IO) {
                    val bytes = requireNotNull(context.contentResolver.openInputStream(uri)) {
                        "Cannot open Micro VAD model"
                    }.use(MicroVadModel::read)
                    val dir = File(context.filesDir, "models/micro-vad").apply { mkdirs() }
                    val dest = File(dir, "vad-v2.tflite")
                    val temp = File.createTempFile("vad-", ".tmp", dir)
                    try {
                        temp.writeBytes(bytes)
                        require(temp.renameTo(dest)) { "Cannot save Micro VAD model" }
                    } finally { temp.delete() }
                    dest.absolutePath
                }
                onValueChange(setting.copy(microVadModelPath = path))
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                vadError = failure.message ?: "Micro VAD import failed"
            } finally { importingVad = false }
        }
    }
    FormItem(label = { Text("Micro VAD · local voice activity") },
        description = { Text("Optional advisory score during dictation. Does not stop or filter transcription. Requires a build with the native Micro VAD library and the verified v2 VAD model.") }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (setting.microVadModelPath.isBlank()) "Disabled" else "Model selected")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !importingVad, onClick = { vadPicker.launch(arrayOf("*/*")) }) {
                    Text("Import VAD model")
                }
                if (setting.microVadModelPath.isNotBlank()) {
                    Button(enabled = !importingVad, onClick = {
                        onValueChange(setting.copy(microVadModelPath = ""))
                    }) { Text("Disable") }
                }
            }
            vadError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
    Text(
        "NVIDIA Parakeet model weights: CC BY 4.0. " +
            "Microphone PCM and transcripts remain on-device. " +
            "Experimental: physical-device speed, accuracy, and RAM use still require qualification.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private suspend fun copyModelToAppDir(context: Context, uri: Uri, subDir: String): File? = withContext(Dispatchers.IO) {
    val dir = File(context.filesDir, "models/$subDir").apply { mkdirs() }
    val name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "${subDir}_${System.currentTimeMillis()}"
    val target = File(dir, name)
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return@withContext null
        target
    } catch (_: Exception) { null }
}

@Composable
private fun NemotronGgufConfiguration(
    setting: ASRProviderSetting.NemotronGguf,
    onValueChange: (ASRProviderSetting) -> Unit,
) {
    val context = LocalContext.current
    val client = koinInject<OkHttpClient>()
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val imported = copyModelToAppDir(context, uri, "nemotron-gguf")
            if (imported != null) onValueChange(setting.copy(modelPath = imported.absolutePath))
        }
    }
    FormItem(label = { Text("Model · Nemotron 3.5 Q5_K_M") },
        description = { Text("559.6 MB · verified downloads use pinned SHA-256; imported files are not verified. Weights: OpenMDW-1.1. Experimental CPU streaming.") }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = setting.modelPath,
                onValueChange = { onValueChange(setting.copy(modelPath = it)) },
                label = { Text("Local GGUF path") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Import GGUF") }
                Button(enabled = !downloading, onClick = {
                    downloading = true
                    progress = 0
                    downloadError = null
                    scope.launch {
                        runCatching {
                            LocalAsrModelManager.downloadNemotron(context, client) { progress = it }
                        }.onSuccess { model ->
                            onValueChange(setting.copy(modelPath = model.absolutePath))
                        }.onFailure { e ->
                            downloadError = e.message ?: "Nemotron download failed"
                        }
                        downloading = false
                    }
                }) { Text("Download verified") }
            }
            if (downloading) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            downloadError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (setting.modelPath.isNotBlank() && !File(setting.modelPath).isFile) {
                Text("Model not found", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    FormItem(label = { Text("Language") },
        description = { Text("Explicit locale: en-US, es-ES, or auto (English and Spanish verified on Pixel 10 Pro).") }) {
        OutlinedTextField(value = setting.language,
            onValueChange = { onValueChange(setting.copy(language = it)) }, modifier = Modifier.fillMaxWidth())
    }
    FormItem(label = { Text("Streaming right context") },
        description = { Text("0, 3, 6, or 13 frames. Lower reduces lookahead; 3 was tested on the Pixel. Audio chunks: 1120 ms.") }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 3, 6, 13).forEach { right ->
                FilterChip(
                    selected = setting.rightContext == right,
                    onClick = { onValueChange(setting.copy(rightContext = right)) },
                    label = { Text("$right") },
                )
            }
        }
    }
    Text("The model file is downloaded only on request. This provider never sends audio to a cloud service.",
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
