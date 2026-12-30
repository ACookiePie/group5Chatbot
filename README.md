# group5Chatbot

生产实习 · 小组项目（6 人）— 中医药知识问答系统，支持多用户的 AI 对话网页应用。

规划包含**前台**（登录注册、AI 对话、流式输出、会话管理、图片上传、个人中心、系统设置）与**后台**（用户管理、使用统计、权限管理、会员档案、预约与服务单、库存管理）。AI 能力基于 Spring AI 接入 OpenAI 兼容模型。

当前状态（2026-12-29，按 `main` 分支 `38d849f` 统计）：6 号公共基础设施与 AI 公共层（含 403/404 错误页收口）、1 号认证账户与会员管理、3 号会话管理/预约与服务单（PR #11）、5 号库存管理与管理后台（含前端页面、路由导航、公共布局样式迁移）已合入 `main`；4 号个人中心/知识库/公告已在 PR #30 实现；2 号 AI 对话与助手集成尚未合入。

## 任务进度表

规则：**打勾 `[x]` = 已完成并合入 `main`，未打勾 `[ ]` = 未完成**。任务划分依据 `docs/需求文档.md` §6.1 分工总表。

| 成员 | 主责模块 | 当前进度 | 说明 |
| --- | --- | --- | --- |
| 6 号 | 公共基础设施 + AI 公共层 | 已完成 | 公共层、AI 路由、检索、工具注册、403/404 错误页、公告查询工具均已交付 |
| 1 号 | 认证账户 + 会员管理 | 已完成 | 已合入 `main`（PR #10） |
| 3 号 | 会话管理 + 预约与服务单 | 已完成 | 已合入 `main`（PR #11） |
| 4 号 | 个人中心与设置 + 中药知识库 + 公告与知识卡片 | 已实现，待联调 | PR #30 |
| 5 号 | 管理后台 + 库存管理 | 已完成（主体）；2 项入口待 4 号 | 已合入 `main`（PR #15~#27）；公告/知识库管理入口待 4 号路由 |
| 2 号 | AI 对话 + 智能助手集成 | 未完成 | 最后集成 1/3/4/5 号工具与接口 |

### 6 号 · 公共基础设施 + AI 公共层

- [x] 统一响应与错误码（`R`、`ErrorCode`、`BizException`、`GlobalExceptionHandler`）
- [x] 鉴权骨架（`SecurityConfig`、`JwtAuthenticationFilter`、`TokenService` / `UserAuthStateProvider` 接口、`@CurrentUser`、`TokenEpochService`）
- [x] 数据源配置、表结构设计、`V001__init.sql` / `reset_data.sql`、`docs/db.md` / `docs/deploy.md`
- [x] 多模型路由（`/api/models`、`ChatModelFactory`、个人多 AI 服务与高级参数）
- [x] 审计与限流切面（`@AuditLog`、`@RateLimit`）
- [x] 图片上传公共接口（`POST /api/upload/image`）
- [x] 中药知识检索服务与 `queryHerbKnowledge` 工具
- [x] 工具注册、调用日志与待确认写操作服务（`ToolRegistry`、`ToolCallLogger`、`PendingActionService`）
- [x] 前端公共请求封装、SSE 解析、Mock、主题 store（`api/request.js`、`api/sse.js`、`mock/`、`stores/theme.js`）
- [x] 公共组件（模型选择器、公告卡片、知识引用卡片、确认卡片、分页、空态/错误态）
- [x] 403/404 错误页收口（`/403` 与 404 兜底页，非管理员访问后台跳 `/403`
- [x] 公告查询工具 `queryAnnouncement`（只查询发布中且未过期公告，置顶优先，最多 5 条，正文截 200 字，调用写 `tool_call_log`）

### 1 号 · 认证账户 + 会员管理

