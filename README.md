#Irminseek
基于GG Chat二次开发的DeepSeek安卓客户端，增加了对话分支管理功能，并做了一系列改动：

## 6. 已完成改动清单（按主题）
### A. 对话分支（核心）
- `ui/chat/ChatViewModel.kt`
  - `send()` 编辑分支：旧段存入 `current.branches`，不再删除后续。
  - `switchBranch()`：切历史分支（连同后续）。
  - `switchVersion()`：切回答版本，并按 `versionTails` **连同后续一起切换**（旧版本无后续则只显示到该版本为止）。
  - `saveAnswerEdit()`：编辑回答加新版本时，把当前后续记到旧版本名下。
  - `buildMessages()` + `siblingIds()`：为用户消息计算 `branchCount/branchIndex`。
- `core/model/ChatModels.kt`：`ChatMessage` 增加 `branchCount/branchIndex`。
- `ui/chat/MessageList.kt`：用户气泡下显示 `< n/m >` 分支切换器；**非最后一条 assistant 也显示 `< n/m >` 版本切换器**（否则继续对话后看不到旧版本）。

### B. 「重新生成/修改提问」重复发当前轮历史（严重 bug，已修）
- `regenerate()`：移除末尾旧 assistant 后 **用 messages 重建 history**，并把**本轮 user 从待发送历史中移除**；`stream()` 只追加一次本轮 user。避免第 N 次重新生成时同一句 user 被发 N 次。

### C. 输入草稿 & 前台恢复
- `data/SettingsStore.kt`：`lastSessionId`、`draftOf(sessionId)`、`saveDraft(...)`。
- `ChatViewModel`：`onInputChange()` 保存草稿；`restore(preserveInput)`；`refreshFromStore()` 保留当前会话与草稿（不被“别的会话更新更晚”切走）；`init` 恢复上次打开的会话。
- 行为变化：**冷启动也会恢复上次会话**（不再总是新对话）。

### D. 上下文窗口
- `ui/settings/ContextSettingsPage.kt`：选项 `32k/64k/128k/512k/1M`（1M 显示格式化）。
- 同步文案：`data/FeatureCatalog.kt`、`ui/settings/AdvancedFeaturesPage.kt`、`SettingsActivity`。
- 说明：大窗口取决于模型/接口实际支持；超限有自动降档逻辑。

### E. 第三方 API 不校验官方 Key
- `ChatViewModel.send()`：仅在 `providers.active() == null` 时才校验官方 API Key；启用第三方后不再被官方 Key 卡住。

### F. 预设“预览实际发送内容”与真实一致
- `ui/settings/TonePresetPage.kt`：预览用 `draft.effectiveSystem()` 原样（留空显示“（留空：不发送 system 身份提示词）”）。
- `core/backend/official/AnthropicMessagesBackend.kt`：空 system **不再回落**官方身份句（第三方通道本就不回落）。

### G. 快速/专家模式显示
- `SessionSummary.mode`；`ui/chat/SessionDrawer.kt` 每行「快/专」；`ui/chat/ChatTopBar.kt` 新建「＋」左边「快/专」；`ChatScreen` 传 `state.mode`。

### H. 首页
- `ChatScreen.HomeEmptyState`：去掉问候语左侧原作者 logo。

### I. 搜索覆盖所有分支（最近改动）
- `ui/chat/SessionSearchScreen.kt`
  - 搜索遍历：当前 `messages` + `branches` + `versionTails` + 每条消息的其它 `versions` 文本。
  - 新增 `sealed interface SearchReveal { Current / Branch / VersionTail / Version }`；`SearchHit.reveal/key`；`SearchTarget.reveal`。
- `ChatViewModel.openSearchTarget()` → 复用 `switchBranch/switchVersion` 自动切到命中分支/版本并返回定位下标；`revealBranch/revealVersionAt` 辅助。
- `ChatScreen`：搜索点击改调 `vm.openSearchTarget(target)`，再按返回下标滚动定位。
- 已知边界：**嵌套分支**（分叉点本身不在当前路径）会回退为“仅打开会话”；普通分支可自动切换。

