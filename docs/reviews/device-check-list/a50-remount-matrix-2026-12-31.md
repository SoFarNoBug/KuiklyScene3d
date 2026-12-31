# A50 全模式冒烟（remount 修复后）· 2026-12-31

设备：SM-A505F · APK 强制 clean 重装后

根因：Demo `key(mode/model/load)` 在原生拆 Surface → 闪一下后黑屏。现 `surfaceRemountKey`：Android/iOS/Ohos=`Unit`，仅 H5 随状态变。

| 页 | 模式 | 结果 | scene luma 约 |
|---|---|---|---|
| Lights | Dir CSM + Shadows ON | PASS | ~56 |
| Lights | Spot | PASS | ~56 |
| Lights | Point | PASS | ~51 |
| Lights | Shadows OFF（Point） | PASS | ~51 |
| Models | SittingBox | PASS | ~45 |
| Models | Tokyo 0.8s（清场） | 暗闪正常 | ~14 |
| Models | Tokyo ≥3s | PASS 稳住 | ~110 |
| Perf | S1 9 | PASS | ~27 |
| Perf | S1 36 ≥2s | PASS 稳住 | ~39 |

进程未死；无 SIGSEGV / RENDER_FAILED。截图：`docs/reviews/device-check-list/a50-shots/`。

漏测教训：每次修完只看「默认态」不够；必须点完所有 chip，且 `installDebug` 若 199 UP-TO-DATE 要 `--rerun-tasks` / clean 再验真机。
