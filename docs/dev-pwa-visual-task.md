# PWA + 教练页视觉任务

用户要把 AlgoFlow 做得像手机软件：先做 PWA 能装到手机桌面，同时重做教练页视觉（见 docs/dev-coach-visual-task.md，一并完成）。

## PWA
先读 index.html、public/、vite.config.js、vercel.json、src/main.js。
1. 新增 public/manifest.webmanifest：name/short_name=AlgoFlow，display=standalone，start_url 与 scope 与现有部署路径一致，theme_color/background_color 取现有界面主色，icons 含 192/512（含 maskable）。
2. 生成图标：用现有品牌元素或简洁字母/图形做 SVG 源图并导出所需 PNG 尺寸放 public/icons/；无现成工具时用纯 SVG 图标+apple-touch-icon PNG（可用系统工具转换，如实说明）。
3. index.html 加 manifest 链接、theme-color、apple-mobile-web-app-capable、apple-mobile-web-app-status-bar-style、apple-touch-icon、viewport-fit=cover。
4. 安全区适配：style.css 中底栏/顶栏加 env(safe-area-inset-*)，全屏 standalone 下不遮挡。
5. Service Worker：手写 public/sw.js（不加依赖），只缓存应用壳与静态资源（cache-first 静态、network-first 导航），绝不缓存 /api/ 请求与训练数据；main.js 中仅生产环境注册，更新策略不卡旧版（skipWaiting+clients.claim 或等价）。注意 Vercel 部署与 hash 路由兼容。
6. 不改 localStorage 结构与备份格式，不改现有功能逻辑。

## 教练页视觉
按 docs/dev-coach-visual-task.md 全部要求执行。

跑 npm test 与 npm run build 并如实记录；检查 dist 含 manifest/sw/图标。完成写 docs/dev/pwa-visual-done.md：改动文件、图标来源、iPhone 添加到主屏幕步骤、未验证项。