### J. 品牌 / 包名 / 图标 / 链接
- `app/build.gradle.kts`：`applicationId = com.github.cuppernsky.irminseek`。
- `res/values/strings.xml`：`app_name = IrminSeek`；`OnboardingScreen/IntroScreen/SettingsActivity/SettingsDetailPages` 品牌文案改为 IrminSeek。
- 图标：用 `D:\AI_Works\Huawei\DIR001\icons\IrminSeek-108.png` 生成 `mipmap-*dpi/ic_launcher.png` 与 `ic_launcher_round.png`（round 做圆形裁剪），并删除 `mipmap-anydpi-v26/ic_launcher*.xml`（否则 API26+ 仍显示旧矢量 logo）。
- `data/SupportLinks.kt`：`UPDATE_URL`、镜像、`REPO_URL` 全部指向 `cuppernsky/IrminSeek`。
- `ui/settings/HelpFaqPage.kt`：标题改「本应用基于以下应用开发」，卡片显示「原应用：ikunboy982688/ggchat」「修改者：cuppernsky/IrminSeek」，移除邮箱/GitHub/爱发电行。

### K. 测试
- `app/src/test/.../SessionSerializationTest.kt`：新增分支/版本字段序列化用例。
- 注意坑：`StoredSession.updatedAt` 默认是动态 `System.currentTimeMillis()`，`encodeDefaults=false` 时构造未显式赋值会导致 round-trip 失败；测试里要显式给 `updatedAt = 1L`。

### L. 重新生成 / 重新编辑提问保留原图片（1.0.3.0011）
- `ChatViewModel.regenerate()`：重新生成时把本轮 user 的 `attachments` 一并重发（`stream(AttachmentPrompt.build(text, atts), atts)`），图片不再丢失；并允许「纯图片/无文字」提问也能重新生成（原判断 `text.isBlank()` 直接 return 会卡住）。
- `ChatViewModel.editFrom()`：进入编辑历史提问时把原提问的 `attachments` 载入输入框（图片可在输入框里手动删除）；取消编辑（`cancelEdit`）恢复进入前状态。为此 `ChatUiState` 新增 `editDraftAttachments` 暂存编辑前附件。
- 编辑后发送：新 user 消息沿用编辑时保留（或删减）的 `attachments`；原分支（含原图）仍存入 `branches`。

### M. 相册 / 文件选择支持多选（1.0.3.0012）
- `ui/chat/ChatInputBar.kt`：相册 launcher 由 `ActivityResultContracts.GetContent()` 改为 `GetMultipleContents()`；文件 launcher 由 `OpenDocument()` 改为 `OpenMultipleDocuments()`。回调改为 `uris.forEach { onAttach(it) }`，一次可返回多张/多个。
- 系统选择器里长按即可进入多选；多选图片时面板保持展开（沿用 `onAttach` 中「图片不收起」逻辑），多选文件后收起。
- 未做改动：App 内「最近照片」横向缩略图本就是点一张加一张的多选，无需调整；拍照仍单张。

### N. 长按菜单命中区 + 长对话卡顿优化（1.0.3.0013）
- `ui/chat/MessageList.kt` AssistantMessage：长按菜单检测改用 `pointerInput` 的 **Initial pass**（`awaitFirstDown(requireUnconsumed=false, pass=Initial)` + `withTimeoutOrNull(longPressTimeout)` 跟踪抬起/移动），在正文每行 `detectTapGestures` 消费 down 之前先观察到按下，因此整条消息任意位置长按都能弹菜单。原实现用 `detectTapGestures(onLongPress)`，down 被正文各行的 `detectTapGestures` 消费，只有落在无子手势的间隙才触发（命中区很飘）。`detectTapGestures` 现只保留单击/双击。
- `ui/chat/Markdown.kt` ProseLines：每行 `lineTop`/`textLayout` 由 `mutableStateOf` 改成普通持有者（`floatArrayOf` / `arrayOfNulls`），避免每行在 `onGloballyPositioned` / `onTextLayout` 布局回调里写 state 触发整行乃至整条长消息反复重组。
- `ui/chat/MessageList.kt`：去掉列表级 `selectionTick`（原每次点击都 +1，导致整个 LazyColumn 每条可见消息重组）。改为 `MutableSharedFlow<Unit>` 共享通道 `dismissSelection`；`MessageItem`/`AssistantMessage` 参数由 `dismissTick: Int` 改为 `dismissFlow`，`LaunchedEffect(dismissFlow){ collect { 清 selectedBlock } }`。点击只通知「有选中」的消息，不再全列表重组。
- 说明：性能部分为静态分析 + 结构性优化。

