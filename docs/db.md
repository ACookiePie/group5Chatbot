# 表结构说明（docs/db.md）

> 建表语句以 `chatbot/src/main/resources/db/migration/V001__init.sql` 为准，本文只做索引式说明。表结构变更写新的编号脚本并同步本文。
> 版本：v0.1（2026-12-29）

## 通用规范

- 主键 `id BIGINT AUTO_INCREMENT`，不建物理外键
- 公共字段 `create_time`、`update_time`，可编辑业务表加 `deleted`、`create_by`
- 枚举存字符串（如 `PENDING`），日志类表只追加
- 字符集 `utf8mb4`，库名 `herb_store`

## 表清单

| 表 | 归属 | 说明 |
| --- | --- | --- |
| `sys_user` | 1 号 | 用户，`username` 唯一，`pwd_version` 改密、退出、禁用时自增；每次请求按数据库当前 `role` 刷新权限 |
| `login_log` | 1 号 | 登录日志 |
| `user_setting` | 4 号 | 用户设置，`user_id` 唯一，`api_key_enc` 为 AES-GCM 密文，`api_key_mask` 脱敏串，`ai_services` 为 JSON，存个人 AI 服务列表与模型高级参数（`temperature`、`maxTokens`、`reasoningEffort`、`contextWindow`）；API Key 上限按 UTF-8 字节数校验以保证密文不超过列宽 |
| `platform_config` | 5 号维护 / 6 号读取 | 键值配置，键：`default_model`、`models`、`register_enabled`、`platform_base_url`、`platform_api_key_enc`、`platform_api_key_mask`、`token_epoch` |
| `rate_limit_rule` | 5 号维护 / 6 号读取 | 限流规则，维度 `chat:perMinute`、`chat:perDay` |
| `rate_request_log` | 6 号 | 分钟级滑动窗口日志，只追加，定时清理 1 小时前数据 |
| `user_daily_quota` | 6 号 | 每日配额，主键 `(user_id, stat_date)` |
| `chat_session` | 3 号 | 会话，`pinned`、`archived`、`deleted` |
| `chat_message` | 3 号 | 消息，`status`：`success`、`aborted`、`error`、`superseded`、`streaming`，`references_json` 存引用 |
| `usage_log` | 2 号写 / 4 号查 | 用量日志，`status`、`request_type`（chat、tool 为实际调用，demo 为演示数据） |
| `pending_action` | 6 号服务 | 待确认写操作，`status`：`PROPOSED`、`CONFIRMED`、`EXECUTED`、`REJECTED`、`EXPIRED`、`FAILED`，`idempotency_key` 唯一 |
| `tool_call_log` | 6 号 | 工具调用日志，参数与结果脱敏截断 |
| `herb_knowledge` | 4 号数据 / 6 号检索 | 知识条目，`name` 唯一，全文索引 `ft_herb(name, alias, effects, notes, contraindication) WITH PARSER ngram` |
| `herb_tag`、`herb_knowledge_tag` | 4 号 | 标签与关联 |
| `member` | 1 号 | 会员，`phone` 唯一；字段 `name/phone/gender/age/level/tags/remark` |
| `appointment` | 3 号 | 预约，`status`：`PENDING`、`CONFIRMED`、`DONE`、`CANCELLED` |
| `service_order` | 3 号 | 服务单，`status`：`IN_PROGRESS`、`DONE`、`CANCELLED` |
| `inventory_item` | 5 号 | 库存条目，`uk_item(name, spec)` |
| `inventory_flow` | 5 号 | 库存流水，`flow_type`：`IN`、`OUT`、`ADJUST` |
| `announcement` | 4 号 | 公告，`status=1` 且在有效期内才展示 |
| `audit_log` | 6 号写 / 5 号查 | 审计日志 |
| `upload_file` | 6 号 | 上传文件元数据 |

## 迁移脚本

| `reset_data.sql` | 仅重置表数据：清空 23 张表后重写全部演示数据与应用账号，不动表结构和数据库账号；数据块与 `V001__init.sql` 保持一致，改数据时两个文件一起改 |


| 脚本 | 内容 |
| --- | --- |
| `V001__init.sql` | 一键初始化：删除并重建 `herb_store`，建 23 张表，写入 23 张表的演示数据与初始账号，可反复执行 |

内置账号：`admin` / `admin123`（管理员）、`test` / `test123`（测试人员）、`wang` / `123456`（店员）。脚本每次执行都会清空整个库并重建这三个账号与全部演示数据。

类型口径：`audit_log.duration_ms` 与 `tool_call_log.duration_ms` 在 `V001__init.sql` 中为 `INT`，而实体 `AuditLogRecord.durationMs`、`ToolCallLog.durationMs` 为 `Long`；当前按 32 位毫秒范围使用，后续统一为 `BIGINT` 或实体改 `Integer` 时需同步迁移脚本与本文。

会员删除规则：`member.deleted = 1`，同时把手机号改为 `D + id`，允许该手机号重新建档。`member.tags` 使用英文逗号分隔存储，接口层使用字符串数组。

认证约定：`sys_user.password` 存 BCrypt 哈希；`pwd_version` 在改密、退出时递增；`status=1` 正常、`0` 停用。`login_log.result=1` 成功、`0` 失败。

登录限流查询使用 `login_log` 的 `idx_login_rate(username, ip, result, create_time)` 索引；不重建数据的已有库执行 `chatbot/src/main/resources/db/upgrade/20261229_login_rate_index.sql` 一次。

标准 MySQL 部署执行 `V001__init.sql`；集成测试/E2E 直接复用 `.env` 的 `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` 连接 MySQL，不再使用 H2，也不在启动时重建表。集成测试大多通过 `@Transactional` 回滚自身写入，少数非事务用例用 `@AfterEach` 显式清理；启动时 `AppInitializer` 改写 `platform_config.token_epoch` 的写入不回滚。E2E 会注册真实账号并写入业务数据与日志，只做逻辑删除、不物理清理。请确认连接的是允许写入的测试/开发库。

### 个人模型与用量

user_setting.ai_services 保存 active 和 services，服务 options 按模型 ID 保存别名与参数。密钥在 JSON 中也使用密文。个人与后台统计只聚合 chat、tool。旧库若曾以 chat 写入演示记录，先用 `chatbot/src/main/resources/db/upgrade/20261229_usage_demo_legacy.sql` 中的 SELECT 核对 id，再按主键 UPDATE 为 demo，不按用户或时间猜测。
知识条目软删除后保留名称唯一约束，再次新增同名条目时事务内恢复原 ID 并替换标签。公告与知识写入通过 AuditLog 记录；audit_log.params_masked 保留前 4000 字符，error_msg 保留前 500 字符。
