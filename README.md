# Block Party (mfbpa)

致敬同人益智平台游戏 **Mario Forever: Block Party** 的 Android 原生复刻工程。核心玩法还原原作的「不能跳的马里奥式推方块解谜」：马里奥**不能跳跃**，只能靠走路、爬梯子、放梯子、放砖块垫脚与炸弹开路，把橙色魔法木砖 **W** 推入水/岩浆或炸掉（部分关卡禁止炸 W），解开开关铁门与 Boss 谜题。包含群岛世界地图、101 关原版结构、三条支线、三艘隐藏跳关船、Boss 解谜关、JSON 关卡导入导出与内置关卡编辑器。

> **版权与素材声明**：本项目与任天堂（Nintendo）及 Softendo / Buziol Games 无任何隶属或授权关系，仅作玩法学习与非商业粉丝向致敬。仓库内所有贴图均为代码程序化绘制的原创像素美术，所有音效与背景音乐均为程序合成的原创芯片音乐，不包含任何从原作或任天堂提取的美术、音频资源。可选的本地素材包覆盖目录永远不会被打包进 APK，也不会被提交进 Git。

## 功能与页面

- **标题主页（Home）**：显示五段版本号、冒险通关进度（x/101）与跳关船发现进度，提供「冒险世界地图」「继续上次关卡」「关卡编辑器」「自制关卡库」「设置 · 应用内更新 · 素材包」入口；有可用更新时显示角标提醒。
- **世界地图（World Map）**：`2760 × 860` 虚拟坐标群岛海图，支持单指拖动平移、双指缩放、「全图 / 定位 / 放大 / 缩小」按钮；键盘方向键/WASD 在已可见节点间寻路，回车/空格进入。
  - 节点颜色与图标含义：**绿色圆点**＝已解锁可通行（含跳关变绿授权，尚未通关）；**金色星星圆点**＝已亲自通关；**灰色锁点**＝未解锁；**紫色**＝已发现的跳关船；**金色皇冠**＝Boss 关卡；**金色脉动圈 + 红帽标记**＝当前光标。
  - 单击节点选中并查看右侧详情（中文名、主题、最佳金币、跳关规则说明），再次点击同一节点（或点「进入关卡」）开始游戏。
- **游戏画面（Gameplay）**：60Hz 固定步长模拟与插值渲染，像素风代码绘制精灵与主题背景，放置梯子/砖块前显示预览虚影。顶部 HUD 显示剩余目标数、金币/目标金币、三道具余量、Boss 血量、飞船限时与告示牌文字。
- **暂停与结算**：暂停菜单可继续、重开、切换预览虚影或退出；失败弹窗给出具体死因中文说明与关卡提示；通关弹窗统计用时、金币、剩余道具与 Boss 击破情况，并可直接跳转推荐下一关。
- **设置（Settings）**：音乐/音效开关、预览虚影开关、自由选关模式、本地素材包覆盖目录管理（含一键复制 adb 命令、支持文件名表与刷新素材）、重置冒险进度（带二次确认）、Channel A 应用内更新完整界面。
- **自制关卡库与关卡编辑器（Editor）**：内置可视化关卡编辑器（绘制/拖拽画笔、Boss 放置与参数、告示牌文字编辑、全部关卡元数据与实时中文校验、一键试玩往返且保留草稿）。自制关卡以独立 JSON 文件保存在内部存储 `files/custom_levels/`，支持 SAF 文件导入/导出 JSON、复制 JSON 到剪贴板，以及从任意战役关卡（含隐藏跳关船）复制模板改造。

## 操作

横屏锁定（`AndroidManifest.xml` 中 `screenOrientation="sensorLandscape"`），沉浸式全屏，游戏运行时保持亮屏。物理键盘（含手柄十字键 `DPAD_*`）与多点触控可同时混用。

> **Android 16 / 17 大屏横屏兼容说明**：自 Android 16（API 36）起，targetSdk ≥ 36 的应用在 `sw ≥ 600dp` 大屏（平板、展开的大折叠、桌面窗口模式）上的 `screenOrientation` 会被系统忽略。本项目在 `<application>` 上声明了 `android:appCategory="game"`（官方对 API 36 与 API 37 均豁免游戏类别的方向限制），同时声明了 `android.window.PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY=true` 作为 API 36 的额外退出保障；并在 `MainActivity` 声明了 `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden|uiMode"`，即使窗口尺寸变化也只回调 `onConfigurationChanged` 重刷沉浸栏而不重建 Activity，避免正在进行的引擎状态与编辑器草稿丢失。

### 游戏内操作

| 动作 | 触屏 | 键盘 / 外接方向键 |
| --- | --- | --- |
| 左右移动 / 推砖 | 左下十字键左、右；斜方向同时输出两个方向（可边走边推/调整） | `←` `→` 或 `A` `D` |
| 爬梯子（上/下） | 左下十字键上、下 | `↑` `↓` 或 `W` `S` |
| 走离平台下落 | 直接往平台外走（马里奥无跳跃键） | `←` 或 `→` 走出边缘 |
| 放炸弹 | 右下「炸弹」按钮（按下瞬间触发） | `Space`（空格） |
| 放梯子 | 右下「梯子」按钮 | `L` |
| 放砖块（中性） | 右下「砖块」按钮（同时不按方向或按住左右/上） | `B` 或 `K`（不按 `↓`/`S`） |
| 向下放砖块 / 向下放梯子 | 左下十字键按住「↓」的同时点「砖块」「梯子」 | 按住 `↓` / `S` 的同时按 `B`/`K` 或 `L` |
| 重开本关 | 顶部「重开」或暂停菜单「重新开始本关」 | `R` |
| 暂停 / 继续 | 顶部「暂停」或暂停菜单「继续」 | `P` 或 `Esc`（Android 返回键同暂停） |
| 提示 / 退出 | 顶部「提示」（开关关卡提示卡）、「退出」（二次确认） | 鼠标/触屏点击顶部按钮 |

