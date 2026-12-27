# group5Chatbot

生产实习小组项目 · AI 对话网页应用（脚手架阶段）。

> 当前状态：前后端脚手架已初始化，**业务代码尚未开始**。本文档只描述仓库现有内容，规划中的功能以后续提交为准。

## 技术栈（按仓库实际依赖）

### 前端 `frontend/`

| 项 | 版本 / 说明 |
| --- | --- |
| Vue | ^3.5.47 |
| Vue Router | ^5.6.1（`src/router/index.js`，当前 `routes` 为空） |
| 构建 | Vite ^8.4.2 + `@vitejs/plugin-vue` ^6.1.1 |
| 开发插件 | `vite-plugin-vue-devtools` ^8.2.1 |
| 语言 | JavaScript（非 TypeScript） |
| Node 要求 | `^22.18.0 \|\| >=24.12.0` |

### 后端 `chatbot/`

| 项 | 版本 / 说明 |
| --- | --- |
| Spring Boot | 4.2.1（parent） |
| Java | 17 |
| Web | `spring-boot-starter-webmvc` |
| ORM | MyBatis-Plus `mybatis-plus-spring-boot4-starter` 3.5.19 |
| 数据库驱动 | `mysql-connector-j`（runtime） |
| AI | `dify-spring-boot-starter`（BOM `dify-bom` 2.3.3） |
| 其他 | Lombok、`spring-boot-devtools` |
| 测试 | `spring-boot-starter-webmvc-test` |

## 仓库结构

```text
group5Chatbot/
├── README.md
├── frontend/
│   ├── README.md
│   ├── index.html
│   ├── package.json
│   ├── jsconfig.json
│   ├── vite.config.js            # @ 别名指向 src
│   └── src/
│       ├── main.js               # 挂载 App + router
│       ├── App.vue               # 仍为 Vue 默认模板页
│       └── router/index.js       # createWebHistory，routes: []
└── chatbot/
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

## 本地运行

### 前端

```bash
cd frontend
pnpm install      # 或 npm install
pnpm dev          # 或 npm run dev
```

其他脚本：`build`（`vite build`）、`preview`（`vite preview`）。

### 后端

```bash
cd chatbot
./mvnw spring-boot:run        # Windows：mvnw.cmd spring-boot:run
```

测试：`./mvnw test`。

注意：`application.yaml` 目前只配置了应用名，未配置 MySQL 数据源；接入数据库前需补充数据源（及 Dify 相关配置）。

## 当前已知情况

- 前端无 Pinia、Element Plus、axios 等业务依赖，`App.vue` 为模板默认页，无路由与页面。
- 后端只有启动类和空的 `contextLoads` 测试，无接口、实体、数据源配置。
- 仓库暂无 `.gitignore`、`docker-compose.yml`、`docs/`。

## 协作约定

1. 分支 — `main` 保护；功能分支命名 `feat/<模块>`（如 `feat/backend-chat`），完成后提 PR，至少 1 人 review 后合并
2. 提交 — Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
3. 提交粒度 — 小而完整，提交信息写清做了什么
4. 敏感信息 — 不提交 API Key、`.env` 等；提交前先补好 `.gitignore`