- [x] 后端：注册 / 登录 / 退出、JWT 签发与解析、`pwd_version` + `token_epoch` 失效机制、`login_log`
- [x] 后端：当前用户、个人资料、修改密码
- [x] 后端：会员档案 CRUD、分页搜索、逻辑删除释放手机号约束
- [x] 后端：AI 工具 `queryMembers`（仅管理员、手机号脱敏）
- [ ] 后端：AI 会员写提案 `proposeCreateMember` / `proposeUpdateMemberRemark` 及确认执行 Handler（PR #32，待合入）
- [x] 前端：登录 / 注册页、路由守卫、账户设置页
- [x] 前端：管理员会员档案页

### 3 号 · 会话管理 + 预约与服务单

- [x] 后端：会话 CRUD、标题搜索、重命名、置顶 / 归档、逻辑删除、归属校验、消息历史分页
- [x] 后端：预约与服务单 CRUD、筛选分页、状态机与非法流转拦截
- [x] 后端：AI 工具 `queryAppointment` 与预约 / 服务单写操作提案
- [x] 前端：会话侧栏（分页、搜索、重命名、置顶、归档、删除）
- [x] 前端：预约与服务单列表页（筛选、弹窗编辑、状态流转、删除）

状态：已通过 PR #11 合入 `main`。

### 4 号 · 个人中心与设置 + 中药知识库 + 公告与知识卡片

- [x] 后端：个人设置持久化（`user_setting`）、API Key 加密与脱敏回退、默认模型（实现 `UserModelConfigProvider`）
- [x] 后端：个人用量统计与用量日志查询
- [x] 后端：中药知识条目 CRUD、标签 / 分类 / 来源、启停，前端 CSV 逐行导入
- [x] 后端：公告 CRUD，知识卡片复用知识条目
- [x] 前端：个人用量、主题切换与深色模式、模型接入设置、用量日志页
- [x] 前端：中药知识条目管理页
- [x] 前端：公告与知识卡片页面

### 5 号 · 管理后台 + 库存管理

- [x] 后端：用户启用 / 禁用、重置密码、角色设置
- [x] 后端：使用统计（用户 / 会话 / 消息 / Token / 趋势）
- [x] 后端：平台配置管理（默认模型、注册开关等；含平台 API Key 加密与脱敏）
- [x] 后端：审计日志查询、限流规则配置
- [x] 后端：库存 CRUD、出入库流水、低库存预警
- [x] 后端：AI 库存工具（`queryInventory` 与写操作提案）
- [x] 前端：管理后台页面（用户管理、统计概览与趋势、平台配置、审计与限流配置）
- [x] 前端：库存列表、出入库操作、低库存预警页
- [x] 公告与知识库入口（管理员登录后在对应页面维护）

状态：已通过 PR #15~#27 合入 `main`，含库存前端公共样式、路由导航（`/inventory`、`/admin/**`）及 `AppLayout.vue` 样式迁移到 `styles/index.css`。

### 2 号 · AI 对话 + 智能助手集成

- [ ] 后端：SSE 流式对话、多轮上下文与 token 裁剪、消息落库、重新生成 / 编辑重发
- [ ] 后端：知识注入与引用、AI 工具调用集成、待确认写操作确认流程
- [ ] 前端：对话页、SSE 渲染、停止生成、重新生成、复制
- [ ] 前端：Markdown / KaTeX / 代码复制、图片多模态、消息编辑重发
- [ ] 前端：多模型切换、知识引用卡片、业务确认交互

说明：依赖 1/3/4/5 号工具与接口，以及 6 号检索、模型路由、上传、SSE 与公共组件（6 号能力已就绪）。

## 技术栈（按仓库实际依赖）

### 前端 `frontend/`

