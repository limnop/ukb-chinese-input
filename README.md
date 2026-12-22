# UKB · Unexpected Keyboard [<img src="https://hosted.weblate.org/widget/unexpected-keyboard/svg-badge.svg" alt="État de la traduction" />](https://hosted.weblate.org/engage/unexpected-keyboard/)

## 中文说明

本项目基于 [Unexpected Keyboard](https://github.com/bqv/Unexpected-Keyboard) 修改。Unexpected Keyboard 是由 [Jules Aguillon（@Julow）](https://github.com/Julow) 发起的轻量 Android 键盘；本分支保留上游键盘功能，并加入中文输入、键帽定制和本地剪贴板历史。

### 下载与安装

[下载最新版](https://github.com/limnop/ukb-chinese-input/releases/latest) · [Aster-006 发行说明](https://github.com/limnop/ukb-chinese-input/releases/tag/vAster-006) · [全部版本](https://github.com/limnop/ukb-chinese-input/releases)

支持 Android 5.0 及以上系统。日常使用请选择正式版。

| Aster-006 安装包 | 用途 | Android 包名 |
| --- | --- | --- |
| [正式版 APK](https://github.com/limnop/ukb-chinese-input/releases/download/vAster-006/ukb-chinese-input-Aster-006-release.apk) | 可覆盖安装同签名的旧版 | `juloo.keyboard2` |
| [调试版 APK](https://github.com/limnop/ukb-chinese-input/releases/download/vAster-006/ukb-chinese-input-Aster-006-debug.apk) | 用于测试与排查，可与正式版并装 | `juloo.keyboard2.debug` |

安装后打开应用，依次点击「启用键盘」和「选择键盘」，然后在「在此试用」文本框检查输入。全新安装默认提供美式 QWERTY 和拼音，沿空格键上滑即可切换。升级会保留已有布局，可在「设置 → 布局」中添加拼音或注音。

若 Android 提示签名不同，先备份需要保留的数据，再考虑卸载冲突版本或使用可并装的调试版。

### UKB Aster · Build 006

- **面板高度（006）** 表情和剪贴板面板的控制键保持单行高度。
- **中英文混输（005）** 在拼音布局连续输入 `nihaoAIzhongguo`，按空格即可上屏「你好AI中国」。也可以用反引号包住任意英文，详见[混输示例](#中英文混输)。
- **滑动防误触（004）** 在「设置 → 拼音输入」调整。默认开启，强度 50%。连续敲击或两根拇指同时按住字母键时，轻微拖动更不容易触发符号。停顿 350 毫秒恢复常规距离，设为 0 可关闭保护。英文布局、空格和退格手势不受影响。
- **声音与振动（003）** 按键音量、振动强度、时长可独立调整，默认值为 45%、60% 和 20 毫秒。开启「随打字速度调整振动」后，快打时振动变短，支持振幅控制的设备上也会变轻。动态振动默认关闭。
- **离线输入（002）** 移除了上游词典、下载功能、联网和开机广播权限。中文候选仍由本地引擎提供，英文和其他语言保留键盘布局，可直接输入。
- **默认布局（001）** 竖屏按键区默认占屏高 25%，含纯数字行。
- **连续组词**：输入 `nihao，shijie` 时，逗号在组词区分隔拼音。可继续编辑、分段选词，或选中整句「你好，世界」。
- **外观**：在「设置 → 主题」连续换肤并试打。莫奈支持系统取色、预设色和自定义色。在「键帽花纹」选择全局、分组或单键图案，支持导入图片。换主题保留花纹。
- **配置**：将[示例清单](doc/aster-example.toml)粘贴到「设置 → 设置清单」，检查差异后应用。未声明的设置保持不变。详见[格式与可用选项](doc/settings-manifest.md)。

[Aster-001 发行说明](https://github.com/limnop/ukb-chinese-input/releases/tag/vAster-001) · [2.8.0 更新说明](doc/releases/v2.8.0.md) · [2.7.0 更新说明](doc/releases/v2.7.0.md) · [性能优化计划](doc/performance.md)

### 中英文混输

拼音布局和实体键盘中文模式都支持混输。输入常见英文或连续两个以上大写字母时，键盘会尝试保留英文片段，前后仍按拼音组词。识别使用本地内置词表。自动识别有歧义时，可以改选原来的中文候选。小写 `ai` 仍走拼音，完整的软件名快捷词如 `chatgpt` 仍优先显示 ChatGPT。

| 输入 | 选择首个候选 |
|---|---|
| `nihaoGitHub` | 你好GitHub |
| `nihaohello` | 你好hello |
| `nihaoAIzhongguo` | 你好AI中国 |
| `` nihao，`Test v2.0` `` | 你好，Test v2.0 |

遇到生僻词、版本号或一整段英文时，从拼音键盘的 `a` 向右上滑出反引号，输入原文，再滑一次反引号结束。两枚反引号之间的数字和空格直接写入组词区。闭合后按空格或点候选即可上屏，反引号会去掉。按回车会保留整串原始输入，包括反引号。

### 本分支功能

- 在「设置 → 主题」按分类浏览配色。新增磷光终端、极简石墨和雾蓝亚克力：[键盘实拍对比](doc/keyboard-themes.png)。亚克力主题使用半透明色层。
- 拼音输入由 WowType v0.7.16 Rust 引擎配合完整雾凇词库、补充字表和词级语言模型，提供整句候选、纠错、模糊音和本地学习；注音输入保留原有实现。
- 拼音预装《诗经》305 篇正文，按分句和带标点的整句收录，每条至少四个汉字。输入全拼即可选中原句，例如 `guanguanjujiuzaihezhizhou` →「关关雎鸠，在河之洲。」。常用软件名支持原名拼写或中文全拼，例如 `chatgpt` → ChatGPT，`claudecode` → Claude Code，`tongyiqianwen` → 通义千问。
- 在拼音布局上，从 `x` 向左上滑输入 `「`，向右下滑输入 `」`；点按仍输入 `x`。
- 拼音布局中，向左上滑动 `c`、`v`、`l` 分别输入「。」「，」「、」。拼音和注音布局中，向左上滑动 Ctrl 打开希腊字母与数学符号面板。
- 软键盘按下时键帽轻微下沉，松手后回弹。
- 软键盘输入拼音时，候选栏上方的气泡随文字宽度伸缩，不占键盘高度。上屏或清空后气泡消失。
- 拼音和注音布局在分体键盘上也保留候选栏。退格优先编辑当前拼音，拼音清空后可继续删除已上屏的文字。
- 英文软键盘直接输入字母和标点，候选栏隐藏。
- 拼音软键盘上的 Shift 和 Caps Lock 能在输入串中保留大写，仍可正常选中文候选。按回车即可按原样上屏字母。
- 内置中文词库；不同词库的数据来源说明见 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。
- 剪贴板默认持久保存最近 70 条文本，支持置顶和分段粘贴。

### Emoji 面板

默认布局下，从底行 `Fn` 键向左下角的笑脸滑动打开面板。面板沿用进入前的中文或英文键盘高度。软键盘与实体键盘的表情列数可分别设置。面板覆盖 Unicode Emoji 18.0 的 3,972 个标准条目。主栏显示常用、笑脸、手势、自然和食物，人物、旅行、活动、物品、符号和旗帜可从「更多」打开。

- 点按直接输入经典款。带角标的表情支持长按，随后点选肤色、性别、方向等变体。点「返回表情分类」可取消。
- 270 面旗帜各有独立的格子。选过的具体变体也可以在「常用」找到。
- 面板和独立的 Emoji 候选使用随包提供的 Noto Color Emoji 字体。普通文字和符号使用原有字体，上屏后的样式由接收应用决定。

在支持的应用中打开面板，默认选中该应用的原生表情分类，仍可通过主栏切换到通用 Emoji。内置 940 张离线静态预览。

| 应用 | 表情数 | 点按输入 |
| --- | ---: | --- |
| QQ | 254 | `U+0014` 加 Android 本地表情 ID 对应的码点 |
| 微信 | 110 | 半角方括号表情码，如 `[微笑]` |
| 抖音（含极速版） | 214 | 半角方括号表情码，如 `[酷拽]` |
| 哔哩哔哩（含全球版及 HD 版） | 362 | 半角方括号表情码，如 `[tv_doge]` |

接收应用决定表情码在当前输入场景中的显示方式。[表情资源来源](THIRD_PARTY_NOTICES.md)

### 文本密码键盘

文本密码框默认使用英文 QWERTY。顶行提供独立的 `1 2 3 4 5 6 7 8 9 0` 数字键，每个键只显示数字。底栏默认显示，提供空格、回车和右侧的收起按钮。在符号页点 `ABC` 可返回密码键盘。

### 实体键盘模式

连接 USB 或蓝牙键盘后，可在普通文本框中使用悬浮候选栏输入拼音。在 UKB 设置的「连接实体键盘时（含 scrcpy UHID）」中，默认选项为「实体键盘模式（悬浮拼音候选栏）」。候选栏悬浮在应用上方，应用输入框保持原位；候选栏宽度随候选文字变化。应用提供光标位置时，候选栏显示在光标下方，空间不足时移到上方。原有的「隐藏所有」和「显示所有」可继续选择。

中文模式空闲时，右下角显示半透明的「中」标志，点按会传给下方应用。有待确认的拼音时，标志让位给候选栏。英文模式下两者都隐藏，单按 Shift 可切回中文。

| 按键 | 功能 |
| --- | --- |
| 单按左 Shift 或右 Shift | 切换拼音和英文 |
| 空格、点击候选或按下候选前的数字 | 上屏当前页首选或对应候选 |
| ↑ / ↓ 或 Page Up / Page Down | 候选翻页 |
| ← / →、Backspace、Delete | 编辑输入中的拼音 |
| Esc / Enter | 取消当前拼音 / 上屏原始字母并保留大小写 |
| Ctrl + C 或 Alt + C | 复制选中的内容 |
| Ctrl + V 或 Alt + V | 粘贴本机剪贴板 |
| Shift + 字母，或 Caps Lock 后输入字母 | 在拼音输入串中写大写字母，仍可正常选中文候选 |
| `{` / `}` | 分别输入 `「` 和 `」` |
| 连按两次 `v` | 打开居中的半透明表情选择器 |
| `-` / `_` 和 `=` / `+` | 在表情选择器中切到上一个或下一个分类 |
| 方向键、Enter / 空格、Esc | 在表情选择器中移动选中项、确认输入或关闭 |

表情选择器分别给当前分类和选中的表情描边。应用内容可透过面板背景看到，面板外仍可操作原应用。中文模式自动转换逗号、句号等常用标点，U 拆字和 V 计算也可直接从实体键盘输入。密码、数字等非普通文本字段直接接收按键。

#### 通过 scrcpy 使用电脑键盘

在 UKB 中选用「实体键盘模式（悬浮拼音候选栏）」，然后用 UHID 模式启动 scrcpy（USB 和无线连接均可）。

```sh
scrcpy --keyboard=uhid
```

如果 Linux 上的电脑输入法拦截了 Ctrl 或 Alt 快捷键，可以让 scrcpy 使用 X11 并禁用窗口的输入法集成。

```sh
env SDL_VIDEO_DRIVER=x11 SDL_IM_MODULE=none XMODIFIERS=@im=none \
    scrcpy --keyboard=uhid
```

要将左 Alt + C / V 也传给 UKB，请在命令末尾加上 `--shortcut-mod=lsuper`。scrcpy 默认将左 Alt 用作自身的快捷键修饰键。[scrcpy 快捷键文档](https://github.com/Genymobile/scrcpy/blob/master/doc/shortcuts.md)

首次连接时，在 Android 的「实体键盘」设置中为 scrcpy 键盘选择与电脑匹配的布局。打开手机上的文本框并在 scrcpy 窗口内打字，即可使用上面的悬浮候选栏和快捷键。UHID 会让 Android 将电脑键盘识别为实体设备。参见 [scrcpy 键盘文档](https://github.com/Genymobile/scrcpy/blob/master/doc/keyboard.md#uhid)。

### I / U / V 模式

在拼音布局开始新的输入串时使用以下前缀：

- **I 上下文联想**：先输入并确认本句的前半段，在拼音空闲时按 `i`。软键盘和实体键盘都会优先按光标前的本句文字匹配词库中的长短语和《诗经》整句，只补上余下的部分，再列出本地语言模型的续词。点按候选、按候选数字或空格，将续词插到光标处。按 Enter 直接上屏字母 `i`，按退格或 Esc 关闭联想，继续打拼音也会退出联想。在句首按 `i` 时，回车仍可直接上屏字母。
- **智能补逗号**：在可补逗号的位置，按 `i` 后选择逗号候选即可插入。段落中的逗号样式由光标两侧的同一段文字决定。已有逗号且全是半角时，中英文都补半角 `,`。如果段落含有全角逗号、尚无逗号，或应用提供的文字不足以判断，则补全角 `，`。
- **U 拆字查字**：输入部件的拼音，如 `umumu` 可选“林”、`uriyue` 可选“明”、`uhuohuohuo` 可选“焱”。支持未输完时的补全和隔音符；部件同音时可能有多个字，完整匹配优先。此模式不包含笔画编码。
- **V 计算与数字转换**：`v1+2*3` 得到 `7`，`v123.45` 提供“壹佰贰拾叁元肆角伍分”、中文数字和原数字。支持括号、负号、小数及 `+ - * / % ^`（乘除也可用 `× ÷`）。未完成或无效的算式保留为原式，不产生伪造结果。
- 点击候选或空格上屏首选，V 模式也可按 `=` 上屏首选。V 模式的数字用于算式，不用于选词；U 模式保留数字选词。退格和方向键编辑输入，Esc 取消，Enter 按现有行为上屏原始输入串。
- U/V 结果不写入普通拼音学习记录；普通拼音中的 `v`（如 `nv`）仍表示 ü。

### 中文输入状态与构建

拼音已完全切换到 [WowType](https://github.com/Gloridust/WowType)，不再回退到旧 Java 拼音引擎。当前随包数据约含 93 万条词条/读音记录，每次最多返回 1000 个候选，支持扩展区汉字。拼音纠错默认开启，模糊音默认关闭，可在设置中调整。启动时会校验词库与模型，发现数据损坏时从 APK 恢复。覆盖安装和修复数据均保留本地学习历史。

2.7.0 已验证候选栏随文字伸缩、跟随光标及在屏幕底部翻到光标上方，以及中英文布局切换 Emoji 时的高度。2.4.0 的模拟器验证覆盖实体键盘的复制、粘贴、角引号和悬浮表情选择，以及远端文本下载和本地剪贴板回退。此前还验证了通用 Emoji 字形和变体、四个平台在测试输入框中的原生表情分类和短码提交，以及文本密码键盘。拼音的候选、整句、纠错、部分选词、退格、数据更新及精确匹配的验证结果见[移植与验证报告](doc/WOWTYPE_PORTING_REPORT.md)。载入完整拼音数据后，进程在 x86_64 模拟器中的 PSS 约为 458 MiB。整体输入质量仍待与上游做系统对比，内存、首次加载和分段组词学习仍有优化空间。

构建需要 Android SDK/NDK、Java、Python 3 和 Rust stable（rustup）。首次构建会下载固定版本的雾凇词库和语言模型，并校验模型 SHA-256；后续复用本地缓存。运行 `./gradlew assembleDebug` 构建调试版，或运行 `./gradlew assembleRelease` 构建发行版。签名配置及测试步骤见 [CONTRIBUTING.md](CONTRIBUTING.md#building-the-wowtype-pinyin-engine)。

从 **UKB Aster · Build 001** 起，每代按英文字母顺序选花名。每个新编号构建在 [build.gradle.kts](build.gradle.kts) 中递增 `buildNumber`，跨代不重置。`versionName` 自动生成为 `Aster-001` 这样的名称，`versionCode` 单独递增并高于此前发出的安装包。正式版和调试版从同一提交构建，核对两包版本与签名后，用 `v<versionName>` 标签发布并上传两份 APK。详见[发布步骤](CONTRIBUTING.md#releasing-this-fork)。

### 上游署名与许可证

本项目基于 Jules Aguillon 及贡献者开发的 Unexpected Keyboard。保留了上游版权声明和 [`LICENSE`](LICENSE) 文件。本分支与上游采用相同的 GNU 通用公共许可证第 3 版（GPL-3.0），本分支的修改也按该许可证发布。内置词库、字体和其他第三方组件可能有各自的许可条件，请同时参阅对应的许可文件和说明。

## English

This is a fork of [Unexpected Keyboard](https://github.com/bqv/Unexpected-Keyboard), the lightweight Android keyboard started by [Jules Aguillon (@Julow)](https://github.com/Julow). It retains the upstream keyboard and adds Chinese input, customizable keycaps and local clipboard history.

### Download and install

[Download the latest release](https://github.com/limnop/ukb-chinese-input/releases/latest) · [Aster-006 release notes](https://github.com/limnop/ukb-chinese-input/releases/tag/vAster-006) · [All releases](https://github.com/limnop/ukb-chinese-input/releases)

The keyboard supports Android 5.0 and later. Use the release APK for daily typing.

| Aster-006 download | Use | Android application ID |
| --- | --- | --- |
| [Release APK](https://github.com/limnop/ukb-chinese-input/releases/download/vAster-006/ukb-chinese-input-Aster-006-release.apk) | Upgrades earlier versions signed with the same key | `juloo.keyboard2` |
| [Debug APK](https://github.com/limnop/ukb-chinese-input/releases/download/vAster-006/ukb-chinese-input-Aster-006-debug.apk) | For testing alongside the release build | `juloo.keyboard2.debug` |

Open the app to enable and select the keyboard. Fresh installs include US QWERTY and Pinyin. Swipe up on Space to switch between them. Upgrades keep existing layouts. Add Pinyin or Zhuyin under Settings → Layouts as needed.

### UKB Aster · Build 006

- **Panel height (006)** keeps the controls in the emoji and clipboard panels one row tall.
- **Mixed Chinese and English (005)** lets you type `nihaoAIzhongguo` in Pinyin and press Space for 你好AI中国. Use backticks for arbitrary text. See [mixed input examples](#mixed-chinese-and-english).
- **Swipe protection (004)** is on at 50% under Settings → Pinyin input. It filters small drags on letter keys during rapid or overlapping taps. Pause for 350 ms to restore the usual swipe distance or set strength to zero to disable it. English layouts, Space and Backspace gestures are unchanged.
- **Sound and vibration (003)** has separate controls for volume (45%), strength (60%) and duration (20 ms). Optional adaptive vibration shortens pulses during fast typing and reduces their strength on supported devices. It is off by default.
- Build 002 removes upstream dictionaries, downloads, and the Internet and boot broadcast permissions. Chinese candidates still work offline. English and other layouts remain available for direct typing.
- **Default layout (001)** includes a plain number row. In portrait mode, the keys occupy 25% of the screen height by default.
- Keep typing after punctuation in Pinyin. For example, compose `nihao，shijie` and select 「你好，世界」 together or choose each segment separately.
- Try themes while typing. Monet supports system, preset and custom colors. Apply patterns or images to all keys, a group or an individual key. These overrides survive theme changes.
- Paste the [example manifest](doc/aster-example.toml) into Settings → Settings manifest and review changes before applying. Unspecified settings stay unchanged.

[Aster-001 release notes](https://github.com/limnop/ukb-chinese-input/releases/tag/vAster-001) · [2.8.0 release notes](doc/releases/v2.8.0.md) · [2.7.0 release notes](doc/releases/v2.7.0.md) · [Performance plan](doc/performance.md)

### Mixed Chinese and English

In the Pinyin layout or Chinese mode on a physical keyboard, type Pinyin around common English words or runs of two or more capital letters. Matching uses a small offline list. You can still choose a Chinese reading if automatic matching guesses wrong. Lowercase `ai` stays Pinyin and standalone shortcuts such as `chatgpt` still offer ChatGPT first.

| Type | First candidate |
|---|---|
| `nihaoGitHub` | 你好GitHub |
| `nihaohello` | 你好hello |
| `nihaoAIzhongguo` | 你好AI中国 |
| `` nihao，`Test v2.0` `` | 你好，Test v2.0 |

For arbitrary names, versions or phrases, swipe up-right from `a` to insert a backtick before and after the text. Inside the pair, digits and spaces are literal. After closing the pair, press Space or tap a candidate to commit without the backticks. Enter commits the raw input including the backticks.

### Features in this fork

- Browse themes by category under Settings → Theme. The three added themes are Phosphor Terminal, Graphite Minimal, and Frosted Acrylic. The acrylic theme uses translucent layers. [See the theme screenshots](doc/keyboard-themes.png).
- WowType v0.7.16 Rust pinyin decoding with the full rime-ice lexicon, supplementary characters and word language model, offering sentence candidates, typo correction, fuzzy pinyin, and local learning. Zhuyin retains its existing implementation.
- Pinyin includes the complete text of the 305 Shijing poems in entries of at least four Han characters. Type the full pinyin to select a clause or punctuated sentence. Bundled software names also match their full spelling or Chinese pinyin, such as `chatgpt` for ChatGPT and `claudecode` for Claude Code.
- On the pinyin layout, swipe up-left from `x` for `「` and down-right for `」`. Tap the key for `x`.
- Swipe up-left on `c`, `v`, or `l` in pinyin to type `。`, `，`, or `、`, respectively. Swipe up-left on Ctrl in pinyin or Zhuyin to open Greek letters and math symbols.
- On-screen keys dip on touch and spring back on release.
- On the soft keyboard, a bubble above the candidates fits the pinyin text without changing keyboard height. It disappears when you commit or clear the composition.
- Split layouts keep the candidate bar for pinyin and Zhuyin. Backspace edits the pinyin composition before deleting committed text.
- The English on-screen keyboard enters letters and punctuation directly and hides the candidate bar.
- Shift and Caps Lock preserve uppercase letters in the on-screen pinyin composition while keeping Chinese candidates available. Press Enter to commit the letters as typed.
- A bundled Chinese word dictionary. See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for the separate dictionary sources.
- Clipboard history keeps the latest 70 text entries by default. Pin entries or paste individual segments.

### Emoji panel

On the default layout, swipe down-left from `Fn` toward the smiley face. The panel keeps the height of the Chinese or English keyboard you opened it from. You can set the emoji column count separately for on-screen and physical keyboards. The panel includes all 3,972 standard Unicode Emoji 18.0 entries. The main bar shows frequently used emoji, smileys, gestures, nature and food. Open **More** for people, travel, activities, objects, symbols and flags. Tap to enter the default form. Hold a marked emoji to choose a skin tone, gender, direction, or other available variant. The panel and standalone emoji candidates use the bundled Noto Color Emoji font.

In supported apps, the panel opens to the app's native emoji category. The main bar still lets you switch to standard Unicode emoji. The keyboard bundles 940 static previews for offline use.

| App | Emoji | Inserted text |
| --- | ---: | --- |
| QQ | 254 | `U+0014` followed by the code point for the Android local face ID |
| WeChat | 110 | An ASCII-bracketed code such as `[微笑]` |
| Douyin (including Lite) | 214 | An ASCII-bracketed code such as `[酷拽]` |
| Bilibili (including the global and HD versions) | 362 | An ASCII-bracketed code such as `[tv_doge]` |

The receiving app and input field determine how these codes render. [Emoji asset sources](THIRD_PARTY_NOTICES.md)

### Text password keyboard

Text password fields open with English QWERTY. The top row contains ten dedicated digit keys from 1 through 0, with no secondary symbols. The bottom row is visible by default and includes Space, Enter and a hide button on the right. Tap `ABC` on the symbol layout to return to the password keyboard.

### Physical keyboard mode

USB and Bluetooth keyboards can compose pinyin in text fields using a floating candidate bar. In UKB settings, **Typing → Physical keyboard behavior (including scrcpy UHID)** defaults to **Physical keyboard mode (floating pinyin candidates)**. **Hide everything** and **Show everything** are also available.

The bar floats over the editor without resizing it. The bar fits the current candidates. When the editor reports a caret position, the bar appears below it and flips above when space is tight. In Chinese mode, the translucent `中` badge in the bottom-right corner lets taps pass through to the app. The candidate bar replaces it while composing. English mode hides the badge and bar.

| Key or action | Behavior |
| --- | --- |
| Tap either Shift key by itself | Switch between pinyin and English |
| Space, tap a candidate, or press its displayed number | Commit the first or selected candidate on the current page |
| Up / Down or Page Up / Page Down | Page through candidates |
| Left / Right, Backspace, Delete | Edit the composition |
| Esc / Enter | Cancel the composition / commit the raw letters with their original case |
| Ctrl + C or Alt + C | Copy the selection |
| Ctrl + V or Alt + V | Paste from the local clipboard |
| Shift + letter, or letters with Caps Lock on | Enter uppercase letters in the pinyin composition and keep Chinese candidates available |
| `{` / `}` | Type 「 and 」 |
| Press `v` twice in a row | Open the centered, translucent emoji picker |
| `-` / `_` and `=` / `+` | Move to the previous or next emoji category |
| Arrow keys, Enter / Space, Esc | Move the emoji selection, insert it, or dismiss the picker |

The picker outlines the active category and the selected emoji separately. The app is visible through the panel and remains interactive outside it. Chinese mode converts common punctuation and supports U component lookup and V calculations. Password and numeric fields receive keys directly.

#### Using scrcpy

Start scrcpy with `scrcpy --keyboard=uhid` over USB or wirelessly. On first connection, choose a layout for the scrcpy keyboard in Android’s physical keyboard settings that matches your computer’s layout. Focus a text field and type in the scrcpy window. UHID presents the computer keyboard to Android as a physical device. [scrcpy keyboard guide](https://github.com/Genymobile/scrcpy/blob/master/doc/keyboard.md#uhid).

If your Linux desktop input method intercepts Ctrl or Alt shortcuts, launch scrcpy with X11 and disable input method integration for its window.

```sh
env SDL_VIDEO_DRIVER=x11 SDL_IM_MODULE=none XMODIFIERS=@im=none \
    scrcpy --keyboard=uhid
```

Append `--shortcut-mod=lsuper` to pass Left Alt + C / V through to UKB. By default, scrcpy reserves Left Alt for its own shortcuts. [scrcpy shortcut guide](https://github.com/Genymobile/scrcpy/blob/master/doc/shortcuts.md)

### I / U / V modes

After committing part of a sentence, press `i` with no active pinyin composition. The keyboard first offers the remaining text of matching dictionary phrases and Shijing sentences, followed by next-word suggestions from the on-device language model. On the on-screen or physical keyboard, tap a candidate, press its number, or press Space to insert the continuation at the caret. Enter commits the literal letter `i`. Backspace and Esc dismiss the suggestions. Typing pinyin also exits prediction mode. At the start of a sentence, you can still press Enter to commit the letter.

When a comma can be inserted at the caret, press `i` and select the comma candidate. The keyboard checks the current paragraph on both sides of the caret. If it contains at least one comma and all its commas are half-width, the candidate is `,` in both Chinese and English text. Use `，` by default when the paragraph contains a full-width comma, has no commas, or the app supplies too little text to determine the style.

Start a new composition on the Pinyin layout with `u` for component-pinyin
lookup (`umumu` → choose 林, `uriyue` → 明), or `v` for calculations
(`v1+2*3` → 7) and Chinese number/currency conversion (`v123.45`). U mode
supports completion and apostrophe separators, but not stroke codes. Homophone
components can produce multiple characters; exact readings rank before completions.

Tap a candidate or press Space to commit; `=` also commits the first V-mode
candidate. Digits enter numbers in V mode and select candidates in U mode.
Backspace and arrows edit, Esc cancels, and Enter commits the raw input.
Neither mode trains the pinyin dictionary. The `v` in ordinary pinyin such as
`nv` continues to represent ü. Invalid or unfinished expressions remain literal.

### Chinese input status and builds

Pinyin now uses [WowType](https://github.com/Gloridust/WowType) exclusively, with no fallback to the former Java decoder. Bundled data contains approximately 930,000 word/reading entries, with up to 1,000 candidates per query and support for supplementary Han characters. Typo correction defaults to on and fuzzy pinyin to off; both are configurable. Startup verifies the extracted dictionary and model, restores damaged files from the APK, and preserves local learning history.

Emulator checks for 2.7.0 covered content-based candidate widths, placement below and above the caret, and emoji panel height in Chinese and English layouts. Checks for 2.4.0 covered physical-keyboard copy, paste, corner quotes, and the floating emoji picker, including remote text downloads and local clipboard fallback. Earlier checks covered Unicode emoji rendering and variants, native emoji categories and code insertion in test editors for all four apps, and the text password keyboard. The [porting and validation report](doc/WOWTYPE_PORTING_REPORT.md) covers pinyin candidates, sentences, typo correction, partial selection, backspace, data upgrades and exact matches. With the full pinyin data loaded, process PSS was about 458 MiB on the x86_64 emulator. A systematic comparison with upstream is pending. Memory use, initial loading and learning phrases across partial selections still need work.

Builds require the Android SDK/NDK, Java, Python 3 and stable Rust via rustup. The first build downloads pinned dictionary/model inputs and verifies the model SHA-256; later builds reuse the local cache. Run `./gradlew assembleDebug` for a debug build or `./gradlew assembleRelease` for a release build. See [CONTRIBUTING.md](CONTRIBUTING.md#building-the-wowtype-pinyin-engine) for signing and test instructions.

### Upstream credit and license

This project is derived from Unexpected Keyboard by Jules Aguillon and its contributors. The upstream copyright notices and [`LICENSE`](LICENSE) are retained. This fork uses the same GNU General Public License, version 3 (GPL-3.0), as upstream, and distributes its modifications under that license. Bundled dictionaries, fonts, and other third-party components may have separate license terms; see their accompanying notices and documentation.

---

⚠️ Google wants to kill the open-source Android community.

See [keepandroidopen.org](https://keepandroidopen.org/) and the [F-Droid blog](https://f-droid.org/en/2025/09/29/google-developer-registration-decree.html).

---

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png"
     alt="Get it on F-Droid"
     height="80">](https://f-droid.org/packages/juloo.keyboard2/)
[<img src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png"
     alt="Get it on Google Play"
     height="80">](https://play.google.com/store/apps/details?id=juloo.keyboard2)

Lightweight and privacy-conscious virtual keyboard for Android.

https://github.com/Julow/Unexpected-Keyboard/assets/2310568/28f8f6fe-ac13-46f3-8c5e-d62443e16d0d

The main feature is that you can type more characters by swiping the keys towards the corners.

This application was originally designed for programmers using Termux.
Now perfect for everyday use.

This application contains no ads and is open source.

Usage: to apply the symbols located in the corners of each key, slide your finger in the direction of the symbols. For example, the Settings are opened by sliding in the left down corner.

| <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Screenshot-1" /> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" alt="Screenshot-2"/> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" alt="Screenshot-3"/> |
| --- | --- | --- |
| <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" alt="Screenshot-4" /> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" alt="Screenshot-5" /> | <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" alt="Screenshot-6" /> |

## Help translate the application

Improve the application translations [using Weblate](https://hosted.weblate.org/engage/unexpected-keyboard/).

[<img src="https://hosted.weblate.org/widget/unexpected-keyboard/multi-auto.svg" alt="État de la traduction" />](https://hosted.weblate.org/engage/unexpected-keyboard/)

## Contributing

For instructions on building the application, see
[Contributing](CONTRIBUTING.md).

## Acknowledgement

The [NLnet foundation](https://nlnet.nl/) funded the work on the spell checking feature.
