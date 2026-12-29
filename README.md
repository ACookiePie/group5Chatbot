# group5Chatbot

生产实习 · 小组项目（6 人）— 中医药知识问答系统，支持多用户的 AI 对话网页应用。

规划包含**前台**（登录注册、AI 对话、流式输出、会话管理、图片上传、个人中心、系统设置）与**后台**（用户管理、使用统计、权限管理、会员档案、预约与服务单、库存管理）。AI 能力基于 Spring AI 接入 OpenAI 兼容模型。

> 当前状态（2026-12-29，按 `main` 分支 `df7e716` 统计）：6 号公共基础设施与 AI 公共层已合入；1 号认证账户与会员管理（PR #10，与 main 有冲突待 rebase）、3 号会话管理、预约与服务单（PR #11，待评审）已提交；4 号、5 号、2 号模块尚未提 PR。前端路由与业务页面随各模块 PR 陆续合入。

## 任务进度表

规则：**打勾 `[x]` = 已完成并合入 `main`，未打勾 `[ ]` = 未完成（含已提 PR 但未合并）**。任务划分依据 `docs/需求文档.md` §6.1 分工总表。

| 成员 | 主责模块 | 当前进度 | 说明 |
| --- | --- | --- | --- |
| 6 号 | 公共基础设施 + AI 公共层 | 已合入（主体完成，2 项待补） | 剩余公共布局/错误页接入、公告查询工具 |
| 1 号 | 认证账户 + 会员管理 | PR #10 待合并 | 与最新 `main` 冲突，需 rebase 后 review |
| 3 号 | 会话管理 + 预约与服务单 | PR #11 待合并 | 待 6 号 review；依赖 1 号会员接口 |
| 4 号 | 个人中心与设置 + 中药知识库 + 公告与知识卡片 | 未完成（未提 PR） | 依赖 6 号公共层（已就绪） |
| 5 号 | 管理后台 + 库存管理 | 未完成（未提 PR） | 依赖 1 号用户体系、6 号审计与限流 |
| 2 号 | AI 对话 + 智能助手集成 | 未完成（未提 PR） | 最后集成 1/3/4/5 号工具与接口 |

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
- [ ] 公共布局与 403/404 错误页接入路由（`frontend/src/router/index.js` 仍为空路由表）
- [ ] 公告查询工具 `queryAnnouncement`（依赖 4 号公告 Service）

### 1 号 · 认证账户 + 会员管理（PR #10）

- [ ] 后端：注册 / 登录 / 退出、JWT 签发与解析、`pwd_version` + `token_epoch` 失效机制、`login_log`
- [ ] 后端：当前用户、个人资料、修改密码
- [ ] 后端：会员档案 CRUD、分页搜索、逻辑删除释放手机号约束
- [ ] 后端：AI 工具 `queryMembers`（仅管理员、手机号脱敏）
- [ ] 前端：登录 / 注册页、路由守卫、账户设置页
- [ ] 前端：管理员会员档案页

状态：PR #10（`feat/auth-member-v2`）已提交，PR 自测后端 11 个测试、Playwright 3 条通过；当前与最新 `main` 存在冲突，需 rebase 并 review 后合并。

### 3 号 · 会话管理 + 预约与服务单（PR #11）

- [ ] 后端：会话 CRUD、标题搜索、重命名、置顶 / 归档、逻辑删除、归属校验、消息历史分页
- [ ] 后端：预约与服务单 CRUD、筛选分页、状态机与非法流转拦截
- [ ] 后端：AI 工具 `queryAppointment` 与预约 / 服务单写操作提案
- [ ] 前端：会话侧栏（分页、搜索、重命名、置顶、归档、删除）
- [ ] 前端：预约与服务单列表页（筛选、弹窗编辑、状态流转、删除）

状态：PR #11（`feat/session-appointment`）已提交，PR 自测后端 5 个测试通过；待 6 号 review，表单里的会员选择待 1 号会员接口合入后替换。

### 4 号 · 个人中心与设置 + 中药知识库 + 公告与知识卡片

- [ ] 后端：个人设置持久化（`user_setting`）、API Key 加密与脱敏回退、默认模型（实现 `UserModelConfigProvider`）
- [ ] 后端：个人用量统计与用量日志查询
- [ ] 后端：中药知识条目 CRUD、标签 / 分类 / 来源、启停、批量导入
- [ ] 后端：公告与知识卡片 CRUD
- [ ] 前端：个人用量、主题切换与深色模式、模型接入设置、用量日志页
- [ ] 前端：中药知识条目管理页
- [ ] 前端：公告与知识卡片页面

### 5 号 · 管理后台 + 库存管理

