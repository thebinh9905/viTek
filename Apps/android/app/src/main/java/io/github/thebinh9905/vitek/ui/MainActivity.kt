package io.github.thebinh9905.vitek.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.thebinh9905.vitek.R
import io.github.thebinh9905.vitek.core.VitekCoreBridge
import io.github.thebinh9905.vitek.smart.Edition

/** Companion app: setup steps and a place to try typing, then settings. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { ThemedHome() }
    }
}

/** Re-reads the theme when the user changes the color setting. */
@Composable
internal fun ThemedHome(initialTab: Int = 0) {
    var version by remember { mutableIntStateOf(0) }
    key(version) { VitekTheme { ViTekHomeScreen(if (version == 0) initialTab else 1) { version++ } } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViTekHomeScreen(initialTab: Int, onThemeChange: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val background = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = background,
        topBar = {
            LargeTopAppBar(
                title = { Text(if (tab == 0) stringResource(R.string.app_name) else "Cài đặt") },
                scrollBehavior = scroll,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = background, scrolledContainerColor = background
                )
            )
        },
        bottomBar = {
            NavigationBar {
                listOf(
                    Triple("Bàn phím", R.drawable.ic_keyboard, R.drawable.ic_keyboard_fill1),
                    Triple("Cài đặt", R.drawable.ic_settings, R.drawable.ic_settings_fill1)
                ).forEachIndexed { index, (label, icon, selectedIcon) ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(painterResource(if (tab == index) selectedIcon else icon), null) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        key(tab) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (tab == 0) {
                    KeyboardTab()
                } else {
                    Edition.SettingsSection()
                    AppearanceGroup(onThemeChange)
                    SettingsTab()
                }
            }
        }
    }
}

/** Whether viTek is turned on, and whether it is the keyboard in use. */
private fun keyboardStatus(context: Context): Pair<Boolean, Boolean> {
    val manager = context.getSystemService(InputMethodManager::class.java)
    val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    return manager.enabledInputMethodList.any { it.packageName == context.packageName } to
        (current?.substringBefore('/') == context.packageName)
}

@Composable
private fun KeyboardTab() {
    val context = LocalContext.current
    var sampleText by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf(keyboardStatus(context)) }
    // Refresh when coming back from system settings or closing the keyboard picker.
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) { status = keyboardStatus(context) }
    val (enabled, selected) = status

    OwlGreeting(
        when {
            !enabled -> "Bật viTek để bắt đầu gõ"
            !selected -> "Còn một bước nữa thôi"
            else -> "Sẵn sàng. Gõ thử nhé!"
        }
    )
    SettingsGroup("Thiết lập") {
        SetupStep("Bật viTek", "Trong cài đặt bàn phím của máy", enabled) {
            context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        SetupStep("Chọn viTek làm bàn phím", "Dùng ngay cho mọi ứng dụng", selected, available = enabled) {
            context.getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }
    }
    SettingsGroup("Gõ thử") {
        OutlinedTextField(
            value = sampleText,
            onValueChange = { sampleText = it },
            placeholder = { Text("Gõ Telex hoặc VNI") },
            shape = RoundedCornerShape(16.dp),
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
    Text(
        Edition.TAGLINE,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

/** The mascot on viTek blue, saying what to do next. */
@Composable
private fun OwlGreeting(message: String) = Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    modifier = Modifier.fillMaxWidth()
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
        Text(
            message,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f)
        )
        Image(painterResource(R.drawable.vitek_owl), contentDescription = null, modifier = Modifier.height(120.dp))
    }
}

@Composable
private fun AppearanceGroup(onThemeChange: () -> Unit) {
    val context = LocalContext.current
    val appearance = remember { Appearance(context) }
    var toneBar by remember { mutableStateOf(appearance.toneBar) }
    SettingsGroup("Bàn phím") {
        SwitchRow("Thanh chọn dấu", toneBar, "Hiện từ đang gõ với đủ các dấu để chạm chọn") {
            toneBar = it
            appearance.toneBar = it
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow("Màu theo hình nền", appearance.wallpaperColors, "Tắt để dùng xanh và vàng của viTek") {
                appearance.wallpaperColors = it
                onThemeChange()
            }
        }
    }
}

@Composable
private fun SetupStep(title: String, detail: String, done: Boolean, available: Boolean = true, onClick: () -> Unit) =
    SettingsRow(title, detail = if (done) "Đã xong" else detail, trailing = {
        if (done) {
            Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary)
        } else {
            Button(onClick = onClick, enabled = available) { Text("Mở") }
        }
    })