多点触控 D-pad 说明：方向判定以十字键圆心为中心做 8 方位扇区（每 45° 一个扇区，中心约 17% 半径内为死区）。支持多根手指同时按住不同方向，方向取并集；所有手指抬起、切后台或弹出菜单时自动清空触控方向，防止「粘键」。三道具按钮均在手指按下瞬间立即触发，按住不会连发；键盘道具键忽略系统自动重复（`repeatCount > 0`）。输入控制器对道具做每帧边沿队列（最多缓存 3 次），高速连点也不会丢操作。

### 世界地图与菜单键盘操作

- 世界地图：`←` `→` `↑` `↓` / `WASD` 在四个方向找最近的可见相邻节点移动光标（自动居中镜头），`Enter` / `Space` 进入当前光标所在且已解锁的关卡，`Esc` 返回标题。
- 标题主页：`Enter` 打开世界地图。设置与关卡库页面：`Esc` 返回。
- 关卡编辑器内 `Esc`：弹出「继续编辑 / 不保存退出 / 保存并退出」确认（无改动时直接退出）。

### 梯子与砖块放置规则（重要）

马里奥没有跳跃能力，**抬升自己或跨越 1 格台阶只能靠梯子或砖块**：

1. **中性放砖块（`brickPreview(false)`，青色/预览虚影提示）**：
   - 优先尝试放在身体高度正前方一格 `(marioX + facing, marioY)`：若马里奥站在地面上（或梯子上）、头顶上方一格与砖块上方一格均无遮挡且非水/岩浆，则马里奥会**自动迈上这块砖的顶部**（预览标记 `willStepUp = true`），从而登上原本跳不上去的一格台阶。
   - 若头顶空间不足（低天花板下不能抬升），自动回退为填在**正前方脚下坑位** `(marioX + facing, marioY + 1)` 或**正下方脚下坑位** `(marioX, marioY + 1)`，不抬升马里奥，用来垫平坑洞铺路。
2. **按住 ↓ 放砖块（`brickPreview(true)`，「填坑模式」）**：
   - 只尝试填**正前方脚下一格** `(marioX + facing, marioY + 1)`，其次填**自身正下方** `(marioX, marioY + 1)`，**绝不抬升马里奥**。
   - 适合在悬崖边低头把坑填平成地板而不把自己顶到尖刺/炮弹高度，或给身后的木砖铺路。放置砖块需要该格地形为空气 `EMPTY`、无方块、不是马里奥所在格、无已放置炸弹。
3. **玩家放置砖块的特性**：玩家用道具放出的砖块（`placedBrick` 标记）**不受重力悬空固定在原地**，因此可以在半空中搭桥、造台阶；但它**不可被推动**，并且会被炸弹炸毁（遇到水不会沉底，适合在液体上方架桥，但要注意别挡住自己走位）。
4. **梯子放置规则（`ladderPreviewCell`）**：
   - 梯子只能放在**空气地形 `EMPTY`** 格（不能盖在钢块/水/岩浆/开关/铁门/现有梯子上），该格须无方块、无炸弹。
   - 不按 ↓ 时：若马里奥已站在梯子上，优先放在**头顶上方一格**接续梯子向上延伸（其次原地）；否则优先放在**自身所在格**（脚下有支撑时直接形成可爬的竖梯段），其次**脚下一格**或**身前一格**。站地面往上爬高台时直接放梯子即可。
   - 按住 ↓ 时：优先放在**脚下一格**（往脚下的平台坑洞里搭竖梯往下爬），其次自身所在格。
   - 梯子是**地形**而非可推动方块，炸弹爆炸会**炸断**爆炸格上的梯子（内置或后放的梯子都会被炸断），炸毁后该格恢复空气。

## 地图图例与方块/道具一览

关卡 JSON 中的 `grid` 是字符串数组，每个字符代表一格。图例顺序与 `LevelData.LEGEND_CHARS = ".#=~!HsG<>OWBIC*+Lk^P"` 完全一致（编辑器调色板也按此顺序展示）：

