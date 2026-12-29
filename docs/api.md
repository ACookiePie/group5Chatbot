# API 契约：认证账户与会员管理

> 模块：1 号任务（认证账户 + 会员管理）  
> 统一响应：`{ "code": 0, "message": "ok", "data": ... }`  
> 鉴权头：`Authorization: Bearer <token>`

## 1. 通用约定

- 成功响应的业务码为 `0`。
- 失败响应使用 HTTP 状态码，并在 `code` 中返回业务码：

  | HTTP | code | 含义 |
  | --- | --- | --- |
  | 400 | 40001 | 请求参数不正确 |
  | 400 | 40002 | 原密码不正确 |
  | 400 | 40003 | 新密码与原密码相同 |
  | 401 | 40100 | 未登录、令牌无效/过期或版本失效 |
  | 401 | 40101 | 用户名或密码错误 |
  | 403 | 40300 | 无权限执行 |
  | 403 | 40301 | 账户已停用 |
  | 404 | 40400 | 接口不存在 |
  | 404 | 40401 | 用户不存在 |
  | 404 | 40402 | 会员档案不存在 |
  | 405 | 40500 | 请求方法不支持 |
  | 409 | 40900 | 数据冲突 |
  | 409 | 40901 | 用户名已存在 |
  | 409 | 40902 | 该用户已有会员档案 |

- JWT 使用 HS256，默认有效期 2 小时，包含 `sub`、`username`、`role`、`ver`、`iss`、`iat`、`exp`。
- 每次受保护请求都会回查用户状态和 `token_version`。改密、退出、账户禁用或角色变化后立即按数据库最新状态处理。
- 角色：`USER`、`ADMIN`；账户状态：`ACTIVE`、`DISABLED`。
- 非 `Bearer` 的 `Authorization` 头不会被当作 JWT；公开接口继续放行，受保护接口仍返回 401。
- 后端只暴露明确的 `/api/**` 接口；除公开接口与 `/error` 外，其他路径默认拒绝。

## 2. 认证与账户

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 公开 | 注册并自动登录，同时创建本人会员档案 |
| POST | `/api/auth/login` | 公开 | 登录，返回 JWT 与用户信息 |
| POST | `/api/auth/logout` | 已登录 | 使当前用户全部已签发令牌失效，前端清除登录态 |
| GET | `/api/user/me` | 已登录 | 当前用户信息 |
| PUT | `/api/user/profile` | 已登录 | 修改昵称、头像地址 |
| PUT | `/api/user/password` | 已登录 | 校验原密码并修改密码；全部旧令牌失效 |

### 注册 `POST /api/auth/register`

```json
{
  "username": "herbal_01",
  "password": "Herbal123",
  "nickname": "小艾"
}
```

约束：用户名 4-32 位字母、数字或下划线，保存前转为小写；密码 8-64 位且至少包含一个字母和一个数字；昵称 2-30 个字符。已逻辑删除的用户名仍保留唯一性，不允许重新注册。

成功返回 `201`：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "token": "<jwt>",
    "tokenType": "Bearer",
    "expiresAt": "2026-12-29T03:46:50Z",
    "user": {
      "id": 2,
      "username": "herbal_01",
      "nickname": "小艾",
      "avatarUrl": null,
      "role": "USER",
      "status": "ACTIVE",
      "lastLoginAt": "2026-12-29T09:46:49",
      "createdAt": "2026-12-29T09:46:49"
    }
  }
}
```

任何用户响应均不包含密码或密码哈希。

### 修改密码 `PUT /api/user/password`

```json
{
  "oldPassword": "Herbal123",
  "newPassword": "Herbal456"
}
```

成功后原令牌立即失效，前端应清除本地令牌并要求重新登录。

## 3. 本人会员档案

会员编号由服务端生成，格式为 `M + yyyyMMdd + 6 位档案 ID`。

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/members/me` | 已登录 | 获取当前用户会员档案；不存在时按账户昵称补建 |
| PUT | `/api/members/me` | 已登录 | 更新当前用户会员档案 |

账户 `nickname` 与会员档案 `displayName` 是两个独立字段：前者是登录后的账户称呼，后者是会员档案名称。注册时以昵称初始化 `displayName`；之后修改账户昵称不会覆盖会员档案，会员档案改名也不会修改账户昵称。

