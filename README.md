# group5Chatbot

生产实习 · 小组项目（6 人）— 中医药门店管理系统，支持多用户的 AI 对话网页应用。

包含**前台**（登录注册、AI 对话、流式输出、会话管理、图片上传、个人中心、系统设置、会员档案、预约与服务单、库存、公告与中药知识库）与**后台**（用户管理、使用统计、权限管理、平台配置、审计与限流）。AI 能力基于 Spring AI 接入 OpenAI 兼容模型，助手只做门店科普与数据查询，不做诊断、处方和用药剂量建议。

当前状态（2026-12-30，按 `main` 分支 `056522d` 统计），6 个模块已全部合入 `main`。

## 任务进度表

| 成员 | 主责模块 | 当前进度 |
| --- | --- | --- |
| 6 号 | 公共基础设施 + AI 公共层 | 已完成 |
| 1 号 | 认证账户 + 会员管理 | 已完成 |
| 3 号 | 会话管理 + 预约与服务单 | 已完成 |
| 4 号 | 个人中心与设置 + 中药知识库 + 公告与知识卡片 | 已完成 |
| 5 号 | 管理后台 + 库存管理 | 已完成 |
| 2 号 | AI 对话 + 智能助手集成 | 已完成 |

## 技术栈（按仓库实际依赖）

### 前端 `frontend/`

| 项 | 版本 / 说明 |
| --- | --- |
| Vue | ^3.5.47（JavaScript，非 TypeScript） |
| Vue Router | ^5.6.1（路由与守卫在 `src/router/index.js`） |
| 状态管理 | Pinia ^4.1.1（`stores/auth.js`、`stores/chat.js`、`stores/theme.js`） |
| UI 组件库 | Element Plus ^2.14.10 + `@element-plus/icons-vue` ^2.3.2 |
| 请求 | axios ^1.23.0 |
| 构建 | Vite ^8.4.2 + `@vitejs/plugin-vue` ^6.1.1 |
| 测试 | `@playwright/test` ^1.66.1（`pnpm test:e2e`，配置见 `playwright.config.js`） |
| 样式检查 | `node scripts/check-frontend-css.mjs` / `pnpm check:css`；CI `.github/workflows/frontend-css-gate.yml` |
| Node | `^22.18.0 \|\| >=24.12.0` |

> 当前已用路由：`/login`、`/register`、`/chat`、`/chat/:sessionId`、`/settings`、`/usage`、`/knowledge`、`/announcements`、`/members`、`/account`、`/inventory`、`/appointments`、`/service-orders`、`/admin/users`、`/admin/stats`、`/admin/config`、`/admin/audit`、`/admin/rate-limit`、`/403`。`/`：管理员跳转 `/members`、普通用户跳转 `/account`；未匹配路径渲染 404 页。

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
│   ├── CODEOWNERS            # main 仓库审批者
│   └── workflows/frontend-css-gate.yml
├── docs/
│   ├── api.md                # 全模块接口契约
│   ├── db.md                 # 表结构说明
│   ├── deploy.md             # 部署文档
│   ├── 需求文档.md            # 需求与分工
│   └── 技术文档.md            # 架构与接口设计
├── scripts/
│   └── check-frontend-css.mjs # 前端样式检查
├── frontend/
│   ├── index.html / vite.config.js / package.json / pnpm-lock.yaml / playwright.config.js
│   ├── e2e/                  # auth-member.spec.js、chat.spec.js、module4.spec.js
│   └── src/
│       ├── api/              # request.js、sse.js 与各模块 api（auth、member、session、chat、assistant、appointment、serviceOrder、inventory、models、upload）
│       ├── assets/           # CREDITS.md、auth-herbs.jpg
│       ├── components/       # 公共组件（AnnouncementBar、AnnouncementCard、AppPagination、ConfirmActionCard、EmptyState、ErrorState、KnowledgeRefCard、ModelSelector）+ AuthShell、MemberSelect、SessionSidebar
│       ├── layouts/AppLayout.vue
│       ├── mock/index.js
│       ├── router/index.js
│       ├── stores/           # auth.js、chat.js、theme.js
│       ├── styles/index.css  # 全局唯一公共样式
│       ├── utils/            # format.js、labels.js
│       ├── views/
│       │   ├── auth/         # LoginView、RegisterView
│       │   ├── chat/         # ChatView
│       │   ├── profile/      # ServiceEditor、Settings、Usage
│       │   ├── account/ member/
│       │   ├── biz/          # InventoryList、AppointmentList、ServiceOrderList
│       │   ├── knowledge/    # Catalog（知识库与公告共用）
│       │   ├── admin/        # UserList、Stats、PlatformConfig、AuditLog、RateLimit
│       │   └── error/        # Forbidden、NotFound
│       ├── App.vue
│       └── main.js
└── chatbot/
    ├── pom.xml / mvnw / mvnw.cmd
    └── src/
        ├── main/java/edu/hebust/.../chatbot/
        │   ├── admin/        # 5 号：后台用户/统计/平台配置/审计/限流
        │   ├── auth/         # 1 号：认证、JWT、登录日志/限流
        │   ├── assistant/    # 6 号：工具注册、待确认写操作；2 号：确认/取消接口
        │   ├── biz/appointment/   # 3 号：预约与服务单、AI 工具/Handler
        │   ├── biz/announcement/  # 4 号：公告 CRUD；6 号：公告查询工具
        │   ├── biz/inventory/     # 5 号：库存条目、流水、AI 工具/Handler
        │   ├── chat/session/      # 3 号：会话与消息历史
        │   ├── chat/dialog/       # 2 号：SSE 对话流水线
        │   ├── common/       # 6 号：统一响应、鉴权、切面、加解密、输入清洗
        │   ├── knowledge/    # 4 号：知识条目 CRUD；6 号：检索服务、查询工具
        │   ├── llm/          # 6 号：多模型路由、个人模型配置
        │   ├── member/ user/ # 1 号：会员档案、用户
        │   ├── settings/     # 4 号：个人设置、用量
        │   ├── upload/       # 6 号：图片上传
        │   └── ChatbotApplication.java
        ├── main/resources/
        │   ├── application.yaml
        │   └── db/
        │       ├── migration/   # V001__init.sql、reset_data.sql
        │       └── upgrade/     # 历史数据说明脚本
        └── test/java/        # 集成测试
