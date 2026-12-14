# MRC Tool

面向 MirrorChyan 的 Android 原生小工具：查询订单 / CDK 基础信息、查看 ops 后台该 CDK 的下载记录，并在有权限时重置下载限额。

## 功能

- 公开订单查询：支持 24 位 CDK 与 WeN / ALN 开头的订单号；无法自动判断时由用户选择查询类型。
- ops 登录：应用内 WebView 完成 GitHub OAuth，换取 ops 会话；会话保存在本机，重启后仍有效。
- 下载记录：登录后自动用订单响应中的 CDK 拉取最近 25 条下载记录，展示资源、版本、时间、文件大小、IP 与客户端标识。
- 重置下载限额：二次确认后调用 recover 接口；按 `/auth/me` 返回的权限决定是否允许操作。
- Material 3 Expressive 界面：`MaterialExpressiveTheme`、expressive 动效、8 档形状、动态取色、深色模式与 edge-to-edge。

## 技术栈

- Kotlin 2.4.21，AGP 9.5.0（内置 Kotlin），Gradle 9.8.0，JDK 21
- compileSdk 37 + minor 1（37.1），targetSdk 37，minSdk 28
- Compose BOM alpha 2026.11.00（material3 1.5.0-rc01）
- OkHttp 5.5.1 + Gson 2.11.0，MVVM + StateFlow，单 Activity、单模块、手动依赖容器

## 构建与测试

先准备 `local.properties`（内容为 Android SDK 路径，已被 git 忽略），并确保 `JAVA_HOME` 指向 JDK 21：

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Debug APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

## 认证与会话

- ops 登录成功不种会话 cookie：OAuth 回调把 `ticket` 交给应用，应用调用 `POST /admin/api/v1/auth/github/exchange` 换取 `access_token` / `refresh_token` 两个 JWT。
- token 使用 AndroidKeyStore 的 AES/GCM 密钥加密后写入 SharedPreferences；WebView 的 GitHub / WAF cookie 由 CookieManager 持久化，原生请求通过 CookieJar 复用。
- access token 约 30 分钟有效，refresh token 约 7 天；应用在请求前检查 `exp`，遇到业务码 `9001` 时做 single-flight 刷新并重试一次；刷新被服务端拒绝后进入“登录已过期”状态，引导重新登录。
- “退出”只清除本机 token 与用户缓存，不调用未经验证的 logout 接口，也不清除 GitHub 登录态。

## 接口范围

应用只调用以下接口：

- `GET https://mirrorchyan.com/api/billing/order/query?cdk=...` / `?order_id=...`
- `GET https://ops.mirrorchyan.com/admin/api/v1/download-logs?cdk=...`
- `POST https://ops.mirrorchyan.com/admin/api/v1/cdk/{cdk}/recover`
- 登录链路：`/auth/github/login`（WebView）、`/auth/github/exchange`、`/auth/me`、`/auth/refresh`

不探测其他管理端点。

## 敏感信息

- `*.har`、`local.properties`、构建产物、截图、签名文件均已被 `.gitignore` 排除。
- 不在源码、测试或文档中写入真实 CDK、订单号、cookie、token；单元测试只使用合成数据。
- HTTP 日志只记录 method / host / path，不记录 query、请求头或响应体。

## 已知限制

- GitHub 可能在部分设备上限制内嵌 WebView 登录；应用已启用第三方 cookie、DOM storage 与去除 `wv` 标记的浏览器 UA。若仍被拒绝，需要改用其他授权方式。
- `download-logs` 服务端默认返回最近 25 条，未使用未经验证的分页参数。
- M3E 依赖处于 rc / alpha 轨道，升级 Compose 版本时需同步核对 material3 API 签名。