### O. 真机实测：卡顿主因是 debug 包 + 弱设备；改用 release（1.0.3.0014）
- 设备：酷比魔方 iPlay8T（armeabi-v7a / 3GB RAM / Android 10 / 800×1280），`adb` 可调试（需在平板点授权）。
- 实测（`dumpsys gfxinfo`）：debug 包冷启动 **14.9s**、一次跳过 402 帧；滑动 Janky 62~80%，中位帧 23~31ms、90th 117~200ms、95th 200ms。静置 4s 渲染 **0 帧**（无常驻动画/空转），说明卡纯来自「滚动时组合/绘制长消息」+ debug 未优化。
- 同一份代码出 release（R8 开）后：冷启动 **1.9s**；滑动中位帧 **17ms**、90th **28ms**、95th **42ms**（极差帧基本消失）；无崩溃、会话数据正常恢复（R8 的 kotlinx.serialization keep 规则有效）。
- 结论：这台弱机上「对话变长卡、复制后卡几秒」主要是 **debug 构建**（无 R8、JIT/校验开销、debug 含 `ui-tooling`）导致；日常使用请装 **release** 包。
- release 本地签名：见第 6 节 P（1.0.3.0015 起改用 `app/sign/keystore.properties` + `app/sign/apkkey.keystore`；此前的临时根 `keystore.properties` 已删除）。
- 产物：`app\build\outputs\apk\release\app-release.apk`（1.0.3.0014）。
- 可继续优化（release 仍有 ~61% 帧 >16ms）：合并 `ProseLines` 连续普通行减少 Text 节点、`buildMessages()` 复用等；结合 Profiler 再定。

### P. 三个 bug 修复 + 签名迁移到 app/sign 正式 keystore（1.0.3.0015）
- 修复1「图片无法点开」：`ui/chat/MessageList.kt` MessageImage 增加点击 → 全屏黑底预览（`androidx.compose.ui.window.Dialog`；缩略图 480px，预览按 `IMAGE_PREVIEW_PX=1600` 二次解码，点击任意处关闭）。
- 修复2「导出不显示位置」：`ui/settings/SettingsActivity.kt` runHistoryExport 改为 Android 10+ 通过 MediaStore 写入公共「下载(Download)」目录（`RELATIVE_PATH=DIRECTORY_DOWNLOADS`，无需存储权限），提示改为「已导出到「下载(Download)/deepseek_data-日期.zip」（…）」；<29 仍写 cache 但提示里给出绝对路径。仍保留系统分享面板。
- 修复3「重新生成错位」：`ChatViewModel.regenerate(messageId: Long? = null)` 支持指定消息（`ChatMessage.messageId` 即列表位置下标）。对中间回答重新生成时：把它之后的对话存进该回答「当前版本的版本尾」(versionTails) → 截断到该回答 → `stream` 生成 → 作为新版本追加回原位置；切回旧版本时后续仍在。`MessageList.onRegenerate` 类型改为 `(ChatMessage)->Unit`，`ChatScreen` 传 `{ m -> vm.regenerate(m.messageId) }`，长按菜单「重新生成」即作用于被长按那条。
- 签名迁移：`app/build.gradle.kts` signingConfigs.release 改为优先读 `app/sign/keystore.properties`（`app/sign/apkkey.keystore`，alias key1），storeFile 相对 properties 所在目录解析；release buildType 的签名启用条件改为「app/sign 或根 keystore.properties 任一存在」。根临时 keystore.properties 已删除。
- 迁移提示：从旧的 debugLocal 签名切到新 keystore，**Android 要求先卸载再安装**（签名不同不能覆盖），会清空该平板本地会话与 API Key（一次性）。
- 产物：`app\build\outputs\apk\release\app-release.apk`（1.0.3.0015，签名 SHA-256 `5E:84:AA:41:44:2A:F2:E0:C9:E4:98:65:33:48:19:F6:8F:65:F6:72:4E:CD:3D:4B:18:4E:EA:76:9A:1B:33:81`）。
- 验证：debug 1.0.3.0015 已覆盖安装到 iPlay8T（同 debugLocal 签名，数据保留），启动正常、会话恢复、2/2 版本切换可见；release R8 混淆下启动/加载正常。