可更新字段：

```json
{
  "displayName": "小艾",
  "gender": "FEMALE",
  "phone": "13800000001",
  "birthDate": "1996-04-12",
  "constitutionType": "QI_DEFICIENCY",
  "focusAreas": ["四季调养", "睡眠调养"],
  "remark": "偏好温和的日常调养内容"
}
```

- `gender`：`UNSPECIFIED` / `FEMALE` / `MALE` / `OTHER`
- `constitutionType`：`UNKNOWN`、`BALANCED`、`QI_DEFICIENCY`、`YANG_DEFICIENCY`、`YIN_DEFICIENCY`、`PHLEGM_DAMPNESS`、`DAMP_HEAT`、`BLOOD_STASIS`、`QI_STAGNATION`、`SPECIAL_DIATHESIS`
- `focusAreas`：最多 8 项，每项最多 20 个字符，不能包含英文逗号
- 体质倾向仅作为内容偏好，不作为诊断、处方或用药依据

## 4. 管理端会员档案

以下接口均要求 `ADMIN`。普通用户访问返回 `403` / `40300`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/members` | 分页搜索会员 |
| GET | `/api/admin/members/{id}` | 获取会员详情 |
| POST | `/api/admin/members` | 新建会员档案 |
| PUT | `/api/admin/members/{id}` | 更新会员档案及状态 |
| DELETE | `/api/admin/members/{id}` | 逻辑删除会员档案 |

### 分页搜索

`GET /api/admin/members?keyword=陈皮&status=ACTIVE&constitutionType=BALANCED&page=1&size=10`

- `keyword`：可选，按字面匹配会员编号、显示名称、电话、调养关注，最长 50 字符；`%`、`_` 不作为通配符
- `status`：可选，`ACTIVE` / `DISABLED`
- `constitutionType`：可选
- `page`：默认 1；`size`：默认 10，最大 100

响应：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "items": [],
    "total": 0,
    "page": 1,
    "size": 10,
    "pages": 0
  }
}
```

### 新建 / 更新字段

新建时可额外传入 `userId` 关联已有登录账户；同一用户只能关联一份未删除档案。未传 `userId` 时可创建独立会员档案。

```json
{
  "userId": null,
  "displayName": "陈皮",
  "gender": "MALE",
  "phone": "13800001234",
  "birthDate": "1992-06-18",
  "constitutionType": "BALANCED",
  "focusAreas": ["食疗养生", "四季调养"],
  "remark": "偏好传统养生内容",
  "status": "ACTIVE"
}
```

删除为逻辑删除，`deleted` 置为 `1`。删除已绑定账户的档案时，同一事务内将旧记录的 `user_id` 置空以释放唯一约束，登录账户本身不受影响；该用户下次访问 `/api/members/me` 时会按当前账户昵称建立新档案，管理员也可以先重新关联账户建档，两种方式不会产生 409。

## 5. AI 助手工具接口

后端 Bean：`edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberQueryTool`

```java
MemberAiSummary getCurrentMember();
List<MemberAiSummary> searchMembers(String keyword, int limit);
```

- `getCurrentMember()`：返回当前登录用户自己的会员摘要。
- `searchMembers()`：仅 `ADMIN` 可调用，只检索 `ACTIVE` 档案，`limit` 限制为 1-20。
- `MemberAiSummary` 只暴露会员编号、显示名称、性别、体质倾向、调养关注、状态、更新时间；不暴露电话、生日、备注和账户密码。

## 5.1 跨模块安全边界

- 前端将 JWT 保存于 `localStorage`，便于当前 SPA 跨刷新保持登录态。2 号模块后续渲染 Markdown 或模型输出时必须在写入 `v-html` 前做 HTML 消毒，禁止把模型原始输出直接作为 HTML 注入。
- 登录失败限流属于公共安全能力，由 6 号基础设施模块统一覆盖；本模块已对不存在的用户名执行等成本 BCrypt 校验，降低时序泄漏。

## 6. 健康检查

`GET /api/health` 为公开接口，返回 `status: UP` 与服务器时间。
