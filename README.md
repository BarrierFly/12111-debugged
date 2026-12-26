# debugging-12111

Minecraft **1.21.11**（Fabric，Yarn `1.21.11+build.6`）的客户端调试整合 mod（mod id `debugging-12111`）。
目前已整合以下 7 个已有调试 mod 的功能，并新增物品栏槽位点击/取放高亮与不一致警告、前进状态中断提示，以及三个针对第三方 mod 的可选功能（Litematica 轻松放置切换原因提示、ViaFabric auto 模式版本不符诊断、ViaFabric auto 模式检测未完成时等待检测），统一到一份 JSON 配置（可选 Mod Menu / Cloth Config 图形界面）：

| 功能 | 原项目 | 包名（保持原样） | 开关字段 |
| --- | --- | --- | --- |
| 实体/粒子渲染防护与资源重载审计 | `entity-render-debugger` | `me.zcode.entity_render_debugger` | `entityRenderDebugger.enabled` |
| 单人实体同步调试 + `/entitysyncdebug` | `entity-sync-debug` | `peoplecanfly.entitysyncdebug` | `entitySyncDebug.enabled` |
| 阻止对已停止整合服务器的请求 | `prevent-request-for-stopped-server` | `peoplecanfly.preventrequestforstoppedserver` | `preventRequestForStoppedServer.enabled` |
| 资源包着色器/后处理回退 | `shader-fallback` | `dev.opencode.shaderfallback`（mixin 包 `net.minecraft.client.gl`） | `shaderFallback.enabled` |
| OpenGL 错误聊天提示 | `gl-error-chat`（由 Mojmap 翻译为 Yarn） | `dev.glerrorchat` | `glErrorChat.enabled` |
| 过程详情（资源重载/世界保存/Xaero 加载详情 + 文本管线自检） | `process-details`（由 Mojmap 翻译为 Yarn） | `dev.processdetails` | `processDetails.enabled`（子开关 `reloadDetails` / `worldSaveDetails` / `xaeroDetails`） |
| 烟花使用监控（仅客户端观察生效；服务端来源检测按 1.1.1 关闭） | `firework-use-monitor`（由 Mojmap 翻译为 Yarn） | `com.fireworkmonitor` | `fireworkUseMonitor.enabled`（`mode` 保留字段，当前不影响客户端观察） |
| 物品栏槽位点击/取放高亮与不一致警告（新增） | 本 mod 新增 | `people.fly.client.slotdebug` | `slotClickDebug.enabled`（`yellowColor` / `greenColor` / `highlightDurationMs` / `warnOnMismatch`） |
| 前进状态中断提示（新增） | 本 mod 新增 | `people.fly.client.forwardstate` | `forwardStateNotify.enabled`（`chatMessage` / `logReason`） |
| Litematica 进入轻松放置模式时提示切换来源（可选，第三方集成） | 本 mod 新增 | `people.fly.client.litematicaeasyplace` | `litematicaEasyPlaceNotify.enabled`（`chatMessage` / `logReason`） |
| ViaFabric auto 模式版本不符时显示检测结果与决定依据（可选，第三方集成） | 本 mod 新增 | `people.fly.client.viafabricaoutodebug` | `viaFabricAutoDebug.enabled`（`appendToDisconnectScreen` / `chatMessage` / `logMessage` / `decisionTtlSeconds`） |
| ViaFabric auto 模式检测未完成时在连接界面提示并等待检测完成（可选，第三方集成） | 本 mod 新增 | `people.fly.client.viafabricautowait` | `viaFabricAutoWait.enabled`（`timeoutSeconds`） |
| 断线调试详情（断线页面显示断开信号与耗时） | 无（新增） | `people.fly.client.disconnectdebug` | `disconnectDebug.enabled` |

> 三个可选第三方集成功能（Litematica 轻松放置提示、ViaFabric auto 模式诊断与等待检测）仅在安装对应第三方 mod（Litematica + MaLiLib / ViaFabric + ViaVersion）时才会应用相关 mixin；未安装时插件会跳过这些 mixin，不影响其余功能。配置框架按便于扩展的方式设计（见下文）。

## 入口与集成方式

- `fabric.mod.json` 只登记统一的入口点：
  - `main`：`people.fly.OneTwoOneOneOneDebugged`（加载/创建统一配置、记录日志，并初始化 `FireworkUseMonitor`）
  - `client`：`people.fly.client.OneTwoOneOneOneDebuggedClient`（依次初始化 13 个功能模块）
  - `modmenu`：`people.fly.client.config.ModMenuIntegration`（可选，仅安装了 Mod Menu 时由 Mod Menu 加载）
- 各功能保留原有 package 与独立 mixin 配置，全部在 `fabric.mod.json` 的 `mixins` 数组中登记为 `client` 环境：
  - `entity_render_debugger.mixins.json`
  - `entity-sync-debug.client.mixins.json`
  - `prevent-request-for-stopped-server.client.mixins.json`
  - `shader_fallback.mixins.json`
  - `gl_error_chat.mixins.json`
  - `process-details.mixins.json`（mixin plugin `ProcessDetailsMixinPlugin` 按 Xaero's World Map 是否安装门控 `mixin/xaero/*`）
  - `firework_use_monitor.mixins.json`（**服务端来源检测按 `firework-use-monitor` 1.1.1 保持关闭**：`mixins` 数组为空，6 个服务端 common mixin 源码保留但不注册；`client` 中的两个客户端观察 mixin 仍启用，仅客户端观察生效）
  - `slot_click_debug.client.mixins.json`（`HandledScreenMixin` / `HandledScreenAccessor` / `CreativeInventoryScreenMixin` / `ClientPlayerInteractionManagerMixin`，全部位于 `client` 列表）
  - `forward_state_notify.client.mixins.json`（`KeyBindingMixin`，位于 `client` 列表，挂钩 `KeyBinding.setPressed(Z)` 的 HEAD 观察原版前进键绑定状态）
  - `litematica_easy_place.client.mixins.json`（mixin plugin `LitematicaEasyPlaceMixinPlugin` 仅在安装 `litematica` 且安装 `malilib` 时应用 `ConfigBooleanMixin`，目标为 `fi.dy.masa.malilib.config.options.ConfigBoolean`）
  - `viafabric_auto_debug.client.mixins.json`（mixin plugin `ViaFabricAutoDebugMixinPlugin`：`AbstractFabricVersionProviderMixin` / `ProtocolUtilsMixin` 在 `(viafabric || viafabric-mc12111)` 且 `viaversion` 已加载时应用，`ProtocolAutoDetectorMixin` 在 `viafabric-mc12111` 且 `viaversion` 已加载时应用，两个原版断开处理器 mixin `ClientLoginNetworkHandlerMixin` / `ClientCommonNetworkHandlerMixin` 在 `(viafabric || viafabric-mc12111)` 且 `viaversion` 已加载时应用）
  - `viafabric_auto_wait.client.mixins.json`（复用 `ViaFabricAutoDebugMixinPlugin`，在 `(viafabric || viafabric-mc12111)` 且 `viaversion` 已加载时应用原版 `ConnectScreenAccessor`，用于在连接界面读写 `ConnectScreen.status`）
  - `disconnect_debug.client.mixins.json`（`ClientConnectionSignalMixin` / `ClientConnectionAccessor` / `ClientConnectionTimingMixin` / `MinecraftClientTimingMixin` / `ClientCommonNetworkHandlerTimingMixin` / `ClientLoginNetworkHandlerDisconnectMixin` / `DisconnectedScreenMixin` / `ScreenAccessor`，全部位于 `client` 列表）