### Q. 备份还原后「API Key / 第三方接口」不生效（1.0.3.0016 → 1.0.3.0017）
- 现象：勾选「API 供应商与密钥 / 平台登录」导出 `.ggbak`，重装后「从备份还原」提示成功，但 API（第三方接口的 Key）没回来，仍需重输。
- 实数核对（用户备份 `ggchat-backup-*.ggbak.zip`，位于 `/sdcard/MT2/`）：包内确有 `prefs/api_providers.xml`（含 `providers` JSON，字段 `apiKey`、`active_id`），但**没有** `prefs/api_credentials.xml`——说明用户用的是「第三方接口」里存的 Key，而非官方 `official_api_key`。
- 根因：`BackupManager.restore` 只把 SharedPreferences 的 XML 覆盖写盘，而 SharedPreferences 是**进程内缓存**，运行时仍读旧值。0016 只修了官方 `api_credentials`，没覆盖第三方 `api_providers`，所以对该用户无效。
- 修复（0017）：`BackupManager.restore` 恢复后，把「密钥类」项显式写回 SharedPreferences（刷新内存缓存 + 落盘，立即生效）：
  - `api_credentials` → `official_api_key`
  - `api_providers` → `active_id` + `providers`（provider 的 apiKey 就在 providers JSON 里）
  新增私有 `prefStringValue()`（从 prefs XML 取 `<string name=..>` 并反转义）+ `applyPrefStrings()`（写回对应 SharedPreferences）。
- 产物：`app\build\outputs\apk\release\app-release.apk`（1.0.3.0017，app/sign 签名）。
- 验证：release 1.0.3.0017 已 `install -r` 覆盖到 iPlay8T（同新 keystore 签名，数据保留），启动正常、无崩溃。
- 操作提示：更新到 0017 后，**重新执行一次「从备份还原」**（选同一 `.ggbak`）即可把第三方接口 Key 立即恢复，无需重启/重输。
- 说明：其余设置/预设类仍走「写 XML + 重启生效」；如需全部即时生效可再扩展逐项写回。

### R. 生成中断/失败丢回答 + 底部导航栏遮挡 + 长按误触发（1.0.3.0018 → 0019）
#### R1. 回答空白 / 重新生成后旧回答丢失（问题1）
- 根因有三处：
  1. `regenerate()` 一开始就把「旧回答及其后续」从 `current.messages` 截掉并 `persist()`。之后服务端失败、切后台被系统杀进程、或页面被销毁时，磁盘上已经是「没有旧回答」的状态 → 旧回答永久丢失。
  2. `stream()` 的失败分支只清 `state`（`sending=false, streaming=null`）就 return，没有回滚旧回答、也没处理 `finalMessage.answerText` 为空的「伪成功」（服务端只回 reasoning/patch 时 `finalMessage != null` 但正文为空 → 落一条空白回答）。
  3. `refreshFromStore()` 在生成中被 ON_RESUME / SessionStoreBus 触发，会用磁盘上的旧状态重建 `state.messages`（此时磁盘还没有这轮回答）→ 回到前台只剩提问/空白。
- 修复（`ChatViewModel.kt`）：
  - 新增 `regenerateBackup: StoredSession?`：重新生成前用 `current.snapshot()`（消息/分支/版本尾列表浅拷贝）完整备份；**重新生成期间不再 persist 截断后的会话**（Title chunk 的 persist 也在 regen 时跳过），只有成功收尾才落盘。失败/取消 → `abortStream()` 把 `current` 与 `sessions` 里的对象一起替换回备份并 persist，旧回答、后续、分支、versionTails 原样恢复。
  - `abortStream(message)` 统一失败收尾：regen 回滚备份；普通发送时无内容的占位删除、有半成品的标记 `INCOMPLETE`（可继续生成/重新生成），再设 `state.error`。`catch (CancellationException)` 先同步回滚再 rethrow；`catch (Exception)` 统一走失败回滚。
  - 失败/空正文判定：`failure != null` 或 `finalMessage == null || finalMessage.answerText.isBlank()` 都走 `abortStream`（用户自己 stop 且无正文时 `message=null`，不报错）。
  - 普通发送新增「生成中占位」：`stream()` 开头往 `current.messages` 追加 `status="WIP"` 的 assistant 占位（`streamingPlaceholderId`），`buildMessages()` 跳过 WIP 占位（不会与流式气泡重复显示）；流式每 `PARTIAL_PERSIST_MS=1200ms` 把半成品写进占位并 `persist()`（`persistPartial`）；收尾原地替换成最终回答（新建回答不再额外 append）。切后台被杀进程后，磁盘上的半成品会被 `SessionStore.load()` 的 `cleanupInterrupted()` 恢复成 `INCOMPLETE`（空内容直接删除）。
  - `refreshFromStore()` 开头 `if (state.sending) return`：生成中不重读磁盘。
