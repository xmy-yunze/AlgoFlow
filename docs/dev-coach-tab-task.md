# 教练升为一级 Tab + 小瑕疵修复

## 问题
AI 教练现在挂在 #/profile/coach 二级路由，进教练像进了子页面。用户要求教练与今日/刷题/记录/我的同一等级。

## 任务
1. 教练升为一级 Tab：路由 #/coach，底栏五 Tab（今日/刷题/教练/记录/我的）平级切换，教练居中闪电 logo，选中高亮；教练页保留底栏，不显示返回按钮、不显示悬浮闪电按钮。
2. 旧路由 #/profile/coach 自动跳转 #/coach；「我的」页 AI 教练入口改为跳 #/coach。
3. 悬浮闪电按钮、题目详情问教练、今日问教练入口统一跳 #/coach 并带上下文。
4. 顺手修：题库筛选下拉框补边框、「我的」页图标颜色类生效、窄屏今日卡文案不压插画、数据管理卡间距统一、日历弹窗 341px 临界宽度。
5. 功能零改动：数据、localStorage、备份、统计、coachApi 接口与超时不动；不改 backend/、manifest、图标。
6. npm test 全过、npm run build 成功；390px 截图教练页与今日页存 docs/dev/ui2-shots/。
7. 写 docs/dev/coach-tab-done.md 说明改动与验证。
