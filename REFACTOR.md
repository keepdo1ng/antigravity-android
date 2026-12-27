# Root 精简版重构清单

目标结构：`root/` `acp/` `phone/` `overlay/` `media/` `update/` `ui/chat/` `ui/settings/`

每一步都要能编译、能在真机上跑，再做下一步。

1. [x] 加入 `root/RootShell.kt`（协程版 `run` + 阻塞版 `exec` + 长驻 `start`）。
2. [x] 一次性 `su -c` 调用迁到 `RootShell`（AgyCliManager、AcpClient、SubagentInspector、AgyEngineService、DevicePermissionHelper）；三份重复的 `shellEscape` 收敛为 `RootShell.quote`；修复 `pkill -f` 命中自身命令行的问题。
   剩余：`PhoneControlServer` 常驻 su 管道（需整体改造）。
3. [ ] 删除普通模式：`ExecutionMode.NORMAL` 及其分支（约 110 处引用，需先有编译环境）。
4. [ ] 拆分 `MainViewModel`（4.7k 行）：会话、设置、更新。
5. [ ] 拆分 `ChatComponents`（5.8k 行）、`SettingsScreen`（4.3k 行）、`MainScreen`（3.2k 行）。
6. [ ] 修复 `/url` 协议限制、空 SHA-512、API Key 明文存储。

## 启动性能
- [x] 加入 `baseline-prof.txt` + `profileinstaller`（参考 com.coolapk.lite：仅 androidx.core + profileinstaller + baseline.prof，单 dex、无 Compose）。

## 省电
- [x] 唤醒锁改为任务期间持有：Java `PARTIAL_WAKE_LOCK` 与内核 `agy_app_root` 都随 `liveRunning` 获取/释放，带 30 分钟超时兜底；不再在服务创建 / ACP 启动时常驻持锁。