- 真机验证（iPlay8T）：生成中按 Home（后台进程被杀，pid 319→713）再打开，回答完整；断网点「重新生成」→ 错误提示 + 旧回答仍在；断网普通发送 → 提问 + 错误条，无空白回答气泡。

#### R2. 底部系统导航栏遮挡（问题2）
- 根因：`MainActivity` 使用了 `enableEdgeToEdge()` + `setDecorFitsSystemWindows(false)`，但聊天页主 Column 只有 `statusBarsPadding()`/`imePadding()`，底部没有让出 `navigationBars`，三大金刚键会盖住免责行/输入栏。
- 修复（`ChatScreen.kt`）：主 Column 在 `imeVisible` 为 false 时加 `Modifier.navigationBarsPadding()`（键盘弹出时 IME inset 已含导航栏，避免重复留白），再保留原来的 12dp 底部间距。
- 真机验证：iPlay8T 三键导航下，「回答由 AI 生成，仅供参考」在导航栏上方（y≈1165-1188，导航栏 1208+）。

#### R3. 长按菜单滑动误触发（问题3，0018 引入回归、0019 修复）
- 根因：`AssistantMessage` 的长按检测在 `Initial pass` 只比较**单帧** `positionChange().getDistance()`。慢速滑动时每帧位移很小（< touchSlop），但 `withTimeoutOrNull(longPressTimeout)` 到时仍会触发菜单；官方是「明显滑动后抬手前不再触发」。
- 0018 初版修复改用 `withTimeout(...) + catch (TimeoutCancellationException)`，**导致正常长按完全失效**：在 `pointerInput` 里用 `withTimeout` 包裹 `awaitPointerEvent`，超时会取消指针事件作用域（Compose 对指针协程取消有特殊处理），长按永远弹不出来。
- 0019 修复（`MessageList.kt`）：回退到 0017 可用的 `withTimeoutOrNull(longPressTimeoutMillis)` 结构（超时返回 null），仅把位移判定从单帧改成**累计** `(change.position - down.position).getDistance() > viewConfiguration.touchSlop`。
- 验证说明：`adb input` 注入的长按连用户气泡（combinedClickable）都不会弹菜单，说明注入本身不支持长按，自动化无法验证；只能靠真手指复测。**不要在 pointerInput 中用 withTimeout 包裹 awaitPointerEvent**。

#### R4. debug 签名修正
- `app/build.gradle.kts`：debug 的「也用正式签名」条件原来只检查根目录 `keystore.properties`，而正式密钥已迁到 `app/sign/keystore.properties`；导致 debug 包仍用 debugLocal 签名，无法覆盖已装 release。现在两处任一存在即用 release 签名（与 M676 注释意图一致）。

#### S. 长对话浮动滚动条（1.0.3.0020）
- 需求：100 回合长对话没有滚动条很难受，希望有可手动拉的滚动条，平时隐藏、上下滑动时出现。
- 新增 `ui/chat/ChatScrollbar.kt`：`ChatScrollbar(listState, thumbColor, modifier)`。
  - 显示：`listState.isScrollInProgress || dragging` 时淡入（200ms），停止后延迟 900ms 淡出；隐藏时不参与手势。
  - 几何：按 **可见项数量占比 / 首项索引比例** 计算 thumb 高度与位置（不用像素总高估算，避免长对话项高差异导致 thumb 失真）；thumb 最小 40dp。
  - 交互：`detectVerticalDragGestures` 拖动 thumb，按比例 `scrollToItem(index)` 跳转。
  - 踩坑：`onSizeChanged` 必须挂在一个**始终存在**的外层 Box 上；第一版把它挂在「提前 return」的 Box 上导致尺寸永远 0、滚动条不显示。
- 接入（`ChatScreen.kt`）：消息列表的 `Box(Modifier.fillMaxSize())` 内、`MessageList` 之后叠 `ChatScrollbar`，`align(CenterEnd).fillMaxHeight().padding(end=2.dp, top=4.dp, bottom=10.dp)`，颜色 `colors.textSecondary.copy(alpha=0.45f)`。
- 真机验证（iPlay8T，200 条消息会话）：滑动时右侧出现短 thumb（约在底部 y≈938-992），停止后淡出；拖动 thumb 列表位置明显变化。
- 顺带修复：`ui/settings/HelpFaqPage.kt` 有一行 `ContactRow("本应用图标…")` 少传 `value` 参数（此前因 Kotlin 增量编译被跳过一直没暴露），改为普通 `Text` 展示，否则全量编译失败。

