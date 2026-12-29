# AlgoFlow 后端部署到 Render 免费档

## 主体
AlgoFlow 后端 Spring Boot（backend/），AI 教练接口 + 聊天接口，模型走 AMD Token Factory（DeepSeek-V4.1-Flash，Key 只走环境变量 RADEON_API_KEY）。前端在 Vercel：https://algo-flow-mauve.vercel.app 。目标：后端部署到 Render 免费 Docker Web Service，拿到 HTTPS 地址，手机正式版能用教练。

## 任务
1. 写根目录 Dockerfile（多阶段）：构建阶段用 JDK 17 + Gradle 构建 backend（依赖走 Maven Central，不用阿里云镜像），运行阶段 JRE 17 精简镜像，JVM 堆上限适配 512MB（如 -Xmx384m）。题库文件 src/data/problem-catalog.json 必须打进镜像并让后端能读到（检查 Catalog 读取路径，改成可配置路径/类路径资源，本地 bootRun 仍能跑）。
2. 端口适配：server.port=${PORT:8080}，Render 注入 PORT。
3. CORS：放行 https://algo-flow-mauve.vercel.app 与本地开发源（localhost:5173、局域网），不要 * 全放行带凭证。
4. 写 render.yaml（Blueprint）：type web、runtime docker、plan free、healthCheckPath /api/health、envVars 占位 RADEON_API_KEY（sync: false，用户在后台填）、COACH_MODEL=DeepSeek-V4.1-Flash。
5. .dockerignore 排除 AlgoFlow-爬虫/、node_modules、docs、.git、backend/build。
6. 本地验证：docker build 成功（本机无 docker 则说明并用 ./gradlew test + bootJar 验证 jar 可运行，PORT 环境变量启动后 curl /api/health 正常）。
7. 写 docs/dev/render-deploy-done.md：文件清单、Render 后台操作步骤（连仓库、选 Blueprint 或 Docker、填环境变量、部署）、Vercel 填 VITE_COACH_API_BASE 步骤、验证方法（curl health、手机教练对话）、休眠唤醒说明、未验证项（Render 连 AMD 中国站是否通，部署后实测）。
8. 前端 coachApi 超时考虑冷启动：首次请求唤醒约 1 分钟，教练页等待文案提示「服务唤醒中，首次约 1 分钟」；health 失败时在线状态灰显。只改文案与状态，不改接口。

## 禁止
- Key 不进任何文件、不进镜像、不进日志
- 不改教练接口路径与出参结构
- 不改 manifest、图标、PWA 配置