| 字符 | 名称 | 内部常量 / 方块类型 | 行为与用途 |
| --- | --- | --- | --- |
| `.` | 空气 | `Tile.EMPTY` | 空白格（编辑器中为橡皮擦） |
| `#` | 地面 | `Tile.SOLID` | 实心地面，外观随主题变化（草地/冰岩/云砖/熔岩砖/城堡砖/飞船甲板）；不可推动、炸不坏，阻挡炮弹与爆炸 |
| `=` | 钢铁 | `Tile.STEEL` | 钢块地形；不可炸毁，阻挡炮弹与爆炸（加农炮旁常用） |
| `~` | 水 | `Tile.WATER` | 玩家掉入立即溺水死亡；自然方块（W/B/I/C）落入直接沉没消除（W 沉没计入消除目标！） |
| `!` | 岩浆 | `Tile.LAVA` | 玩家掉入立即烫死；自然方块落入直接沉没消除 |
| `H` | 梯子（固定地形） | `Tile.LADDER` | 可上下攀爬；炸弹会炸断；方块不能推入有梯子的格子 |
| `s` | 开关 | `Tile.SWITCH` | 被炮弹击中时切换铁门开闭（`gatesOpen = !gatesOpen`）；**被炸弹炸坏后变为 `SWITCH_BROKEN` 并永久固定为切换后的铁门状态**（开关冻结，铁门不再改变） |
| `G` | 铁门 | `Tile.GATE` | 由 `gatesOpen` 控制开闭；关闭时挡住玩家与方块，开启时可穿过；关闭时阻挡爆炸 |
| `<` | 左向加农炮 | `Tile.CANNON_L` | 按 `cannonPeriodTicks` 周期向左发射炮弹 |
| `>` | 右向加农炮 | `Tile.CANNON_R` | 按 `cannonPeriodTicks` 周期向右发射炮弹 |
| `O` | 传送光环 | `Tile.RING` | 马里奥触碰时，若 `warpTo` 非空则进入跳关传送（`Status.WARPED` → `warpTargetId = warpTo`）；光环本身有冷却防反复触发 |
| `W` | **魔法木砖（关卡目标）** | `BlockKind.WOOD` | **核心目标**：可推动、受重力下落、会被炸弹炸毁、落入水/岩浆沉没。消除全部 `W`（且金币达标）即过关。`noBombTargets = true` 时爆炸波及 `W` 会直接判玩家失败 |
| `B` | 普通木箱 | `BlockKind.CRATE` | 可推动、可炸毁、受重力下落、入水沉没；**非目标**，消掉它不算过关（Boss 战掉落的掩护箱也是 `CRATE`） |
| `I` | 铁块 | `BlockKind.IRON` | **不可推动、炸不坏、阻挡爆炸延伸**，但**受重力下落并会沉入水/岩浆**。可用炸弹炸掉它脚下的木箱让它砸向刺猬或改变落点；落在马里奥头上也会砸伤人！ |
| `C` | 冰块 | `BlockKind.ICE` | 可推动、**一颗炸弹即可炸碎**、受重力下落、入水沉没；非目标方块 |
| `*` | 金币 | `ItemKind.COIN` | 马里奥走过拾取；`requiredCoins > 0` 时必须累计收集达到 `requiredCoins` 才会触发过关 |
| `+` | 炸弹补给包 | `ItemKind.BOMB` | 拾取后炸弹库存 +1（`BombPlaced` 放置炸弹时消耗 1 个库存） |
| `L` | 梯子补给包 | `ItemKind.LADDER` | 拾取后梯子库存 +1 |
| `k` | 砖块补给包 | `ItemKind.BRICK` | 拾取后砖块库存 +1 |
| `^` | 刺猬怪 | 实体 `hedgehogs` | 在地面上按 `HEDGEHOG_STEP_TICKS` 来回巡逻，遇墙/台阶/液体边缘转向；**马里奥碰到即死**（可用炸弹炸死，爆炸范围内清除） |
| `P` | 马里奥出生点 | 玩家起点 | 每关**有且仅有一个**；在编辑器放置新 `P` 会自动移除旧 `P` |

过关判定（非 Boss 普通关）：所有目标 `W` 消除（沉没或炸毁）且 `coinsCollected >= requiredCoins` → `Status.WON`。Boss 关卡目标为**击败 Boss**（HP 归零），Boss 死亡时所有残余 `W` 自动魔法消散并直接达成过关条件。

## 物理、挤压、炸弹与 Boss 机制

以下常量集中在 `game/Tile.kt` 的 `object GameTuning` 中（60 tick = 1 秒）：

| 常量 | 当前值 | 含义 |
| --- | --- | --- |
| `FPS` | 60 | 固定模拟频率（`GameView` 用 1/60s 累加器步进，单帧最多追 5 tick 防螺旋卡顿，渲染做位置插值） |
| `PLAYER_STEP_TICKS` | 8 | 玩家走一格耗时（约 0.13s） |
| `PLAYER_CLIMB_TICKS` | 9 | 爬梯子一格耗时 |
| `PLAYER_FALL_TICKS` | 4 | 玩家自由下落一格耗时 |
| `BLOCK_FALL_TICKS` | 4 | 自然方块下落一格耗时（每 4 tick 重力步进一次） |
| `PROJECTILE_STEP_TICKS` | 4 | 炮弹/魔法弹/火焰弹每格推进间隔 |
| `HEDGEHOG_STEP_TICKS` | 28 | 刺猬巡逻移动间隔 |
| `CRUSH_MIN_FALL_DIST` | 2 | 方块砸中玩家致命所需的最小已下落落差 |
| `BOMB_FUSE_TICKS` | 110 | 炸弹引信长度（约 1.83s） |
| `BOMB_BLAST_RADIUS` | 2 | 爆炸向上下左右四个方向各延伸的最大格数 |
| `CHAIN_FUSE_TICKS` | 10 | 连锁引爆引信：处于爆炸格内的其他炸弹引信被压到 ≤10 tick（约 0.17s）后接连爆炸 |
| `BOSS_STUN_TICKS` | 300 | Boss 受击后停止新一轮弹幕齐射的眩晕时长（5 秒） |
| `BOSS_BURST_SPACING` | 16 | Boss 一次三连发弹幕内每发间隔 tick |
| `BOSS_BOMB_ASSIST_TICKS` | 420 | Boss 战防死锁补给计时（7 秒） |
| `WARP_COOLDOWN_TICKS` | 40 | 光环触发后的冷却 tick 数 |

### 推箱、重力与「压死 / 头顶托砖（Wedge）」规则