#### T. 键盘弹出后输入框被遮挡（1.0.3.0021）
- 现象：点输入框唤起键盘后，输入框和文字被键盘完全盖住（之前能正常避让到键盘上方）。
- 根因：0018 为修「三大金刚键遮挡」在 Column 上加了 `navigationBarsPadding()`，与原有 `imePadding()` 分开叠加。两者都消费底部 inset，叠加后 `imePadding()` 被吃掉（`WindowInsets.ime` 底部值算 0），键盘弹起时 Column 不上移 → 输入框被盖；而 `imeVisible` 仍检测到键盘（底部间距 12dp→0 会下移 33px），看起来像"输入框反而往下走"。
- 修复（`ChatScreen.kt`）：去掉 `navigationBarsPadding()` 与 `imePadding()`，改为单一
  `Modifier.windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom).union(WindowInsets.ime))`，底部 padding 取「导航栏 / 输入法」较高者。
- 真机验证（iPlay8T，debug+release）：键盘弹出后 EditText bounds 从 `[34,1053][766,1122]` 变为 `[34,593][766,662]`，输入卡片完整显示在键盘上方；收起键盘后输入栏/免责行仍不被导航栏遮挡。
- 教训：**不要同时使用 `navigationBarsPadding()` + `imePadding()`**，用 `WindowInsets.systemBars.only(WindowInsetsSides.Bottom).union(WindowInsets.ime)` 一次解决。

#### U. 生成中上滑阅读不被拉回底部（1.0.3.0022）
- 需求：AI 生成长回复时文字正常跟到末尾，但用户想边生成边读前面时，按住/拖动回复内容不应被强制自动滚到底（官方行为）。
- 原因：原 `followBottom` 状态机只在「手指抬起且惯性也停了」才置 false。拖动松手后的**惯性期间**仍为 true，生成中的新字（每 chunk 触发 `LaunchedEffect(total, streamingLength)`）会抢滚回底部；另外「长按选中文本」不触发 LazyColumn 的 drag，完全不改变 followBottom。
- 修复（`MessageList.kt`）：
  - `LazyColumn` 的 `detectTapGestures` 增加 `onPress`：手指一按住消息就 `followBottom = false`；`tryAwaitRelease()` 后若 `!canScrollForward`（本来就在底）再恢复 true。这样按住阅读/长按选字都不会被拉走。
  - `snapshotFlow(Triple(dragging, isScrollInProgress, canScrollForward))`：一旦 `isDrag` 就 `followBottom = !canForward`（拖动开始即暂停，不等惯性结束）；惯性停止时若到底恢复 true，停在中间保持 false。
  - 自己发消息仍强制 `followBottom = true`（原有）。
- 真机验证（iPlay8T/debug 0022）：生成 2500 字过程中向上回看，间隔 6 秒两帧画面完全不变（不再弹回底部，且右下仍是停止按钮说明仍在生成）；生成结束后滑到底正常显示结尾与动作行。
- 备注：用户手工替换了 `app/src/main/res/mipmap-{ldpi,mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}` 下的 `ic_launcher.png` / `ic_launcher_round.png`（共 6 套 12 张）。已校验均为有效 PNG，尺寸分别 36/48/72/96/144/192，`assembleRelease` 通过，未改坏。