- 所有 mixin/事件处理器都会在运行时读取统一配置的 `enabled` 开关：关闭某功能后相关挂钩直接走原版逻辑（no-op），无需重启即可通过配置界面切换；`entity-sync-debug` 的命令在关闭时会提示功能已禁用。
- `gl-error-chat` 与新增的 `process-details`、`firework-use-monitor` 的 Java 代码均由 Mojmap 翻译为 Yarn 映射（mixin 注解目标已改为 Yarn 名称，由 Loom 重映射为 intermediary）；`gl-error-chat` 的 4 个 Java 文件保留了 LGPL-3.0 文件头；`shader-fallback` 的 `zh_cn.json` 已为正常的 UTF-8 中文。
- `process-details` 的可选 Xaero 集成通过 `modCompileOnly files("libs/xaeroworldmap-fabric-1.21.11-1.40.16.jar")` 与 `modCompileOnly files("libs/xaerolib-fabric-1.21.11-1.1.15.jar")` 编译；Xaero jar 为 All Rights Reserved，不入库、不打包进 jar，需自行放入 `libs/`（见“构建”）。

## 统一配置

配置文件路径：`<游戏目录>/config/debugging-12111.json`（通过 `FabricLoader.getInstance().getConfigDir()` 解析）。
首次启动会自动创建默认配置；加载时容错处理（无效 JSON 会备份为 `debugging-12111.json.corrupt` 并写入默认值，`null` 段会重建，负的冷却时间会被钳制为 0），保存时先写 `.tmp` 再原子替换。

默认配置结构：

```json
{
  "entityRenderDebugger": {
    "enabled": true,
    "chatReports": true,
    "logStackTraces": true,
    "writeReports": true,
    "atlasStitchFallback": true,
    "chatCooldownMs": 5000
  },
  "entitySyncDebug": {
    "enabled": true
  },
  "preventRequestForStoppedServer": {
    "enabled": true
  },
  "shaderFallback": {
    "enabled": true
  },
  "glErrorChat": {
    "enabled": true
  },
  "processDetails": {
    "enabled": true,
    "reloadDetails": true,
    "worldSaveDetails": true,
    "xaeroDetails": true
  },
  "fireworkUseMonitor": {
    "enabled": true,
    "mode": "QUIET"
  },
  "slotClickDebug": {
    "enabled": true,
    "yellowColor": "#FFFFFF00",
    "greenColor": "#FF00FF00",
    "highlightDurationMs": 100,
    "warnOnMismatch": true
  },
  "forwardStateNotify": {
    "enabled": true,
    "chatMessage": true,
    "logReason": true
  },
  "litematicaEasyPlaceNotify": {
    "enabled": true,
    "chatMessage": true,
    "logReason": true
  },
  "viaFabricAutoDebug": {
    "enabled": true,
    "appendToDisconnectScreen": true,
    "chatMessage": true,
    "logMessage": true,
    "decisionTtlSeconds": 120
  },
  "viaFabricAutoWait": {
    "enabled": true,
    "timeoutSeconds": 60
  },
  "disconnectDebug": {
    "enabled": true
  }
}
```

说明：

- 各集成功能原有的独立配置文件（如 `config/entity_render_debugger.json`）不再使用；`me.zcode.entity_render_debugger.DebugConfig`
  现在只是统一配置的读取门面，所有选项实时读取统一配置。