@Composable
private fun SettingsTab() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("vitek_backup_v1", Context.MODE_PRIVATE) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var e2eePassphrase by remember { mutableStateOf("") }
    val packDefs = remember {
        listOf(
            "tech" to "Công nghệ & DevOps",
            "finance" to "Tài chính & Kế toán",
            "legal" to "Pháp lý & Hành chính",
            "medical" to "Y tế & Sức khoẻ"
        )
    }
    var enabledPacks by remember {
        mutableStateOf(
            (prefs.getString("vocabulary_packs", "") ?: "")
                .split(',')
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        )
    }

    fun formatPacksCsv(packs: Set<String>): String =
        packDefs.map { it.first }.filter { packs.contains(it) }.joinToString(",")

    fun updateStoredPacksInJson(baseJson: String, csv: String): String {
        val obj = org.json.JSONObject(baseJson)
        val settings = obj.optJSONObject("settings") ?: org.json.JSONObject()
        settings.put("vocabularyPacks", csv)
        obj.put("settings", settings)
        return obj.toString()
    }

    val defaultLocalBackup = """{"formatVersion":1,"exportedAt":0,"settings":{},"shortcuts":{},"customEnglishWords":[],"pinnedClipboard":[]}"""
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val stored = prefs.getString("bundle_json", defaultLocalBackup) ?: defaultLocalBackup
            val withPacks = runCatching { updateStoredPacksInJson(stored, formatPacksCsv(enabledPacks)) }.getOrDefault(stored)
            val normalized = runCatching { VitekCoreBridge.validateBackup(withPacks) }.getOrNull() ?: withPacks
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(normalized.toByteArray(Charsets.UTF_8))
            }
            backupStatus = "Đã xuất tệp .vitekbackup (đã tự động lọc mật khẩu & OTP)."
        }.onFailure {
            backupStatus = "Không thể xuất tệp: ${it.localizedMessage}"
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val incoming = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            } ?: error("Không thể đọc tệp.")
            val local = prefs.getString("bundle_json", defaultLocalBackup) ?: defaultLocalBackup
            val merged = VitekCoreBridge.mergeBackup(local, incoming)
            if (merged == null) {
                backupStatus = "Tệp sao lưu không hợp lệ hoặc phiên bản không được hỗ trợ."
            } else {
                val importedPacks = runCatching {
                    val obj = org.json.JSONObject(merged)
                    val csv = obj.optJSONObject("settings")?.optString("vocabularyPacks", "") ?: ""
                    csv.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
                }.getOrDefault(enabledPacks)
                enabledPacks = importedPacks
                prefs.edit()
                    .putString("bundle_json", merged)
                    .putString("vocabulary_packs", formatPacksCsv(importedPacks))
                    .apply()
                backupStatus = "Đã nhập & gộp tệp .vitekbackup thành công (chống hồi sinh mục đã xoá)."
            }
        }.onFailure {
            backupStatus = "Không thể nhập tệp: ${it.localizedMessage}"
        }
    }

    val exportEncryptedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pass = e2eePassphrase.trim()
        if (pass.isEmpty()) {
            backupStatus = "Vui lòng nhập mật khẩu mã hoá E2EE."
            return@rememberLauncherForActivityResult
        }
        runCatching {
            val stored = prefs.getString("bundle_json", defaultLocalBackup) ?: defaultLocalBackup
            val withPacks = runCatching { updateStoredPacksInJson(stored, formatPacksCsv(enabledPacks)) }.getOrDefault(stored)
            val encrypted = VitekCoreBridge.encryptBackup(withPacks, pass, 0)
                ?: error("Mã hoá E2EE thất bại.")
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(encrypted.toByteArray(Charsets.UTF_8))
            }
            backupStatus = "Đã xuất tệp mã hoá .viteksync."
        }.onFailure {
            backupStatus = "Không thể xuất tệp mã hoá: ${it.localizedMessage}"
        }
    }

    val importEncryptedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val pass = e2eePassphrase.trim()
        if (pass.isEmpty()) {
            backupStatus = "Vui lòng nhập mật khẩu mã hoá E2EE."
            return@rememberLauncherForActivityResult
        }
        runCatching {
            val env = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            } ?: error("Không thể đọc tệp.")
            val incoming = VitekCoreBridge.decryptBackup(env, pass)
            if (incoming == null) {
                backupStatus = "Giải mã thất bại (sai mật khẩu hoặc tệp bị chỉnh sửa)."
            } else {
                val local = prefs.getString("bundle_json", defaultLocalBackup) ?: defaultLocalBackup
                val merged = VitekCoreBridge.mergeBackup(local, incoming)
                if (merged == null) {
                    backupStatus = "Không thể gộp dữ liệu sau giải mã."
                } else {
                    val importedPacks = runCatching {
                        val obj = org.json.JSONObject(merged)
                        val csv = obj.optJSONObject("settings")?.optString("vocabularyPacks", "") ?: ""
                        csv.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
                    }.getOrDefault(enabledPacks)
                    enabledPacks = importedPacks
                    prefs.edit()
                        .putString("bundle_json", merged)
                        .putString("vocabulary_packs", formatPacksCsv(importedPacks))
                        .apply()
                    backupStatus = "Đã giải mã & gộp tệp .viteksync thành công."
                }
            }
        }.onFailure {
            backupStatus = "Không thể nhập tệp mã hoá: ${it.localizedMessage}"
        }
    }

    SettingsGroup("Từ vựng chuyên ngành") {
        packDefs.forEach { (id, title) ->
            SwitchRow(title, enabledPacks.contains(id)) { checked ->
                val next = if (checked) enabledPacks + id else enabledPacks - id
                enabledPacks = next
                prefs.edit().putString("vocabulary_packs", formatPacksCsv(next)).apply()
            }
        }
    }

    val anyFile = arrayOf("application/json", "text/plain", "*/*")
    SettingsGroup("Sao lưu") {
        SettingsRow("Tệp sao lưu", detail = "Chuyển thiết lập giữa các máy bằng tệp .vitekbackup")
        ButtonPair(
            "Xuất", { exportLauncher.launch("viTek-backup.vitekbackup") },
            "Nhập và gộp", { importLauncher.launch(anyFile) }
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        SettingsRow("Tệp mã hoá", detail = "Đặt mật khẩu, rồi lưu tệp .viteksync vào thư mục bạn đồng bộ")
        OutlinedTextField(
            value = e2eePassphrase,
            onValueChange = { e2eePassphrase = it },
            label = { Text("Mật khẩu") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_lock), null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        ButtonPair(
            "Xuất", { exportEncryptedLauncher.launch("viTek-sync.viteksync") },
            "Nhập và gộp", { importEncryptedLauncher.launch(anyFile) },
            enabled = e2eePassphrase.isNotBlank()
        )
        backupStatus?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }

    SettingsGroup("Quyền riêng tư") {
        SettingsRow(
            "Gõ tiếng Việt xử lý trên máy",
            detail = "Không có quảng cáo hay theo dõi. viTek không học từ ô mật khẩu và chế độ ẩn danh.",
            icon = R.drawable.ic_lock
        )
    }
}

@Composable
private fun ButtonPair(
    first: String, onFirst: () -> Unit, second: String, onSecond: () -> Unit, enabled: Boolean = true
) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
) {
    FilledTonalButton(onClick = onFirst, enabled = enabled) { Text(first) }
    OutlinedButton(onClick = onSecond, enabled = enabled) { Text(second) }
}
