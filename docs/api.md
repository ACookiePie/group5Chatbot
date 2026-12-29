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
| 40500 | 405 | 请求方法不支持 |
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
| token | `JwtTokenService`（1 号已实现） | JJWT HS256；携带 `pwdVersion` 与 `epoch`，`parse(token)` 返回 `LoginUser` |
| 用户状态 | `UserAuthStateProviderImpl`（1 号已实现） | 过滤器用它校验账号 `status`、`pwd_version`，并以数据库当前 `role` 刷新权限 |
| 用户模型配置 | 实现 `UserModelConfigProvider`（4 号） | 返回 `ModelConfig(baseUrl, apiKey, model, params)`，`params` 取自 `user_setting.ai_services` 的默认服务，可为 null |
| 写操作执行 | 实现 `ActionHandler`（1、3、5 号） | `actionType()` 返回类型，`execute(PendingAction)` 真正写库 |
| 待确认写操作 | `PendingActionService.propose/get/confirm/reject` | 5 分钟过期，CAS 幂等 |
| 模型调用 | `ChatModelFactory.getClient(ModelConfig)` | 返回 `ChatClient`，按配置缓存 |
| 知识检索 | `KnowledgeSearchService.search(query, topK)` | 返回 `KnowledgeHit`，已过滤停用与删除 |
| 工具注册 | 类加 `@AiTool`，方法加 `@Tool(name=..., description=...)` | 启动自动注册，重名启动报错，调用写 `tool_call_log` |

## 5. 各模块接口（待负责人补充）

### 认证与账户（1 号）

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 公开 | 注册并返回 JWT 与用户信息 |
| POST | `/api/auth/login` | 公开 | 登录，返回 JWT、过期时间、用户信息，并写 `login_log` |
| POST | `/api/auth/logout` | 登录 | `pwd_version + 1`，已有 token 失效 |
| GET | `/api/user/me` | 登录 | 当前用户信息，不含密码 |
| PUT | `/api/user/profile` | 登录 | 修改 `nickname`、`avatar`、`phone` |
| PUT | `/api/user/password` | 登录 | 校验原密码；改密后 `pwd_version + 1`，旧 token 失效 |

- 注册：`{ username, password, nickname?, phone? }`；用户名 4-32 位字母/数字/下划线，密码 8-64 位且含字母和数字。
- 登录响应：`{ token, tokenType:"Bearer", expiresAt, user:{ id, username, nickname, avatar, phone, role, status, lastLoginTime, createTime } }`。
- 角色 `admin` / `user`；状态 `1` 正常、`0` 停用。
- 登录默认按“用户名 + IP”限制最近 60 秒最多 10 次失败，超限返回 `429 / 42900`；可通过 `LOGIN_MAX_FAILURES` 与 `LOGIN_FAILURE_WINDOW_SECONDS` 调整。
- 转发 IP 仅在请求来自 `TRUSTED_PROXIES` 白名单时采信，默认仅信任 `127.0.0.1`、`::1`。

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