- `entity-render-debugger` 的详细报告仍写入 `<游戏目录>/entity_render_debugger/reports/`（保持原有行为，目录名未改）。
- 原有 `entity-sync-debug`、`prevent-request-for-stopped-server`、`shader-fallback`、`gl-error-chat` 没有独立配置文件，现在都增加了 `enabled` 开关。
- 新增段缺省时自动使用默认值；`processDetails` 的 `reloadDetails` / `worldSaveDetails` / `xaeroDetails` 分别控制资源重载详情、退出单人世界保存详情与 Xaero 世界地图加载详情（关闭后对应渲染/追踪逻辑 no-op；`xaeroDetails` 关闭时恢复 Xaero 原版加载界面）。
- `fireworkUseMonitor.mode` 字段保留以兼容旧配置（可选 `QUIET` / `NETWORK` / `ALL`，非法值归一化为 `QUIET`，原 `fireworkusemonitor.mode` 系统属性 / `FIREWORKUSEMONITOR_MODE` 环境变量仍可设置）；但按 `firework-use-monitor` 1.1.1 的设定，服务端来源检测已关闭（common mixin 不注册、源码保留），当前只有客户端观察生效，因此 `mode` 目前不影响任何行为。关闭 `enabled` 后客户端观察 no-op。
- `slotClickDebug` 为新增功能段：`enabled` 总开关；`yellowColor` / `greenColor` 为 `#AARRGGBB` 字符串（也接受 `#RRGGBB`、`0xAARRGGBB`、`0xRRGGBB` 和裸 6/8 位十六进制，非法值在 `normalize()` 时恢复为默认 `#FFFFFF00` / `#FF00FF00`）；`highlightDurationMs` 默认 `100`，加载时钳制到 `0..60000`；`warnOnMismatch` 默认 `true`。关闭 `enabled` 后不追踪、不绘制高亮、不警告。
- `forwardStateNotify` 为新增功能段：`enabled` 总开关（默认 `true`）；`chatMessage` 默认 `true`（聊天栏提示）；`logReason` 默认 `true`（写入日志）。开启后监听原版前进键绑定的“按下 → 未按下”变化：玩家松开前进键、界面打开（原版 `MinecraftClient.setScreen` 会调用 `KeyBinding.unpressAll()` 清除全部按键状态）或其他模组直接改动前进键都会提示，并显示中断瞬间当前正按下的所有键盘按键与鼠标按键；被方块或实体阻挡而无法前进不会改变前进键状态，因此不会触发。关闭 `enabled` 后不检测、不提示、不写日志。
- `litematicaEasyPlaceNotify` 为可选第三方集成段：`enabled` 总开关（默认 `true`）；`chatMessage` 默认 `true`（聊天栏提示）；`logReason` 默认 `true`（写入日志）。关闭 `enabled` 后完全不检测、不提示、不写日志。
- `viaFabricAutoDebug` 为可选第三方集成段：`enabled` 总开关（默认 `true`）；`appendToDisconnectScreen` 默认 `true`（追加到断开界面原因文本）；`chatMessage` 默认 `true`（聊天栏提示，断开时入队、下次进入世界后补发）；`logMessage` 默认 `true`（WARN 日志）；`decisionTtlSeconds` 默认 `120`，加载时钳制到 `5..3600`。关闭 `enabled` 后不采集决策、不输出诊断。
- `viaFabricAutoWait` 为可选第三方集成段：`enabled` 总开关（默认 `true`）；`timeoutSeconds` 默认 `60`，加载时钳制到 `1..300`。开启后在 ViaFabric auto 模式取服务端版本且检测尚未完成时，于连接界面显示等待提示并最多等待 `timeoutSeconds` 秒；关闭后恢复 ViaFabric 原逻辑（`getNow` 立即返回 `null`）。
- `disconnectDebug` 为新增功能段：`enabled` 总开关（默认 `true`）。开启后在原版断线页面显示两块调试信息：一是本次断连期间收到的所有断开信号（服务器 Disconnect/LoginDisconnect/ServerTransfer 包、通道失效、TCP RST、读取超时、通道关闭、传输/解码/数据包异常、客户端请求关闭连接等）。原版会跳过的数据包异常也会保留，进入断线页面后继续收到的信号会继续追加显示（绿色标注）；`channelInactive` 只能证明 Netty 通道失效，不能单独证明 TCP FIN 或 RST。二是从首个事件到进入断线页面期间各阶段的累计与相邻阶段耗时，进入断线页面首帧渲染后固定不再更新。仅在连接类型为登录/配置/游玩阶段（非服务器列表 ping）时记录。原版记录的断开原因不会改变。
- 修改 `debugging-12111.json` 后可在下次启动时生效；通过配置界面保存会立即更新内存中的配置并写入文件。

### 可选图形配置界面（Mod Menu + Cloth Config）

- 依赖声明为可选（`modCompileOnly`，不打包进 jar；`fabric.mod.json` 中只放在 `suggests`，不放在 `depends`）：
  - `me.shedaniel.cloth:cloth-config-fabric:21.11.152`
  - `com.terraformersmc:modmenu:17.0.1`
- 同时安装 Mod Menu 和 Cloth Config 时，可在 Mod Menu 中打开 `debugging-12111` 的配置界面，修改所有开关与参数并保存到 `config/debugging-12111.json`。
- 未安装 Cloth Config 时，Mod Menu 入口会显示一个说明界面而不是崩溃；未安装 Mod Menu 时不影响 mod 本身运行，直接编辑 JSON 即可。

### 为后续功能扩展配置

1. 在 `people.fly.config.DebuggedConfig` 中增加一个 public 字段（新功能段，继承 `FeatureConfig` 即可自带 `enabled`，或在段内添加带默认值的 public 参数）。
2. 在 `normalize()` 中补上 `null` 段的修复（如需要）。
3. 在 `people.fly.client.config.ClothConfigScreenFactory` 中按现有模式添加开关/输入项及对应的 lang key（`assets/debugging-12111/lang/en_us.json`、`zh_cn.json`）。
4. Gson 会为旧配置文件中缺失的字段自动填入默认值，未知字段会被忽略，无需迁移脚本。

## 各功能摘要

### 1. 实体渲染调试器（`me.zcode.entity_render_debugger`）

- 实体渲染防护：`EntityRenderManager` 的 `shouldRender` / `getAndUpdateRenderState` / `getLight` / 两个 `getRenderer` 重载；第一人称手臂（`HeldItemRenderer` / `PlayerEntityRenderer#renderRightArm`/`renderLeftArm`）；`EntityRendererFactories` 重载时逐个工厂捕获异常并审计缺失渲染器；世界/GUI/物品拾取粒子/刷怪笼的实体渲染调用点。
- 实体生成同步防护：`ClientPlayNetworkHandler#onEntitySpawn` 的 `createEntity` / `Entity#onSpawnPacket` / `ClientWorld#addEntity` 三步分别捕获异常并跳过出问题的实体，避免被 `PacketApplyBatcher` 断开连接。
- 粒子防护：粒子创建、tick、billboard 渲染、整批渲染、缺失 sprite set / null sprite 回退 missingno、粒子定义加载失败降级、粒子图集拼接失败时用 missingno-only 兜底图集（受 `atlasStitchFallback` 控制）。
- 资源重载审计：实体渲染器缺失审计、粒子 sprite 资源/定义/工厂审计、缓存 missingno sprite 刷新。
- 报告：聊天栏（可悬停查看堆栈）+ 日志 + `entity_render_debugger/reports/` 下的详细根因报告文件；相同报告按 `chatCooldownMs` 限流并统计被省略次数。

### 2. 实体同步调试（`peoplecanfly.entitysyncdebug`）

