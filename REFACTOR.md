# Root 精简版重构清单

目标结构：`root/` `acp/` `phone/` `overlay/` `media/` `update/` `ui/chat/` `ui/settings/`

每一步都要能编译、能在真机上跑，再做下一步。

1. 加入 `root/RootShell.kt`，应用 `permissions.patch`。
2. 把一次性 `su -c` 调用迁到 `RootShell.run`（AgyCliManager、AcpClient、SubagentInspector、AgyEngineService、DevicePermissionHelper）。长驻进程用 `start`。PhoneControlServer 的常驻 su 管道暂时保留。
3. 删除普通模式：`ExecutionMode.NORMAL` 及其分支。浮窗和手机操控仍依赖无障碍的部分要保留。
4. 拆分 `MainViewModel`：会话、设置、更新。
5. 拆分 `ChatComponents`、`SettingsScreen`。
6. 修复 `/url` 协议限制、空 SHA-512、API Key 明文存储。
