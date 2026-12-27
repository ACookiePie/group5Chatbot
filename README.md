# group5Chatbot

生产实习小组项目 · 多人 AI 对话网页应用。

支持用户注册登录、多会话管理、流式（SSE）输出、图片上传与多模态提问、用户自填 API Key / 平台统一 Key 回退，以及管理后台（用户管理、用量统计、权限控制）。

> 当前状态：**项目骨架阶段**。仓库仅包含前后端脚手架，业务功能尚未实现。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 前端 | Vue 3 · Vite · Vue Router |
| 后端 | Spring Boot 4 · Java 17 · MyBatis-Plus · Dify Spring Boot Starter |
| 数据库 | MySQL |
| 构建 | pnpm（前端）· Maven Wrapper（后端） |

## 仓库结构

```text
group5Chatbot/
├── frontend/                 # Vue 3 前端 SPA
│   ├── src/
│   │   ├── App.vue
│   │   ├── main.js
│   │   └── router/index.js   # 路由（待配置）
│   └── vite.config.js
└── chatbot/                  # Spring Boot 后端
    ├── src/main/java/edu/hebust/aldxxgcxy/scsx/group5/chatbot/
    │   └── ChatbotApplication.java
    ├── src/main/resources/application.yaml
    └── pom.xml
```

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

Windows 下使用 `mvnw.cmd spring-boot:run`。需先在本机准备好 MySQL 并在 `application.yaml` 中配置数据源。

## 规划功能

### 前台

- 登录 / 注册（JWT）
- AI 对话：新建 / 切换会话、流式输出、停止生成、重新生成、复制
- 会话管理：列表、重命名、删除（逻辑删除）、搜索
- 图片上传与多模态消息
- 个人中心：昵称 / 密码 / 头像 / 用量
- 系统设置：主题、API Key / base_url / 默认模型

### 后台

- 用户管理：搜索、启用 / 禁用、重置密码、角色设置
- 使用统计：用户 / 会话 / 消息数、Token 用量、每日趋势
- 权限管理：`admin` / `user` 角色隔离
- 平台配置：平台 API Key、默认模型、注册开关

## 协作约定

- 分支：`main` 保护，每人使用 `feat/<模块>` 分支，功能完成后提 PR，至少 1 人 review 后合并
- 提交信息遵循 Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
- 每人只改自己负责的模块目录，公共代码（鉴权、统一响应、请求封装）改动需走 PR review
- 接口契约先定，前端可基于 mock 并行开发
- 数据库表结构变更通过迁移脚本新增，不手改已有脚本
- 敏感信息不入库不入仓库：`.gitignore` 排除 `node_modules/` `target/` `dist/` `uploads/` `.env` 等，只提交 `.example` 模板；API Key 一律不提交