- 单人游戏中每 20 tick 对比服务端已开始追踪的实体（`EntityTrackerEntry#startTracking/stopTracking`）与客户端世界，宽限期后缺失的实体在聊天栏提示并写入详细日志，恢复时记录日志。
- `/entitysyncdebug counts` 与 `/entitysyncdebug counts dump` 客户端命令。
- 关闭 `entitySyncDebug.enabled` 后 mixin 不再记录追踪状态，检查器与命令直接跳过。

### 3. 阻止对已停止服务器的请求（`peoplecanfly.preventrequestforstoppedserver`）

- 跟踪整合服务器 `stop`/`shutdown` 生命周期，在服务器线程之外拦截 `ThreadExecutor` 的 `execute/send/submit/submitAndJoin`、`MinecraftServer#executeSync`、已停止时的 `IntegratedServer#stop`，以及已关闭 `PacketApplyBatcher` 的数据包；记录日志并显示一次 Toast。
- 关闭 `preventRequestForStoppedServer.enabled` 后所有拦截方法直接放行。

### 4. 着色器回退（`dev.opencode.shaderfallback`）

- 资源包着色器预处理失败（`#moj_import` 缺文件导致的 NPE）、编译失败或文件缺失时，从内置默认资源包读取原版着色器/后处理替换，避免整个资源重载失败；支持后处理管线回退并显示 Toast 提示。
- 关闭 `shaderFallback.enabled` 后所有回退、标记、报告逻辑不生效（`readSource` 直接按原版抛出异常）。

### 5. GL 错误聊天提示（`dev.glerrorchat`）

- 同时挂钩 `GlStateManager#_getError` 与原始 LWJGL `GL11.glGetError`（避免重复报告），把非零 GL 错误码、常量名、调用点与堆栈、线程/渲染线程、游戏状态、GL 设备信息打印到聊天栏（可点击复制完整报告）并写入日志；5 秒内同调用点同错误码合并为一行提醒。
- 已从 Mojmap 翻译为 Yarn；关闭 `glErrorChat.enabled` 后报告方法直接返回。

### 6. 过程详情（`dev.processdetails`，由 Mojmap 翻译为 Yarn）

- 资源重载详情：在原版加载界面（`SplashOverlay#renderProgressBar` TAIL）进度条下方绘制阶段/百分比/耗时、任务计数与等待中的 reloader；贴图集（`AtlasManager`）逐张拼接/GPU 上传进度；三个生物群系色表（草/树叶/枯叶）的队列、读取、应用阶段与资源包链；GPU 警告列表（`VideoWarningManager`）状态。对应 `processDetails.reloadDetails`。
- 文本管线自检：绘制详情前预编译 `pipeline/gui_text`（优先当前资源包栈、回退原版包），避免首次文本绘制因 shader 源缓存为空而失败，并输出 shader 诊断日志。
- 世界保存详情：退出单人世界时在“正在保存世界”界面（`MessageScreen#renderBackground` TAIL）显示总进度/耗时、当前维度与区块写入进度、当前关服等待阶段及服务端线程栈顶、守护线程列表与存活时长（首次采样记录日志）。对应 `processDetails.worldSaveDetails`。
- 可选 Xaero's World Map 详情：仅当安装 `xaeroworldmap` 时通过 `ProcessDetailsMixinPlugin` 应用 `mixin/xaero/*`，替换 Xaero 的加载界面为实时地图管线详情；步骤 30 秒不变时输出完整诊断日志。对应 `processDetails.xaeroDetails`（关闭时不取消原版 Xaero 加载界面）。
- 关闭 `processDetails.enabled` 后所有渲染、追踪、守护线程采样与 Xaero 追踪均 no-op。
- 原 lang 资源保留在 `assets/process-details/lang/en_us.json`、`zh_cn.json`（`process-details.*` 键名不变）。

### 7. 烟花使用监控（`com.fireworkmonitor`，由 Mojmap 翻译为 Yarn）

- **服务端来源检测按 `firework-use-monitor` 1.1.1 保持关闭**：1.1.1 明确“server detection disabled (mixins list emptied, sources kept), client observer kept, per user request after live testing”。因此本 mod 的 `firework_use_monitor.mixins.json` 中 `mixins` 数组为空，`CrossbowItemMixin`、`FireworkRocketEntityMixin`、`FireworkRocketItemMixin`、`ServerboundUseItemOnPacketMixin`、`ServerboundUseItemPacketMixin`、`SummonCommandMixin` 六个服务端 common mixin 的源码与 `FireworkUseMonitor` 服务端逻辑均保留但不启用；配置中的 `fireworkUseMonitor.mode` 字段也保留，但当前不影响客户端观察。
- 客户端观察：挂钩 `ClientPlayerInteractionManager#interactItem/interactBlock`，当本地玩家使用烟花火箭且调用栈不含物理输入锚点（鼠标右键 `Mouse#onMouseButton` / 使用键 `MinecraftClient#handleInputEvents`）时，视为程序化/模组触发，记录日志并在动作栏提示发起调用的模组栈帧。
- 关闭 `fireworkUseMonitor.enabled` 后客户端观察 no-op。

### 8. 物品栏槽位点击/取放高亮与不一致警告（`people.fly.client.slotdebug`，新增）