- **水平推动**：马里奥走向相邻方块 `W` / `B`（未放置砖）/ `C` 时尝试将其沿方向推一格。目标格必须在界内、非硬地形（`SOLID`/`STEEL`）、开启的铁门可通过，且**不能是梯子 `LADDER`、光环 `RING`、开关 `SWITCH`**、不能已有方块或炸弹。一次只能推动单格后方为空的方块（不连锁推两个叠在一起的箱子）。`I` 铁块与玩家放置的砖块不可推动。
- **自然方块重力**：`W`、`B`（含 Boss 掉落箱）、`I`、`C` 每 `BLOCK_FALL_TICKS`（4 tick）检查下落；下方是水或岩浆时直接沉没消失；掉出地图底部边界也视为沉底清除并播放水花。
- **方块砸死判定（`CRUSH_MIN_FALL_DIST = 2`）**：
  - 若一个方块**已经下落了 ≥ 2 格**后撞上马里奥所在格 → 马里奥被压扁，死亡原因 `CRUSHED`（被落下的方块压扁了）。因此铁块 `I`、木砖从高处落下都是危险物。
  - 若方块仅因马里奥从它上方走开、或相邻放置造成的**零落差/极短落差贴合**（落在马里奥头顶或擦到头顶而累计下落距离 `< 2`），马里奥会用头**托住**方块——方块停在马里奥头上不掉下来（原作经典「顶砖/夹缝（wedge）」技巧）。玩家可以利用头顶托砖临时卡住落点，但要小心它在下方重新获得 ≥2 格落差后再砸下。
- **开关、铁门与炮弹**：加农炮按 `cannonPeriodTicks` 发射炮弹，炮弹沿直线前进（每 `PROJECTILE_STEP_TICKS` 一格），遇到硬地形、关闭的铁门、方块或世界边界消失；炮弹碰到马里奥 → `CANNONBALL` 死亡；炮弹击中开关 `s` → `SwitchToggled` 切换铁门开闭。用**炸弹炸开关**会把它炸成 `SWITCH_BROKEN`，同时把 `gatesOpen` 取反一次并**永久冻结**为当前开/关状态（适合把烦人的周期性铁门永久锁在开启状态，但无法再次改变）。
- **炸弹爆炸形状与阻挡**：炸弹引信 `BOMB_FUSE_TICKS = 110` tick，爆炸范围是以炸弹格为中心的**十字形**（上下左右各最多 `BOMB_BLAST_RADIUS = 2` 格，含中心格）：
  - 遇到实心地面/钢铁 `SOLID`/`STEEL`、关闭的铁门直接停止延伸（不波及墙后）；
  - 遇到 `IRON` 铁块在铁块前停止（铁块本身不被摧毁也不进入爆炸格）；
  - 其余方向遇到第一个方块（`W`/`B`/`C`/放置砖）会把它所在的格子纳入爆炸并摧毁它，然后**停止继续向该方向延伸**（不会穿过木箱炸到后面的方块）；
  - 爆炸格上的固定梯子被炸断；开关被炸坏并冻结铁门；爆炸格上的刺猬被炸死；未被摧毁波及的炸弹在范围内会被连锁引爆（`CHAIN_FUSE_TICKS = 10`）。
  - 玩家自身处在爆炸格内 → 被炸死（`EXPLOSION`）。若 `noBombTargets = true` 且爆炸格包含任意 `W` → 立刻判失败（`BOMBED_FORBIDDEN_BLOCK`）。Boss 战中爆炸波及 Boss 的 2×2 身体任意一格且不在无敌期内即造成伤害。
- **全部死亡原因**（UI 均有对应中文文案）：
  - `CRUSHED` 被落下的方块压扁（落差 ≥2）
  - `DROWNED` 落水溺水 / `LAVA` 掉入岩浆
  - `EXPLOSION` 被自己炸弹炸到 / `BOMBED_FORBIDDEN_BLOCK` 本关禁止炸毁目标木砖却炸到了 `W`
  - `CANNONBALL` 加农炮弹 / `FIREBALL` 酷霸王火焰 / `MAGIC_BOLT` 卡美克魔法弹
  - `HEDGEHOG` 碰到刺猬怪 / `BOSS` Boss 相关击杀 / `TIME_UP` 限时耗尽（飞船关卡超时即失败）

### Boss 关机制（卡美克 KAMEK 与酷霸王 BOWSER）

- **体型与攻击**：Boss 占 2×2 格（`x..x+1`, `y..y+1` 为左上角坐标）。按 `periodTicks` 周期准备一次 **3 连发弹幕**（每发间隔 `BOSS_BURST_SPACING = 16` tick）：卡美克发射**魔法弹**（`MAGIC_BOLT`），酷霸王发射**火焰**（`FIREBALL`）。若配置了 `boss.drops` 坐标列表，Boss 还会按 `periodTicks / 2` 周期轮流从这些投放点落下掩护木箱 `CRATE`（非目标方块，可推可炸）。Boss 本体不可推动，也不受重力下落。
- **用炸弹攻击 Boss**：把炸弹引到爆炸十字能覆盖 Boss 2×2 身体的任意一格即可造成 1 点伤害。Boss 初始 `hp` 由关卡定义（`hp >= 1`）。
- **受击眩晕与无敌间隔**：每次命中 Boss：`HP - 1`、`bossStunTicks = 300`（5 秒内**不再发起新的 3 连发弹幕**，正在进行的齐射被中断清空；掩护箱掉落仍按原计时继续），并获得 `bossInvulnTicks = 60`（1 秒无敌间隔，防止一次连锁爆炸在同一帧内把 Boss 秒杀多次，因此高 HP Boss 需要用多颗分批爆炸的炸弹或多次攻击击败）。
- **防死锁炸弹补给**：只要 Boss 存活，当玩家**剩余炸弹库存为 0 且场上没有未爆炸弹**时，内置计时器累计到 `BOSS_BOMB_ASSIST_TICKS = 420`（7 秒）后，会自动在玩家附近寻找空地生成一个 `+` 炸弹补给包，确保 Boss 关永远不会因为炸弹用光而死局。
- **击败 Boss 通关**：Boss HP 归零时立即清除场上所有魔法弹与火焰弹，触发「魔法消散（Dispel）」——**关卡内所有剩余的 `W` 魔法木砖全部化作光点消散**，随即判定过关（`Status.WON`，`bossDefeated = true`）。

