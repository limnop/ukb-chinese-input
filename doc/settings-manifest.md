# UKB 设置清单 v1

[可复制示例](aster-example.toml)包含 Aster 初始布局、反馈和竖屏尺寸。打开「设置 → 设置清单」，粘贴文本，点击「检查改动」。核对差异后点「应用」，也可取消返回编辑。

Build 002 已移除旧词典选项。导入旧清单前，请删除 `[typing]` 下的 `suggestions` 项。

## 写法

采用 TOML 的受限子集。首个有效行必须是 `version = 1`，它只标记清单格式。其后用单独一行的分组标题，每行写一个 `键 = 值`。允许空行和双引号外的 `#` 注释。标识符与枚举区分大小写。

- 布尔值为 `true` 或 `false`。整数使用十进制，无引号、符号、前导零或单位。
- 字符串使用英文双引号。仅布局列表使用单行字符串数组。禁止转义、尾逗号、多行值、嵌套表及表达式。
- 至少填写一个设置。重复分组、重复键、未知项、错误类型或越界值会使整份清单无效。报告首个错误的行号，修改后可再次检查。
- 仅生成已列出设置的变更计划。省略的设置保持原样。布局数组整体替换原列表。不能指定内部配置版本、文件路径、任意偏好键或脚本。

## 支持的选项

| 分组 | 键 | 允许值 |
|---|---|---|
| `[layout]` | `layouts` | 非空、不重复的内置布局 ID 数组，按顺序排列。可用 `system`，不可用 `custom`。见 [pref_layout_values](../res/values/layouts.xml) |
| | `number_row` | `"no_number_row"`、`"no_symbols"`、`"symbols"` |
| | `split` | `"wide"`、`"landscape"`、`"never"` |
| | `numpad` | `"never"`、`"landscape"`、`"always"` |
| `[keys]` | `alt`、`arrows_center` | 布尔值。后者控制方向键中心的 Compose 键 |
| `[typing]` | `auto_capitalization`、`pinyin_fuzzy`、`pinyin_typo_correction`、`pinyin_swipe_guard` | 布尔值 |
| | `pinyin_swipe_strength` | 0–100，默认 50。设为 0 或关闭防误触开关即可恢复原有滑动距离 |
| | `physical_keyboard` | `"compose"`、`"hide"`、`"show"` |
| `[feedback]` | `sound`、`custom_vibration`、`linear` | 布尔值。硬件轻触仅在自定义振动开启、设备支持、强度 60%、时长 20 ms 且动态振动关闭时使用 |
| | `volume` | 按键音量 0–100，默认 45，0 静音 |
| | `adaptive` | 布尔值，默认关闭。开启后连续快打会缩短振动，并在支持振幅控制的设备上减弱力度 |
| | `strength` | 0–100，默认 60，0 关闭自定义振动。无振幅控制时非零值使用设备默认力度 |
| | `duration_ms` | 0–100，0 关闭自定义振动输出 |
| `[appearance]` | `theme` | [pref_theme_values](../res/values/arrays.xml) 中的主题 ID，不含分组标题 |
| | `monet_seed` | `"#RRGGBB"` 或 `"system"`，仅在莫奈主题下可见，不自动更换主题 |
| | `height_portrait`、`height_portrait_unfolded` | 百分比，分别为 10–100、10–50 |
| | `height_landscape`、`height_landscape_unfolded` | 百分比，20–65 |
| | `margin_bottom_portrait`、`margin_bottom_portrait_unfolded`、`margin_bottom_landscape_unfolded` | 0–250 dp |
| | `margin_bottom_landscape` | 0–120 dp |

## 实现说明

用 `new SettingsManifest(resources).parse(text)` 获取按输入顺序排列的只读映射。捕获 `SettingsManifest.Invalid`，用 `line` 定位并展示错误。除 `layouts` 为有序 ID 列表外，结果使用偏好存储对应的键和类型。布局应通过 LayoutsPreference 的序列化器保存，处理 system 与切换索引越界。先校验全量及展示差异，再统一应用，兼顾普通与设备保护偏好。