- 点击事件：所有 `HandledScreen`（玩家物品栏、箱子、创造模式物品栏等）中，鼠标左/右键在槽位上按下时记录点击事件（界面实例、槽位对象/索引、槽位屏幕坐标、`System.nanoTime()` 时间戳），并以黄色边框高亮该槽位 `highlightDurationMs`（默认 100ms，真实时间而非 tick）。
- 取放操作检测：仅在 `HandledScreen.mouseClicked/mouseDragged/mouseReleased` 的线程局部点击上下文内，通过 `ClientPlayerInteractionManager.clickSlot` 的 HEAD/RETURN 检测操作（创造模式物品栏覆写了 `onMouseClick` 且不走 `clickSlot`，由 `CreativeInventoryScreenMixin` 单独覆盖）。只接受 `PICKUP`、`QUICK_MOVE`、`QUICK_CRAFT`（stage 1/2）和 `PICKUP_ALL`，排除滚轮、`SWAP`（数字键/快捷栏按键）、`CLONE`（pick block）与 `THROW`；并比较操作前后的本地屏幕处理器快照（各槽位与光标物品堆），未实际搬运物品（如空手点击空槽位）不产生绿色高亮与警告。
- 首个操作槽位：普通点击/Shift/双击为本次点击流程中第一个实际改变物品的操作槽位；拖动批量操作（`QUICK_CRAFT`）在 `mouseDragged` 阶段按拖拽经过顺序记录第一个进入 `cursorDragSlots` 的槽位，在 `mouseReleased` 提交（stage 2 实际搬运物品）时以该槽位作为首格并记录操作事件时间，不会把 stage 0/2 的哨兵槽位 `-999` 或终点/最后经过的槽位当作首格。
- 绿色高亮：首个操作槽位以绿色边框高亮 `highlightDurationMs`；同一格同时有黄/绿高亮时先画黄色再画绿色，保证绿色可见。
- 不一致警告：点击槽位与首个操作槽位（索引或槽位对象不同）不一致时，在聊天栏输出警告（包含两个槽位的索引与界面坐标、两次事件的毫秒间隔，保留两位小数）并写入 `WARN` 日志；`warnOnMismatch=false` 可关闭警告（绿色高亮仍保留）。点击未触发实际取放操作时不警告、不产生绿色高亮；新点击替换旧会话，`HandledScreen.removed()`、界面切换、世界切换（客户端 tick 检查）时清理会话与高亮。
- 渲染：`HandledScreen.render` TAIL 使用 `DrawContext.drawStrokedRectangle` 按屏幕坐标（`screen.x + slot.x, screen.y + slot.y`）绘制 16×16 槽位边框（1px），过期/失效/非当前界面的高亮自动清理；颜色与时长读取 `slotClickDebug` 配置。
- 关闭 `slotClickDebug.enabled` 后不追踪、不绘制、不警告。

### 9. Litematica 轻松放置切换原因提示（`people.fly.client.litematicaeasyplace`，可选第三方集成，新增）

- 目标：Litematica 1.21.11（`litematica-sakura` 的 `origin/LTS/1.21.11`，mojmap，mod id `litematica`）的配置项 `fi.dy.masa.litematica.config.Configs$Generic.EASY_PLACE_MODE`（malilib `fi.dy.masa.malilib.config.options.ConfigBoolean`，默认 `false`）。
- 注入点：`ConfigBooleanMixin`（`@Mixin(targets = "fi.dy.masa.malilib.config.options.ConfigBoolean")`）在 `setBooleanValue(Z)V`、`setValueFromString(Ljava/lang/String;)V`、`setValueFromJsonElement(Lcom/google/gson/JsonElement;)V` 的 `HEAD` / `RETURN` 调用 `LitematicaEasyPlaceNotifier`，仅处理与 `Configs.Generic.EASY_PLACE_MODE` 同一实例（先按名称 `"easyPlaceMode"` 过滤，再用反射比较静态字段身份）且值由 `false` 变为 `true` 的切换；`true -> false` 不提示。`setValueFromJsonElement` 直接写字段而不经过 `setBooleanValue`，因此单独注入；配置加载时默认值 `false -> true` 也会被识别为“配置文件加载”。
- 触发来源分类（对切换时的 `new Throwable().getStackTrace()` 分类）：
  1. `配置文件加载`：经由 `setValueFromJsonElement`，或栈中出现 `fi.dy.masa.litematica.config.Configs` / `fi.dy.masa.malilib.config.ConfigUtils` / `fi.dy.masa.malilib.util.JsonUtils`（如 `Configs.loadFromFile -> ConfigUtils.readConfigBase`）。
  2. `热键切换`：栈中出现 `fi.dy.masa.malilib.hotkeys.*`（`KeyCallbackToggleBooleanConfigWithMessage` / `KeyCallbackToggleBoolean` 等）、`fi.dy.masa.malilib.event.InputEventHandler` 或 `fi.dy.masa.litematica.event.KeyCallbacks`；并通过反射读取 `fi.dy.masa.litematica.config.Hotkeys.EASY_PLACE_TOGGLE` 的 `getKeybind().getKeysDisplayString()` 显示当前按键（未绑定/读取失败时显示 `hotkey (easyPlaceToggle)`）。
  3. `配置界面`：栈中出现 `fi.dy.masa.litematica.gui.*`、`fi.dy.masa.malilib.gui.*`、`fi.dy.masa.malilib.config.gui.*`，或类名包含 `BooleanEntry` / `ConfigTypeWrapper`（malilib 的 `ConfigButtonBoolean`、`WidgetConfigOption*`、`GuiConfigsBase`、Litematica `GuiConfigs` 等）。
  4. `其他模组调用 X`：取第一个不属于 JDK、原版 Minecraft、Fabric API、Mixin、malilib/Litematica、本 mod 的栈帧，显示 `类名.方法名`（lambda 类名去掉 `$$Lambda...` 后缀）；若全部属于上述范围则显示“未知来源”。
- 输出：进入轻松放置模式时向客户端聊天栏发送一条本地化消息，同时包含触发来源与切换瞬间当前正按下的所有键位（`[debugging-12111] Litematica 已进入轻松放置模式，原因：...；当前正按下的键位：...` / 英文对应文本；键位为键盘 `GLFW_KEY_SPACE..GLFW_KEY_LAST` 与鼠标 `GLFW_MOUSE_BUTTON_1..GLFW_MOUSE_BUTTON_LAST`，通过 `GLFW.glfwGetKey` / `GLFW.glfwGetMouseButton` 读取，使用 `InputUtil.Type.KEYSYM` / `InputUtil.Type.MOUSE` 的本地化名称，以 `, ` 分隔，无按键时为“无”/`none`）；键位在切换瞬间快照，消息内容不随补发时间变化。同时写 INFO 日志（英文描述，含来源与 `pressed keys`）。若切换时没有玩家/不在世界中（例如启动时加载配置），消息进入有界待发队列（`PendingChatQueue`），在客户端 `END_CLIENT_TICK` 检测到玩家已进入世界后补发。非客户端线程触发时无法调用 GLFW，键位列表为空，消息同样排队到客户端线程发送。键位读取与格式化由 `people.fly.client.input.PressedKeys` 统一实现，前进状态中断提示也使用同一工具。
- 门控：`LitematicaEasyPlaceMixinPlugin` 仅在 `FabricLoader.isModLoaded("litematica") && isModLoaded("malilib")` 时应用 mixin；目标类与字段全部通过字符串/反射访问，不需要编译期依赖 Litematica/malilib。第三方目标的注入使用 `require = 0`：若未来 malilib 版本改动导致方法描述符不匹配，Mixin 只记录警告并跳过该注入，不会使游戏崩溃。关闭 `litematicaEasyPlaceNotify.enabled` 后不检测、不提示、不写日志。

