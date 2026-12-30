# 部署文档（docs/deploy.md 初稿，M4 完善）

## 1. 环境

- JDK 17、Node 22.18+、Nginx
- MySQL 8 用云端实例，服务器不装库
- 仓库根放 `.env`（参考 `.env.example`），权限 600，不入库

## 2. 时区配置

Java 与 MySQL 会话必须统一为 `Asia/Shanghai`，避免 Linux 默认 UTC 下 Java `LocalDateTime.now()` 与 SQL `NOW()` 混用，导致提案过期、公告有效期、预约与统计边界偏差。

- systemd 服务设置环境变量 `Environment=TZ=Asia/Shanghai`
- JVM 启动参数加 `-Duser.timezone=Asia/Shanghai`（Windows/nssm 同样需要）
- JDBC `DB_URL` 使用 `connectionTimeZone=Asia/Shanghai&forceConnectionTimeZoneToSession=true`，使数据库会话时区与 Java 一致

systemd 示例：

```ini
[Service]
WorkingDirectory=/opt/group5chatbot/chatbot
Environment=TZ=Asia/Shanghai
ExecStart=/usr/bin/java -Duser.timezone=Asia/Shanghai -jar /opt/group5chatbot/chatbot/chatbot-0.0.1-SNAPSHOT.jar
```

## 3. 数据库初始化

```bash
mysql -h <host> -P 3306 -u <user> -p < chatbot/src/main/resources/db/migration/V001__init.sql
```

`V001__init.sql` 自带删库重建：先 `DROP DATABASE herb_store` 再建库建表，并写入 23 张表的演示数据与初始账号，每次执行都是全新状态。内置账号：`admin` / `admin123`（管理员），`test` / `test123`（测试人员），`wang` / `123456`（店员）。

只重置表数据、保留表结构与数据库账号时执行：`mysql -h <host> -P 3306 -u <user> -p herb_store < chatbot/src/main/resources/db/migration/reset_data.sql`，它会清空 23 张表并重写演示数据与应用账号。

已存在且不重建数据的库，需要执行一次登录限流查询索引升级：

```bash
mysql -h <host> -P 3306 -u <user> -p herb_store < chatbot/src/main/resources/db/upgrade/20261229_login_rate_index.sql
```

登录接口默认按“用户名 + IP”统计最近 60 秒失败次数，达到 10 次返回 `42900`。部署在同机 Nginx 后时默认只信任 `127.0.0.1` / `::1`；如代理位于其他地址，通过 `TRUSTED_PROXIES` 配置白名单。

云端实例安全组放行部署机与各成员出口 IP。`ngram_token_size` 保持默认 2。

## 4. 后端

```bash
cd chatbot
mvnw.cmd clean package -DskipTests      # Windows，Linux/macOS 用 ./mvnw
# .env 放仓库根或 jar 同目录，启动时自动加载
TZ=Asia/Shanghai java -Duser.timezone=Asia/Shanghai -jar target/chatbot-0.0.1-SNAPSHOT.jar
```

启动日志确认 `registered ai tools` 与 `Started ChatbotApplication`；首次部署可看到 `token_epoch` 初始化，只有显式开启轮换时才会出现 `token_epoch rotated`。

首次启动会在 `token_epoch` 缺失时写入一个 UUID；之后正常重启和多实例启动默认保留该值，不会把在线用户全部登出。只有临时设置 `ROTATE_TOKEN_EPOCH=true` 才会在启动时强制轮换并使全部旧 token 失效。`JWT_EXPIRE_HOURS` 默认 24 小时。当数据库中没有启用的管理员时，必须配置 `.env` 的 `INIT_ADMIN_PASSWORD`，否则启动失败；若 `admin` 用户名已被逻辑删除，启动时会恢复该账号、重置密码并递增 `pwd_version`。注意 `V001__init.sql` 与 `reset_data.sql` 仍会写入演示账号 `admin` / `admin123` 等，生产环境执行初始化脚本后应立即修改默认密码；库里已有启用管理员时 `INIT_ADMIN_PASSWORD` 不生效。生产 jar 不包含测试 profile 或测试数据脚本；集成测试/E2E 直接复用 `.env` 的 `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` 连接 MySQL，不再使用 H2，并会写入数据（`token_epoch` 初始化写入不回滚，E2E 注册的账号只做逻辑删除），请指向测试/开发库。

守护进程可用 systemd 或 nssm，工作目录指向 jar 所在目录。

## 5. 前端与 Nginx

```bash
cd frontend
pnpm install --frozen-lockfile
pnpm build           # 产物 dist/
```

Nginx 把 `dist/` 作为静态目录，`/api/` 与 `/uploads/` 反代到 `127.0.0.1:8080`，SSE 需关闭缓冲：

```nginx
location /api/ {
  proxy_pass http://127.0.0.1:8080;
  proxy_http_version 1.1;
  proxy_set_header Host $host;
  proxy_set_header X-Real-IP $remote_addr;
  proxy_set_header X-Forwarded-For $remote_addr;
  proxy_set_header Connection '';
  proxy_buffering off;
  proxy_cache off;
  proxy_read_timeout 300s;
  proxy_send_timeout 300s;
}
location /uploads/ { proxy_pass http://127.0.0.1:8080; expires 7d; }
```

上传目录 `APP_UPLOAD_DIR` 指向固定磁盘路径，随服务一起备份。

## 6. 多实例

- 所有实例连同一个库，共用同一份 `.env`
- 限流计数、`token_epoch`、`pwd_version` 都从库里读写
- 正常启动默认复用共享库中的 `token_epoch`；仅紧急全量登出时临时设置 `ROTATE_TOKEN_EPOCH=true` 重启一个实例

## 7. 常见问题

| 现象 | 排查 |
| --- | --- |
| 启动报 `${DB_URL}` 无法解析 | 没找到 `.env`，检查启动目录与仓库根 `.env` |
| 接口返回 40100 | token 缺失、签名无效、未带 `Bearer ` 前缀，或用户已删除 |
| 返回 40101 | token 过期或服务重启过，重新登录 |
| 对话返回 50300 | 未配置模型 Key，检查 `.env` 的 `LLM_*` 或平台配置 |
| 上传返回 40001 | 图片类型不在 png、jpg、jpeg、webp 或超过 5MB |
