# 接口契约（docs/api.md）

> 6 号维护格式，各模块负责人补充自己的条目。字段只增不删，语义变更另起字段并通知全组。
> 版本：v0.1（2026-12-29，M1 冻结骨架）

## 1. 通用约定

- 前缀 `/api`，资源用复数名词，动作放子路径，如 `PUT /api/admin/users/{id}/status`
- 鉴权头 `Authorization: Bearer <token>`，除 `POST /api/auth/login`、`POST /api/auth/register`、`/api/health`、`/uploads/**` 外都要登录（`/api/auth/logout` 需要登录）
- 响应体固定 `{ "code": 0, "message": "ok", "data": ... }`，`code` 非 0 即失败，HTTP 状态与 code 对应
- 分页请求 `page`（默认 1）、`size`（默认 20，上限 100），分页响应 `{ "list": [], "total": 0, "page": 1, "size": 20 }`
- 时间格式 `yyyy-MM-dd HH:mm:ss`，日期 `yyyy-MM-dd`，字段 lowerCamel；例外：`action_proposal.expiresAt` 使用 `yyyy-MM-dd'T'HH:mm:ss`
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
| GET | `/api/models` | 当前用户 AI 对话可选模型：个人默认服务启用时返回该服务已勾选且平台已启用的模型，否则返回平台已启用模型；返回 `{ defaultModel, models:[{name,label,vision,tools,alias,...}] }`。无可选模型时 `models` 为空、`defaultModel` 为 null，不回退到全部目录 | 已实现 |
| GET | `/api/models/catalog` | 平台已启用模型目录（偏好设置勾选模型用），返回 `{ models:[{name,label,vision,tools,alias,...}] }` | 已实现 |
| POST | `/api/upload/image` | 图片上传，form-data 字段 `file`，校验扩展名、MIME 与文件魔数，超过 5MB 或缺少 `file` 返回 `40001`；`original_name` 超过 255 字符时截断，写盘或落库失败会清理已写文件；返回 `{ url, fileId }` | 已实现 |
| POST | `/api/assistant/actions/{id}/confirm` | 确认待确认写操作，返回 `{ actionId, status, resultJson }` | 已实现 |

`/api/assistant/actions/{id}/reject` 由 2 号 `AssistantController` 调用 `PendingActionService.reject(id, userId)`，同样返回 `{ actionId, status, resultJson }`（取消时 `resultJson` 为 null）。确认成功 `status` 只有 `EXECUTED`，取消成功只有 `REJECTED`；`CONFIRMED` 是服务内部过渡状态，不会作为成功响应返回。`resultJson` 是 JSON **字符串**（或 `null`），不是对象。错误映射：归属不符 `40301`；不存在/已过期（含已过期但未清理的 reject）`60001`；重复或已处理 `60002`；执行器业务校验失败按其业务 code 返回（如 `40001`/`40400`/`409xx`），未预期异常 `50000`。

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
- 登录响应：`{ token, tokenType:"Bearer", expiresAt, user:{ id, username, nickname, avatar, phone, role, status, lastLoginTime, createTime } }`；`expiresAt` 格式同全局约定 `yyyy-MM-dd HH:mm:ss`。
- 角色 `admin` / `user`；状态 `1` 正常、`0` 停用。
- 登录默认按“用户名 + IP”限制最近 60 秒最多 10 次失败，超限返回 `429 / 42900`；可通过 `LOGIN_MAX_FAILURES` 与 `LOGIN_FAILURE_WINDOW_SECONDS` 调整。
- 转发 IP 仅在请求来自 `TRUSTED_PROXIES` 白名单时采信，默认仅信任 `127.0.0.1`、`::1`。