## 101 关原版结构与跳关规则

关卡总数严格对齐原作 **101 关**（`Campaign.levels` 共 101 个，`WorldMap` 节点数一致）：

| 分组 | 编号范围 | 数量 | 说明 |
| --- | --- | --- | --- |
| 主线 1 岛（微风草原 GRASS） | `1-1` ~ `1-22` | 22 | 初始解锁 `1-1`，通关 `1-N` 解锁主线后继 `1-(N+1)` 及相连的支线/支线回接点 |
| 主线 2 岛（寒冰洞窟 ICE） | `2-1` ~ `2-25` | 25 | 由 `1-22` 通往 `2-1` |
| 主线 3 岛（云端群岛 SKY） | `3-1` ~ `3-18` | 18 | 由 `2-25` 通往 `3-1` |
| 主线 4 岛（酷霸王城 CASTLE） | `4-1` ~ `4-12` | 12 | 由 `3-18` 通往 `4-1`（`4-12` 含最终 Boss 酷霸王等 Boss 关卡） |
| 支线 A（Branch A） | `A-1` ~ `A-7` | 7 | 挂在 `1-5` 分出，于 `A-7` 汇回 `1-14` |
| 支线 B（Branch B） | `B-1` ~ `B-7` | 7 | 挂在 `2-6` 分出，于 `B-7` 汇回 `2-19` |
| 支线 C（Branch C · 筑城砖） | `C-1` ~ `C-7` | 7 | 主线外独立支线（`C` 段 7 关连链，主题为砖块/熔岩筑城解谜） |
| 隐藏跳关船（Warpships，编号 `Z-*`） | `Z-1`, `Z-2`, `Z-3` | 3 | 不在常规主线解锁链里，必须先找到对应隐藏光环**发现**（`discoveredWarps`）后才在世界地图出现并可随时登船 |

合计：主线 77（22+25+18+12）+ 支线 21（3×7）+ 隐藏跳关船 3 = **101 关**。主题还包含 `LAVA`（熔岩炼狱）、`CASTLE`、`SHIP`（跳关飞船专用甲板）。

### 三艘跳关船与「跳关变绿但终点仍需亲自通关」规则

| 跳关船 | 入口位置（藏有通往它的 `O` 光环的关卡） | 跳关船 ID | 抵达终点光环后解锁的目的地（`warpUnlocks`） | 飞船限时 | 沿途变绿可通行的范围（`warpUnlockSet(origin, dest)`） |
| --- | --- | --- | --- | --- | --- |
| 跳关船 1 | `1-7` | `Z-1` | `1-20` | 55 秒 | 主线顺序中从 `1-7` 之后到 `1-20` 之前的关卡（`1-8` ~ `1-19`） |
| 跳关船 2 | `2-3` | `Z-2` | `3-1` | 60 秒 | 主线全局顺序 `mainOrder` 中从 `2-3` 之后到 `3-1` 之前的跨岛区间（`2-4` ~ `2-25`） |
| 跳关船 3 | `3-4` | `Z-3` | `3-15` | 65 秒 | 主线顺序中从 `3-4` 之后到 `3-15` 之前的关卡（`3-5` ~ `3-14`） |

**跳关完整流程与规则**（严格按原作语义实现）：

1. **发现飞船**：在 `1-7` / `2-3` / `3-4` 内找到隐藏的 `O` 光环（跳关船专用关卡 `Z-1/Z-2/Z-3` 的 `warpTo` 为 `null`，入口关的 `warpTo` 指向对应 `Z-*`，`warpUnlocks` 为 `null`）。踩上光环后弹出「发现隐藏跳关船」对话框：
   - 游戏立即把目标 `Z-*` 写入 `progress.discoveredWarps` 持久化（之后它永久出现在世界地图上，可随时从地图登船重玩）；
   - 玩家可当场选择「登船出发」进入飞船，或选「继续本关」通过 `engine.resumeAfterWarpDialog()` 回到光环旁继续挑战原关卡（不会强制跳关），也可返回世界地图。
2. **驾驶飞船**：跳关船是 `Theme.SHIP` 的高难度动作解谜关，有 `timeLimitSec`（55/60/65 秒）限时，顶部 HUD 显示剩余秒数（≤10 秒变红警示）。**时间耗尽直接失败（`TIME_UP`）**。飞船关的通关出口是终点处的 `O` 光环，踩上即触发 `Status.WARPED` 并携带 `warpTargetId = level.warpTo`（目的地关卡 ID）。
3. **抵达目的地结算（`recordClear` 特判 `Z-*` 且 `warpUnlocks` 非空）**：
   - 把飞船自身 ID（如 `Z-1`）加入 `progress.cleared`（记录为已通关飞船）；
   - 计算跳过区间 `granted = WorldMap.warpUnlockSet(origin, level.warpUnlocks)`，把其中沿途关卡加入 `progress.warpGranted`（**跳关变绿授权集合**）。
   - **重要区别**：沿途跳过的关卡只是进入 `warpGranted` 而**不进入 `cleared`**！因此它们在世界地图上显示为**绿色可通行节点**（可以直接进入挑战），从地图通行规则上也视为已打通道路，但「已通关」星星数不会虚假增加。
   - **目的地关卡（`1-20` / `3-1` / `3-15`）也会被解锁变绿，但同样不在 `cleared` 中**！按照跳关规则，**目的地关卡必须由玩家亲自通关一次**才会计入已通关并正常解锁其后继主线。结算弹窗会明确列出本次变绿的关卡区间并提示玩家这一点，提供「立即前往 `<目的地>` 亲自通关」和「返回世界地图查看绿色跳关路线」两个按钮。