## 7. 已知边界 / 待办
- 搜索：嵌套分支跳转未做递归展开（当前回退为打开会话）。
- 导入/导出仍按**当前线性分支**处理，**不包含** `branches` / `versionTails`（导出会丢隐藏分支）。
- 上下文 512k/1M 是否真正可用取决于所连模型/接口。
- 「检查更新」需仓库 `cuppernsky/IrminSeek` 根目录有 `latest.json`，且其中的 versionCode/versionName 与新包匹配，否则手动检查更新会失败。
- `.android` 不可写是机器环境问题，未根治（用项目内 keystore 绕过）。
- 冷启动恢复上次会话（有意行为变更）。
- API Key：debug 可在 `local.properties` 写 `DEEPSEEK_API_KEY=...`；第三方接口启用后不校验官方 Key。
- 生成中断恢复（0018）：普通发送会每 1.2s 落盘半成品；重新生成**故意不落盘新半成品**，优先保证旧回答完整，若中途被杀则这轮新回答丢失、旧回答保留。重新生成成功收尾才把新版本写盘。
- 长按菜单（0019）：滑动判定的取消阈值是系统 `touchSlop`（约 8dp）；`adb input` 注入长按不可用，最终手感需真实手指复测。长按超时必须用 `withTimeoutOrNull`，**禁止** `withTimeout`。
- 滚动条（0020）：按「项数」比例计算，若单条消息内容跨很多屏（一条消息塞满上百回合），thumb 比例会偏大、拖动粒度为消息级；正常多消息长对话表现正常。
- 键盘避让（0021）：底部 inset 只用 `WindowInsets.systemBars.only(Bottom).union(WindowInsets.ime)`；**禁止**再叠加 `navigationBarsPadding()` + `imePadding()`（会消费冲突，输入框被键盘盖住）。
- 生成中滚动跟随（0022）：`followBottom` 由「按下即暂停 + 拖动即暂停 + 到底恢复」控制；以后改流式渲染（chunk 频率/LaunchedEffect key）时不要破坏这套暂停逻辑，否则又会每来一段字把用户拽回底部。




# 以下为GG Chat原版介绍

