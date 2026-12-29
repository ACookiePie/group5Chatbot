# 数据库设计：认证账户与会员管理

> 迁移脚本：`V1__create_auth_and_member_tables.sql`、`V2__release_deleted_member_user_ids.sql`  
> 生产基线：MySQL 8.x；自动化测试与本地演示使用 H2 MySQL 兼容模式。

## 1. `sys_user` 用户账户表

| 字段 | 类型 | 约束/说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键，自增 |
| `username` | VARCHAR(50) | 非空，唯一；接口层规范为 4-32 位小写字母、数字或下划线 |
| `password_hash` | VARCHAR(100) | 非空，BCrypt 哈希，不保存明文密码 |
| `nickname` | VARCHAR(50) | 非空，公开显示名称 |
| `avatar_url` | VARCHAR(500) | 可空，头像地址 |
| `user_role` | VARCHAR(20) | 非空：`USER` / `ADMIN` |
| `status` | VARCHAR(20) | 非空：`ACTIVE` / `DISABLED` |
| `token_version` | INT | 非空，默认 0；改密、退出时递增，用于令牌失效 |
| `last_login_at` | DATETIME | 可空 |
| `created_at` | DATETIME | 非空 |
| `updated_at` | DATETIME | 非空 |
| `deleted` | TINYINT | 非空，默认 0；MyBatis-Plus 逻辑删除标记 |

索引：

- `uk_sys_user_username(username)`
- `idx_sys_user_status(status)`
- `idx_sys_user_role(user_role)`

安全约束：

- 密码仅保存 BCrypt 哈希；任何 DTO 不返回 `password_hash`。
- JWT 每次请求回查本表状态、角色和 `token_version`，因此禁用账户、调整角色、改密和退出可立即生效。
- `status`、`user_role` 字段供 5 号用户管理模块复用；认证模块提供即时校验语义，不实现管理端用户维护接口。

## 2. `member_profile` 会员档案表

| 字段 | 类型 | 约束/说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键，自增 |
| `user_id` | BIGINT | 可空，唯一，外键关联 `sys_user(id)`；独立档案可为空 |
| `member_no` | VARCHAR(64) | 非空，唯一；最终值为 `M + yyyyMMdd + 6 位 ID` |
| `display_name` | VARCHAR(50) | 非空，会员显示名称 |
| `gender` | VARCHAR(20) | 非空，默认 `UNSPECIFIED` |
| `phone` | VARCHAR(32) | 可空 |
| `birth_date` | DATE | 可空，不能晚于当天 |
| `constitution_type` | VARCHAR(40) | 非空，默认 `UNKNOWN`；九种体质及未评估 |
| `focus_areas` | VARCHAR(500) | 可空，英文逗号分隔，最多 8 项 |
| `remark` | VARCHAR(500) | 可空 |
| `status` | VARCHAR(20) | 非空，默认 `ACTIVE`：`ACTIVE` / `DISABLED` |
| `created_by` | BIGINT | 可空，创建人用户 ID |
| `created_at` | DATETIME | 非空 |
| `updated_at` | DATETIME | 非空 |
| `deleted` | TINYINT | 非空，默认 0；逻辑删除 |

索引与约束：

- `uk_member_profile_member_no(member_no)`
- `uk_member_profile_user_id(user_id)`
- `fk_member_profile_user(user_id) -> sys_user(id)`
- `idx_member_profile_status(status)`
- `idx_member_profile_constitution(constitution_type)`
- `idx_member_profile_updated_at(updated_at)`

## 3. 数据归属与访问规则

- 注册时在同一事务内创建 `sys_user` 与本人 `member_profile`。
- 普通用户只能读取、更新自己的会员档案，不能通过任何本人接口指定 `userId`。
- 管理端会员 CRUD/搜索仅 `ADMIN` 可访问。
- 删除会员档案只设置 `deleted = 1`，不物理删除；同时把 `user_id` 置空，释放 `uk_member_profile_user_id`，避免历史逻辑删除行阻塞同一账户重新建档。
- `V2` 用于修复已按旧版本 `V1` 建库并产生逻辑删除行的环境，将已删除记录的 `user_id` 释放；新环境顺序执行 `V1`、`V2`。
- AI 工具只读取未删除且 `status = ACTIVE` 的档案，并返回脱敏摘要；不向模型暴露电话、生日和备注。
- 体质倾向字段属于用户自述的内容偏好信息，不作为诊断或治疗依据；系统不存储诊断、处方和用药剂量。

## 4. 迁移与配置

- 表结构变更必须新增更高版本 Flyway 脚本，不修改已应用脚本。
- `application.yaml` 通过 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET_BASE64`、`CORS_ALLOWED_ORIGINS` 注入环境配置。
- `application-local.yml`、`.env`、真实口令、JWT 密钥与数据库凭据不得提交。
- `demo` profile 使用内存 H2 与固定演示账号，仅用于本地演示。
- 自动化测试使用 H2 MySQL 兼容模式，不等同于真实 MySQL 8 验证；合并到共享环境前仍须在云 MySQL 或本地 MySQL 8 实例执行一次 Flyway 迁移冒烟测试。