4. **解锁算法与自由选关**：
   - `WorldMap.computeUnlocked(cleared, warpGranted, discoveredWarps)`：某节点的后继若前置在 `cleared` 或 `warpGranted`（或前置为已被发现的跳关船）中，则判定为已解锁。
   - 设置里的「自由选关模式（`freeSelectUnlocked`）」开启后，所有非隐藏关卡（不含 `Z-1/Z-2/Z-3`）直接可选，但**跳关船仍需先找到隐藏光环发现**，且不篡改真实 `cleared` 存档。关闭自由选关后立即恢复严格存档解锁。
   - 存档保存在 SharedPreferences `mfbpa_progress`，包含 `cleared`、`warpGranted`、`discoveredWarps`、`bestCoins`（每关历史最多金币）、`lastPlayedNode`（主页「继续上次」）与 `cursorNode`（地图光标位置）。

## 关卡 JSON 格式与内置编辑器

### JSON 结构

关卡 JSON 以 UTF-8 编码存储，核心网格字段名为 **`grid`（字符串数组，每行一个字符串）**；完整 `formatVersion` 为 `1`。以下是一个可直接在「自制关卡库 → 导入 JSON 文件」导入的完整最小示例（已通过 `validate()` 校验）：

```json
{
  "formatVersion": 1,
  "id": "demo_bridge",
  "title": "Demo Bridge",
  "titleZh": "示例：填坑过水沟",
  "theme": "GRASS",
  "grid": [
    "========================",
    "=......................=",
    "=......................=",
    "=......................=",
    "=......................=",
    "=......................=",
    "=..P....W.W............=",
    "############~~~~########",
    "========================"
  ],
  "bombs": 3,
  "ladders": 4,
  "bricks": 6,
  "requiredCoins": 0,
  "noBombTargets": false,
  "gatesOpen": false,
  "cannonPeriodTicks": 160,
  "timeLimitSec": 0,
  "signs": [
    { "x": 2, "y": 6, "text": "Hint", "textZh": "按住下方向键点砖块可填坑，但 W 落水也算消除！直接把它推下水吧。" }
  ],
  "hints": [
    "把两块 W 推进水里或炸掉即可过关（本关不禁止炸 W）。",
    "空格放炸弹，L 放梯子，B 放砖块。"
  ]
}
```

字段说明：

- `id`：`[A-Za-z0-9_-]{1,24}`。`CustomLevelStore` 以 `sanitizeId(id)` 作为文件名 `<id>.json` 原子写入（临时文件 `.tmp` rename），同 `id` 覆盖保存。
- `title` / `titleZh`：英文/中文标题。
- `theme`：`GRASS`、`ICE`、`SKY`、`LAVA`、`CASTLE`、`SHIP`（不区分大小写读取，非法值回退 `GRASS`）。
- `grid`：宽度 8~40、高度 6~20，行列数不足 `gridWidth`/`gridHeight` 时用 `.` 补齐（`normalizedRows()`）；每格必须是 `LEGEND_CHARS` 内字符。
- `bombs` / `ladders` / `bricks`：初始三道具数量（0~99）。
- `requiredCoins`：过关所需金币数（0 表示不要求金币，但必须 `<=` 关卡内 `*` 总数）。
- `noBombTargets`：为 `true` 时爆炸波及 `W` 直接判负。
- `gatesOpen`：铁门初始开启状态。
- `cannonPeriodTicks`：加农炮发射周期（帧，40~3600，默认 160）。
- `timeLimitSec`：限时秒数（0 表示无限制）。
- `warpTo`（可选字符串）：设置后关内 `O` 光环才会生效，踩上后跳到 `warpTo` 指定的关卡 ID。
- `warpUnlocks`（可选字符串）：跳关船专用目的地 ID（`1-20`、`3-1`、`3-15`）。非空时 `timeLimitSec` 必须 `> 0`。
- `boss`（可选对象）：`{ "type": "KAMEK"|"BOWSER", "x": Int, "y": Int, "periodTicks": Int, "hp": Int, "drops": [[x, y], ...] }`。`fromJson` 读取时把 `periodTicks` 收敛到 `60..3600`（默认 360）、`hp` 收敛到 `1..99`（默认 3）；`validate()` 要求 `type` 为 `KAMEK`/`BOWSER`、`x in 0 until w-1`、`y in 0 until h-1`（留出 2×2 身体空间）、`hp >= 1`。
- `signs`（可选数组）：`{ "x", "y", "text", "textZh" }`，玩家在牌子相邻格时屏幕下方弹出 `textZh` 气泡。
- `hints`（可选字符串数组）：关卡提示文本，可通过顶部「提示」按钮随时展开，失败弹窗也会自动附上。

**`validate()` 校验条件汇总**：`id` 格式合法；宽 8~40、高 6~20；无未知字符；恰好 1 个 `P`；`requiredCoins` 不超过实际金币数；至少有 1 个 `W`、Boss 或非空 `warpTo` 三者之一作为通关/出口目标；`warpUnlocks` 非空必须 `timeLimitSec > 0`；Boss `type` 为 `KAMEK`/`BOWSER`、坐标不越界、`hp >= 1`。未通过 `validate()` 的草稿不能试玩、不能保存（但导出/复制 JSON 仍可用于备份未完成的草稿）。

