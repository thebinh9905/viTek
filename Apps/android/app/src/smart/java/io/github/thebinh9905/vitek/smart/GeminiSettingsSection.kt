package io.github.thebinh9905.vitek.smart

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Surface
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
    var route by remember { mutableStateOf(settings.route) }
    var hasKey by remember { mutableStateOf(settings.apiKey != null) }
    var typedKey by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    fun browse(url: String) = context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    fun choose(value: GeminiRoute) {
        route = value
        settings.route = value
    }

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
        RouteRow(
            "Ứng dụng Gemini", "Theo gói bạn đang đăng nhập ở đó, kể cả Google AI Pro. Không cần khóa.",
            R.drawable.ic_open_in_new, route == GeminiRoute.APP
        ) { choose(GeminiRoute.APP) }
        RouteRow(
            "Trả lời ngay trên bàn phím", "Dùng khóa Gemini API của bạn",
            R.drawable.ic_key, route == GeminiRoute.KEY
        ) { choose(GeminiRoute.KEY) }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
        if (route == GeminiRoute.APP) {
            Text(
                "Chọn một việc trên bàn phím, viTek mở Gemini với sẵn nội dung. Sao chép câu trả lời, quay lại ô đang gõ " +
                    "và chạm “Dán từ Gemini”.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            if (!GeminiApp.isInstalled(context)) {
                TextButton(
                    onClick = { browse("https://play.google.com/store/apps/details?id=${GeminiApp.PACKAGE}") },
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) { Text("Cài ứng dụng Gemini") }
            }
        } else {
            CreditCard { browse("https://aistudio.google.com/learn/claim-google-ai-plan-credits-in-ai-studio") }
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
                        browse("https://aistudio.google.com/apikey")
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
    }
    Text(
        if (route == GeminiRoute.APP) {
            "viTek không thấy tài khoản Google của bạn. Nội dung gửi sang Gemini theo cài đặt quyền riêng tư của bạn ở đó. "
        } else {
            "Nội dung bạn gửi đi thẳng tới Google. Với khóa miễn phí, Google có thể dùng nội dung đó để cải thiện " +
                "sản phẩm và cho người duyệt đọc, nên đừng gửi thông tin riêng tư. "
        } + "Gemini bị ẩn ở ô mật khẩu và chế độ ẩn danh.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun RouteRow(title: String, detail: String, icon: Int, selected: Boolean, onSelect: () -> Unit) = SettingsRow(
    title,
    Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    detail,
    icon,
    { RadioButton(selected = selected, onClick = null) }
)

/** Google gives plan subscribers API credits; that is how a plan pays for answers inside the keyboard. */
@Composable
private fun CreditCard(onClaim: () -> Unit) = Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.tertiaryContainer,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
) {
    Column(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 4.dp)) {
        Text("Có Google AI Pro?", style = MaterialTheme.typography.titleSmall)
        Text(
            "Gói tặng 10 USD tín dụng API mỗi tháng, dùng được với khóa ở đây. Google yêu cầu nạp trước một khoản, thường từ 5 USD.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp)
        )
        TextButton(onClick = onClaim, contentPadding = PaddingValues(0.dp)) {
            Text("Cách nhận tín dụng", color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}
