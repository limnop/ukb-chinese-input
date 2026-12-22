# Aster 性能优化计划

下一阶段先建立可复现的性能基线，再根据测量结果安排优化顺序。基线代码为 `a664f66`。以下是计划，尚未形成跑分结果。

| 场景 | 测量内容 | 回归检查 |
| --- | --- | --- |
| 首次唤起、再次唤起、首次切换拼音 | 请求到键盘可交互、首批候选出现的时间 | 首键无丢失，词库就绪后候选更新 |
| 连续拼音、带标点长句、退格与移动光标 | 按键到候选可见的 P50、P95，解码耗时和主线程阻塞 | 相同词库与学习状态下比较候选顺序和上屏结果 |
| 纯色、纹理、逐键图片、连续换肤 | 帧耗时、慢帧、每次交互的内存分配 | 试打内容、焦点、花纹优先级保持一致 |
| 词库载入、反复打开与收起键盘、后台驻留 | 进程 PSS、Java 与原生堆、图片缓存峰值及回落 | 检查旧视图、位图和词库实例是否持续累积 |

## 执行顺序

1. 固定设备、系统、构建类型、词库、测试文本及温度条件。冷启动和热启动分别测量，模拟器与真机结果分开记录。只使用合成测试文本。
2. 记录基线与采样次数，用 Perfetto、帧统计和内存快照定位耗时或分配集中的路径。不同词库加载状态下的历史 PSS 数字不能直接比较。
3. 依据实测瓶颈确定目标，每次只改变一个主要变量，保留前后对照和复现步骤。
4. 复跑输入、切换与内存场景，执行 Debug 和 Release 单元测试。报告性能变化、功能回归和仍未验证的设备。

## English

The next milestone focuses on performance. Establish a reproducible baseline at `a664f66` for startup, Pinyin candidate latency, rendering and memory. Separate cold and warm runs, emulator and device measurements, and dictionary states. Profile first, then compare each change against the same workload and rerun functional tests.
