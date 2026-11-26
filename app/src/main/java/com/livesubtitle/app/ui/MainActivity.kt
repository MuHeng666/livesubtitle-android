package com.livesubtitle.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.livesubtitle.app.R
import com.livesubtitle.app.core.AudioSource
import com.livesubtitle.app.core.LanguageCatalog
import com.livesubtitle.app.core.NetworkMode
import com.livesubtitle.app.core.SettingsStore
import com.livesubtitle.app.language.LanguagePackManager
import com.livesubtitle.app.service.SubtitleService

class MainActivity : AppCompatActivity() {
    private lateinit var settings: SettingsStore
    private lateinit var packManager: LanguagePackManager
    private var running = false

    companion object {
        private const val REQ_PERMISSIONS = 1001
        private const val REQ_PROJECTION = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsStore(this)
        packManager = LanguagePackManager(this, settings)
        setContentView(buildUi())
    }

    private fun buildUi(): ScrollView {
        val dp = { v: Int -> (v * resources.displayMetrics.density).toInt() }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(40))
        }
        val scroll = ScrollView(this).apply { addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }

        root.addView(title("实时字幕", 22f))
        root.addView(sub("在线视频 · 麦克风拾音 · 一句一现"))

        val btnStart = Button(this).apply { text = getString(R.string.start) }
        root.addView(btnStart, fullWidth(dp(48)))
        btnStart.setOnClickListener { toggleStart() }

        root.addView(section("① 语言设置"))
        root.addView(label("识别语言（原声）"))
        val langSpinner = Spinner(this)
        val names = LanguageCatalog.SOURCES.map { "${it.name} / ${it.englishName}" }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, names)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        langSpinner.adapter = adapter
        val idx = LanguageCatalog.SOURCES.indexOfFirst { it.code == settings.sourceLanguage }
        langSpinner.setSelection(if (idx >= 0) idx else 0)
        root.addView(langSpinner, fullWidth(dp(48)))
        langSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                settings.sourceLanguage = LanguageCatalog.SOURCES[position].code
            }
        }

        val packStatus = TextView(this).apply { textSize = 13f; setTextColor(Color.GRAY) }
        root.addView(packStatus)
        fun refreshPackStatus() {
            val lang = LanguageCatalog.find(settings.sourceLanguage)
            packStatus.text = if (lang == null) "未知语言" else
                if (packManager.isDownloaded(lang)) "语言包：已就绪" else "语言包：未下载（需系统离线识别包）"
        }
        refreshPackStatus()

        val btnPack = Button(this).apply { text = "打开系统语言包设置" }
        root.addView(btnPack, fullWidth(dp(44)))
        btnPack.setOnClickListener { packManager.openSystemLanguageSettings(); refreshPackStatus() }

        root.addView(sub("目标语言固定为中文。原声语言除英语外，需先在系统里下载对应离线识别包。"))

        root.addView(section("② 音频来源"))
        val sourceSpinner = Spinner(this)
        val sourceAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, listOf("麦克风（外放拾音，推荐）", "系统内部音频（受限，可能抓不到）"))
        sourceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        sourceSpinner.adapter = sourceAdapter
        root.addView(sourceSpinner, fullWidth(dp(48)))
        sourceSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                settings.audioSource = if (position == 0) AudioSource.MIC else AudioSource.INTERNAL
            }
        }

        root.addView(section("③ 字幕样式"))
        root.addView(label("字号"))
        val sizeSeek = SeekBar(this).apply { max = 34; progress = settings.textSize.toInt() }
        root.addView(sizeSeek, fullWidth(dp(44)))
        sizeSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) { settings.textSize = maxOf(10f, p.toFloat()) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })

        val swOriginal = Switch(this).apply { text = "显示原文"; isChecked = settings.showOriginal }
        root.addView(swOriginal, fullWidth(dp(44)))
        swOriginal.setOnCheckedChangeListener { _, c -> settings.showOriginal = c }

        root.addView(label("字幕框宽度"))
        val widthSeek = SeekBar(this).apply { max = 600; progress = settings.widthDp }
        root.addView(widthSeek, fullWidth(dp(44)))
        widthSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) { settings.widthDp = maxOf(200, p) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })

        val colorRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val colors = listOf("白字" to Color.WHITE, "黄字" to Color.YELLOW, "青字" to Color.CYAN, "绿字" to Color.GREEN)
        for ((name, color) in colors) {
            Button(this).apply {
                text = name; textSize = 12f
                colorRow.addView(this, LinearLayout.LayoutParams(0, dp(42), 1f))
                setOnClickListener { settings.textColor = color; Toast.makeText(this@MainActivity, "已设为$name，重启字幕生效", Toast.LENGTH_SHORT).show() }
            }
        }
        root.addView(colorRow, fullWidth(dp(44)))

        val alphaRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for ((name, alpha) in listOf("透明" to 0x00, "半透" to 0x80, "实底" to 0xCC)) {
            Button(this).apply {
                text = name; textSize = 12f
                alphaRow.addView(this, LinearLayout.LayoutParams(0, dp(42), 1f))
                setOnClickListener {
                    settings.bgColor = (alpha shl 24) or (Color.BLACK and 0x00FFFFFF)
                    Toast.makeText(this@MainActivity, "已设为$name，重启字幕生效", Toast.LENGTH_SHORT).show()
                }
            }
        }
        root.addView(alphaRow, fullWidth(dp(44)))

        root.addView(section("④ 网络与翻译"))
        val netSpinner = Spinner(this)
        val netAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, listOf("自动", "国内直连", "VPN / 代理", "纯离线"))
        netAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        netSpinner.adapter = netAdapter
        root.addView(netSpinner, fullWidth(dp(48)))
        netSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                settings.networkMode = when (position) {
                    0 -> NetworkMode.AUTO; 1 -> NetworkMode.DOMESTIC
                    2 -> NetworkMode.VPN; else -> NetworkMode.OFFLINE
                }
            }
        }

        root.addView(label("翻译接口（OpenAI 兼容，留空则用离线词典）"))
        val endpoint = EditText(this).apply { hint = "https://api.deepseek.com/v1/chat/completions"; setText(settings.cloudEndpoint); textSize = 13f }
        root.addView(endpoint, fullWidth(dp(44)))
        val key = EditText(this).apply { hint = "API Key"; setText(settings.cloudKey); textSize = 13f }
        root.addView(key, fullWidth(dp(44)))
        val model = EditText(this).apply { hint = "模型名"; setText(settings.cloudModel); textSize = 13f }
        root.addView(model, fullWidth(dp(44)))
        Button(this).apply { text = "保存接口设置" }.also {
            root.addView(it, fullWidth(dp(44)))
            it.setOnClickListener {
                settings.cloudEndpoint = endpoint.text.toString().trim()
                settings.cloudKey = key.text.toString().trim()
                settings.cloudModel = model.text.toString().trim()
                Toast.makeText(this, "已保存", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(sub("有 API Key 时走云端 LLM，翻译保留语气与语境；纯离线时用内置词典兜底，质量有限。"))

        root.addView(section("⑤ 权限"))
        val btnPerm = Button(this).apply { text = "检查并授权" }
        root.addView(btnPerm, fullWidth(dp(44)))
        btnPerm.setOnClickListener { requestPermissionsIfNeeded() }

        root.addView(sub("版本 1.0 · 悬浮字幕一句一现，不堆叠"))
        return scroll
    }

    private fun title(text: String, size: Float) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(Color.rgb(26, 26, 26))
        gravity = Gravity.CENTER; setPadding(0, 16, 0, 8)
    }

    private fun section(text: String) = TextView(this).apply {
        this.text = text; textSize = 17f; setTextColor(Color.rgb(107, 26, 26))
        setPadding(0, 28, 0, 8)
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text; textSize = 14f; setTextColor(Color.DKGRAY)
        setPadding(0, 12, 0, 4)
    }

    private fun sub(text: String) = TextView(this).apply {
        this.text = text; textSize = 12f; setTextColor(Color.GRAY)
        setPadding(0, 6, 0, 6)
    }

    private fun fullWidth(h: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, h
    ).apply { topMargin = 8 }

    private fun toggleStart() {
        if (!checkPermissions()) {
            requestPermissionsIfNeeded()
            return
        }
        if (running) {
            stopService(Intent(this, SubtitleService::class.java))
            running = false
            Toast.makeText(this, "已停止", Toast.LENGTH_SHORT).show()
        } else {
            val intent = Intent(this, SubtitleService::class.java).apply { action = SubtitleService.ACTION_START }
            if (settings.audioSource == AudioSource.INTERNAL) {
                requestProjection(intent)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
                else startService(intent)
                running = true
                Toast.makeText(this, "已启动，去播放视频", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestProjection(base: Intent) {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as android.media.projection.MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_PROJECTION)
        pendingStartIntent = base
    }

    private var pendingStartIntent: Intent? = null

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PROJECTION && resultCode == Activity.RESULT_OK && data != null) {
            val intent = pendingStartIntent ?: return
            intent.putExtra(SubtitleService.EXTRA_PROJECTION_CODE, resultCode)
            intent.putExtra(SubtitleService.EXTRA_PROJECTION_DATA, data)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
            running = true
            Toast.makeText(this, "已启动（内部音频尽力捕获）", Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkPermissions(): Boolean {
        val mic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val overlay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(this) else true
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        else true
        return mic && overlay && notif
    }

    private fun requestPermissionsIfNeeded() {
        val need = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) ActivityCompat.requestPermissions(this, need.toTypedArray(), REQ_PERMISSIONS)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }
}