### 10. ViaFabric auto 模式版本不符诊断（`people.fly.client.viafabricaoutodebug`，可选第三方集成，新增）

- 目标：ViaFabric `origin/ver/1.14-1.21` 的 `viafabric-mc12111` 模块（MC 1.21.11）与公共模块 `viafabric`：`com.viaversion.fabric.common.provider.AbstractFabricVersionProvider.getClosestServerProtocol(UserConnection)`、`checkAddressBlocked(SocketAddress)`、`com.viaversion.fabric.common.util.ProtocolUtils.isSupported(ProtocolVersion, ProtocolVersion)`、`com.viaversion.fabric.mc12111.service.ProtocolAutoDetector.detectVersion(InetSocketAddress)`（`FabricVersionProvider.detectVersion` 委托给它）。
- 决策采集（`ViaFabricAutoDebug`，`ThreadLocal` 上下文，调用线程内同步采集，`getClosestServerProtocol` RETURN 时移除并保存最近一次已完成的 auto 模式决策）：
  - `AbstractFabricVersionProviderMixin`：`getClosestServerProtocol` HEAD 通过反射读取 `connection.isClientSide()`、`protocolInfo.protocolVersion()`、`channel.remoteAddress()`、`getConfig().isClientSideEnabled()`、`getConfig().getClientSideVersion()` 及 `AddressParser.parse(host).protocol()`；有效请求版本 = 地址解析覆盖值（若存在）否则配置 `client-side-version`，仅当 `clientSide && clientSideEnabled && 有效请求版本 == -2` 视为 auto 模式。RETURN 读取返回的 `ProtocolVersion` 作为最终连接版本，并仅保存 auto 模式决策。`checkAddressBlocked` RETURN 捕获 `blocked`。
  - `ProtocolUtilsMixin`：`isSupported` RETURN 捕获候选服务器版本（第一个参数）与 `supported` 结果。
  - `ProtocolAutoDetectorMixin`：`detectVersion` RETURN 在存在活动决策上下文时对返回的 `CompletableFuture<ProtocolVersion>` 附加 `whenComplete`，记录最终成功版本或失败异常；ViaFabric 自身连接前的预检测（无活动上下文）不处理。
  - `getClosestServerProtocol` 中 `CompletableFuture.getNow(Object)` 调用点由 `@Redirect` 拦截，精确记录决策当时 `getNow` 返回的版本或抛出的异常（future 尚未完成返回 `null`；future 异常完成时 `getNow` 抛 `CompletionException`，被 ViaFabric 捕获后服务器版本保持 `-2`）。若 `ProtocolAutoDetector` hook 未生效，`getNow` 拦截会作为后备附加 `whenComplete`。
  - 所有 `ProtocolVersion` 信息（`getVersion()` / `getName()` / `isKnown()`）均通过反射读取；`ProtocolVersion.getProtocol(-2)` 显示为 `Unknown (-2) (protocol -2, unknown)`。
- 断开检测与显示：`ClientLoginNetworkHandlerMixin` 与 `ClientCommonNetworkHandlerMixin` 在 `onDisconnected(DisconnectionInfo)` HEAD 通过 `@ModifyVariable(argsOnly = true)` 调用 `ViaFabricAutoDebug.handleDisconnect(info, phase, this)`：
  - 仅在 `viaFabricAutoDebug.enabled`、存在未过期的 auto 模式决策（`decisionTtlSeconds`，默认 120 秒，按连接完成时间计时）、断开原因文本匹配版本不符关键词、且远端地址与决策记录一致（地址不可得时退化为最近决策）时触发；同一决策只消费一次（避免重复显示）。
  - 版本不符识别：强关键词（`incompatible`、`not compatible`、`outdated`、`version mismatch`、`protocol mismatch`、`wrong/bad/different version`、`unsupported version/client/server/protocol`、`client/server/protocol version`、`update your client/game`、`不兼容`、`版本不符/不匹配/不一致/不兼容/错误/过低/过旧/过时/不支持`、`旧版`、`过时`、`请更新`、`客户端版本`、`服务端版本`、`服务器版本`、`协议版本`、`版本要求` 等）直接命中；宽关键词（`version`、`protocol`、`mismatch`、`unsupported`、`please use`、`版本`、`不符`、`不支持`、`协议`、`请使用`）需至少命中两个不同宽词或同时含版本号（如 `1.21.4`、`protocol 769`、`version 769`），以避免 `Protocol error`、`Please use /login`、`请使用正版账号登录` 等无关提示误报。
  - 诊断内容（本地化 `Text` 用于断开界面与聊天，英文纯文本用于日志）：auto 模式请求来源（配置 `client-side-version` 或地址覆盖）、远端地址/主机名、客户端本机协议、自动检测的决策时结果（已返回版本 / `getNow` 返回 `null` / 抛出的异常）与最终结果（成功版本、以 `null` 完成、失败异常、仍未完成、未返回 future）、回退判定前的候选服务器版本、是否被 `client-side-force-disable` 阻止、ViaVersion 是否支持转换、是否回退及原因、最终用于连接的版本，以及“决定依据”结论（如：检测到 `1.21.4 (769)` 并被采用；或检测未得到可用版本导致保持 `Unknown (-2)` 不支持并回退到本机协议 `1.21.11 (774)`；或检测到版本但地址被强制禁用/无转换路径而回退；或检测到 ViaVersion 不认识的协议号而回退）。
  - 输出：`appendToDisconnectScreen` 时把诊断块用换行追加到 `DisconnectionInfo.reason()` 后（保留原 `report()` 与 `bugReportLink()`），在 `DisconnectedScreen` 的 `MultilineTextWidget` 中完整显示；`chatMessage` 时入队，在客户端 `END_CLIENT_TICK` 玩家回到世界后的第一个 tick 补发（`MinecraftClient.disconnect` 会清空聊天栏，登录/配置阶段断开时也没有玩家）；`logMessage` 时以 WARN 写入日志。