| 项 | 版本 / 说明 |
| --- | --- |
| Vue | ^3.5.47（JavaScript，非 TypeScript） |
| Vue Router | ^5.6.1（路由与守卫在 `src/router/index.js`） |
| 状态管理 | Pinia ^4.1.1（`stores/auth.js`、`stores/theme.js`） |
| UI 组件库 | Element Plus ^2.14.10 + `@element-plus/icons-vue` ^2.3.2 |
| 请求 | axios ^1.23.0 |
| 构建 | Vite ^8.4.2 + `@vitejs/plugin-vue` ^6.1.1 |
| 测试 | `@playwright/test` ^1.66.1（`pnpm test:e2e`，配置见 `playwright.config.js`） |
| 样式门禁 | `node scripts/check-frontend-css.mjs` / `pnpm check:css`；CI `.github/workflows/frontend-css-gate.yml` |
| Node | `^22.18.0 \|\| >=24.12.0` |

> 当前已用路由：`/login`、`/register`、`/members`、`/account`、`/inventory`、`/appointments`、`/service-orders`、`/admin/users`、`/admin/stats`、`/admin/config`、`/admin/audit`、`/admin/rate-limit`、`/403`。`/` 管理员跳 `/members`、普通用户跳 `/account`；未匹配路径渲染 404 页。

### 后端 `chatbot/`

| 项 | 版本 / 说明 |
| --- | --- |
| Spring Boot | 4.2.1（parent） |
| Java | 17 |
| Web | `spring-boot-starter-webmvc` |
| ORM | MyBatis-Plus 3.5.19（`mybatis-plus-spring-boot4-starter`、`mybatis-plus-jsqlparser`） |
| 数据库 | MySQL（`mysql-connector-j`，runtime） |
| AI 接入 | Spring AI 2.1.1（`spring-ai-starter-model-openai`，OpenAI 兼容模型） |
| 认证 | Spring Security + JJWT 0.12.6 |
| 其他 | Lombok、AspectJ（`aspectjweaver`，审计/限流切面）、Validation、`spring-boot-devtools` |
| 测试 | `spring-boot-starter-webmvc-test` |

## 仓库结构

```text
group5Chatbot/
├── .env.example              # 环境变量模板（复制为 .env 使用，.env 不入库）
├── README.md
├── .github/
│   ├── CODEOWNERS            # 默认审批人 @ACookiePie
│   └── workflows/frontend-css-gate.yml
├── docs/
│   ├── api.md                # 接口契约（含库存/管理后台/会员/认证）
│   ├── db.md                 # 表结构说明
│   ├── deploy.md             # 部署文档
│   ├── 需求文档.md            # 需求与分工
│   └── 技术文档.md            # 架构与接口设计
├── scripts/
│   └── check-frontend-css.mjs # 前端样式门禁（零依赖）
├── frontend/
│   ├── index.html / vite.config.js / package.json / pnpm-lock.yaml / playwright.config.js
│   ├── e2e/auth-member.spec.js
│   └── src/
│       ├── api/              # request.js、sse.js、auth.js、member.js、inventory.js、admin/*
│       ├── assets/           # CREDITS.md、auth-herbs.jpg
│       ├── components/       # 公共组件（6 号）、SessionSidebar（3 号）、AuthShell
│       ├── layouts/AppLayout.vue
│       ├── mock/index.js
│       ├── router/index.js
│       ├── stores/           # auth.js、theme.js
│       ├── styles/index.css  # 唯一公共样式入口（含 AppLayout 迁入样式）
│       ├── utils/            # format.js、labels.js
│       ├── views/
│       │   ├── auth/ account/ member/ error/
│       │   ├── biz/InventoryList.vue、AppointmentList.vue、ServiceOrderList.vue
│       │   └── admin/{UserList,Stats,PlatformConfig,AuditLog,RateLimit}.vue
│       ├── App.vue
│       └── main.js
└── chatbot/
    ├── pom.xml / mvnw / mvnw.cmd
    └── src/
        ├── main/java/edu/hebust/.../chatbot/
        │   ├── admin/        # 5 号：后台用户/统计/平台配置/审计/限流
        │   ├── auth/         # 1 号：认证、JWT、登录日志/限流
        │   ├── biz/appointment/# 3 号：预约与服务单、AI 工具/Handler
        │   ├── biz/inventory/# 5 号：库存条目、流水、AI 工具/Handler
        │   ├── chat/session/# 3 号：会话与消息历史
        │   ├── assistant/ member/ upload/ knowledge/ llm/ user/ common/ ...
        │   └── ChatbotApplication.java
        ├── main/resources/
        │   ├── application.yaml
        │   └── db/migration/ # V001__init.sql、reset_data.sql
        └── test/java/        # 集成测试
```