- [ ] 后端：用户启用 / 禁用、重置密码、角色设置
- [ ] 后端：使用统计（用户 / 会话 / 消息 / Token / 趋势）
- [ ] 后端：平台配置管理（默认模型、注册开关等）
- [ ] 后端：审计日志查询、限流规则配置
- [ ] 后端：库存 CRUD、出入库流水、低库存预警
- [ ] 后端：AI 库存工具（`queryInventory` 与写操作提案）
- [ ] 前端：管理后台页面（用户管理、统计概览与趋势、平台配置、审计与限流配置）
- [ ] 前端：库存列表、出入库操作、低库存预警页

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
| Vue Router | ^5.6.1（`src/router/index.js`，路由表待业务模块接入） |
| UI 组件库 | Element Plus ^2.14.10 |
| 请求 | axios ^1.23.0 |
| 构建 | Vite ^8.4.2 + `@vitejs/plugin-vue` ^6.1.1 |
| 开发插件 | `vite-plugin-vue-devtools` ^8.2.1 |
| Node | `^22.18.0 \|\| >=24.12.0` |

> PR #10 另引入 `pinia`、`@element-plus/icons-vue`、`@playwright/test`，合入后同步更新本表。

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
| 其他 | Lombok、AOP（AspectJ）、`spring-boot-devtools`、Validation |
| 测试 | `spring-boot-starter-webmvc-test` |

> PR #10 另引入 Flyway 与 H2（demo/test），合入后同步更新本表。

## 仓库结构

```text
group5Chatbot/
├── .env.example              # 环境变量模板（复制为 .env 使用，.env 不入库）
├── README.md
├── .github/CODEOWNERS        # 默认审批人 @ACookiePie
├── docs/
│   ├── api.md                # 接口契约
│   ├── db.md                 # 表结构说明
│   ├── deploy.md             # 部署文档
│   ├── 需求文档.md            # 需求与分工
│   └── 技术文档.md            # 架构与接口设计
├── frontend/
│   ├── index.html / vite.config.js / package.json
│   └── src/
│       ├── api/              # request.js、sse.js
│       ├── components/       # 公共组件（6 号）
│       ├── mock/             # mock 路由与数据
│       ├── router/index.js   # 路由表（待接入）
│       ├── stores/theme.js   # 主题状态
│       ├── App.vue
│       └── main.js
└── chatbot/
    ├── pom.xml / mvnw / mvnw.cmd
    └── src/main/
        ├── java/edu/hebust/.../chatbot/
        │   ├── common/       # 响应/异常/安全骨架/审计限流/平台配置/初始化
        │   ├── llm/          # 多模型路由与个人多 AI 服务
        │   ├── upload/       # 图片上传
        │   ├── knowledge/    # 知识检索与 queryHerbKnowledge
        │   └── assistant/    # 工具注册、调用日志、待确认写操作
        └── resources/
            ├── application.yaml
            └── db/migration/ # V001__init.sql、reset_data.sql
```

业务模块目录（`auth/`、`user/`、`member/`、`chat/`、`biz/`、`admin/`、`settings/` 等）及对应前端页面随 PR #10、#11 和后续模块合入。

## 快速开始

### 1. 配置

复制仓库根目录的 `.env.example` 为 `.env` 并按注释填写（`.env` 已被 `.gitignore` 忽略，禁止提交）；键说明见模板内注释。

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

测试：`./mvnw test`（Windows：`mvnw.cmd test`）。

### 4. 前端

```bash
cd frontend
pnpm install      # 或 npm install
pnpm dev          # 或 npm run dev
```

其他脚本：`build`（`vite build`）、`preview`（`vite preview`）。当前 `main` 路由表为空，前端业务页面待 PR #10 / #11 及后续模块合入后可用。

## 功能规划

### 前台

- 登录 / 注册（JWT）
- AI 对话：新建 / 切换会话、流式输出、停止生成、重新生成、复制
- 会话管理：列表、重命名、删除（逻辑删除）、搜索（拓展）
- 图片上传与多模态消息
- 个人中心：昵称 / 密码 / 头像 / 用量
- 系统设置：主题、默认模型

### 后台

- 用户管理：搜索、启用 / 禁用、重置密码、角色设置
- 使用统计：用户 / 会话 / 消息数、Token 用量、每日趋势
- 权限管理：`admin` / `user` 角色隔离
- 平台配置：默认模型、注册开关

## 协作约定

1. 分支 — `main` 保护；**所有更改（代码 / 文档 / 配置）必须走 PR 合入 `main`，禁止直接推 `main`**；功能分支命名 `feat/<模块>`（如 `feat/auth-member`）、`docs/<主题>` 等，完成后提 PR；`.github/CODEOWNERS` 指定 @ACookiePie 为默认审批人，至少 1 人 review 后合并
2. 提交 — Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
3. 提交粒度 — 小而完整，提交信息写清做了什么
4. 敏感信息 — 不提交 API Key、数据库口令、`.env`、`application-local.yml`；提交前先补好 `.gitignore`，只提交 `.example` 模板
5. 接口优先 — 接口契约先定（`docs/api.md`），前端可用 mock 并行开发；公共目录（`common/`、`api/request.js`、`api/sse.js`、`mock/`）改动需 6 号 review
