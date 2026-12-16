# 蓝牙小车遥控 App（自己做的，可编译成 APK）

> 说明：这台电脑上没有装 Android SDK / JDK，**无法在这里直接编译出 .apk**。
> 所以给你一个「打开就能编译」的完整工程：用 Android Studio 点一下 Build 就能生成 APK 装到手机上。

---

## 一、方案 A：Android Studio 编译（推荐，10 分钟）

### 1. 装 Android Studio
官网下载：https://developer.android.com/studio
安装时一路下一步，它会自动装好 JDK + SDK（约 4~6 GB，第一次启动比较慢）。

### 2. 打开工程
Android Studio → **Open** → 选择解压后的 `app-project` 文件夹 → 等待右下角 Gradle 同步完成。

> 如果提示 "Gradle plugin 版本不匹配"，点 `Update` 让它自动升级即可，代码不用改。

### 3. 生成 APK
菜单 **Build → Build Bundle(s) / APK(s) → Build APK(s)**
完成后右下角点 **locate**，APK 在：
```
app\build\outputs\apk\debug\app-debug.apk
```

### 4. 装到手机
- 用数据线把 `app-debug.apk` 拷到手机里，点开安装（需允许"未知来源"）；
- 或手机开 USB 调试，直接点 Android Studio 的 ▶ Run。

### 5. 使用前：先配对蓝牙模块
手机「设置 → 蓝牙」里配对 **HC-05 / HC-06**（PIN 一般是 `1234` 或 `0000`），
再打开 App → 点「刷新已配对设备」→ 点设备名连接 → 显示「已连接」就能开车。

---

## 二、方案 B：没有 Android Studio 也能做（App Inventor，纯网页）

如果装不了 Android Studio，用 MIT App Inventor（浏览器里拼积木，能导出 APK）：

1. 打开 http://ai2.appinventor.mit.edu ，用 Google 账号登录；
2. 新建项目 → 放 5 个 Button（前进/后退/左转/右转/停）+ 1 个 ListPicker + 1 个 Slider；
3. 加 `BluetoothClient` 组件，`ListPicker.BeforePicking` 里调用 `BluetoothClient.AddressesAndNames`；
4. 点按钮时执行：`BluetoothClient.SendText` / **Send1ByteNumber**，参数就是下表的指令值；
5. 菜单 **Build → Android App (.apk)** 下载安装。

> 关键：HC-05 是**经典蓝牙**，要用 `BluetoothClient`（不是 BLE 组件）。

---

## 三、App 与单片机的指令约定

| 操作 | 发送字节 | 单片机动作 |
|---|---|---|
| 前进 | `0x01` | 两轮正转 + PWM |
| 左转 | `0x02` | 右轮转、左轮停 |
| 停车 | `0x03` | 两轮停（滑行） |
| 右转 | `0x04` | 左轮转、右轮停 |
| 后退 | `0x05` | 两轮反转 |
| 原地左转 | `0x06` | 左正右反 |
| 原地右转 | `0x07` | 左反右正 |
| 调速 | `0x08`~`0x0F` | 占空比 3%~87%（1/4/8/12/16/20/24/28 除 32） |

串口参数：**9600, 8N1**。

---

## 四、工程结构

```
app-project/
├─ settings.gradle
├─ build.gradle
├─ gradle.properties
└─ app/
   ├─ build.gradle
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ java/com/example/btcar/MainActivity.java
      └─ res/
         ├─ layout/activity_main.xml
         └─ values/strings.xml
```

- 纯 Java + 系统原生控件，**没有任何第三方依赖**，Gradle 同步失败的概率最低；
- 支持 Android 5.0 ~ 14（minSdk 21 / targetSdk 34），已处理 Android 12+ 的蓝牙运行时权限；
- 中断式指令：按一下发一个字节，单片机自己保持动作，不需要一直按住。

---

## 五、常见问题

| 现象 | 原因 / 解决 |
|---|---|
| 列表是空的 | 没在系统设置里配对；或 Android 12+ 没给蓝牙权限 |
| 连接失败 `read failed, socket might closed` | HC-05 已被别的 App 占用，先在系统蓝牙里断开，或重启模块电源 |
| 连接成功但车不动 | 波特率不是 9600；或单片机没收到（先用手机蓝牙串口助手发 0x01 试） |
| 按钮反应慢 | 正常，SPP 每次发送约 20~50ms |
| 装 APK 提示"禁止安装" | 设置里允许该来源安装应用 |