> 4 号 `settings/`、公告/知识库 CRUD 与 2 号 `chat/dialog/` 等待对应 PR 合入后补充。

## 快速开始

### 1. 配置

复制仓库根目录的 `.env.example` 为 `.env` 并按注释填写（`.env` 已被 `.gitignore` 忽略，禁止提交）；键说明见模板内注释。必需项：`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`（至少 32 字节）、`APP_CRYPTO_KEY`（Base64 32 字节）；可选 `LLM_*`、`APP_UPLOAD_DIR`、`INIT_ADMIN_PASSWORD`。

### 2. 数据库初始化（MySQL 8）

```bash
mysql -h <host> -P 3306 -u <user> -p < chatbot/src/main/resources/db/migration/V001__init.sql
```

`V001__init.sql` 会先 `DROP DATABASE herb_store` 再重建表并写入演示数据与内置账号（`admin` / `admin123`、`test` / `test123`、`wang` / `123456`），同时重建数据库测试账号 `herb_test`（需执行者具备 `CREATE USER` 权限）。只重置数据、保留表结构时执行 `reset_data.sql`。

### 3. 后端

```bash
cd chatbot
./mvnw spring-boot:run          # Windows：mvnw.cmd spring-boot:run
```

测试：`./mvnw test`（Windows：`mvnw.cmd test`）；当前共 21 个测试（含 `InventoryCoreIntegrationTest`、`InventoryAiIntegrationTest`、`AdminUserIntegrationTest`、`AdminStatsIntegrationTest`、`AdminPlatformConfigIntegrationTest`、`AdminAuditRateLimitIntegrationTest`、`AuthMemberIntegrationTest` 等）。

测试/E2E 直接复用 `.env` 的 MySQL 配置（`DB_URL` / `DB_USERNAME` / `DB_PASSWORD`，见 `.env.example` 与 `docs/db.md`），不再使用 H2，也不再在启动时建表/清库。集成测试通过事务回滚，E2E 会写入/清理测试数据；请确认 `.env` 指向允许测试写入的 MySQL 测试/开发库。

### 4. 前端

```bash
cd frontend
pnpm install --frozen-lockfile
pnpm dev          # 默认 http://127.0.0.1:5173，代理 /api、/uploads 到 8080
```

其他脚本：

- `pnpm build` — 生产构建
- `pnpm preview` — 预览构建产物
- `pnpm check:css` — 运行前端样式门禁（等价于仓库根目录 `node scripts/check-frontend-css.mjs`）
- `pnpm test:e2e` — Playwright E2E（`playwright.config.js` 使用 `e2e` profile 起前后端）

## 功能状态

### 已合入 `main`

- 认证与账户：登录 / 注册 / 退出（JWT、`pwd_version`/`token_epoch` 失效）、个人资料、修改密码、管理员会员档案（含 `queryMembers` 工具）
- 库存管理：库存条目 CRUD、出入库/盘点流水（事务锁行、防负库存）、低库存筛选与标红、流水查询；AI 工具 `queryInventory`、`proposeInventoryFlow`
- 管理后台：用户启禁用/重置密码/角色、统计概览与每日趋势、平台配置（模型列表/默认模型/注册开关/平台 base_url/平台 API Key 加密脱敏回显）、审计日志查询、限流规则配置
- 前端：公共请求/SSE/Mock/主题、公共组件、AppLayout 与路由守卫、登录/注册/账户/会员/库存/5 个后台页面、公共样式入口与 CSS 门禁
- 会话管理、预约与服务单：会话列表/搜索/重命名/置顶归档/逻辑删除、消息历史分页、归属校验；预约与服务单 CRUD 与状态流转；AI 工具 `queryAppointment` 及写操作提案与 Handler（3 号）
- 错误页收口：`/403` 页、404 兜底路由、非管理员访问后台跳 `/403`（6 号）

