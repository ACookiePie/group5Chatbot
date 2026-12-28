# group5Chatbot

生产实习 · 小组项目（6 人）— 支持多用户的 AI 对话网页应用。

规划包含**前台**（登录注册、AI 对话、流式输出、会话管理、图片上传、个人中心、系统设置）与**后台**（用户管理、使用统计、权限管理）。AI 能力规划通过 Spring AI 接入大模型（依赖尚未引入）。

> 当前状态：**脚手架阶段**。仓库只有前后端工程骨架，业务功能尚未实现；标注「规划」的内容尚未落地。

## 技术栈（按仓库实际依赖）

### 前端 `frontend/`

| 项 | 版本 / 说明 |
| --- | --- |
| Vue | ^3.5.47（JavaScript，非 TypeScript） |
| Vue Router | ^5.6.1（`src/router/index.js`，当前 `routes` 为空） |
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

认证（Spring Security + JWT）与 SSE 流式的依赖尚未引入。

## AI 接入（Spring AI，推荐配置）

推荐引入 **Spring AI 2.1.1**（`spring-ai-bom`）：要求 Java 17+ 与 Spring Boot 4.2.x，与当前 Spring Boot 4.2.1 匹配；默认按 OpenAI 兼容协议接入（可接 OpenAI、DeepSeek、通义千问等兼容端点）。当前 `pom.xml` 尚未加入，写法如下：

```xml
<!-- chatbot/pom.xml：新增 dependencyManagement（若已有则合并） -->
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.ai</groupId>
            <artifactId>spring-ai-bom</artifactId>
            <version>2.1.1</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<!-- chatbot/pom.xml：在 <dependencies> 中追加 -->
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-model-openai</artifactId>
</dependency>
```

- 换供应商只换 starter，版本由 BOM 管理（如 `spring-ai-starter-model-ollama` 接本地 Ollama、`spring-ai-starter-model-anthropic` 等）
- 配置放 `application-local.yml`（不入库）：`spring.ai.openai.api-key`、`spring.ai.openai.base-url`、`spring.ai.openai.chat.options.model`

## 仓库结构

当前实际文件：

```text
group5Chatbot/
├── .github/
│   └── CODEOWNERS            # 默认审批人 @ACookiePie
├── README.md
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

注意：`application.yaml` 目前只配置了应用名，数据源（MySQL）与 AI 接入配置待补充；本地配置放 `application-local.yml`（不入库）。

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

- 前端无 Pinia、Element Plus、axios 等业务依赖，`App.vue` 为模板默认页，无路由与页面。
- 后端只有启动类和空的 `contextLoads` 测试，无接口、实体、数据源配置。
- 仓库已有 `frontend/.gitignore`、`chatbot/.gitignore` 与 `.github/CODEOWNERS`；尚无 `docs/`、`application-local.yml` 与 `.example` 配置模板。

## 协作约定

1. 分支 — `main` 保护；功能分支命名 `feat/<模块>`（如 `feat/backend-chat`），完成后提 PR；`.github/CODEOWNERS` 指定 @ACookiePie 为默认审批人，至少 1 人 review 后合并
2. 提交 — Conventional Commits：`feat:` `fix:` `docs:` `refactor:` `chore:`
3. 提交粒度 — 小而完整，提交信息写清做了什么
4. 敏感信息 — 不提交 API Key、数据库口令、`.env`、`application-local.yml`；提交前先补好 `.gitignore`，只提交 `.example` 模板
5. 接口优先 — 接口契约先定（`docs/api.md`），前端可用 mock 并行开发