- 门控：`ViaFabricAutoDebugMixinPlugin` 按 mod 存在性分别应用：`AbstractFabricVersionProviderMixin` / `ProtocolUtilsMixin` 需要 `(viafabric || viafabric-mc12111) && viaversion`；`ProtocolAutoDetectorMixin` 需要 `viafabric-mc12111 && viaversion`；两个原版断开处理器 mixin 需要 `(viafabric || viafabric-mc12111) && viaversion`。ViaFabric 1.21.11 的实际 mod id 为 `viafabric-mc12111`（其公共代码位于依赖 mod `viafabric` 中，两者任一存在即视为已安装 ViaFabric），因此共享钩子同时接受两个 id，未安装 ViaFabric 时所有相关 mixin 均跳过。第三方目标的注入使用 `require = 0`：若未来 ViaFabric 版本改动导致目标方法不匹配，只记录警告并跳过，不会使游戏崩溃。
- 编译期占位类型：`src/viaStubs/java` 仅提供 `com.viaversion.viaversion.api.connection.UserConnection` 与 `com.viaversion.viaversion.api.protocol.version.ProtocolVersion` 两个空壳类型，用于让 mixin 处理器签名编译出与目标擦除签名一致的描述符（`viaStubs` sourceSet 通过 `compileOnly` / `clientCompileOnly` 加入编译类路径，不属于 main/client 源集，不会打包进 jar）。运行时对 ViaVersion/ViaFabric 类型全部使用反射，不链接具体方法实现。

### 11. ViaFabric auto 模式检测未完成时等待检测（`people.fly.client.viafabricautowait`，可选第三方集成，新增）

- 目标：ViaFabric 的 `AbstractFabricVersionProvider.getClosestServerProtocol(UserConnection)` 在 auto 模式（`serverVer == -2`）下调用 `detectVersion((InetSocketAddress) addr).getNow(null)`。检测 future 尚未完成时 `getNow(null)` 会立即返回 `null`，ViaFabric 随后把服务器版本当作未知 (-2) 并回退到客户端本机协议。
- 行为：复用 `AbstractFabricVersionProviderMixin` 中针对该 `getNow` 调用点的 `@Redirect`，先交由 `ViaFabricAutoWait.resolve(future, null)`：
  - future 已完成：直接按原逻辑返回 `getNow(null)` 的结果或异常，不显示等待提示。
  - future 未完成且 `viaFabricAutoWait.enabled=true`：立即在连接/加载界面（`ConnectScreen`）状态文本显示等待提示（`debugging-12111.viaFabricAutoWait.loadingScreenMessage`，包含最长等待秒数），同时写入 INFO 日志；随后最多等待 `timeoutSeconds` 秒（默认 60，范围 1..300）直到检测 future 完成，并把检测到的 `ProtocolVersion` 返回给 ViaFabric 用于版本判定。
  - future 以 `null` 完成、等待超时（`TimeoutException`）或被中断：返回原回退值 `null`（日志记录超时/中断警告），ViaFabric 继续原有回退逻辑；future 异常完成：抛出 `CompletionException`（与原 `getNow` 一致，由 ViaFabric 捕获并记录 `Couldn't auto detect`）。
  - 等待结束（成功/超时/异常）后在客户端线程恢复 `ConnectScreen` 之前的 `status` 文本；仅当当前界面仍是同一 `ConnectScreen` 且状态仍是本功能设置的等待文本时才恢复，避免覆盖原版后续更新（如“正在加入世界…”）或已切换的界面。
- 界面更新：`ConnectScreenAccessor`（`@Mixin(ConnectScreen.class)`，`@Accessor("status")` 读写私有 `status` 字段）注册在独立的 `viafabric_auto_wait.client.mixins.json` 中；从网络线程通过 `MinecraftClient.execute` 在客户端线程更新界面，不直接跨线程渲染。
- 配置与界面：独立配置段 `viaFabricAutoWait`（`enabled` 默认 `true`，`timeoutSeconds` 默认 `60`，`normalize()` 钳制到 `1..300`）；Cloth Config 的“通用”分类新增总开关，新增“ViaFabric auto 模式等待检测”分类配置 `timeoutSeconds`；`zh_cn.json` / `en_us.json` 提供对应本地化文本。关闭 `enabled` 后直接走原 `getNow` 逻辑（不等待、不改加载界面文本），无需重启。
- 兼容性：与现有 ViaFabric 诊断采集共用同一个 `getNow` 重定向，等待完成后的实际结果会照常被 `ViaFabricAutoDebug.onAutoDetectNow` 记录为决策时结果，版本不符断开诊断继续有效；未安装 ViaFabric + ViaVersion 时 `viafabric_auto_wait.client.mixins.json` 中的 `ConnectScreenAccessor` 与重定向均不应用，不影响其他功能。

### 12. 断线调试详情（`people.fly.client.disconnectdebug`，新增）

- 注入点：客户端连接建立流程（`ClientConnection.addFlowControlHandler`）在 `splitter` 之前安装原始传输监听器 `RawSignalWatcher`，并在管线末尾（原版 `packet_handler` 之前）安装解码后数据包监听器 `PacketSignalWatcher`；`ClientConnectionSignalMixin`、`ClientConnectionAccessor`、`ClientConnectionTimingMixin`、`MinecraftClientTimingMixin`、`ClientCommonNetworkHandlerTimingMixin`、`ClientLoginNetworkHandlerDisconnectMixin`、`DisconnectedScreenMixin` 与 `ScreenAccessor` 记录断开流程。
- 断开信号：服务器 `DisconnectS2CPacket` / `LoginDisconnectS2CPacket` / `ServerTransferS2CPacket`、通道失效（`channelInactive`）、TCP RST、读取超时、通道关闭、传输/解码/数据包异常、客户端请求关闭连接等；原版会跳过的数据包异常仍会记录，进入 `DisconnectedScreen` 后继续收到的信号仍会追加并以绿色标注。`channelInactive` 本身不能单独证明 TCP FIN。
- 耗时阶段：从首个事件到进入断线页面期间记录捉异常、`handleDisconnection` 开始/结束、客户端清理步骤（取消任务、卸载世界、`MinecraftClient.onDisconnected`、卸载黑名单、停止录制、停止流程）及断线页面显示步骤的累计与相邻阶段耗时；只显示本次流程实际执行到的阶段，未执行/不适用的步骤不会伪造耗时（例如登录阶段不经过 play 专属的 `MinecraftClient.disconnect` 清理流程）。在 `DisconnectedScreen` 首帧开始渲染时冻结不再更新，并在日志输出摘要。
- 仅在连接类型为登录/配置/游玩阶段时记录，不追踪服务器列表 ping 连接；仅附加显示信息，不改变原版断开原因与断开行为。关闭 `disconnectDebug.enabled` 后不追踪、不显示。