```

## 快速开始

### 1. 配置

复制仓库根目录的 `.env.example` 为 `.env` 并按注释填写（`.env` 已被 `.gitignore` 忽略，禁止提交）；键说明见模板内注释。必需项：`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`（至少 32 字节）、`APP_CRYPTO_KEY`（Base64 32 字节）；可选 `LLM_*`、`APP_UPLOAD_DIR`、`INIT_ADMIN_PASSWORD`（仅当库里没有启用管理员时必填；执行 `V001__init.sql` 后已有 `admin` 时不生效）、`TRUSTED_PROXIES`、`LOGIN_MAX_FAILURES`、`LOGIN_FAILURE_WINDOW_SECONDS`。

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

测试：`./mvnw test`（Windows：`mvnw.cmd test`），当前 62 个 `@Test`（集成测试与少量纯单元测试）。

测试/E2E 直接复用 `.env` 的 MySQL 配置（`DB_URL` / `DB_USERNAME` / `DB_PASSWORD`，见 `.env.example` 与 `docs/db.md`），不再使用 H2，也不再在启动时建表/清库。集成测试大多通过 `@Transactional` 回滚自身写入，少数非事务用例用 `@AfterEach` 显式清理；应用启动时若缺少 `token_epoch` 会初始化一次（该写入不回滚），默认重启不再轮换。E2E 会创建并清理可删除的会员等测试数据，但注册产生的测试用户及登录/审计等追加日志可能保留（只做逻辑删除）。请确认 `.env` 指向允许测试写入的独立测试库，并定期重置测试数据。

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

- 认证与账户：登录 / 注册 / 退出（JWT、`pwd_version` / `token_epoch` 失效）、个人资料、修改密码、路由守卫与登录态、管理员会员档案
- 会员 AI 写提案：`proposeCreateMember`、`proposeUpdateMemberRemark` 生成待确认操作，确认后由 `ActionHandler` 写入并记审计
- 会话管理、预约与服务单：会话列表/搜索/重命名/置顶归档/逻辑删除、消息历史分页、归属校验；预约与服务单 CRUD 与状态流转；AI 工具 `queryAppointment` 及写操作提案
- 个人中心与设置：偏好设置（主题切换唯一入口，含跟随系统 / 浅色 / 深色）、个人多 AI 服务与模型高级参数、项目用量、用量日志
- 中药知识库与门店公告：知识条目 CRUD、标签、启停、CSV 导入、检索服务与引用工具 `queryHerbKnowledge`；公告 CRUD 与查询工具 `queryAnnouncement`
- 库存管理：库存条目 CRUD、出入库/盘点流水（事务锁行、防负库存）、低库存筛选与标红、流水查询；AI 工具 `queryInventory`、`proposeInventoryFlow`
- 管理后台：用户启禁用/重置密码/角色、统计概览与每日趋势、平台配置（模型列表/默认模型/注册开关/平台 base_url/平台 API Key 加密脱敏）、审计日志查询、限流规则配置
- AI 对话：SSE 流式对话、多轮上下文、停止生成、重新生成与编辑重发、消息落库、图片多模态、Markdown 与 KaTeX 渲染、多模型切换、知识引用、待确认提案交互
- 公共能力：统一响应与错误码、鉴权骨架、`@AuditLog` 与 `@RateLimit` 切面、多模型路由、工具注册与调用日志、图片上传、`/403` 与 404 错误页、前端请求封装/SSE 解析/Mock/公共组件/公共样式与 CSS 检查

## 协作约定

1. 分支 — `main` 保护；**所有更改（代码 / 文档 / 配置）必须通过 PR 合入 `main`，已禁止非管理员协作者直接推 `main`**；功能分支命名 `feat/<模块>`（如 `feat/auth-member`）、`docs/<主题>` 等，完成后提 PR；`.github/CODEOWNERS` 指定了审批者，审批者 review 后合并
2. 提交 — Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
3. 提交粒度 — 小而完整，提交信息写清做了什么
4. 敏感信息 — 不提交 API Key、数据库口令、`.env`、`application-local.yml`；提交前先补好 `.gitignore`，只提交 `.example` 模板
5. 接口优先 — 接口契约先定（`docs/api.md`），前端可用 mock 并行开发；公共目录（`common/`、`common/web/`、`api/request.js`、`api/sse.js`、`mock/`、`styles/`）改动需 6 号 review
6. 合入前自查 — 后端 `cd chatbot && ./mvnw test`；前端 `cd frontend && pnpm build && pnpm check:css`；`git diff --check` 通过

### 前端约定

1. 全局公共样式 — 全局 CSS 统一放在 `frontend/src/styles/index.css`，`main.js` 只引入这一个公共 CSS；禁止各页面/模块新建全局 CSS 文件。
2. 统一变量 — 颜色、字体、字号、圆角、间距、阴影一律用 `index.css` 中 `:root` / `html.dark` 定义的 CSS 变量（`var(--...)`），禁止在组件里写死色值或另起一套变量与常量；深色模式靠 `html.dark` 切换变量，组件不单独写深色分支。
3. 尽量不在 `.vue` 里写 CSS — 顺序固定：先复用 `styles/index.css` 已有公共类和变量；公共样式缺失时优先把所需样式补进 `styles/index.css`（可复用就加，不要先写私有样式）；只有与公共样式存在较大冲突、确属该组件私有的布局微调时，才在 `<style scoped>` 中写少量必要规则。禁止在 `.vue` 内复制公共样式、重定义 `:root` 或覆盖全局标签。
4. 复用优先 — 优先使用 Element Plus 与公共组件（`AppPagination`、`EmptyState`、`ErrorState`、`ModelSelector`、`AnnouncementCard`、`KnowledgeRefCard`、`ConfirmActionCard`），不要另写一套同功能组件或样式；新增公共类前先搜索 `index.css` 是否已有。
5. 样式写法 — 类名语义化、短横线风格（如 `.member-toolbar`），避免单字母或与 Element Plus 冲突的类名；禁止行内 `style`（动态计算宽度/颜色等确需绑定时除外）；页面需适配移动端（375px 宽无横向溢出，宽表格横向滚动）。
6. 公共样式改动 — 修改或新增 `frontend/src/styles/index.css` 中的变量、公共类会影响所有页面，需在 PR 中说明影响范围并经 6 号 review。
7. CSS 检查与迁移 — PR 修改 `frontend/**` 会自动运行 CSS Gate（`.github/workflows/frontend-css-gate.yml`）；新增 `.vue` 样式块/静态行内样式会以 warning 提示审阅，硬编码颜色或重定义主题为 ERROR。
