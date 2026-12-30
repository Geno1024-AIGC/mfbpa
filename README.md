# Block Party (mfbpa)

致敬同人益智平台游戏 **Mario Forever: Block Party** 的 Android 复刻工程。核心玩法还原原作的「不能跳的马里奥式推方块解谜」：推木砖入海/炸掉、搬梯子上下高台、铁砖不可推动也不可炸毁、冰砖可炸可推、落砖会砸死人，以及群岛地图、岛屿主题关卡、Boss 解谜关、支线与隐藏关。

> **版权与素材声明**：本项目与任天堂（Nintendo）及 Softendo / Buziol Games 无任何隶属或授权关系，仅作玩法学习与非商业粉丝向致敬。仓库内所有贴图均为代码程序化绘制的原创像素美术，所有音效与背景音乐均为程序合成的原创芯片音乐，不包含任何从原作或任天堂提取的美术、音频资源。

## 操作

- 横屏锁定（`sensorLandscape`），贴近原作单屏竞技场。
- 触屏：左下虚拟十字键（左右移动/推砖，上下爬梯），右下「炸弹」「梯子」键，顶部暂停/重开/提示。
- 外接键盘（蓝牙/USB）：方向键或 `WASD` 移动，`Space` 放炸弹，`L` 放梯子，`R` 重开，`P` / `Esc` 暂停。

## 构建

需要 JDK 21 与 Android SDK（`compileSdk = 37`）。

- `./gradlew testDebugUnitTest`：运行 JVM 单元测试（纯 Kotlin 游戏引擎、关卡可解性回放、地图与更新器逻辑均可在无设备环境测试）。
- `./gradlew assembleDebug`：本地调试包（`.debug` applicationId 后缀）。
- `./gradlew assembleRelease`：使用组织共享 keystore 签名的正式包。

### 本地 `local.properties`（不入库）

必须在仓库根目录提供（或设置同名环境变量，环境变量优先）：

- `sdk.dir`：Android SDK 路径（也可由用户级 `~/.gradle/gradle.properties` 提供）。
- `BUILD_COUNT_URL`、`BUILD_COUNT_TOKEN`：build-count 服务地址与令牌。
- `keystore.storeFile`、`keystore.storePassword`、`keystore.keyPassword`、`keystore.keyAlias`（默认 `geno`）：共享签名 keystore 信息。密码与密钥文件永不提交。
