# frontend

Frontend of the project

## 样式门禁

样式约定见仓库根目录 `README.md`「前端约定」与 `docs/技术文档.md` §7.10（全局 CSS 唯一入口为 `src/styles/index.css`，尽量不在 `.vue` 中写 CSS）。

本地校验（零依赖，任意 Node 22+）：

```bash
# 仓库根目录执行；也可进入 frontend 后运行 pnpm check:css
node scripts/check-frontend-css.mjs

# 更严格：WARNING 也视为失败
node scripts/check-frontend-css.mjs --strict

# 输出 Markdown 报告
node scripts/check-frontend-css.mjs --report=css-gate-report.md
```

PR 修改 `frontend/**` 时 `.github/workflows/frontend-css-gate.yml` 会自动运行，结果写入工作流 Summary 并上传 `frontend-css-gate-report` 产物：

- **ERROR（阻塞合并）**：额外全局 CSS 文件（只允许 `src/styles/index.css`）、`main.js` 引入其他本地 CSS、`.vue` 样式块内重定义 `:root` / `html.dark` / `prefers-color-scheme`、`.vue` 样式块内硬编码颜色（`#hex`、`rgb()`、`hsl()`）。
- **WARNING（提示审阅）**：`.vue` 中存在非空 `<style>` 块（需确认已先复用公共样式）、模板静态 `style="..."`、尚未创建/引入 `src/styles/index.css`。