[![Release](https://img.shields.io/github/v/release/ikunboy982688/ggchat?label=release&color=4d6bfe)](https://github.com/ikunboy982688/ggchat/releases/latest)
[![License](https://img.shields.io/badge/license-AGPL--3.0-blue)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-7.0%2B-3ddc84)](https://github.com/ikunboy982688/ggchat/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff)](https://github.com/ikunboy982688/ggchat)
[![Build](https://img.shields.io/badge/build-Gradle%208.9-02303a)](https://github.com/ikunboy982688/ggchat)

**全网还原度最高的开源 DeepSeek 安卓客户端**（非官方）。

Kotlin + Jetpack Compose 实现；对话走 DeepSeek 公开的 API，**需要你自己的 API Key**。
所有数据（会话、附件、设置）只保存在本机，不上传任何服务器。

> **本项目与 DeepSeek 官方没有任何隶属关系**，不是官方产品。
> 如果你想要最稳定、功能最全的体验，请使用官方 App。

## 下载

- 最新安装包：<https://github.com/ikunboy982688/ggchat/releases/latest>
- 需要 Android 7.0+（minSdk 24），约 4 MB
## 亮点

- **界面高度还原**：布局、间距、圆角、动效曲线与官方 App 几乎一致，切换页面/展开思考/胶囊选中时的过渡都做了同样的处理，日常使用几乎分辨不出差别。
- **走官方 API**：默认接 `api.deepseek.com`，用你自己的 Key 直连，模型能力、联网搜索、文件解析、语音合成全部来自官方服务 —— 所以**体验和原版基本相同**，不是本地模拟。
- **两种模式对应官方的两档模型**：

| 模式 | 模型 | 说明 |
|---|---|---|
| 快速模式 | `deepseek-flash` | 响应快，适合日常问答 |
| 专家模式 | `deepseek-v4-pro` | 更强推理与 Agent 能力 |

> 官方在 [DeepSeek-V4-Pro 正式版上线公告](https://api-docs.deepseek.com/zh-cn/news/news260813/) 里也是这么做的：
> 「用户可以通过 APP 或网页端选择**“专家模式”**使用全新的 V4 Pro 正式版模型，API 模型名不变。」

- **深度思考**：思考过程单独折叠展示，支持随时展开、停止、继续生成。
- **智能搜索**：输入框下方一键开关，搜索与读链接由服务端工具完成，回答带来源引用。
- **通话与语音**：语音通话页有同样的流体光球（静音/聆听状态切换）、可直接打断；朗读音色选择用同款流体色块预览，四种音色与官方一致。
- **更多**：图片/文档附件、语音输入与朗读、MCP 工具、公式与 Mermaid 渲染、聊天背景。

## 功能

- **对话**：流式输出、深度思考、停止 / 继续、重新生成、编辑提问
- **模式**：快速（flash）/ 专家（v4-pro），支持温度与上下文预算
- **联网与工具**：智能搜索、读链接（服务端工具，部分模型不支持）
- **附件**：图片（视觉理解）、PDF / Word / PPT / txt / md / csv 等文档
- **语音**：录音转文字、朗读（TTS，可调语速与音色）
- **通话**：语音对话页面（VAD 端点检测）
- **本地能力**：会话搜索、导出 / 导入（`.ggbak`）、MCP 工具、公式与 Mermaid 渲染
- **个性化**：深浅色、字号、聊天背景（导入图片、模糊 / 遮罩）
- **隐私**：无账号体系、无统计上报、无广告
## 截图

| 首页 | 对话（文档提问 + 深度思考） |
|---|---|
| <img src="docs/screenshots/home.png" width="300"> | <img src="docs/screenshots/chat.png" width="300"> |

| 设置 | 个性化（聊天背景） |
|---|---|
| <img src="docs/screenshots/settings.png" width="300"> | <img src="docs/screenshots/personalize.png" width="300"> |

| 语音通话（静音态） | 语音通话（聆听中） | 朗读音色 |
|---|---|---|
| <img src="docs/screenshots/call.png" width="240"> | <img src="docs/screenshots/call-listening.png" width="240"> | <img src="docs/screenshots/voice.png" width="240"> |
## 构建

要求：

- JDK 17
- Android SDK Platform 36（`compileSdk = 36`，`minSdk = 24`）
- Gradle 8.9（仓库自带 wrapper）

```bash
./gradlew assembleDebug      # 调试包
./gradlew assembleRelease    # 正式包（R8 裁剪 + 资源压缩）
./gradlew testDebugUnitTest  # 单元测试
```

`local.properties`（可选，不提交）：

```properties
sdk.dir=D:\\Android\\Sdk

# 只有 debug 构建会把这两个值编译进去，方便本地自测；release 永远是空 Key
DEEPSEEK_API_KEY=sk-xxxxxxxx
DEEPSEEK_BASE_URL=https://api.deepseek.com/v1
```

> 仓库**不包含**签名密钥。需要正式签名时，在仓库外放一份 `keystore.properties`；
> 该文件不存在时，release 产出未签名包（可自行签名）。

## 使用

1. 首次启动会显示 20 秒说明页（非官方产品、需自备 Key、对话由自己的 Key 直连）；
2. 到 [platform.deepseek.com](https://platform.deepseek.com) 创建 API Key；
3. App 内「设置 → 账号管理」填入 Key，点「测试」确认可用；
4. 回到对话页开始使用。

会话、附件与设置都只存在本机；导出的 `.ggbak` 备份包含会话与偏好设置。

## 版本与更新

- 版本号规则、发版步骤见 [docs/VERSIONING.md](docs/VERSIONING.md)；
- 应用内更新：进 App 时静默查一次（24 小时最多一次，可「跳过此版本」），也可以「设置 → 关于 → 检查更新」手动触发；
  拉取仓库根目录的 `latest.json`（首选 `raw.githubusercontent.com`，不通时自动回退到 `gh-proxy.com` 镜像）后比对 `versionCode`；
- 完整流程见 [docs/UPDATE-FLOW.md](docs/UPDATE-FLOW.md)。

## 目录结构

```
app/src/main/java/com/ggchat/android/
├── core/            协议层（Anthropic 兼容后端、SSE 解析、模型与工具定义）
├── data/            本地存储（会话、设置、备份、聊天背景、更新检查）
├── audio/           录音、频谱、音频后处理
└── ui/              Compose 界面（chat / call / settings / theme / components）
```

## 许可

[AGPL-3.0](LICENSE)。

## 声明

- 本项目为非官方客户端，与 DeepSeek 官方无隶属关系，也不代表其立场；
- 仓库为独立实现，不含官方闭源 App 的代码与商标素材（图标为自绘或开源图标）；所用开源组件见 [NOTICE.md](NOTICE.md)；
- 使用本项目产生的任何内容与后果由使用者自行承担，请遵守 DeepSeek 的服务条款。

## English

Unofficial, open-source **Android client for the DeepSeek API** — Kotlin + Jetpack Compose.

- **Bring your own API key** (no account, no ads, no in-app purchases); chats, attachments and settings stay on the device.
- **UI and motion parity** with the official app: quick/expert mode switch, deep-thinking and smart-search toggles, auto read-aloud, side drawer, hold-to-talk with slide-up-to-cancel.
- **Real-time progress in the notification shade** while a reply streams (characters + elapsed time).
- **In-app update check** on launch with mirror fallback; ~4 MB R8-minified APK, Android 7.0+.

Download: <https://github.com/ikunboy982688/ggchat/releases/latest> · Not affiliated with DeepSeek.
