# 实时字幕（LiveSubtitle）

按小米 AI 字幕样式实现的第三方悬浮字幕应用。一句一现、整句消失、不堆叠。

## 当前能做什么

- 悬浮字幕窗，可拖动，字号 / 颜色 / 背景透明度 / 宽度可调
- 一句翻译完立即替换上一句，不累积、不铺满屏幕
- 目标语言固定中文
- 原声语言（16 种）：日语、英语、法语、德语、俄语、印地语、捷克语、西班牙语、泰语、越南语、印尼语、马来语、菲律宾语、缅甸语、高棉语、老挝语
- 网络模式：自动 / 国内直连 / VPN / 纯离线
- 有 API Key 时走云端 LLM，保留语气与语境；无网络时用内置词典兜底
- 音频来源：麦克风外放拾音（推荐）、系统内部音频（尽力而为）

## 三条硬限制（必须看清）

1. **系统内部音频抓不到是常态。** Android 10+ 的 `AudioPlaybackCapture` 要求目标 App 允许被捕获，主流视频 App 和 DRM 内容普遍禁止。所以实际能用的是「外放拾音」：手机扬声器放视频，麦克风收声。腾讯视频、B站等外放场景可用；耳机模式不可用。小米自带字幕能抓系统音是因为它有系统签名。
2. **纯离线翻译质量有限。** 离线模式用内置短语词典，只覆盖常见口语句。要做到「有感情、按语境」，必须配置云端 LLM API Key。离线 + 高质量 + 实时，三者当前不可兼得。
3. **识别依赖系统语言包。** 默认用 Android `SpeechRecognizer`，日语等语种需先在手机「设置 → 系统 → 语言和输入 → 语音输入 → 离线识别包」下载对应语言。应用内「打开系统语言包设置」按钮会跳过去。东南亚小语种（缅甸语、高棉语、老挝语）系统离线包通常缺失，这几语种要用云端接口，或换 sherpa-onnx + Whisper 多语言模型（见下文引擎替换）。

**各语种离线可用性参考：**

| 语种 | 系统离线识别包 | 建议 |
|---|---|---|
| 日语、英语 | 常见，可下载 | 外放拾音 + 离线包 |
| 法语、德语、俄语、西班牙语、印地语、捷克语 | 部分机型有 | 先检查系统设置 |
| 泰语、越南语、印尼语、马来语、菲律宾语 | 较少见 | 优先云端接口 |
| 缅甸语、高棉语、老挝语 | 基本没有 | 必须云端或换 Whisper 引擎 |

## 如何编译（不需要 Android Studio）

工程已配置 GitHub Actions 云端编译：

1. 把本目录所有文件推到你的 GitHub 仓库 `MuHeng666/<repo>` 的 `main` 分支
2. 进入仓库 → Actions → 等待 `Build APK` 完成
3. 在本次运行的 Artifacts 里下载 `livesubtitle-debug`
4. 解压得到 `app-debug.apk`，传到小米手机安装

首次安装需要打开「允许安装未知来源应用」。

## 如何在手机上使用

1. 打开应用 → 点「检查并授权」，授予录音、悬浮窗、通知权限
2. 语言设置里选原声语言，点「打开系统语言包设置」下载对应离线识别包
3. 建议音频来源选「麦克风（外放拾音，推荐）」
4. 若想高质量翻译：在「网络与翻译」填入 OpenAI 兼容接口，例如
   - 国内：`https://api.deepseek.com/v1/chat/completions`，模型 `deepseek-chat`
   - 国外/OpenAI：`https://api.openai.com/v1/chat/completions`，模型 `gpt-4o-mini`
5. 点「启动字幕」，然后打开视频 App 全屏播放，字幕会悬浮显示

## 引擎替换（可选增强）

默认 ASR 走系统识别。要换成 sherpa-onnx SenseVoice（更快、更准、完全离线）：

1. 下载 sherpa-onnx Android AAR，放到 `app/libs/`
2. 在 `app/build.gradle.kts` 取消注释 `implementation(files("libs/sherpa-onnx.aar"))`
3. 用 `AsrEngine` 的相同接口实现 `SherpaAsrEngine`，回调 `onPartial` / `onFinal`
4. 模型从 ModelScope 国内镜像下载：
   `https://www.modelscope.cn/models/poloniumrock/SenseVoiceSmallOnnx`

## 工程结构

```
app/src/main/java/com/livesubtitle/app/
├── App.kt
├── core/         模型定义、语言目录、设置存储
├── audio/        音频采集（麦克风 + MediaProjection）
├── asr/          系统 SpeechRecognizer 封装、气口断句
├── translate/    云端 LLM + 离线词典兜底
├── language/     语言包状态管理
├── network/      网络模式判定
├── subtitle/     悬浮窗绘制与拖动
├── service/      前台服务，串联全链路
└── ui/           主界面
```
