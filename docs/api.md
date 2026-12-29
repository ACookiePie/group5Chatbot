# 接口契约（docs/api.md）

> 6 号维护格式，各模块负责人补充自己的条目。字段只增不删，语义变更另起字段并通知全组。
> 版本：v0.1（2026-12-29，M1 冻结骨架）

## 1. 通用约定

- 前缀 `/api`，资源用复数名词，动作放子路径，如 `PUT /api/admin/users/{id}/status`
- 鉴权头 `Authorization: Bearer <token>`，除 `/api/auth/**`、`/api/health`、`/uploads/**` 外都要登录
- 响应体固定 `{ "code": 0, "message": "ok", "data": ... }`，`code` 非 0 即失败，HTTP 状态与 code 对应
- 分页请求 `page`（默认 1）、`size`（默认 20，上限 100），分页响应 `{ "list": [], "total": 0, "page": 1, "size": 20 }`
- 时间格式 `yyyy-MM-dd HH:mm:ss`，日期 `yyyy-MM-dd`，字段 lowerCamel
- `/api/admin/**` 需要 `admin` 角色，普通用户返回 40300

## 2. 错误码

| code | HTTP | 含义 |
| --- | --- | --- |
| 0 | 200 | 成功 |
| 40001 | 400 | 参数校验失败 |
| 40100 | 401 | 未登录或 token 无效 |
| 40101 | 401 | token 已过期，或服务已重启导致启动标识不符 |
| 40102 | 401 | 账号已禁用或密码已变更 |
| 40300 | 403 | 无权限 |
| 40301 | 403 | 越权访问他人资源 |
| 40400 | 404 | 资源不存在 |
| 40900 | 409 | 唯一值冲突 |
| 40901 | 409 | 状态流转非法 |
| 42900 | 429 | 触发限流 |
| 50000 | 500 | 服务器内部错误 |
| 50200 | 502 | 模型调用失败 |
| 50201 | 504 | 模型调用超时 |
| 50300 | 503 | 模型未配置 |
| 60001 | 404 | 待确认操作不存在或已过期 |
| 60002 | 409 | 待确认操作已处理 |

## 3. 6 号负责的接口

| 方法 | 路径 | 说明 | 状态 |
| --- | --- | --- | --- |
| GET | `/api/health` | 健康检查，返回 `"up"` | 已实现 |
| GET | `/api/models` | 可选模型列表，返回 `{ defaultModel, models:[{name,label,vision,tools}] }` | 已实现 |
| POST | `/api/upload/image` | 图片上传，form-data 字段 `file`，返回 `{ url, fileId }` | 已实现 |
| POST | `/api/assistant/actions/{id}/confirm` | 确认待确认写操作，返回 `{ actionId, status, resultJson }` | 服务已实现，Controller 由 2 号补 |

`/api/assistant/actions/{id}/reject` 由 2 号在 AssistantController 中调用 `PendingActionService.reject(id, userId)`。

## 4. 公共工具能力（非 HTTP）

| 能力 | 入口 | 说明 |
| --- | --- | --- |
| 限流 | `@RateLimit("chat")` | 切面读取 `rate_limit_rule` 的 `chat:perMinute`、`chat:perDay` |
| 审计 | `@AuditLog(module="MEMBER", action="DELETE")` | 切面写 `audit_log`，参数脱敏 |
| 当前用户 | 控制器参数 `@CurrentUser LoginUser user` | 取 `userId`、`username`、`role` |
| 统一响应 | `R.ok(data)`、`R.fail(ErrorCode)` | 业务异常抛 `BizException` |
| token | 实现 `TokenService`（1 号） | `parse(token)` 返回 `LoginUser`，失败抛 `BizException(40101/40102)` |
| 用户状态 | 实现 `UserAuthStateProvider`（1 号） | 过滤器用它校验账号状态与 `pwd_version` |
| 用户模型配置 | 实现 `UserModelConfigProvider`（4 号） | 返回 `ModelConfig(baseUrl, apiKey, model, params)`，`params` 取自 `user_setting.ai_services` 的默认服务，可为 null |
| 写操作执行 | 实现 `ActionHandler`（1、3、5 号） | `actionType()` 返回类型，`execute(PendingAction)` 真正写库 |
| 待确认写操作 | `PendingActionService.propose/get/confirm/reject` | 5 分钟过期，CAS 幂等 |
| 模型调用 | `ChatModelFactory.getClient(ModelConfig)` | 返回 `ChatClient`，按配置缓存 |
| 知识检索 | `KnowledgeSearchService.search(query, topK)` | 返回 `KnowledgeHit`，已过滤停用与删除 |
| 工具注册 | 类加 `@AiTool`，方法加 `@Tool(name=..., description=...)` | 启动自动注册，重名启动报错，调用写 `tool_call_log` |

## 5. 各模块接口（待负责人补充）

### 认证与账户（1 号）
`POST /api/auth/register`、`POST /api/auth/login`、`POST /api/auth/logout`、`GET /api/user/me`、`PUT /api/user/profile`、`PUT /api/user/password`，字段待补。

### 会话管理（3 号）
`GET/POST /api/sessions`、`PUT /api/sessions/{id}`、`DELETE /api/sessions/{id}`、`GET /api/sessions/{id}/messages`，字段待补。

### AI 对话（2 号）
`POST /api/sessions/{id}/chat`、`/regenerate`、`/edit`，SSE 事件见技术文档 6.3，字段待补。

### 个人中心与设置（4 号）
`GET/PUT /api/settings`、`GET /api/usage/logs`、`GET /api/usage/summary`，字段待补。

### 中药知识库（4 号）
`GET /api/knowledge`、`GET /api/knowledge/{id}`、`/api/admin/knowledge/**` 写接口，字段待补。

### 公告（4 号）
`GET /api/announcements`、`/api/admin/announcements/**`，字段待补。

### 会员（1 号）
`/api/members/**`，字段待补。

### 预约与服务单（3 号）
`/api/appointments/**`、`/api/service-orders/**`，字段待补。

### 库存（5 号）
`/api/inventory/**`、`/api/inventory-flows/**`，字段待补。

### 管理后台（5 号）
`/api/admin/users`、`/api/admin/stats`、`/api/admin/config`、`/api/admin/audit`、`/api/admin/rate-limits`，字段待补。