### 13. 前进状态中断提示（`people.fly.client.forwardstate`，新增）

- 观察对象：原版前进键绑定（`MinecraftClient.options.forwardKey`）的按下状态。`KeyBindingMixin` 在 `KeyBinding.setPressed(Z)` 的 `HEAD` 调用 `ForwardStateNotifier`，此时字段尚未写入，可读到旧值；仅当该绑定就是前进键且状态由“按下”变为“未按下”时报告。
- 触发原因分类（对报告时的 `new Throwable().getStackTrace()` 分类）：
  1. `界面打开`：栈中出现 `MinecraftClient.setScreen`（原版在设置界面前调用 `KeyBinding.unpressAll()`），或出现 `KeyBinding.unpressAll` 但当前界面为空。显示界面标题与类名，例如 `界面打开（物品栏 / InventoryScreen）`；此时物理前进键通常仍被按住，正好可从“当前正按下的键位”看出来。
  2. `松开前进键`：栈中出现 `Keyboard.onKey`、`Mouse.onMouseButton` 或 `KeyBinding.updatePressedStates`（界面关闭/鼠标锁定时的按键状态同步）。
  3. `其他模组调用`：取第一个不属于 JDK、原版 Minecraft、Fabric API、Mixin、本 mod 的栈帧，显示 `类名.方法名`（lambda 类名去掉 `$$Lambda...` 后缀）。
  4. `未知原因`：无法归类时。
- 输出：向客户端聊天栏发送一条本地化消息：`[debugging-12111] 前进状态已中断（前进键：%s），原因：%s；当前正按下的键位：%s`（英文对应文本），其中键位为中断瞬间当前正按下的所有键位（键盘 `GLFW_KEY_SPACE..GLFW_KEY_LAST` 与鼠标 `GLFW_MOUSE_BUTTON_1..GLFW_MOUSE_BUTTON_LAST`，通过 GLFW 原始状态读取，使用 `InputUtil.Type.KEYSYM` / `InputUtil.Type.MOUSE` 的本地化名称，以 `, ` 分隔，无按键时为“无”）；键位在中断瞬间快照，消息内容不随补发时间变化。同时写 INFO 日志（英文描述，含前进键名、原因与 `pressed keys`）。若中断时没有玩家/不在世界中，消息进入有界待发队列（`PendingChatQueue`），在客户端 `END_CLIENT_TICK` 检测到玩家已进入世界后补发。非客户端线程触发时无法调用 GLFW，键位列表为空，消息同样排队到客户端线程发送。
- 与“被阻挡”的区别：方块/实体碰撞、贴边潜行、骑乘、鞘翅飞行等只影响实际位移，不改变前进键绑定状态，因此不会触发；只有松开前进键、界面打开清除按键状态或其他模组改动前进键时才会提示。
- 关闭 `forwardStateNotify.enabled` 后不检测、不提示、不写日志。与 Litematica 轻松放置提示共用 `people.fly.client.input.PressedKeys` 读取/格式化当前按下的键位。

## 构建

需要 JDK 21+（当前环境使用 JDK 25）以及可用的 Gradle 9.9.4（模板 `loom_version=1.20-SNAPSHOT` 要求 Gradle ≥ 9.9.0）。

`process-details` 的可选 Xaero 集成需要两个编译期 jar（All Rights Reserved，已加入 `.gitignore` 的 `libs/`，不入库、不打包进 jar）。请先从 Xaero's World Map 1.40.16 的 mod jar 中准备，并放置到 `debugging-12111/libs/`（本仓库工作区可直接从 `process-details/libs/` 复制）：

```
libs/xaeroworldmap-fabric-1.21.11-1.40.16.jar
libs/xaerolib-fabric-1.21.11-1.1.15.jar   (从 worldmap jar 的 META-INF/jars/ 解出)
```

然后：

```bash
./gradlew --no-daemon --console=plain build
```

产物：`build/libs/debugging-12111-1.0.0.jar`（正式 jar）以及 `debugging-12111-1.0.0-sources.jar`。

`src/viaStubs/java` 中的两个 ViaVersion 占位类型只参与编译（`viaStubs` sourceSet 输出仅通过 `compileOnly` / `clientCompileOnly` 进入编译类路径），不会出现在正式 jar 中，可用 `jar tf build/libs/debugging-12111-1.0.0.jar | grep viaversion` 确认无输出。

## 许可证与来源

- 整合项目整体沿用模板的 CC0-1.0（见 `LICENSE`，同一份文本也保存在 `licenses/template-CC0-LICENSE`）。
- 各来源组件的许可证文件保存在 `licenses/` 目录并一并打包进 jar：
  - 模板 / 本 mod 新增代码（槽位点击调试、Litematica 与 ViaFabric 可选集成、统一配置与界面）：CC0-1.0（`licenses/template-CC0-LICENSE` 与根目录 `LICENSE`）
  - `entity-render-debugger`：The Unlicense（`licenses/entity-render-debugger-UNLICENSE`），作者 ZCode / Fallen_Breath
  - `entity-sync-debug`：CC0-1.0（`licenses/entity-sync-debug-LICENSE`），作者 peoplecanfly
  - `prevent-request-for-stopped-server`：CC0-1.0（`licenses/prevent-request-for-stopped-server-LICENSE`），作者 peoplecanfly
  - `shader-fallback`：MIT（`licenses/shader-fallback-LICENSE`），作者 OpenCode
  - `gl-error-chat`：LGPL-3.0（`licenses/gl-error-chat-LICENSE`），作者 OpenCode；源文件保留原始 LGPL 文件头
  - `process-details`：MIT（`licenses/process-details-LICENSE`），作者 ZCode
  - `firework-use-monitor`：MIT（`licenses/firework-use-monitor-LICENSE`），作者 firework_use_monitor contributors
- Xaero's World Map / XaeroLib 为 All Rights Reserved，仅作为编译期依赖引用，不随本 mod 分发。
