# group5Chatbot

生产实习 · 小组项目（6 人）— 支持多用户的 AI 对话网页应用。

规划包含**前台**（登录注册、AI 对话、流式输出、会话管理、图片上传、个人中心、系统设置）与**后台**（用户管理、使用统计、权限管理）。AI 能力规划通过 Spring AI 接入大模型（依赖尚未引入）。

> 当前状态：**认证与会员管理模块已落地**。已实现注册登录、JWT 登录态、个人资料、修改密码、会员档案 CRUD/搜索和 AI 会员查询工具接口；AI 对话、会话管理、知识库等其他模块仍待实现。

## 技术栈（按仓库实际依赖）

### 前端 `frontend/`

| 项 | 版本 / 说明 |
| --- | --- |
| Vue | ^3.5.47（JavaScript，非 TypeScript） |
| Vue Router | ^5.6.1（`src/router/index.js`，当前 `routes` 为空） |
| UI 组件库（规划） | Element Plus ^2.14.10（图标 `@element-plus/icons-vue` ^2.3.2） |
| 构建 | Vite ^8.4.2 + `@vitejs/plugin-vue` ^6.1.1 |
| 开发插件 | `vite-plugin-vue-devtools` ^8.2.1 |
| Node | `^22.18.0 \|\| >=24.12.0` |

### 后端 `chatbot/`

| 项 | 版本 / 说明 |
| --- | --- |
| Spring Boot | 4.2.1（parent） |
| Java | 17 |
| Web | `spring-boot-starter-webmvc` |
| ORM | MyBatis-Plus 3.5.19（`mybatis-plus-spring-boot4-starter`） |
| 数据库 | MySQL（`mysql-connector-j`，runtime） |
| AI 接入（规划） | Spring AI（`spring-ai-bom` 2.1.1，要求 Java 17+ / Spring Boot 4.2.x；依赖尚未引入） |
| 其他 | Lombok、`spring-boot-devtools` |
| 测试 | `spring-boot-starter-webmvc-test` |

认证已引入 Spring Security 7 + Nimbus JWT；SSE 流式依赖尚未引入。

## 仓库结构

当前实际文件：

```text
group5Chatbot/
├── .github/
│   └── CODEOWNERS            # 默认审批人 @ACookiePie
├── README.md
├── docs/
│   └── 项目方案与需求文档.md
├── frontend/
│   ├── .gitignore
│   ├── README.md
│   ├── index.html
│   ├── package.json
│   ├── jsconfig.json
│   ├── vite.config.js            # @ 别名指向 src
│   └── src/
│       ├── main.js
│       ├── App.vue               # 仍为 Vue 默认模板页
│       └── router/index.js       # createWebHistory，routes: []
└── chatbot/
    ├── .gitignore
    ├── pom.xml
    ├── mvnw
    ├── mvnw.cmd
    └── src/
        ├── main/java/edu/hebust/aldxxgcxy/scsx/group5/chatbot/
        │   └── ChatbotApplication.java
        ├── main/resources/
        │   └── application.yaml  # 仅 spring.application.name: chatbot
        └── test/java/edu/hebust/aldxxgcxy/scsx/group5/chatbot/
            └── ChatbotApplicationTests.java
```

模块规划（待实现）：

```text
frontend/src/
├── api/        # 请求封装
├── stores/     # 状态管理
├── views/      # auth / chat / settings / admin
└── components/

chatbot/src/main/java/.../chatbot/
├── auth/ user/ chat/ llm/ upload/ settings/ stats/ common/

docs/
├── api.md      # 接口契约
└── db.md       # 表结构说明
```

## 快速开始

### 一键演示模式（无需 MySQL）

后端 `demo` profile 使用 H2 内存库并写入演示数据：

```powershell
cd chatbot
$env:SPRING_PROFILES_ACTIVE = "demo"
.\mvnw.cmd spring-boot:run
```

另开终端启动前端：

```powershell
cd frontend
pnpm install
pnpm dev
```

访问 `http://127.0.0.1:5173`。演示账号：

| 角色 | 用户名 | 密码 |
| --- | --- | --- |
| 管理员 | `admin` | `Admin@12345` |
| 普通会员 | `member` | `Member@12345` |

前端端到端测试（使用本机 Edge）：

```powershell
cd frontend
pnpm test:e2e
```

### 前端（标准模式）

```bash
cd frontend
pnpm install
pnpm dev
```

其他脚本：`build`（`vite build`）、`preview`（`vite preview`）。

### 后端（MySQL 标准模式）

```bash
cd chatbot
./mvnw spring-boot:run        # Windows：mvnw.cmd spring-boot:run
```

测试：`./mvnw test`。

先创建 MySQL 数据库，并通过环境变量配置 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET_BASE64`；配置模板见 `chatbot/src/main/resources/application-local.yml.example`。Flyway 启动时自动执行表结构迁移。默认配置不会自动创建数据库，本地真实配置放 `application-local.yml` 或环境变量（不入库）。

### 接口与数据库文档

- 认证与会员接口契约：`docs/api.md`
- 认证与会员数据模型：`docs/db.md`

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

## 当前已知情况

- 1 号任务模块已实现：Vue 3 登录/注册/路由守卫/个人中心/会员档案页；Spring Security + Nimbus JWT、BCrypt、Flyway V1/V2 迁移、会员 CRUD/搜索、AI 会员查询工具接口。
- `common/` 下的统一响应、异常处理、Security/JWT、MyBatis 配置和 `docs/api.md`、`docs/db.md` 为 1 号为打通认证与会员流程先行实现的公共骨架，合并前需请 6 号 review，并在 PR 说明中标注供其后续扩展。
- 前端已引入 Element Plus、Pinia、axios 与 `@element-plus/icons-vue`；后端已引入 Spring Security、Validation、Flyway、Nimbus JOSE 与 H2 演示/测试驱动。
- 其他成员负责的 AI 对话、会话、知识库、个人中心扩展、管理后台和公共基础设施仍需按分工接入。
- 仓库已有 `docs/api.md`、`docs/db.md` 与 `application-local.yml.example`；真实密钥和本地配置不入库。

## 协作约定

1. 分支 — `main` 保护；**所有更改（代码 / 文档 / 配置）必须走 PR 合入 `main`，禁止直接推 `main`**；功能分支命名 `feat/<模块>`（如 `feat/backend-chat`）、`docs/<主题>` 等，完成后提 PR；`.github/CODEOWNERS` 指定 @ACookiePie 为默认审批人，至少 1 人 review 后合并
2. 提交 — Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
3. 提交粒度 — 小而完整，提交信息写清做了什么
4. 敏感信息 — 不提交 API Key、数据库口令、`.env`、`application-local.yml`；提交前先补好 `.gitignore`，只提交 `.example` 模板
5. 接口优先 — 接口契约先定（`docs/api.md`），前端可用 mock 并行开发