### 会话管理（3 号）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/sessions` | 会话列表：`page`、`size`、`keyword`（标题模糊）、`archived`（0 进行中，默认；1 已归档）；置顶优先，其余按更新时间倒序；只返回当前用户未删除的会话 |
| POST | `/api/sessions` | 新建会话，body `{ title?, model? }`，`title` 缺省「新对话」且不超过 50 字；返回会话 |
| GET | `/api/sessions/{id}` | 会话详情；不存在或已删除 `40400`，非本人 `40301` |
| PUT | `/api/sessions/{id}` | 局部更新，body `{ title?, pinned?, archived?, model? }`，未传字段不改；`pinned`、`archived` 取 0/1 |
| PUT | `/api/sessions/{id}/rename` | 重命名，body `{ title }`，1~50 字 |
| DELETE | `/api/sessions/{id}` | 逻辑删除（`deleted=1`），消息随会话查询返回 `40400` |
| GET | `/api/sessions/{id}/messages` | 消息历史分页：`page`、`size`、`includeSuperseded`（默认 false）；按消息 id 倒序返回，前端渲染时再正序展示；默认过滤 `status=superseded` 的旧消息，调试时可传 `includeSuperseded=true` |

`SessionResponse`：`{ id, title, model, pinned, archived, createTime, updateTime }`

`MessageResponse`：`{ id, sessionId, role, content, model, imageUrls: string[], promptTokens, completionTokens, status, errorMsg, references: [{ knowledgeId, name, summary, source }], seq, createTime, updateTime }`

会话与消息归属校验：会话不存在（含已逻辑删除）返回 `40400`；会话存在但属于他人返回 `40301`，不暴露他人资源是否存在。消息接口沿用会话归属校验。

供 2 号调用（非 HTTP，`chat.session.service`）：

- `ChatSessionService.requireOwned(id, userId)`、`requireActiveOwned(id, userId)`（归属 + 未归档）
- `ChatSessionService.touch(sessionId, model)`（写消息后刷新 `update_time`）
- `ChatSessionService.autoTitleIfDefault(sessionId, content)`（标题仍为「新对话」时按首句摘要，最多 20 字；`appendUserMessage`、`updateUserMessage` 已自动调用）
- `ChatMessageService.appendUserMessage(sessionId, userId, content, model, imageUrls)`（先校验会话归属且未归档，再锁会话行分配 `seq`）
- `ChatMessageService.appendAssistantMessage(sessionId, userId, model)`（先落 `status=streaming` 空助手消息，返回 messageId；同样校验归属/归档并串行分配 `seq`）
- `ChatMessageService.updateAssistantMessage(sessionId, userId, messageId, content, status, errorMsg, promptTokens, completionTokens, references)`（校验会话归属、消息属于该会话且角色为 `assistant`；`status` 取 `success` / `aborted` / `error` / `superseded`；仅当消息当前仍为 `streaming` 时条件更新为终态，否则返回 `null` 并跳过覆盖）
- `ChatMessageService.updateUserMessage(sessionId, userId, messageId, content, model, imageUrls)`（校验未归档会话归属、目标为当前用户的用户消息且未被 `superseded`；更新内容/模型/图片：`imageUrls == null` 保留原图、空列表显式清空，`model == null` 或空串保留原模型；更新后刷新会话模型/更新时间，并在标题仍为默认时刷新摘要；供 2 号 `/edit` 调用）
- `ChatMessageService.updateUserMessageAndSupersede(sessionId, userId, messageId, content, model, imageUrls)`（单事务完成更新用户消息 + 将其后消息置 `superseded`，供 2 号 `/edit` 避免两次调用间的并发追加被误替换）
- `ChatMessageService.editAndAppendAssistant(sessionId, userId, messageId, content, model, imageUrls)`（在会话行锁单事务内更新用户消息、将其后消息置 `superseded` 并追加新的 `streaming` 助手消息；供 2 号 `/edit` 调用）
- `ChatMessageService.startRegenerate(sessionId, userId, anchorMessageId, model)`（在会话行锁单事务内校验锚点仍是该会话最新的未替换用户消息，否则抛 `40901`；只替换锚点之后的旧助手回复并追加新的 `streaming` 助手消息；供 2 号 `/regenerate` 调用）
- `ChatMessageService.listHistory(sessionId, userId, page, size[, includeSuperseded])`（默认过滤 `superseded`）
- `ChatMessageService.listRecent(sessionId, limit)`（最近 N 条非 `superseded` 且非 `streaming` 消息，按 id 正序返回）
- `ChatMessageService.supersedeFrom(sessionId, afterMessageId)`（先锁会话行，校验锚点消息属于该会话后，把该消息之后的记录置 `superseded`）
- `ChatMessageService.recoverStuckStreamingMessages()`（启动时把遗留 `streaming` 消息回收为 `error`，`@Profile("!test")` 启动任务调用）
- `seq` 并发：追加消息时在当前事务内 `SELECT ... FOR UPDATE` 锁定会话行后再计算 `MAX(seq)+1`，同一会话的消息写入串行化

