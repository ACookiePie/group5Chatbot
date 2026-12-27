# group5Chatbot

生产实习 · 小组项目（6 人） · 技术栈：Vue 3 + Spring Boot 3

一个支持多用户的 AI 对话网页应用，包含**前台**（用户登录注册、AI 对话、流式输出、会话管理、图片上传、个人中心、系统设置）与**后台**（用户管理、使用统计、权限管理）。AI 接入采用 OpenAI 兼容协议，支持用户自填 API Key 与平台统一 Key 回退两种模式。

> 当前状态：**项目骨架阶段**。仓库仅包含前后端脚手架，业务功能尚未实现；下文结构中的业务目录为规划内容。

## 技术选型

| 层 | 选型 | 说明 |
| --- | --- | --- |
| 前端 | Vue 3 + TypeScript + Vite | 单 SPA，`/` 前台、`/admin` 后台 |
| UI | Element Plus + Pinia + Vue Router | 路由守卫按角色隔离 |
| 后端 | Spring Boot 3 + Java 17 + MyBatis-Plus | REST + SSE |
| 认证 | Spring Security + JWT | 角色：`user` / `admin` |
| 流式 | Spring MVC `SseEmitter` | 上游 OpenAI 兼容接口 SSE 透传 |
| 数据库 | PostgreSQL 16（推荐）；SQLite 备选 | PG 并发更稳，Docker Compose 一键起；Flyway 管建表 |
| 文件存储 | 本地磁盘 `uploads/` | 限制类型与大小，静态映射访问 |
| 部署 | Docker Compose（PG + 后端 + 前端 Nginx 可选） | 本机演示也可 `pnpm dev` + `mvn spring-boot:run` |

## 仓库结构

```text
group5Chatbot/
├── frontend/                 # Vue 3 SPA
│   └── src/
│       ├── api/              # axios 封装、各模块接口
│       ├── stores/           # Pinia
│       ├── router/           # 路由 + 权限守卫
│       ├── views/
│       │   ├── auth/         # 登录/注册
│       │   ├── chat/         # 对话页
│       │   ├── settings/     # 个人中心/系统设置
│       │   └── admin/        # 后台：用户管理、统计、权限
│       └── components/
├── chatbot/                  # Spring Boot 3 后端（方案文档中称 backend/）
│   └── src/main/java/edu/hebust/aldxxgcxy/scsx/group5/chatbot/
│       ├── auth/             # JWT、登录注册
│       ├── user/             # 用户、管理端用户 CRUD
│       ├── chat/             # 会话、消息、SSE 转发
│       ├── llm/              # OpenAI 兼容客户端
│       ├── upload/           # 图片上传
│       ├── settings/         # 用户设置、平台配置
│       ├── stats/            # 用量统计
│       └── common/           # 统一响应、异常、鉴权
├── docs/
│   ├── api.md                # 接口契约（先定后写）
│   └── db.md                 # 表结构说明
├── docker-compose.yml        # PostgreSQL（+ 可选应用容器）
└── .gitignore
```

## 功能清单

### 前台

1. 登录 / 注册 — 用户名 + 密码 + JWT；密码 BCrypt 加密
2. AI 对话 — 新建/切换会话，发送消息，SSE 流式输出，停止生成，重新生成，复制
3. 会话管理 — 会话列表、重命名、删除（逻辑删除）、搜索（拓展）
4. 图片上传 — 图片上传 + 多模态消息（发给支持 vision 的模型）；`image_url` 方式组装
5. 个人中心 — 修改昵称/密码、头像、查看用量
6. 系统设置 — 主题/背景颜色、API Key / base_url / 默认模型配置（用户自填，未填回退平台 Key）

### 后台

1. 用户管理 — 列表/搜索、启用/禁用、重置密码、角色设置（admin/user）
2. 使用统计 — 总用户数、总会话数、总消息数、Token 用量、每日调用趋势图
3. 权限管理 — 简单角色模型：`admin` 可访问 `/admin` 全部接口，`user` 仅前台；接口层用注解/拦截器校验
4. 平台配置 — 平台 API Key、默认模型/base_url、注册开关

## 接口与数据约定

- 统一响应：`{ code: 0, message: "ok", data: ... }`；鉴权头 `Authorization: Bearer <token>`
- 接口契约详见 `docs/api.md`（落地时编写）；SSE 事件：

```text
data: {"type":"delta","content":"..."}
data: {"type":"done","promptTokens":N,"completionTokens":M}
data: {"type":"error","message":"..."}
```

- 数据库表：`users` `conversations` `messages` `user_settings` `system_config` `uploads` `usage_logs`（详见 `docs/db.md`）
- AI 接入：统一走 OpenAI 兼容 `POST {base_url}/chat/completions`（`stream: true`）；用户自填 Key 优先，未填回退平台 Key；用户 Key 使用 AES-GCM 加密存库、密钥放环境变量，接口永不回显明文；用户消息带图片时按 `image_url` 多模态组装；每轮结束写入 `usage_logs`

## 本地运行

### 前端

```bash
cd frontend
pnpm install
pnpm dev
```

默认地址 `http://localhost:5173`。

### 后端

```bash
cd chatbot
./mvnw spring-boot:run
```

Windows 下使用 `mvnw.cmd spring-boot:run`。需先启动 PostgreSQL 并配置数据源（`docker compose up -d` 一键起库）。

## 协作规范

1. 分支 — `main` 保护；每人 `feat/<模块>`（如 `feat/backend-chat`）；功能完成提 PR，至少 1 人 review 后合并
2. 提交 — Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
3. 模块边界 — 每人只改自己模块目录，公共代码（`common/`、`api/` 封装）改动走 PR review
4. 接口优先 — 接口契约先定，前端可用 mock 并行开发
5. 数据库变更 — 通过 Flyway 新增迁移脚本，不手改已有脚本
6. 协作节奏 — 每天站会同步进度与阻塞；小步合并，频繁 rebase `main` 避免大冲突
7. 敏感信息 — `.gitignore` 排除 `node_modules/` `target/` `dist/` `uploads/` `.env` `application-local.yml`；只提交 `.example` 模板；API Key 不入库不入仓库

## 里程碑

| 阶段 | 内容 | 产出 |
| --- | --- | --- |
| M1 | 仓库初始化、技术验证（JWT + SSE + PG 连通）、接口契约冻结 | 可跑骨架 |
| M2 | 后端全部接口 + 前端登录/布局/聊天页打通 | 端到端可对话 |
| M3 | 图片多模态、设置/Key 回退、会话管理完善 | 前台功能齐 |
| M4 | 管理后台（用户/统计/权限）+ 拓展功能选做 | 前后台完整 |
| M5 | 联调测试、Docker Compose、文档与演示 | 验收 |