### 编辑器使用说明

- **三种模式**：
  - `绘制`：顶部水平滚动调色板选择 21 种字符（`.` 为橡皮擦，标签显示 `⌫`），在网格上**按住拖动即可连续绘制**（自动跳过已处理的同一格）；放置 `P` 自动清除全图旧 `P`。
  - `Boss`：点击网格任意位置放置/移动 Boss 左上角（自动夹在 `0..w-2`、`0..h-2`），绘制紫色半透明 2×2 足迹与金色边框；可切换 `KAMEK` / `BOWSER`、调整 HP（1~20）与攻击周期（60~900 帧，步进 30），或「移除 Boss」。注：`boss.drops` 掩护箱落点可通过导入 JSON 精细指定，编辑器默认保留已有 `drops` 中未越界的坐标。
  - `告示牌`：点击任意格子弹出文字编辑对话框，保存 / 修改 / 删除该格告示牌；牌子在网格右上角以金色圆点标记显示，不会改变底层地形。
- **右侧参数面板**：ID、中/英文标题、主题、网格宽高（调整宽高时自动保留重叠区域内容、新增底行补 `#` 地面、自动收敛越界 Boss 与裁掉越界牌子）、三道具数量、所需金币、加农炮周期、限时、禁止炸 W、铁门初始开启、`warpTo` / `warpUnlocks`（带规则说明）、多行提示（一行一条）。底部实时显示 `validate()` 的中文错误列表与智能提示（例如「设置了 warpTo 但网格里没有 O 光环」）。
- **草稿跨试玩保留**：点击「▶ 试玩」（仅在校验通过时可点）会把当前草稿存入 `AppState.editorDraft` 并进入游戏；试玩胜利或退出时选「返回编辑器」，会回到同一个编辑器实例草稿状态（包括尚未保存的修改），可反复「改 → 试 → 改」。
- **保存 / 另存副本 / 导出 / 复制 JSON / 返回**：
  - `保存`：写入 `files/custom_levels/<sanitizeId(id)>.json`；若从已有自制关卡进入编辑器并修改了 ID，保存新文件后会自动清理旧 ID 文件，避免残留重复关卡。
  - `另存副本`：自动分配不与库内冲突的新 `id`（如 `my_level-2`）并保存为新关卡，同时把编辑器当前 ID 切换为该副本 ID。
  - `导出 JSON`：调用系统 SAF 创建文件（`CreateDocument("application/json")`）写出格式化 JSON；写失败时也会提示改用「复制 JSON」兜底。
  - `复制 JSON`：直接复制完整格式化 JSON 字符串到剪贴板（无需文件权限）。
  - `返回`：若草稿有未保存修改或存在校验错误，弹出「继续编辑 / 不保存退出 / 保存并退出」确认框。

## 本地素材包覆盖（可选，永不打包进 APK）

默认情况下 APK **100% 使用原创代码像素画与程序合成芯片音**，不内置任何第三方素材。如果玩家在自己设备上拥有合法素材文件，可在「设置 → 本地素材包覆盖（可选）」中开启开关后使用同名文件覆盖：

- **覆盖目录**：`File(context.getExternalFilesDir(null) ?: context.filesDir, "asset-pack")`，即 `/sdcard/Android/data/<包名>/files/asset-pack/`（若外部存储不可用回退内部存储 `files/asset-pack`）。设置页会显示当前实际绝对路径，并提供「复制 adb 命令」按钮（一键复制 `adb push ./asset-pack/. /sdcard/Android/data/<包名>/files/asset-pack/`）。
- **安全约束**：文件仅在运行时读取，**不放在 `src/main/assets` 或 `res` 中**，仓库根目录 `/asset-pack/` 已加入 `.gitignore`。逻辑素材名经 `AssetPackOverride.sanitizeName` 过滤（防路径穿越），不支持绝对路径或 `..` 跳出覆盖目录。缺少的同名文件自动静默回退内置绘制/合成版本。
- **立即生效**：设置页「刷新素材」与游戏恢复前台时会清除贴图与音频路径缓存重新扫描；游戏内每关开始会同步覆盖目录开关。
- **支持的图片文件名（`<name>.png`，透明背景，任意尺寸最近邻缩放；普通格建议 16×16，`kamek`/`bowser` 建议 32×32）**：

  `mario.png`, `mario_climb.png`, `mario_win.png`, `mario_dead.png`, `wood.png`, `crate.png`, `brick.png`, `iron.png`, `ice.png`, `ground.png`, `steel.png`, `ladder.png`, `water.png`, `lava.png`, `gate.png`, `switch_on.png`, `switch_off.png`, `switch_broken.png`, `cannon_l.png`, `cannon_r.png`, `bomb.png`, `coin.png`, `ring.png`, `sign.png`, `hedgehog.png`, `kamek.png`, `bowser.png`

  其中 `brick.png` 对应玩家放置的砖块，`crate.png` 对应木箱，`wood.png` 对应目标魔法木砖 `W`，`switch_on.png` / `switch_off.png` 对应铁门开启/关闭时的开关显示状态。

