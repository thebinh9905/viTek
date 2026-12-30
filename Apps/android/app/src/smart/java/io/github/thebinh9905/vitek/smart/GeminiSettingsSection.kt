package io.github.thebinh9905.vitek.smart

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.thebinh9905.vitek.R
import io.github.thebinh9905.vitek.ui.SettingsGroup
import io.github.thebinh9905.vitek.ui.SettingsRow
import io.github.thebinh9905.vitek.ui.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MODEL_LABELS = mapOf(
    GeminiSettings.MODEL_FLASH to ("Gemini 3.8 Flash" to "Chất lượng tốt hơn"),
    GeminiSettings.MODEL_FLASH_LITE to ("Gemini 3.5 Flash-Lite" to "Nhẹ hơn")
)

@Composable
internal fun GeminiSettingsSection() {
    val context = LocalContext.current
    val settings = remember { GeminiSettings(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(settings.enabled) }
    var model by remember { mutableStateOf(settings.model) }
    var hasKey by remember { mutableStateOf(settings.apiKey != null) }
    var typedKey by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    fun saveAndCheck() {
        if (typedKey.isNotBlank()) {
            // Keystore can fail on some devices; the key is then not saved at all.
            runCatching { settings.apiKey = typedKey }
            typedKey = ""
            hasKey = settings.apiKey != null
        }
        val key = settings.apiKey
        if (key == null) {
            status = "Máy này không lưu được khóa an toàn."
            return
        }
        checking = true
        status = "Đang kiểm tra…"
        scope.launch {
            status = withContext(Dispatchers.IO) {
                try {
                    GeminiClient(key, settings.model)
                        .stream(GeminiPrompt.build("Trả lời đúng một từ: OK"), GeminiCall()) {}
                    "Khóa hoạt động."
                } catch (e: GeminiException) {
                    e.message
                }
            }
            checking = false
        }
    }

    SettingsGroup("Gemini") {
        SwitchRow("Dùng Gemini trên bàn phím", enabled, "Chỉ gửi nội dung khi bạn bấm") {
            enabled = it
            settings.enabled = it
        }
        OutlinedTextField(
            value = typedKey,
            onValueChange = { typedKey = it },
            label = { Text(if (hasKey) "Đã lưu khóa. Nhập khóa mới để thay" else "Khóa Gemini API") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_lock), null) },
            supportingText = status?.let { { Text(it) } },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Button(enabled = !checking && (typedKey.isNotBlank() || hasKey), onClick = ::saveAndCheck) {
                Text(if (typedKey.isNotBlank()) "Lưu và kiểm tra" else "Kiểm tra khóa")
            }
            if (hasKey) {
                TextButton(onClick = { settings.apiKey = null; hasKey = false; status = "Đã xóa khóa." }) { Text("Xóa khóa") }
            } else {
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                }) { Text("Lấy khóa") }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        for (id in GeminiSettings.MODELS) {
            val (name, detail) = MODEL_LABELS.getValue(id)
            SettingsRow(
                name,
                Modifier.selectable(selected = model == id, role = Role.RadioButton) { model = id; settings.model = id },
                detail,
                trailing = { RadioButton(selected = model == id, onClick = null) }
            )
        }
    }
    Text(
        "Nội dung bạn gửi đi thẳng tới Google. Với khóa miễn phí, Google có thể dùng nội dung đó để cải thiện " +
            "sản phẩm và cho người duyệt đọc, nên đừng gửi thông tin riêng tư. Gemini bị ẩn ở ô mật khẩu và chế độ ẩn danh.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}
