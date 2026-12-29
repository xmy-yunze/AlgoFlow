# AlgoFlow 教练后端部署到 Render Free

## 文件与运行方式

| 文件 | 用途 |
| --- | --- |
| `Dockerfile` | 用 Temurin JDK 17 和项目 Gradle Wrapper 构建 bootJar。运行层只带 JRE 17、应用和题库，以非 root 用户启动。堆上限 320 MiB，给 512 MiB 实例上的线程、元空间和本地内存留余量。 |
| `.dockerignore` | 仅允许构建必需的文件进入上下文。排除爬虫、前端依赖、文档、Git、本地构建产物、环境文件和带本机代理的 `backend/gradle.properties`。 |
| `render.yaml` | 免费 Docker Web Service、健康检查、模型名与密钥占位。 |
| `backend/settings.gradle` | 构建插件优先从 Maven Central 解析，保留 Gradle Plugin Portal 作为后备。 |
| `backend/src/main/java/cn/algoflow/coach/WebConfiguration.java` | 允许正式站、localhost、127.0.0.1 和 5173 端口的私网 IPv4 开发源。关闭跨域凭证。可用 `FRONTEND_ORIGINS` 追加逗号分隔的完整来源。 |
| `backend/src/test/java/cn/algoflow/coach/CoachHttpTest.java` | 检查允许和拒绝的预检请求。 |
| `src/lib/coachApi.js`、`src/pages/CoachChat.vue`、`src/pages/CoachPage.vue` | 请求超时 135 秒，覆盖唤醒和生成。等待时提示首次唤醒时间，健康检查失败时灰显离线。 |

沿用 `backend/build.gradle` 的 Maven Central 和 `backend/src/main/resources/application.properties` 的 `server.port=${PORT:8080}`。Render 自动设置 PORT。Catalog 读取 `CATALOG_PATH`，镜像将 `src/data/problem-catalog.json` 复制到 `/app/data/problem-catalog.json` 并设置对应绝对路径。本地在 backend 下执行 `./gradlew bootRun` 时仍默认读取 `../src/data/problem-catalog.json`。

## Render 部署

1. 确认上述改动已推送到 GitHub 仓库 `xmy-yunze/AlgoFlow` 的目标分支。登录 [Render Dashboard](https://dashboard.render.com/)，连接 GitHub 并授权此仓库。
2. 推荐选择 **New → Blueprint**，选仓库、目标分支和根目录的 `render.yaml`。确认只创建一个 Free Web Service。首次创建时按提示在 Render 后台填写 `RADEON_API_KEY`，确认 `COACH_MODEL` 为 `DeepSeek-V4.1-Flash`，然后部署。已有 Blueprint 后续同步不会再次提示输入密钥，请在服务的 Environment 中维护。[Blueprint 说明](https://render.com/docs/blueprint-spec)
3. 手动方式可改选 **New → Web Service**，无需重复创建 Blueprint。使用同一仓库和分支，Root Directory 留空，Runtime 选 Docker，Dockerfile Path 填 `./Dockerfile`，Context 填 `.`，实例选 Free，Health Check Path 填 `/api/health`。在 Environment 中设置上述两项变量并部署。
4. 等状态变为 Live，复制服务页实际分配的 HTTPS 根地址。不要猜测域名。密钥只填在 Render 后台，勿写入仓库、构建参数、前端或日志。不要启用 `COACH_MOCK`。

## Vercel 正式环境

打开绑定 [AlgoFlow 正式站](https://algo-flow-mauve.vercel.app) 的项目，在 Settings → Environment Variables 新增或编辑 `VITE_COACH_API_BASE`。选择 Production，值填复制的 HTTPS 根地址，不加 `/api`。保存后在 Deployments 重新部署包含前端改动的正式版本。Vite 在构建时读取该值，[环境变量变更需要新部署](https://vercel.com/docs/environment-variables)。

## 联调与验收

将以下占位地址替换为实际域名。请求无需携带 AMD 密钥。

```sh
BASE='https://<实际服务域名>'
curl -fsS --max-time 135 "$BASE/api/health"
curl -i -X OPTIONS "$BASE/api/coach/chat" \
  -H 'Origin: https://algo-flow-mauve.vercel.app' \
  -H 'Access-Control-Request-Method: POST' \
  -H 'Access-Control-Request-Headers: Content-Type'
curl -fsS --max-time 135 "$BASE/api/coach/chat" \
  -H 'Content-Type: application/json' \
  -d '{"messages":[{"role":"user","content":"请给我一个提示"}],"context":{"page":"today","problemId":"LUOGU:P2249"}}'
```

- 健康检查应返回 `status=UP`、`modelConfigured=true`、`mock=false`。预检响应的 Allow-Origin 应与正式站完全一致。
- 健康检查只反映服务和模型配置。聊天返回 `mode=AI` 和非空 `reply` 才能确认已获得模型回复。`RULE_FALLBACK` 表示规则降级。检查密钥配置、模型权限、额度和 Render 到 AMD 中国站的网络。
- 手机上重新打开正式站，进入 AI 教练，发一条题目提示请求，确认有回复且没有“规则版”标识。再打开“总结建议”生成一次，确认分析、推荐和复习计划均可显示。
- [Render 免费服务](https://render.com/docs/free) 连续 15 分钟没有入站流量会休眠。下次访问约需 1 分钟唤醒，之后模型生成还需时间。看到“服务唤醒中，首次约 1 分钟”时请等待。若超时，重新进入教练页检查状态后重试。
- CORS 仅限制浏览器跨域读取。公开服务仍可被直接请求，请关注 AMD 额度和用量。

## 本地复验

```sh
(cd backend && env -u RADEON_API_KEY ./gradlew test bootJar)
npm test
npm run build
docker build -t algoflow-coach:local .
docker run --rm --memory=512m -e PORT=10000 -p 127.0.0.1:18891:10000 algoflow-coach:local
# 另开终端
curl -fsS http://127.0.0.1:18891/api/health
```

本地未注入密钥时应返回 `UP`、`modelConfigured=false`、`mock=true`。后端 24 项测试、bootJar、前端 38 项测试和生产构建通过。独立 JAR 在 PORT=18891 启动，健康检查通过，聊天降级回复包含正确题名。

Docker 镜像构建成功。以 512 MiB 内存上限和 PORT=10000 启动容器，健康检查返回 UP，正式域名的 CORS 预检返回 200，聊天降级能读取题名。无密钥单次请求后内存快照为 136.9 MiB，生产并发峰值仍待实测。

Playwright 在 375 px 宽的本地生产构建上模拟健康检查，确认等待时显示唤醒提示、失败灰显、恢复绿色在线，页面无水平溢出。

尚待线上验证 Render 到 AMD 中国站的连通性、真实模型响应、免费实例冷启动与并发内存占用、Vercel 正式环境和手机端对话。