- **支持的音频文件名（`.ogg` 或 `.wav`，同名 `.ogg` 优先于 `.wav`）**：
  - 音效名（全部 22 个，即 `SfxLibrary.sfxNames`）：`step`, `climb`, `push`, `thud`, `bomb_place`, `ladder_place`, `brick_place`, `explode`, `splash`, `coin`, `pickup`, `cannon`, `switch_toggle`, `switch_freeze`, `hedgehog_die`, `boss_hit`, `boss_die`, `dispel`, `buzz`, `death`, `win`, `warp`。例如 `explode.ogg` 覆盖爆炸声、`coin.wav` 覆盖金币声。
  - 背景音乐名（`SfxLibrary.bgmNames`，按主题循环播放，共 6 首）：`bgm_grass`（草原）、`bgm_ice`（寒冰）、`bgm_sky`（云端）、`bgm_lava`（熔岩）、`bgm_castle`（城堡）、`bgm_ship`（飞船甲板）。内置曲目为「主旋律 + 贝斯 + 轻打击噪声」三轨合成的原创芯片音乐（方波/25% 脉冲/三角波/锯齿波/噪声通道），旋律段双遍拼接并做首尾平滑接缝，单首约 8~10 秒循环。
  - `AssetPackOverride.supportedAudioNames = sfxNames + bgmNames`（共 28 个音频逻辑名），设置页「支持的文件名」与 `presentSummary` 已放置文件统计均直接读取这些常量，永远与代码保持一致。

## 构建、CI 与测试

### 本地构建

需要 JDK 21 与 Android SDK（`compileSdk = 37`，`minSdk = 26`，`targetSdk = 37`）。

- `./gradlew testDebugUnitTest`：运行全部 JVM 单元测试。引擎（`GameEngine` 纯 Kotlin 状态机）、101 关战役生成与可解性回放、世界地图/跳关解锁、输入队列、仓库序列化、关卡编辑器纯逻辑、芯片合成器与更新器五段版本解析均在无 Android 设备环境运行。
- `./gradlew lintRelease`：运行 Release 静态检查（与 CI 一致）。
- `./gradlew assembleDebug`：本地调试包（`applicationId` 加 `.debug` 后缀，`versionName` 加 `-debug` 后缀）。
- `./gradlew assembleRelease`：使用组织共享 keystore 签名的正式包（开启 R8 `isMinifyEnabled = true` 与资源压缩 `isShrinkResources = true`）。**注意**：`assembleRelease` 在配置期就会向 build-count 服务 **POST** 计数（非只读）。

### 本地 `local.properties`（不入库）

必须在仓库根目录提供（或设置同名环境变量，环境变量优先）：

- `sdk.dir`：Android SDK 路径（也可由用户级 `~/.gradle/gradle.properties` 提供）。
- `BUILD_COUNT_URL`、`BUILD_COUNT_TOKEN`：build-count 服务地址与令牌。
- `keystore.storeFile`、`keystore.storePassword`、`keystore.keyPassword`、`keystore.keyAlias`（默认 `geno`）：共享签名 keystore 信息。密码与密钥文件永不提交、永不在日志打印。

### CI 流水线（`.github/workflows/build.yml`）

- 触发条件：推送到 `master` 分支，或手动 `workflow_dispatch`。
- 并发与串行任务：
  1. **Test and lint**：Temurin JDK 21 → `./gradlew testDebugUnitTest` → `./gradlew lintRelease`（lint 报告作为 `lint-report` 构件上传，即使 lint 失败也保留诊断）。
  2. **Sign and package**：从 org secret 物化 keystore → `./gradlew assembleRelease`（配置期上报 build count）→ `apksigner verify` 验证签名 → 用 `aapt2 dump badging` 从 APK 读取真实 `versionName` 与 `versionCode` → 生成带版本戳的文件名并上传 `app-release` 构件。解析或签名校验任何一步失败都会直接中止发布，绝不发布未签名或版本号不可读的包。
  3. **Publish canary**：读取上一步产出的版本号与 APK，更新 tag `canary` 的滚动 **prerelease**（`--prerelease`、非 draft，release 标题/正文包含五段版本号与 commit SHA），覆盖上传签名 APK 后再次读回 release 校验标题、draft 状态与 prerelease 标志。

## 代码目录结构

```
app/src/main/kotlin/com/geno1024/ai/mfbpa/
├── MainActivity.kt                 # Activity 入口：窗口沉浸、生命周期、键盘桥、Compose 导航
├── game/                           # 纯 Kotlin 引擎（不依赖 Android，可在 JVM 单测）
│   ├── GameEngine.kt               # 60Hz 状态机：推砖/重力/炸弹/开关铁门/炮弹/刺猬/Boss/跳关
│   ├── Tile.kt                     # 常量、BlockKind、ItemKind、Theme、GameTuning
│   ├── LevelData.kt                # JSON 编解码、validate()、字符图例
│   ├── WorldMap.kt                 # 101 节点群岛坐标、解锁/跳关算法、ProgressData
│   ├── InputController.kt          # 触控+键盘方向合并、道具边沿队列
│   ├── AssetPackOverride.kt        # 可选外部素材目录解析与文件名校验
│   ├── campaign/                   # 101 关原创设计战役（含 3 艘跳关船与入口光环关）
│   ├── audio/                      # ChipSynth 芯片合成、SfxLibrary、SoundEngine 播放引擎
│   └── render/GameView.kt          # 60Hz 自定义 View 渲染器：像素精灵绘制、插值、预览虚影
├── data/Repositories.kt            # Settings / Progress / CustomLevelStore 持久化
├── update/                         # 通道 A 更新器：AppVersion、ReleaseInfo、Mirror、UpdateInstaller、UpdateViewModel
└── ui/                             # Compose 界面（主题、主页、地图、游戏内覆盖层、设置、编辑器、关卡库）
```