会员档案仅管理员可维护，统一走 `/api/admin/members/**`；普通用户返回 40300。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/members` | 分页搜索，参数 `keyword`、`gender`、`level`、`page`、`size` |
| GET | `/api/admin/members/{id}` | 会员详情 |
| POST | `/api/admin/members` | 新建会员，写审计日志 |
| PUT | `/api/admin/members/{id}` | 更新会员，写审计日志 |
| DELETE | `/api/admin/members/{id}` | 逻辑删除并释放手机号唯一约束，写审计日志 |

- 字段：`name`、`phone`、`gender`、`age`、`level`、`tags[]`、`remark`。
- `keyword` 按字面匹配姓名、手机号、标签、备注，`%`、`_` 不作为通配符。
- 分页响应沿用公共 `{ list, total, page, size }`。
- 删除后同一手机号可重新建档。
- AI 工具 `@Tool(name="queryMembers")`：仅管理员上下文可调用，只读、最多 20 条，手机号脱敏，不返回备注。

### 预约与服务单（3 号）
`/api/appointments/**`、`/api/service-orders/**`，字段待补。

### 库存（5 号）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/inventory` | 库存列表：`keyword`（药材名/规格模糊）、`status`（0 停用 / 1 正常）、`lowStockOnly`（true 仅低库存，即 `quantity <= safe_stock`）、`page`、`size`（默认 1/20，上限 100）；按更新时间倒序 |
| GET | `/api/inventory/{id}` | 库存详情，不存在或已删除 `40400` |
| POST | `/api/inventory` | 新增库存条目，body `{ name, spec?, unit?, quantity?, safeStock, location?, status? }`；`quantity` 为初始数量（缺省 0，大于 0 时自动生成一条 `IN` 流水「期初入库」）；名称 + 规格唯一（含已删除记录），冲突 `40900` |
| PUT | `/api/inventory/{id}` | 修改条目基础信息，body `{ name, spec?, unit?, safeStock, location?, status? }`；**不允许直接改数量**，数量只能通过流水驱动；同名同规格冲突 `40900` |
| DELETE | `/api/inventory/{id}` | 逻辑删除条目；名称 + 规格唯一约束不释放（删除后同名同规格仍不可新建） |
| GET | `/api/inventory-flows` | 流水查询：`itemId`、`flowType`（IN/OUT/ADJUST）、`dateStart`、`dateEnd`（`yyyy-MM-dd`，按流水时间闭区间）、`page`、`size`；按时间倒序 |
| POST | `/api/inventory-flows` | 新增流水，body `{ itemId, flowType, quantity, remark? }`；`IN`/`OUT` 的 `quantity` 必须大于 0，`ADJUST` 的 `quantity` 为带符号调整差值且不能为 0；`OUT` 或负向 `ADJUST` 后数量不能小于 0（`40901`）；停用条目不能新增流水（`40901`）；流水只增不改 |

`InventoryItemResponse`：`{ id, name, spec, unit, quantity, safeStock, location, status, lowStock, createTime, updateTime }`，`lowStock` 在 `quantity <= safeStock` 时为 `true`。

`InventoryFlowResponse`：`{ id, itemId, itemName, flowType, changeQty, beforeQty, afterQty, remark, operatorId, operatorName, createTime }`，`changeQty` 带符号（入库为正、出库为负、盘点调整为差值）；流水在同一个事务内锁定条目、计算前后数量、更新库存并落库，满足「流水累加等于当前数量」。

库存读写接口登录用户可用（入口 `/inventory` 登录可访问）；低库存预警列表使用 `GET /api/inventory?lowStockOnly=true`，前端同时依据 `lowStock` 字段标红。

AI 工具（5 号）：

| 工具名 | actionType | 说明 |
| --- | --- | --- |
| `queryInventory` | - | 只读查询库存：`name`（关键字）、`lowStockOnly`；最多 20 条，返回 `{ rows, items, note }`，每条含是否低库存 |
| `proposeInventoryFlow` | `INVENTORY_FLOW` | 生成库存流水待确认提案：`itemId` 或 `itemName`（+ 可选 `spec`）、`flowType`、`quantity`、`remark?`；返回 `{ actionId, status: "PROPOSED" }`，确认后由 `InventoryFlowHandler` 复用 `InventoryFlowService.createFlow` 写库 |

### 管理后台（5 号）

除特别说明外，以下接口均需 `admin` 角色（`/api/admin/**` 普通用户返回 `40300`）。

#### 用户管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/users` | 分页列表：`keyword`（用户名/昵称模糊）、`status`（0 禁用 / 1 正常）、`role`（user/admin）、`page`、`size`；返回用户基础信息（不含密码），按创建时间倒序 |
| GET | `/api/admin/users/{id}` | 用户详情 |
| PUT | `/api/admin/users/{id}/status` | body `{ status }`（0/1）；禁用时 `pwd_version` 自增使旧 token 立即失效（下次请求返回 `40102`）；不能禁用当前登录账号，不能禁用最后一个管理员（`40901`） |
| PUT | `/api/admin/users/{id}/password` | body `{ password? }`；传 `password` 为指定新密码（8-64 位、含字母和数字、≤72 字节），留空时自动生成 12 位临时密码；响应 `{ userId, username, password, generated }` **只回显一次**，同时 `pwd_version` 自增使旧 token 失效；审计日志对请求中的 `password` 脱敏 |
| PUT | `/api/admin/users/{id}/role` | body `{ role }`（user/admin）；不能修改当前登录管理员的角色，不能取消最后一个管理员（`40901`）；角色变更后 JWT 过滤器每次请求从库刷新权限，下一请求生效 |

#### 统计

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/stats/overview` | 统计概览：`{ userCount, sessionCount, messageCount, totalTokens, memberCount, lowInventoryCount }`；`sessionCount` 统计未删除会话，`messageCount` 统计全部消息，`totalTokens` 为 `usage_log.total_tokens` 合计，`lowInventoryCount` 为 `inventory_item.quantity <= safe_stock` 且未删除的条目数 |
| GET | `/api/admin/stats/trend` | 近 N 天趋势：`days`（1-30，默认 7）；返回数组 `[{ date, requestCount, promptTokens, completionTokens, totalTokens }]`，按日期升序，无数据的日期补 0 |

#### 平台配置

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/config` | 返回 `{ defaultModel, models: [{ name, label, vision, tools }], registerEnabled, platformBaseUrl, platformApiKeyMasked, platformApiKeyConfigured }`；不返回密钥明文/密文 |
| PUT | `/api/admin/config` | 局部更新：`{ defaultModel?, models?, registerEnabled?, platformBaseUrl?, apiKey?, clearPlatformApiKey? }`；`apiKey` 用 AES-GCM 加密存 `platform_api_key_enc` 并生成脱敏 `platform_api_key_mask`，留空不覆盖已有 Key，`clearPlatformApiKey: true` 清空；`registerEnabled` 写入 `register_enabled` 并即时影响注册接口；`defaultModel` 必须在 `models` 列表中；`platformBaseUrl` 为空或 `http(s)://` 开头 |

#### 审计与限流配置

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/audit` | 审计日志分页：`module`、`username`（模糊）、`success`（0/1）、`dateStart`、`dateEnd`（`yyyy-MM-dd`）、`page`、`size`；返回 `{ id, userId, username, module, action, method, path, paramsMasked, ip, success, errorMsg, durationMs, createTime }`，其中 `paramsMasked` 为写入时脱敏内容 |
| GET | `/api/admin/rate-limits` | 限流规则列表 |
| PUT | `/api/admin/rate-limits/{dimension}` | 更新限流规则，body `{ limitCount, windowSeconds, enabled, description? }`；`enabled=1` 时 `limitCount` 必须 ≥1，`windowSeconds` 取 1-86400；更新后清空当前实例规则缓存即时生效；维度如 `chat:perMinute`、`chat:perDay`，不存在返回 `40400` |

审计日志中的写操作（用户状态/角色/密码、平台配置、限流配置、库存与流水等）由 `@AuditLog` 切面写入 `audit_log`；库存与后台操作模块名分别为 `INVENTORY`、`ADMIN_USER`、`PLATFORM_CONFIG`、`RATE_LIMIT`。