### AI 对话（2 号）

所有对话接口均需登录；请求体为 JSON，响应为 `Content-Type: text/event-stream;charset=UTF-8`（SSE，事件见技术文档 6.3），并发响应头带 `Cache-Control: no-cache`、`X-Accel-Buffering: no`。**错误通道边界**：连接建立前的鉴权、参数、归属、归档、限流、模型未配置等错误返回统一 JSON `{ code, message, data: null }`（含 `40001/40100/40101/40102/40300/40301/40400/40901/42900/50300`）；SSE 建立后的模型失败、超时或内部错误通过 `error` 事件返回（`50200/50201/50000`），失败时不再发送 `done`；建连后发生的状态校验等其他业务错误统一映射为 `50000`（日志保留原始 code）；输入/输出合规拒答与正常完成仍走 `done`（`refused=true`）。服务端每 15 秒发送 `: ping` 注释保活，单次连接超时 300 秒。

| 方法 | 路径 | 请求体 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/sessions/{id}/chat` | `{ content, model?, imageUrls? }` | `content` 与 `imageUrls` 至少一项非空，`content` 最长 8000 字；`imageUrls` 最多 4 张、每张 ≤5MB，只接受 `/api/upload/image` 生成的 `/uploads/` 地址，必须存在 `upload_file` 记录且归属当前用户；携带图片时模型必须具有 `vision` 能力（否则 `40001`） |
| POST | `/api/sessions/{id}/regenerate` | `{ model? }` | 重新生成最后一条助手回复：在会话行锁事务内确认锚点仍是最后一条未被替换的用户消息（并发 `/chat` 或再生成后锚点过期抛 `40901`，建连后按错误通道映射为 `50000`），只替换锚点之后的旧助手回复并追加新助手消息后重跑；没有可复用用户消息返回 `40001`；若最后一条用户消息尚无助手回复则直接生成新回复 |
| POST | `/api/sessions/{id}/edit` | `{ messageId, content, model?, imageUrls? }` | `messageId` 必须是当前会话中未被替换的 `role=user` 消息：消息不存在或不属于当前用户 `40400`、角色不是用户消息 `40001`、已被替换 `40901`；`content` 与解析后的图片至少一项非空，`content` 最长 8000 字；更新内容/图片并将该消息之后的消息置 `superseded`，再在同一会话行锁事务内新增助手消息并从该消息重新生成；`model` 省略时同下方解析顺序；`imageUrls` 省略时沿用原消息图片，传 `[]` 清空图片 |

图片上传当前前端一次只支持 1 张，接口层最多接收 4 张并兼容历史消息中的多图（用于后续扩展）。

`model` 解析顺序（三个接口一致）：请求 `model` → 会话 `session.model` → 用户当前启用的个人模型服务的默认模型 → 平台 `default_model` → `.env LLM_MODEL`；`base_url`/`api_key` 优先取当前用户个人服务，其次平台配置，最后 `.env`；最终缺少任一项返回 `50300`。当前用户启用了个人模型服务时，请求模型必须是该服务关联且 `/api/models` 允许的模型，否则返回 `40001`；未启用个人服务、走平台/环境兜底时后端不强制校验 `/api/models` 列表（前端仍以该列表作为可选范围）。

SSE 事件（`event:` + 单行 JSON `data:`）：

- `start`：`{ messageId, userMessageId, sessionId, model }`，建立流后立即发送；`messageId` 为本次助手消息 id（数字），`userMessageId` 为当前用户消息 id（`/chat` 为新落库的用户消息，`/regenerate`、`/edit` 为被重跑的用户消息），用于前端替换本地临时 id。
- `delta`：`{ content }`，文本增量。
- `tool_call`：`{ name, status: "start"|"done", args?, durationMs?, summary? }`。
- `reference`：`{ items: [{ knowledgeId, name, summary, source }] }`；`summary` 取功效（无功效时取注意事项）前 80 字。
- `action_proposal`：`{ actionId, actionType, title, fields, expiresAt }`，`fields` 项可以是 `{ label, value }`，也可以带变更前后值 `{ label, before, after }`（`ConfirmActionCard` 两种都支持）；`expiresAt` 格式 `yyyy-MM-dd'T'HH:mm:ss`；仅当提案状态为 `PROPOSED` 且未过期时发送，幂等复用已处理/已过期提案时不发送。
- `done`：`{ messageId, status: "success", model, promptTokens, completionTokens, latencyMs, refused, content }`；`content` 为最终落库文本（已拼接免责声明或替换为拒答文案），前端以它对齐流式增量与持久化消息；拒答也以 `done` 返回并带 `refused: true`。
- `error`：`{ code, message }`，仅用于 SSE 建立后的错误：`50200` 模型调用失败、`50201` 模型超时、`50000` 其他内部错误（含建连后的状态/归属校验失败，以及助手消息落库失败）；发送 `error` 后连接结束且不再发 `done`。中止/超时/上游报错时已生成的部分内容同样先做输出合规过滤，命中则落拒答文案并清空引用。

`POST /api/assistant/actions/{id}/confirm` 成功返回 `{ actionId, status: "EXECUTED", resultJson }`；`POST /api/assistant/actions/{id}/reject` 成功返回 `{ actionId, status: "REJECTED", resultJson: null }`。`resultJson` 为 JSON 字符串；两者由 2 号 `AssistantController` 调用 `PendingActionService` 并校验归属。越权 `40301`；不存在/已过期 `60001`；重复或已处理 `60002`；执行器业务校验失败按业务 code（如 `40001`/`40400`/`409xx`），未预期异常 `50000` 且返回默认文案（不回传原始异常消息）；失败时 `result_json` 的 `error` 先经脱敏再截断。`CONFIRMED`/`EXPIRED`/`FAILED` 为服务内部或错误状态，不作为成功响应 `status` 返回。同幂等键重复提案复用已有记录，若其 `PROPOSED` 已过期则先生成 `EXPIRED` 状态并返回该状态；滞留超 10 分钟的 `CONFIRMED` 由定时任务回收为 `FAILED`。

### 个人中心与设置（4 号）
> 边界：这里只管理个人级配置（主题、个人 AI 服务、个人密钥与模型参数、个人用量），不能编辑平台模型目录或平台级 Key。未配置个人服务或 ctive 为空串时回退到管理员在「平台配置」维护的平台默认配置。
- GET /api/settings 返回当前用户的 theme（system/light/dark）、active（服务 ID，空串回退平台）、services 数组。PUT /api/settings 提交完整配置，返回脱敏结果。
- PUT /api/settings/theme 仅更新主题，请求体 `{"theme":"light|dark|system"}`，不受已保存服务模型停用或域名解析状态影响。
- 服务只包含 id、name、baseUrl（公网 HTTPS）、enabled、model（默认模型）、models（从平台已启用模型目录勾选的模型 ID 数组）。个人服务不再支持模型别名、温度、最大输出、上下文窗口、思考等级等参数，传入 `params` 或非空 `options` 会被拒绝（40001）；这些参数由管理员在平台配置按模型统一维护。保存时校验 `models` 必须全部属于平台已启用模型且 `model` 在 `models` 内。key 仅写入，读取时为空串，mask 为脱敏值；保留原地址时空 key 沿用旧密钥，新增或改地址必须提供密钥；仅对新增或 baseUrl 变更的服务解析校验域名。若原服务全部模型被停用/移除，前端停用该服务并清空默认选择；提交空模型列表且未改地址和密钥时后端保留原加密配置，其他服务仍可独立保存。
- `PUT /api/settings` 的 `key` 不能超过 320 UTF-8 字节（保证 AES-GCM+Base64 密文可写入 `api_key_enc` 列）。
- GET /api/usage/summary 和 GET /api/usage/logs 支持 start、end（yyyy-MM-dd，含首尾日）、model、type（chat/tool）、status（success/error/aborted）。仅查询本人记录，不含 demo。
- 汇总返回 calls、sessions、messages、prompt、completion、tokens、successes、errors、aborted、daily（dayKey、prompt、completion、tokens、calls）、byModel（model、tokens、calls）和 modelNames。
- 日志 page 从 1 开始，每页 20 条，返回 list、total、page、size。行字段为 id、createTime、model、requestType、promptTokens、completionTokens、totalTokens、latencyMs、status。dayKey 为 yyyy-MM-dd，时间按库内本地时间返回，例如 2026-12-29T08:00:00。

### 中药知识库（4 号）
GET /api/knowledge 和 GET /api/knowledge/{id} 只返回启用且未删除的条目。管理员在 /api/admin/knowledge 使用 GET 列表、POST 新增，追加 /{id} 后 PUT 更新、DELETE 软删除。
字段为 name（必填，最多 100 字符）、alias、category、nature、meridian、effects、notes、contraindication、source（必填，最多 255 字符）、tags（分隔符为 | 或逗号，每项最多 50 字符）、status（默认启用）；文本字段写入前去除首尾空白。CSV 在前端预览并逐条 POST，同名已删除条目会恢复。

### 公告（4 号）
GET /api/announcements 按置顶优先返回有效公告。管理员在 /api/admin/announcements 使用 GET 列表、POST 新增，追加 /{id} 后 PUT 更新、DELETE 软删除。
title（最多 100 字符）与 content 必填，pinned 默认 false，status 默认 true；title/content 写入前去除首尾空白。startTime、endTime 允许为空，采用本地时间格式 2026-12-29T08:00:00，含开始、不含结束。

### AI 工具（3 号，按技术文档 6.4）

| 工具名 | actionType | 说明 |
| --- | --- | --- |
| `queryAppointment` | - | 只读查询预约：`dateStart`、`dateEnd`（`yyyy-MM-dd`，可为空）、`status`、`memberName`；最多 10 条，返回 `{ rows, items, note }` |
| `proposeCreateAppointment` | `CREATE_APPOINTMENT` | 生成新增预约提案：`memberId?`（优先）或唯一匹配的 `memberName`、`project`、`appointTime`（`yyyy-MM-dd HH:mm:ss`，兼容 ISO `yyyy-MM-ddTHH:mm:ss`，不接受时区）、`remark?`；同名会员不生成提案并返回候选（含脱敏手机号/等级）提示模型追问 `memberId`；写 `pending_action` 并返回 `{ actionId, status: "PROPOSED" }` |
| `proposeUpdateAppointmentStatus` | `UPDATE_APPOINTMENT_STATUS` | 生成修改预约状态提案：`appointmentId`、`status`（目标状态）；先校验合法流转，非法流转抛 `40901` 不生成提案 |
| `proposeCreateServiceOrder` | `CREATE_SERVICE_ORDER` | 生成新增服务单提案：`memberId?`（优先）或唯一匹配的 `memberName`、`project`、`serverName`、`startTime?`（为空取当前时间，兼容 ISO 本地时间）、`materialNote?` |

提案 `payload_json` 保存执行所需完整参数（时间统一 `yyyy-MM-dd HH:mm:ss`），`preview_json` 为 `[{ label, value }]` 数组，对应 `action_proposal` 事件的 `fields`。写提案工具要求 `ToolContext` 同时提供 `userId`、`sessionId`、`messageId`，缺失任一上下文返回 `40001`，避免幂等键退化为跨会话/消息复用。确认接口由 2 号 `AssistantController` 调 `PendingActionService.confirm`，执行器（`ActionHandler`）在 `biz/appointment/handler`。

### 会员（1 号）

会员档案仅管理员可维护，统一走 `/api/admin/members/**`；普通用户返回 40300。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/members` | 分页搜索，参数 `keyword`、`gender`、`level`、`page`、`size`；列表的 `phone` 默认脱敏为 `138****1234` |
| GET | `/api/admin/members/{id}` | 会员详情；返回明文 `phone` 供管理员编辑表单回填 |
| POST | `/api/admin/members` | 新建会员，写审计日志 |
| PUT | `/api/admin/members/{id}` | 更新会员，写审计日志 |
| DELETE | `/api/admin/members/{id}` | 逻辑删除并释放手机号唯一约束，写审计日志 |
| GET | `/api/members/options` | 登录用户可读的会员选项：`keyword`（姓名/手机号/标签/备注字面模糊）、`limit`（1-50，默认 20），返回 `[{ id, name, phoneMasked, level }]`；不返回手机号明文与备注 |

- 字段：`name`、`phone`、`gender`、`age`、`level`、`tags[]`、`remark`。
- `keyword` 按字面匹配姓名、手机号、标签、备注，`%`、`_` 不作为通配符。
- 分页响应沿用公共 `{ list, total, page, size }`。
- 删除后同一手机号可重新建档。
- AI 工具 `@Tool(name="queryMembers")`：仅管理员上下文可调用，支持 `keyword`（姓名/手机号/标签/备注）、`level`（会员等级，可为空）、`limit`（1-10，默认 10），只读、最多返回 10 条，手机号脱敏，不返回备注。普通用户 AI 对话页不得展示该工具入口，或应明确提示无权限。
- `/api/members/options` 仅用于业务表单选择会员，属于登录用户可用的只读窄接口；需求 2.3 要求普通店员可查看门店会员数据，因此未放在 `/api/admin/**` 下。
- AI 写提案工具（均仅管理员上下文可调用，不直接写库）：
  - `proposeCreateMember`：参数为 `name`、`phone`、`gender`、`age`、`level`、`tags[]`、`remark`，生成 `actionType=CREATE_MEMBER` 的待确认操作。
  - `proposeUpdateMemberRemark`：参数为 `memberId`、`remark`，生成 `actionType=UPDATE_MEMBER_REMARK` 的待确认操作。
  - 两个工具成功时返回 `{ actionId, status }`。`payload_json` 保存确认执行所需参数；`preview_json` 固定为数组 `[{ label, value }]` 或 `[{ label, before, after }]`，对应 `action_proposal` 事件的 `fields`，新增会员的手机号在预览中脱敏。
  - 写提案上下文必须同时包含 `userId`、`sessionId`、`messageId`，缺失时返回 `40001`（`MSG_MISSING_CONTEXT`）且不生成提案；幂等键由用户、会话、消息、工具名和参数共同生成，相同上下文和参数的重复调用复用原待确认操作及其当前状态。
  - `name`、`phone` 先去除首尾空白再校验（姓名 2-50 字符、11 位手机号），HTTP 与 AI 提案路径一致；更新时 `age` 等可空字段传 `null` 会清空原值并落库。
  - 提案阶段校验基础字段，修改备注时还会先检查会员存在；手机号唯一性、标签英文逗号等完整业务规则在确认执行时重新检查，失败时待确认操作标记为 `FAILED`。
  - 用户确认后由 1 号提供的 `ActionHandler` 复用 `MemberService` 执行写入，并记录 `audit_log(module=ASSISTANT, action=EXECUTE)`；确认、取消接口仍由 2 号按公共层约定接入。
  - `AssistantController#confirm` 必须按接口约定仅返回 `{ actionId, status, resultJson }`，不得直接返回 `PendingAction` 实体，因为其 `payload_json` 可能包含新增会员的完整手机号。

### 预约与服务单（3 号）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/appointments` | 预约列表：`page`、`size`、`dateStart`、`dateEnd`（`yyyy-MM-dd`，按 `appoint_time` 闭区间）、`status`、`memberId`、`memberName`（会员姓名模糊）；按预约时间倒序 |
| GET | `/api/appointments/{id}` | 预约详情，不存在 `40400` |
| POST | `/api/appointments` | 新增预约，body `{ memberId, project, appointTime, remark? }`；会员必须存在（`40400`），`appointTime` 格式 `yyyy-MM-dd HH:mm:ss` 且必须晚于当前时间（`40001`）；创建后 `status=PENDING` |
| PUT | `/api/appointments/{id}` | 全量修改 `{ memberId, project, appointTime, remark? }`；已完成 / 已取消不可改（`40901`） |
| PUT | `/api/appointments/{id}/status` | 状态流转，body `{ status }`：`PENDING → CONFIRMED → DONE`，未完成状态均可 `→ CANCELLED`；非法流转 `40901` |
| DELETE | `/api/appointments/{id}` | 删除预约；仅 `PENDING` / `CANCELLED` 可删，已确认或已完成返回 `40901` |
| GET | `/api/service-orders` | 服务单列表：`page`、`size`、`dateStart`、`dateEnd`（按 `start_time` 闭区间）、`status`、`memberId`、`memberName`（会员姓名模糊）；按开始时间倒序 |
| GET | `/api/service-orders/{id}` | 服务单详情，不存在 `40400` |
| POST | `/api/service-orders` | 新增服务单，body `{ memberId, project, serverName, startTime, materialNote? }`；会员必须存在；创建后 `status=IN_PROGRESS` |
| PUT | `/api/service-orders/{id}` | 全量修改，字段同上；仅 `IN_PROGRESS` 可改（`40901`） |
| PUT | `/api/service-orders/{id}/status` | 状态流转，body `{ status }`：`IN_PROGRESS → DONE` 或 `IN_PROGRESS → CANCELLED`；终态不可再流转（`40901`） |
| DELETE | `/api/service-orders/{id}` | 删除服务单；`IN_PROGRESS` 不可删（`40901`），已完成 / 已取消可删 |

`AppointmentResponse`：`{ id, memberId, memberName, project, appointTime, status, remark, createdBy, createTime, updateTime }`

`ServiceOrderResponse`：`{ id, memberId, memberName, project, serverName, startTime, status, materialNote, createdBy, createTime, updateTime }`

- 预约与服务单为门店共享数据，登录用户均可读写（符合需求 2.3）；`memberName` 通过 1 号 `MemberService` 只读回填，不再直接查询 `member` 表；`memberName` 模糊筛选与 `MemberService` 统一按字面匹配（`%`、`_` 不作为通配符）。
- `appointTime` / `startTime` 支持 `yyyy-MM-dd HH:mm:ss`，并兼容 ISO 本地时间 `yyyy-MM-ddTHH:mm:ss`（不接受时区后缀）。
- 状态更新、全量修改与删除均使用带状态条件的原子 SQL（`WHERE id = ? AND status ...`），检查影响行数，并发流转冲突时按 `40901` 处理。
- 前端预约 / 服务单表单通过 `GET /api/members/options` 的会员选择器选择会员，不再手填会员 ID。

### 库存（5 号）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/inventory` | 库存列表：`keyword`（药材名/规格模糊）、`status`（0 停用 / 1 正常）、`lowStockOnly`（true 仅低库存，即 `quantity <= safe_stock`）、`page`、`size`（默认 1/20，上限 100）；按更新时间倒序 |
| GET | `/api/inventory/{id}` | 库存详情，不存在或已删除 `40400` |
| POST | `/api/inventory` | 新增库存条目，body `{ name, spec?, unit?, quantity?, safeStock, location?, status? }`；`quantity` 为初始数量（缺省 0，大于 0 时自动生成一条 `IN` 流水「期初入库」）；停用条目（`status=0`）同时传 `quantity>0` 返回 `40001`；名称 + 规格唯一（含已删除记录），冲突 `40900` |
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
| `proposeInventoryFlow` | `INVENTORY_FLOW` | 生成库存流水待确认提案：`itemId` 或 `itemName`（+ 可选 `spec`）、`flowType`、`quantity`、`remark?`；要求 `ToolContext` 含 `userId`、`sessionId`、`messageId`，缺失返回 `40001`；返回 `{ actionId, status: "PROPOSED" }`，确认后由 `InventoryFlowHandler` 复用 `InventoryFlowService.createFlow` 写库 |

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
> 边界：/api/admin/config 只管理平台级资源（平台可用模型目录、平台默认模型、注册开关、平台模型 Base URL 与平台 API Key），供未配置个人服务时回退使用；个人服务的密钥、勾选模型与参数由用户在 /api/settings 维护，不在平台配置中编辑。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/config` | 返回 `{ defaultModel, models: [{ name, label, vision, tools, alias, enabled, temperature, maxTokens, reasoningEffort, contextWindow }], registerEnabled, platformBaseUrl, platformApiKeyMasked, platformApiKeyConfigured }`；不返回密钥明文/密文。默认模型必须是已启用的目录模型 |
| PUT | `/api/admin/config` | 局部更新：`{ defaultModel?, models?, registerEnabled?, platformBaseUrl?, apiKey?, clearPlatformApiKey? }`；`models` 中每项可带 `alias`、`enabled`、`temperature`（0–2）、`maxTokens`（1–32768）、`contextWindow`（>0）、`reasoningEffort`（off/minimal/low/medium/high/xhigh/max）；仅管理员（admin）可调用，普通用户 40300；`apiKey` AES-GCM 加密保存并脱敏，留空不覆盖，`clearPlatformApiKey: true` 清空；`registerEnabled` 即时生效；`defaultModel` 必须在已启用模型目录中；`platformBaseUrl` 为空或 `http(s)://` 开头 |

#### 审计与限流配置

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/audit` | 审计日志分页：`module`、`username`（模糊）、`success`（0/1）、`dateStart`、`dateEnd`（`yyyy-MM-dd`）、`page`、`size`；返回 `{ id, userId, username, module, action, method, path, paramsMasked, ip, success, errorMsg, durationMs, createTime }`，其中 `paramsMasked` 为写入时脱敏内容 |
| GET | `/api/admin/rate-limits` | 限流规则列表 |
| PUT | `/api/admin/rate-limits/{dimension}` | 更新限流规则，body `{ limitCount, windowSeconds, enabled, description? }`；`enabled=1` 时 `limitCount` 必须 ≥1；分钟规则窗口 `windowSeconds` 取 1-86400，按日规则（`*:perDay`）固定按自然日计数、`windowSeconds` 必须为 86400（其他值返回 `40001`）；规则实时读取数据库，多实例下更新后即时生效；维度如 `chat:perMinute`、`chat:perDay`，不存在返回 `40400` |

审计日志中的写操作（用户状态/角色/密码、平台配置、限流配置、库存与流水等）由 `@AuditLog` 切面写入 `audit_log`；库存与后台操作模块名分别为 `INVENTORY`、`ADMIN_USER`、`PLATFORM_CONFIG`、`RATE_LIMIT`。审计 IP 与登录日志统一使用 `ClientIpResolver`：仅请求来自 `TRUSTED_PROXIES` 时采信 `X-Forwarded-For` / `X-Real-IP`。