### 规划中（待合入）

- 个人设置/用量、中药知识库、公告与知识卡片（4 号）
- 会员 AI 写提案与确认执行（1 号，PR #32）
- AI 对话 SSE、多轮上下文、多模态、工具确认交互（2 号）
- 公共能力补充：公告/知识库后台入口

## 协作约定

1. 分支 — `main` 保护；**所有更改（代码 / 文档 / 配置）必须走 PR 合入 `main`，禁止直接推 `main`**；功能分支命名 `feat/<模块>`（如 `feat/auth-member`）、`docs/<主题>` 等，完成后提 PR；`.github/CODEOWNERS` 指定 @ACookiePie 为默认审批人，至少 1 人 review 后合并
2. 提交 — Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
3. 提交粒度 — 小而完整，提交信息写清做了什么
4. 敏感信息 — 不提交 API Key、数据库口令、`.env`、`application-local.yml`；提交前先补好 `.gitignore`，只提交 `.example` 模板
5. 接口优先 — 接口契约先定（`docs/api.md`），前端可用 mock 并行开发；公共目录（`common/`、`api/request.js`、`api/sse.js`、`mock/`、`styles/`）改动需 6 号 review
6. 合入前自查 — 后端 `cd chatbot && ./mvnw test`；前端 `cd frontend && pnpm build && pnpm check:css`；`git diff --check` 通过

### 前端约定

1. 公共样式唯一入口 — 全局 CSS 统一放在 `frontend/src/styles/index.css`（主题变量、reset/基础排版、公共布局类、Element Plus 变量与样式覆盖），`main.js` 只引入这一个公共 CSS；禁止各页面/模块新建全局 CSS 文件。
2. 统一变量 — 颜色、字体、字号、圆角、间距、阴影一律用 `index.css` 中 `:root` / `html.dark` 定义的 CSS 变量（`var(--...)`），禁止在组件里写死色值或另起一套 token；深色模式靠 `html.dark` 切换变量，组件不单独写深色分支。
3. 尽量不在 `.vue` 里写 CSS — 顺序固定：先复用 `styles/index.css` 已有公共类和变量；公共样式缺失时优先把所需样式补进 `styles/index.css`（可复用就加，不要先写私有样式）；只有与公共样式存在较大冲突、确属该组件私有的布局微调时，才在 `<style scoped>` 中写少量必要规则。禁止在 `.vue` 内复制公共样式、重定义 `:root` 或覆盖全局标签。
4. 复用优先 — 优先使用 Element Plus 与公共组件（`AppPagination`、`EmptyState`、`ErrorState`、`ModelSelector`、`AnnouncementCard`、`KnowledgeRefCard`、`ConfirmActionCard`），不要另写一套同功能组件或样式；新增公共类前先搜索 `index.css` 是否已有。
5. 样式写法 — 类名语义化、短横线风格（如 `.member-toolbar`），避免单字母或与 Element Plus 冲突的类名；禁止行内 `style`（动态计算宽度/颜色等确需绑定时除外）；页面需适配移动端（375px 宽无横向溢出，宽表格横向滚动）。
6. 公共样式改动 — 修改或新增 `frontend/src/styles/index.css` 中的变量、公共类会影响所有页面，需在 PR 中说明影响范围并经 6 号 review。
7. 门禁与迁移 — PR 修改 `frontend/**` 会自动运行 CSS Gate（`.github/workflows/frontend-css-gate.yml`）；新增 `.vue` 样式块/静态行内样式会以 warning 提示审阅，硬编码颜色或重定义主题为 ERROR。`AppLayout.vue` 原 284 行 `<style scoped>` 已按规范迁入 `styles/index.css`（统一 `app-` 前缀）；其余既有 Vue 样式块在改到对应文件时逐步迁移。
