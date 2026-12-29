-- 中医药门店管理系统 一键初始化脚本（建库 + 建表 + 全量演示数据 + 初始账号）
-- 每次执行都会先删除 herb_store 库再重建，所有旧数据和旧账号全部清空
-- 执行：mysql -h <host> -P 3306 -u <user> -p < V001__init.sql
SET NAMES utf8mb4;

DROP DATABASE IF EXISTS herb_store;
CREATE DATABASE herb_store DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE herb_store;

-- 数据库测试账号（需要执行者具备 CREATE USER 权限），每次重置一并重建
DROP USER IF EXISTS 'herb_test'@'%';
CREATE USER 'herb_test'@'%' IDENTIFIED BY 'Herb@2026';
GRANT ALL PRIVILEGES ON herb_store.* TO 'herb_test'@'%';
FLUSH PRIVILEGES;

CREATE TABLE IF NOT EXISTS sys_user (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(50) NOT NULL,
  password VARCHAR(100) NOT NULL,
  nickname VARCHAR(50) NOT NULL DEFAULT '',
  avatar VARCHAR(255) NOT NULL DEFAULT '',
  phone VARCHAR(20) NOT NULL DEFAULT '',
  role VARCHAR(20) NOT NULL DEFAULT 'user',
  status TINYINT NOT NULL DEFAULT 1,
  pwd_version INT NOT NULL DEFAULT 0,
  last_login_time DATETIME NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

CREATE TABLE IF NOT EXISTS login_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL,
  username VARCHAR(50) NOT NULL,
  ip VARCHAR(64) NOT NULL DEFAULT '',
  result TINYINT NOT NULL DEFAULT 1,
  message VARCHAR(255) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id, create_time),
  KEY idx_login_rate (username, ip, result, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录日志';

CREATE TABLE IF NOT EXISTS user_setting (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  theme VARCHAR(20) NOT NULL DEFAULT 'system',
  default_model VARCHAR(100) NOT NULL DEFAULT '',
  api_key_enc VARCHAR(500) NOT NULL DEFAULT '',
  api_key_mask VARCHAR(100) NOT NULL DEFAULT '',
  base_url VARCHAR(255) NOT NULL DEFAULT '',
  ai_services JSON NULL COMMENT '个人AI服务与模型高级参数',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户设置';

CREATE TABLE IF NOT EXISTS platform_config (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  config_key VARCHAR(100) NOT NULL,
  config_value TEXT NULL,
  description VARCHAR(255) NOT NULL DEFAULT '',
  update_by BIGINT NULL,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台配置';

CREATE TABLE IF NOT EXISTS rate_limit_rule (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  dimension VARCHAR(64) NOT NULL,
  limit_count INT NOT NULL DEFAULT 0,
  window_seconds INT NOT NULL DEFAULT 60,
  enabled TINYINT NOT NULL DEFAULT 1,
  description VARCHAR(255) NOT NULL DEFAULT '',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_dimension (dimension)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='限流规则';

CREATE TABLE IF NOT EXISTS rate_request_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  dimension VARCHAR(64) NOT NULL,
  request_time DATETIME(3) NOT NULL,
  KEY idx_user (user_id, dimension, request_time),
  KEY idx_time (request_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分钟级限流滑动窗口日志';

CREATE TABLE IF NOT EXISTS user_daily_quota (
  user_id BIGINT NOT NULL,
  stat_date DATE NOT NULL,
  used INT NOT NULL DEFAULT 0,
  limit_count INT NOT NULL DEFAULT 0,
  PRIMARY KEY (user_id, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日调用配额';

CREATE TABLE IF NOT EXISTS chat_session (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  title VARCHAR(100) NOT NULL DEFAULT '新对话',
  model VARCHAR(100) NOT NULL DEFAULT '',
  pinned TINYINT NOT NULL DEFAULT 0,
  archived TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  KEY idx_user (user_id, deleted, pinned, update_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话';

CREATE TABLE IF NOT EXISTS chat_message (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  role VARCHAR(20) NOT NULL,
  content MEDIUMTEXT NULL,
  model VARCHAR(100) NOT NULL DEFAULT '',
  image_urls TEXT NULL,
  prompt_tokens INT NOT NULL DEFAULT 0,
  completion_tokens INT NOT NULL DEFAULT 0,
  status VARCHAR(20) NOT NULL DEFAULT 'success',
  error_msg VARCHAR(500) NULL,
  references_json TEXT NULL,
  seq INT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_session (session_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息';

CREATE TABLE IF NOT EXISTS usage_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  session_id BIGINT NULL,
  message_id BIGINT NULL,
  model VARCHAR(100) NOT NULL DEFAULT '',
  prompt_tokens INT NOT NULL DEFAULT 0,
  completion_tokens INT NOT NULL DEFAULT 0,
  total_tokens INT NOT NULL DEFAULT 0,
  latency_ms INT NOT NULL DEFAULT 0,
  status VARCHAR(20) NOT NULL DEFAULT 'success',
  error_msg VARCHAR(500) NULL,
  request_type VARCHAR(20) NOT NULL DEFAULT 'chat',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id, create_time),
  KEY idx_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用量日志';

CREATE TABLE IF NOT EXISTS pending_action (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  session_id BIGINT NULL,
  message_id BIGINT NULL,
  tool_name VARCHAR(64) NOT NULL,
  action_type VARCHAR(64) NOT NULL,
  title VARCHAR(100) NOT NULL DEFAULT '',
  payload_json TEXT NOT NULL,
  preview_json TEXT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PROPOSED',
  idempotency_key VARCHAR(64) NOT NULL,
  expire_at DATETIME NOT NULL,
  executed_at DATETIME NULL,
  result_json TEXT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_idempotency (idempotency_key),
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='待确认写操作';

CREATE TABLE IF NOT EXISTS tool_call_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL,
  session_id BIGINT NULL,
  message_id BIGINT NULL,
  tool_name VARCHAR(64) NOT NULL,
  args_masked VARCHAR(1000) NULL,
  result_summary VARCHAR(1000) NULL,
  success TINYINT NOT NULL DEFAULT 1,
  error_msg VARCHAR(500) NULL,
  duration_ms INT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 工具调用日志';

CREATE TABLE IF NOT EXISTS herb_knowledge (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  alias VARCHAR(255) NOT NULL DEFAULT '',
  category VARCHAR(50) NOT NULL DEFAULT '',
  nature VARCHAR(100) NOT NULL DEFAULT '',
  meridian VARCHAR(100) NOT NULL DEFAULT '',
  effects TEXT NULL,
  notes TEXT NULL,
  contraindication TEXT NULL,
  source VARCHAR(255) NOT NULL DEFAULT '',
  status TINYINT NOT NULL DEFAULT 1,
  create_by BIGINT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_name (name),
  FULLTEXT KEY ft_herb (name, alias, effects, notes, contraindication) WITH PARSER ngram
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='中药知识条目';

CREATE TABLE IF NOT EXISTS herb_tag (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(50) NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识标签';

CREATE TABLE IF NOT EXISTS herb_knowledge_tag (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  knowledge_id BIGINT NOT NULL,
  tag_id BIGINT NOT NULL,
  UNIQUE KEY uk_rel (knowledge_id, tag_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识条目与标签关联';

CREATE TABLE IF NOT EXISTS member (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(50) NOT NULL,
  phone VARCHAR(20) NOT NULL,
  gender VARCHAR(10) NOT NULL DEFAULT '',
  age INT NULL,
  level VARCHAR(20) NOT NULL DEFAULT '普通',
  tags VARCHAR(255) NOT NULL DEFAULT '',
  remark VARCHAR(500) NOT NULL DEFAULT '',
  create_by BIGINT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_phone (phone),
  KEY idx_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员档案';

CREATE TABLE IF NOT EXISTS appointment (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_id BIGINT NOT NULL,
  member_name VARCHAR(50) NOT NULL DEFAULT '',
  project VARCHAR(100) NOT NULL DEFAULT '',
  appoint_time DATETIME NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  remark VARCHAR(500) NOT NULL DEFAULT '',
  created_by BIGINT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_time (appoint_time),
  KEY idx_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预约';

CREATE TABLE IF NOT EXISTS service_order (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_id BIGINT NOT NULL,
  project VARCHAR(100) NOT NULL DEFAULT '',
  server_name VARCHAR(50) NOT NULL DEFAULT '',
  start_time DATETIME NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
  material_note VARCHAR(500) NOT NULL DEFAULT '',
  created_by BIGINT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务单';

CREATE TABLE IF NOT EXISTS inventory_item (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  spec VARCHAR(100) NOT NULL DEFAULT '',
  unit VARCHAR(20) NOT NULL DEFAULT 'g',
  quantity DECIMAL(10,2) NOT NULL DEFAULT 0,
  safe_stock DECIMAL(10,2) NOT NULL DEFAULT 0,
  location VARCHAR(50) NOT NULL DEFAULT '',
  status TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_item (name, spec)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存条目';

CREATE TABLE IF NOT EXISTS inventory_flow (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  item_id BIGINT NOT NULL,
  item_name VARCHAR(100) NOT NULL DEFAULT '',
  flow_type VARCHAR(10) NOT NULL,
  change_qty DECIMAL(10,2) NOT NULL,
  before_qty DECIMAL(10,2) NOT NULL,
  after_qty DECIMAL(10,2) NOT NULL,
  remark VARCHAR(255) NOT NULL DEFAULT '',
  operator_id BIGINT NULL,
  operator_name VARCHAR(50) NOT NULL DEFAULT '',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_item (item_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存流水';

CREATE TABLE IF NOT EXISTS announcement (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(100) NOT NULL,
  content TEXT NOT NULL,
  pinned TINYINT NOT NULL DEFAULT 0,
  start_time DATETIME NULL,
  end_time DATETIME NULL,
  status TINYINT NOT NULL DEFAULT 1,
  create_by BIGINT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  KEY idx_status (status, pinned)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告';

CREATE TABLE IF NOT EXISTS audit_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL,
  username VARCHAR(50) NULL,
  module VARCHAR(50) NOT NULL,
  action VARCHAR(50) NOT NULL,
  method VARCHAR(100) NULL,
  path VARCHAR(255) NULL,
  params_masked TEXT NULL,
  ip VARCHAR(64) NULL,
  success TINYINT NOT NULL DEFAULT 1,
  error_msg VARCHAR(500) NULL,
  duration_ms INT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_time (create_time),
  KEY idx_module (module)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审计日志';

CREATE TABLE IF NOT EXISTS upload_file (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL,
  original_name VARCHAR(255) NOT NULL DEFAULT '',
  stored_path VARCHAR(255) NOT NULL,
  url VARCHAR(255) NOT NULL,
  mime VARCHAR(100) NOT NULL DEFAULT '',
  size_bytes BIGINT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='上传文件';

-- ============================================================
-- 演示数据：23 张表全部覆盖
-- ============================================================

-- 1. 用户：admin / admin123（管理员），test / test123（测试人员），wang / 123456（普通店员）
INSERT INTO sys_user (id, username, password, nickname, avatar, phone, role, status, pwd_version, last_login_time, deleted) VALUES
(1, 'admin', '$2a$10$N/QWouzlfhuLlfHOcRAOAe1Vgb/FxkaOTSad7lWAHsPz8IlbHS49K', '系统管理员', '', '13800000000', 'admin', 1, 0, NOW(), 0),
(2, 'test',  '$2a$10$NBCuWDbLu0646ZnM8LtZlumyNZUF5xxMJNFgjwrqkpSab/.020eLS', '测试店员',   '', '13800000002', 'user',  1, 0, NOW(), 0),
(3, 'wang',  '$2a$10$hMfb2OM4rfkMdoGs9XIjLubaa/NVe8MaQ9Fi0ZEeC6/gF5yfz.w8K', '王药师',     '', '13800000003', 'user',  1, 0, NULL,  0);

-- 2. 登录日志
INSERT INTO login_log (user_id, username, ip, result, message, create_time) VALUES
(1, 'admin', '127.0.0.1', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 2 HOUR)),
(2, 'test',  '127.0.0.1', 1, '登录成功', DATE_SUB(NOW(), INTERVAL 1 HOUR)),
(2, 'test',  '127.0.0.1', 0, '密码错误', DATE_SUB(NOW(), INTERVAL 3 HOUR));

-- 3. 用户设置
INSERT INTO user_setting (user_id, theme, default_model, api_key_enc, api_key_mask, base_url) VALUES
(1, 'dark',   'qwen-plus', '', '', ''),
(2, 'light',  'qwen-plus', '', '', ''),
(3, 'system', 'qwen-vl-plus', '', '', '');

-- 4. 平台配置
INSERT INTO platform_config (config_key, config_value, description) VALUES
('default_model', 'qwen-plus', '平台默认模型'),
('models', '[{"name":"qwen-plus","label":"通义千问 Plus","vision":false,"tools":true},{"name":"qwen-vl-plus","label":"通义千问 VL","vision":true,"tools":true}]', '可选模型 JSON 数组，每项含 name、label、vision、tools'),
('register_enabled', 'true', '是否开放注册'),
('platform_base_url', '', '平台模型 base_url'),
('platform_api_key_enc', '', '平台 API Key 密文'),
('platform_api_key_mask', '', '平台 API Key 脱敏展示'),
('token_epoch', '', '服务启动标识，后端启动时自动更新');

-- 5. 限流规则
INSERT INTO rate_limit_rule (dimension, limit_count, window_seconds, enabled, description) VALUES
('chat:perMinute', 20, 60, 1, '每分钟发送消息次数'),
('chat:perDay', 200, 86400, 1, '每用户每日模型调用次数');

-- 6. 分钟级限流滑动窗口日志
INSERT INTO rate_request_log (user_id, dimension, request_time) VALUES
(2, 'chat', DATE_SUB(NOW(3), INTERVAL 20 SECOND)),
(2, 'chat', DATE_SUB(NOW(3), INTERVAL 10 SECOND)),
(3, 'chat', DATE_SUB(NOW(3), INTERVAL 5 SECOND));

-- 7. 每日调用配额
INSERT INTO user_daily_quota (user_id, stat_date, used, limit_count) VALUES
(1, CURDATE(), 1, 200),
(2, CURDATE(), 3, 200),
(3, CURDATE(), 1, 200);

-- 8. 会话（普通、置顶、归档各一个）
INSERT INTO chat_session (id, user_id, title, model, pinned, archived, deleted, create_time, update_time) VALUES
(1, 2, '黄芪的功效介绍', 'qwen-plus', 0, 0, 0, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 2, '冬季养生咨询',   'qwen-plus', 1, 0, 0, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(3, 2, '已归档的旧会话', 'qwen-plus', 0, 1, 0, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY));

-- 9. 消息
INSERT INTO chat_message (session_id, user_id, role, content, model, prompt_tokens, completion_tokens, status, references_json, seq, create_time) VALUES
(1, 2, 'user', '介绍一下黄芪', '', 0, 0, 'success', NULL, 1, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1, 2, 'assistant', '黄芪为补虚药，味甘、微温，归肺、脾经，功效为补气升阳、固表止汗、利水消肿、生津养血。以上内容仅供参考，不构成诊疗建议。如有不适，请咨询执业医师或药师。', 'qwen-plus', 120, 82, 'success', '[{"knowledgeId":1,"name":"黄芪","summary":"补气升阳，固表止汗，利水消肿，生津养血","source":"《中国药典》2020年版（科普整理）"}]', 2, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1, 2, 'user', '那当归有什么功效', '', 0, 0, 'success', NULL, 3, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(1, 2, 'assistant', '当归为补虚药，味甘、辛，性温，归肝、心、脾经，功效为补血活血、调经止痛、润肠通便。', 'qwen-plus', 98, 31, 'aborted', '[{"knowledgeId":3,"name":"当归","summary":"补血活血，调经止痛，润肠通便","source":"《中国药典》2020年版（科普整理）"}]', 4, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 2, 'user', '冬天应该怎么养生', '', 0, 0, 'success', NULL, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 2, 'assistant', '冬季宜早睡晚起，注意保暖，饮食可适当温补，具体调理请咨询门店药师。以上内容仅供参考，不构成诊疗建议。如有不适，请咨询执业医师或药师。', 'qwen-plus', 110, 70, 'success', NULL, 2, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 2, 'user', '哪些药材快没库存了', '', 0, 0, 'success', NULL, 3, DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(2, 2, 'assistant', '当前低于安全库存的药材有：当归、甘草、金银花。以上内容仅供参考，不构成诊疗建议。如有不适，请咨询执业医师或药师。', 'qwen-plus', 160, 45, 'success', NULL, 4, DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(3, 2, 'user', '你好', '', 0, 0, 'success', NULL, 1, DATE_SUB(NOW(), INTERVAL 10 DAY));

-- 10. 用量日志
INSERT INTO usage_log (user_id, session_id, message_id, model, prompt_tokens, completion_tokens, total_tokens, latency_ms, status, error_msg, request_type, create_time) VALUES
(2, 1, 2, 'qwen-plus', 120, 82, 202, 2300, 'success', NULL, 'chat', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(2, 1, 4, 'qwen-plus', 98, 31, 129, 1100, 'aborted', NULL, 'chat', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 2, 6, 'qwen-plus', 110, 70, 180, 2100, 'success', NULL, 'chat', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 2, 8, 'qwen-plus', 160, 45, 205, 900, 'success', NULL, 'chat', DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(3, NULL, NULL, 'qwen-plus', 0, 0, 0, 30000, 'error', '模型响应超时', 'chat', DATE_SUB(NOW(), INTERVAL 6 HOUR));

-- 11. 待确认写操作
INSERT INTO pending_action (user_id, session_id, message_id, tool_name, action_type, title, payload_json, preview_json, status, idempotency_key, expire_at, executed_at, result_json, create_time) VALUES
(2, 1, 3, 'proposeUpdateMemberRemark', 'UPDATE_MEMBER_REMARK', '修改会员备注',
 '{"memberId":1,"remark":"偏好艾灸调理"}',
 '[{"label":"会员","value":"张伟"},{"label":"备注","before":"无","after":"偏好艾灸调理"}]',
 'EXECUTED', 'demo-executed-0001', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), '{"result":"备注已更新"}', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 2, 7, 'proposeCreateAppointment', 'CREATE_APPOINTMENT', '新增预约',
 '{"memberId":2,"project":"艾灸调理","appointTime":"2026-12-31 09:00:00"}',
 '[{"label":"会员","value":"李娜"},{"label":"项目","value":"艾灸调理"},{"label":"预约时间","value":"2026-12-31 09:00"}]',
 'PROPOSED', 'demo-proposed-0002', DATE_ADD(NOW(), INTERVAL 5 MINUTE), NULL, NULL, NOW());

-- 12. 工具调用日志
INSERT INTO tool_call_log (user_id, session_id, message_id, tool_name, args_masked, result_summary, success, error_msg, duration_ms, create_time) VALUES
(2, 2, 7, 'queryInventory', '{"lowStockOnly":true}', '{"rows":3,"note":"命中 3 条"}', 1, NULL, 35, DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(2, 1, 3, 'queryHerbKnowledge', '{"keyword":"当归"}', '{"rows":1,"note":"只可依据以上条目内容作答"}', 1, NULL, 12, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 1, 1, 'queryMember', '{"name":"张伟"}', '{"rows":1,"phoneMasked":"138****0001"}', 1, NULL, 18, DATE_SUB(NOW(), INTERVAL 3 DAY));

-- 13. 中药知识条目
INSERT INTO herb_knowledge (name, alias, category, nature, meridian, effects, notes, contraindication, source, status, create_by, deleted) VALUES
('黄芪', '绵芪、炙黄芪', '补虚药', '甘，微温', '归肺、脾经', '补气升阳，固表止汗，利水消肿，生津养血', '表实邪盛、气滞湿阻者慎用', '阴虚阳亢、疮疡初起者不宜单用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('枸杞子', '枸杞、甘杞', '补虚药', '甘，平', '归肝、肾经', '滋补肝肾，益精明目', '脾虚便溏者不宜过量', '外邪实热、脾虚有湿者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('当归', '秦归、云归', '补虚药', '甘、辛，温', '归肝、心、脾经', '补血活血，调经止痛，润肠通便', '湿盛中满、大便溏泄者慎用', '孕妇慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('甘草', '国老、甜草', '补虚药', '甘，平', '归心、肺、脾、胃经', '补脾益气，清热解毒，祛痰止咳，缓急止痛，调和诸药', '不宜与海藻、大戟、甘遂同用', '湿盛胀满、水肿者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('金银花', '忍冬花、双花', '清热药', '甘，寒', '归肺、心、胃经', '清热解毒，疏散风热', '脾胃虚寒者慎用', '不宜久服', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('人参', '红参、白参', '补虚药', '甘、微苦，微温', '归脾、肺、心、肾经', '大补元气，复脉固脱，补脾益肺，生津养血，安神益智', '不宜与藜芦同用', '实证、热证而正气不虚者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('党参', '潞党参、上党参', '补虚药', '甘，平', '归脾、肺经', '健脾益肺，养血生津', '不宜与藜芦同用', '气滞、肝火盛者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('白术', '于术、冬术', '补虚药', '甘、苦，温', '归脾、胃经', '健脾益气，燥湿利水，止汗，安胎', '阴虚燥渴、气滞胀闷者慎用', '津液亏耗者不宜', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('茯苓', '云苓、白茯苓', '利水渗湿药', '甘、淡，平', '归心、肺、脾、肾经', '利水渗湿，健脾，宁心', '虚寒滑精者慎用', '阴虚无湿者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('陈皮', '橘皮、广陈皮', '理气药', '苦、辛，温', '归肺、脾经', '理气健脾，燥湿化痰', '气虚及阴虚燥咳者慎用', '吐血证者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('山药', '怀山药、淮山', '补虚药', '甘，平', '归脾、肺、肾经', '补脾养胃，生津益肺，补肾涩精', '湿盛中满者慎用', '实热邪实者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('薏苡仁', '苡米、薏米', '利水渗湿药', '甘、淡，凉', '归脾、胃、肺经', '利水渗湿，健脾止泻，除痹，排脓，解毒散结', '津液不足者慎用', '孕妇慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('麦冬', '麦门冬、寸冬', '补虚药', '甘、微苦，微寒', '归心、肺、胃经', '养阴生津，润肺清心', '脾胃虚寒泄泻者慎用', '风寒咳嗽者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('菊花', '杭菊、滁菊', '解表药', '甘、苦，微寒', '归肺、肝经', '散风清热，平肝明目，清热解毒', '脾胃虚寒者慎用', '气虚胃寒者不宜多用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('决明子', '草决明、马蹄决明', '清热药', '甘、苦、咸，微寒', '归肝、大肠经', '清肝明目，润肠通便', '气虚便溏者慎用', '孕妇慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('酸枣仁', '枣仁、酸枣核', '安神药', '甘、酸，平', '归肝、胆、心经', '养心补肝，宁心安神，敛汗，生津', '有实邪郁火者慎用', '孕妇慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('大枣', '红枣、干枣', '补虚药', '甘，温', '归脾、胃、心经', '补中益气，养血安神', '湿盛脘腹胀满者慎用', '痰湿偏盛者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('生姜', '鲜姜、姜皮', '解表药', '辛，微温', '归肺、脾、胃经', '解表散寒，温中止呕，化痰止咳，解鱼蟹毒', '阴虚内热者慎用', '热盛或痔疮者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('薄荷', '苏薄荷、南薄荷', '解表药', '辛，凉', '归肺、肝经', '疏散风热，清利头目，利咽透疹，疏肝行气', '体虚多汗者慎用', '哺乳期妇女慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('连翘', '连壳、青翘', '清热药', '苦，微寒', '归肺、心、胆经', '清热解毒，消肿散结，疏散风热', '脾胃虚寒者慎用', '气虚发热者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('太子参', '孩儿参、童参', '补虚药', '甘、微苦，平', '归脾、肺经', '益气健脾，生津润肺', '不宜与藜芦同用', '表实邪盛者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('西洋参', '花旗参、洋参', '补虚药', '甘、微苦，凉', '归心、肺、肾经', '补气养阴，清热生津', '不宜与藜芦同用', '中阳衰微、胃有寒湿者忌服', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('熟地黄', '熟地、大熟地', '补虚药', '甘，微温', '归肝、肾经', '补血滋阴，益精填髓', '质地黏腻，脾虚痰多者慎用', '气滞痰多、腹满便溏者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('生地黄', '生地、干地黄', '清热药', '甘，寒', '归心、肝、肾经', '清热凉血，养阴生津', '脾虚便溏者慎用', '脾胃虚寒者忌服', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('白芍', '白芍药、杭白芍', '补虚药', '苦、酸，微寒', '归肝、脾经', '养血调经，敛阴止汗，柔肝止痛，平抑肝阳', '不宜与藜芦同用', '虚寒腹痛泄泻者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('川芎', '芎藭、小叶川芎', '活血化瘀药', '辛，温', '归肝、胆、心包经', '活血行气，祛风止痛', '阴虚火旺者慎用', '月经过多者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('丹参', '赤参、紫丹参', '活血化瘀药', '苦，微寒', '归心、肝经', '活血祛瘀，通经止痛，清心除烦，凉血消痈', '不宜与藜芦同用', '无瘀血者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('红花', '草红花、红蓝花', '活血化瘀药', '辛，温', '归心、肝经', '活血通经，散瘀止痛', '孕妇忌用', '有出血倾向者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('桃仁', '桃核仁、炒桃仁', '活血化瘀药', '苦、甘，平', '归心、肝、大肠经', '活血祛瘀，润肠通便，止咳平喘', '孕妇慎用', '便溏者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('益母草', '坤草、茺蔚', '活血化瘀药', '苦、辛，微寒', '归肝、心包、膀胱经', '活血调经，利尿消肿，清热解毒', '孕妇慎用', '阴虚血少者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('阿胶', '驴皮胶、东阿胶', '补虚药', '甘，平', '归肺、肝、肾经', '补血滋阴，润燥，止血', '脾胃虚弱者慎用', '消化不良者不宜', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('何首乌', '首乌、制首乌', '补虚药', '苦、甘、涩，微温', '归肝、心、肾经', '制后补肝肾、益精血，生品解毒消痈、润肠通便', '生品与制品功用不同，请遵医嘱', '大便溏泄及有湿痰者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('杜仲', '川杜仲、盐杜仲', '补虚药', '甘，温', '归肝、肾经', '补肝肾，强筋骨，安胎', '阴虚火旺者慎用', '湿热痹证者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('续断', '川续断、接骨草', '补虚药', '苦、辛，微温', '归肝、肾经', '补肝肾，强筋骨，续折伤，止崩漏', '阴虚火旺者慎用', '风湿热痹者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('牛膝', '怀牛膝、川牛膝', '活血化瘀药', '苦、甘、酸，平', '归肝、肾经', '逐瘀通经，补肝肾，强筋骨，利尿通淋，引血下行', '孕妇慎用', '月经过多者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('菟丝子', '菟丝、吐丝子', '补虚药', '辛、甘，平', '归肝、肾、脾经', '补益肝肾，固精缩尿，安胎，明目，止泻', '阴虚火旺者慎用', '大便燥结者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('北沙参', '沙参、辽沙参', '补虚药', '甘、微苦，微寒', '归肺、胃经', '养阴清肺，益胃生津', '不宜与藜芦同用', '风寒咳嗽者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('玉竹', '萎蕤、尾参', '补虚药', '甘，微寒', '归肺、胃经', '养阴润燥，生津止渴', '脾虚有痰湿者慎用', '胃有痰湿气滞者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('百合', '卷丹、药百合', '补虚药', '甘，寒', '归心、肺经', '养阴润肺，清心安神', '风寒咳嗽者慎用', '脾胃虚寒者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('石斛', '铁皮石斛、金钗石斛', '补虚药', '甘，微寒', '归胃、肾经', '益胃生津，滋阴清热', '湿温尚未化燥者忌服', '脾胃虚寒者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('天冬', '天门冬、明天冬', '补虚药', '甘、苦，寒', '归肺、肾经', '养阴润燥，清肺生津', '脾胃虚寒者慎用', '风寒咳嗽者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('桔梗', '苦梗、大药', '化痰止咳平喘药', '苦、辛，平', '归肺经', '宣肺，利咽，祛痰，排脓', '阴虚久咳者慎用', '咳血者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('川贝母', '川贝、松贝', '化痰止咳平喘药', '苦、甘，微寒', '归肺、心经', '清热润肺，化痰止咳，散结消痈', '不宜与川乌、草乌、附子同用', '脾胃虚寒者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('枇杷叶', '巴叶、炙枇杷叶', '化痰止咳平喘药', '苦，微寒', '归肺、胃经', '清肺止咳，降逆止呕', '胃寒呕吐者慎用', '肺寒咳嗽者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('桑叶', '霜桑叶、冬桑叶', '解表药', '甘、苦，寒', '归肺、肝经', '疏散风热，清肺润燥，清肝明目', '脾胃虚寒者慎用', '风寒感冒者不宜', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('葛根', '粉葛、野葛根', '解表药', '甘、辛，凉', '归脾、胃、肺经', '解肌退热，生津止渴，透疹，升阳止泻，通经活络', '胃寒者慎用', '表虚多汗者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('柴胡', '北柴胡、南柴胡', '解表药', '辛、苦，微寒', '归肝、胆、肺经', '疏散退热，疏肝解郁，升举阳气', '阴虚阳亢者慎用', '大叶柴胡有毒，不可入药', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('山楂', '山里红、炒山楂', '消食药', '酸、甘，微温', '归脾、胃、肝经', '消食健胃，行气散瘀，化浊降脂', '胃酸过多者慎用', '孕妇慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('砂仁', '缩砂、阳春砂', '化湿药', '辛，温', '归脾、胃、肾经', '化湿开胃，温脾止泻，理气安胎', '阴虚血燥者慎用', '气虚者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0),
('香附', '莎草根、制香附', '理气药', '辛、微苦、微甘，平', '归肝、脾、三焦经', '疏肝解郁，理气宽中，调经止痛', '气虚无滞者慎用', '阴虚血热者慎用', '《中国药典》2020年版（科普整理）', 1, 1, 0);

-- 14. 标签
INSERT INTO herb_tag (id, name) VALUES
(1, '补虚'), (2, '清热'), (3, '安神'), (4, '理气'), (5, '解表'), (6, '药食同源');

-- 15. 条目与标签关联
INSERT INTO herb_knowledge_tag (knowledge_id, tag_id)
SELECT k.id, t.id FROM herb_knowledge k JOIN herb_tag t ON
  (k.name = '黄芪' AND t.name IN ('补虚', '药食同源'))
  OR (k.name = '枸杞子' AND t.name IN ('补虚', '药食同源'))
  OR (k.name = '当归' AND t.name = '补虚')
  OR (k.name = '甘草' AND t.name IN ('补虚', '清热'))
  OR (k.name = '金银花' AND t.name = '清热')
  OR (k.name = '人参' AND t.name = '补虚')
  OR (k.name = '党参' AND t.name = '补虚')
  OR (k.name = '山药' AND t.name IN ('补虚', '药食同源'))
  OR (k.name = '薏苡仁' AND t.name = '药食同源')
  OR (k.name = '陈皮' AND t.name IN ('理气', '药食同源'))
  OR (k.name = '酸枣仁' AND t.name = '安神')
  OR (k.name = '菊花' AND t.name IN ('解表', '清热'))
  OR (k.name = '生姜' AND t.name IN ('解表', '药食同源'))
  OR (k.name = '薄荷' AND t.name = '解表')
  OR (k.name = '大枣' AND t.name = '药食同源');

-- 16. 会员档案
INSERT INTO member (id, name, phone, gender, age, level, tags, remark, create_by, deleted) VALUES
(1, '张伟', '13800000001', '男', 45, '金卡', '艾灸', '偏好艾灸调理', 2, 0),
(2, '李娜', '13800000002', '女', 32, '银卡', '体质调理', '经常预约推拿', 2, 0),
(3, '王芳', '13800000003', '女', 58, '金卡', '慢病随访', '对中药气味敏感', 2, 0),
(4, '刘洋', '13800000004', '男', 27, '普通', '', '首次到店', 3, 0),
(5, '陈静', '13800000005', '女', 39, '银卡', '体质调理', '', 2, 0),
(6, '杨帆', '13800000006', '男', 51, '银卡', '艾灸', '', 3, 0),
(7, '赵敏', '13800000007', '女', 29, '普通', '', '学生会员', 2, 0),
(8, '周杰', '13800000008', '男', 63, '金卡', '慢病随访', '需家属陪同', 3, 0),
(9, '吴梅', '13800000009', '女', 47, '银卡', '', '', 2, 0),
(10, '徐强', '13800000010', '男', 36, '普通', '', '', 2, 0);

-- 17. 预约
INSERT INTO appointment (member_id, member_name, project, appoint_time, status, remark, created_by) VALUES
(1, '张伟', '艾灸调理',   DATE_ADD(NOW(), INTERVAL 1 DAY),  'PENDING',   '上午到店', 2),
(2, '李娜', '推拿理疗',   DATE_ADD(NOW(), INTERVAL 2 HOUR), 'CONFIRMED', '', 2),
(3, '王芳', '中药熏蒸',   DATE_ADD(NOW(), INTERVAL 3 HOUR), 'CONFIRMED', '带旧病历', 2),
(4, '刘洋', '体质辨识',   DATE_ADD(NOW(), INTERVAL 3 DAY),  'PENDING',   '', 3),
(5, '陈静', '头部按摩',   DATE_SUB(NOW(), INTERVAL 1 DAY),  'DONE',      '服务满意', 2),
(6, '杨帆', '艾灸拔罐',   DATE_SUB(NOW(), INTERVAL 2 DAY),  'DONE',      '', 3),
(7, '赵敏', '艾灸调理',   DATE_ADD(NOW(), INTERVAL 1 DAY),  'CANCELLED', '临时有事', 2),
(8, '周杰', '足浴调理',   DATE_SUB(NOW(), INTERVAL 3 HOUR), 'DONE',      '', 3);

-- 18. 服务单
INSERT INTO service_order (member_id, project, server_name, start_time, status, material_note, created_by) VALUES
(5, '头部按摩', '王药师', DATE_SUB(NOW(), INTERVAL 1 DAY), 'DONE', '使用精油', 2),
(6, '艾灸拔罐', '王药师', DATE_SUB(NOW(), INTERVAL 2 DAY), 'DONE', '', 3),
(8, '足浴调理', '王药师', DATE_SUB(NOW(), INTERVAL 3 HOUR), 'DONE', '使用艾草包', 3),
(1, '艾灸调理', '王药师', NOW(), 'IN_PROGRESS', '艾条 2 支', 2),
(2, '推拿理疗', '王药师', NOW(), 'IN_PROGRESS', '', 2),
(7, '体质辨识', '王药师', DATE_SUB(NOW(), INTERVAL 4 DAY), 'CANCELLED', '客户取消', 2);

-- 19. 库存条目
INSERT INTO inventory_item (id, name, spec, unit, quantity, safe_stock, location, status, deleted) VALUES
(1, '黄芪',   '饮片', 'g', 1200.00, 500.00, '药柜A', 1, 0),
(2, '当归',   '饮片', 'g', 300.00,  400.00, '药柜A', 1, 0),
(3, '枸杞子', '饮片', 'g', 800.00,  300.00, '药柜A', 1, 0),
(4, '甘草',   '饮片', 'g', 200.00,  300.00, '药柜B', 1, 0),
(5, '金银花', '饮片', 'g', 150.00,  200.00, '药柜B', 1, 0),
(6, '人参',   '饮片', 'g', 50.00,   20.00,  '药柜C', 1, 0),
(7, '党参',   '饮片', 'g', 600.00,  300.00, '药柜B', 1, 0),
(8, '白术',   '饮片', 'g', 500.00,  300.00, '药柜B', 1, 0),
(9, '茯苓',   '饮片', 'g', 700.00,  300.00, '药柜B', 1, 0),
(10, '陈皮',  '饮片', 'g', 400.00,  200.00, '药柜C', 1, 0),
(11, '山药',  '饮片', 'g', 900.00,  400.00, '药柜C', 1, 0),
(12, '菊花',  '饮片', 'g', 350.00,  200.00, '药柜C', 1, 0);

-- 20. 库存流水
INSERT INTO inventory_flow (item_id, item_name, flow_type, change_qty, before_qty, after_qty, remark, operator_id, operator_name, create_time) VALUES
(1, '黄芪',   'IN',     1500.00, 0.00,    1500.00, '月初入库', 3, '王药师', DATE_SUB(NOW(), INTERVAL 7 DAY)),
(1, '黄芪',   'OUT',    -300.00, 1500.00, 1200.00, '艾灸调理领用', 3, '王药师', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, '当归',   'IN',     500.00,  0.00,    500.00,  '月初入库', 3, '王药师', DATE_SUB(NOW(), INTERVAL 7 DAY)),
(2, '当归',   'OUT',    -200.00, 500.00,  300.00,  '推拿理疗领用', 3, '王药师', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(4, '甘草',   'OUT',    -150.00, 350.00,  200.00,  '足浴调理领用', 3, '王药师', DATE_SUB(NOW(), INTERVAL 3 HOUR)),
(5, '金银花', 'IN',     300.00,  0.00,    300.00,  '月初入库', 3, '王药师', DATE_SUB(NOW(), INTERVAL 7 DAY)),
(5, '金银花', 'OUT',    -150.00, 300.00,  150.00,  '日常领用', 3, '王药师', DATE_SUB(NOW(), INTERVAL 4 HOUR)),
(3, '枸杞子', 'ADJUST', 50.00,   750.00,  800.00,  '盘点调整', 3, '王药师', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, '人参',   'IN',     80.00,   0.00,    80.00,   '月初入库', 3, '王药师', DATE_SUB(NOW(), INTERVAL 7 DAY)),
(6, '人参',   'OUT',    -30.00,  80.00,   50.00,   '礼盒领用', 3, '王药师', DATE_SUB(NOW(), INTERVAL 2 DAY));

-- 21. 公告
INSERT INTO announcement (title, content, pinned, start_time, end_time, status, create_by, deleted) VALUES
('冬至养生小贴士', '冬季注意保暖，饮食温补，具体调理请咨询门店药师。', 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1, 1, 0),
('本周推拿排班', '本周三、周五下午推拿理疗正常接诊，欢迎提前预约。', 0, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 7 DAY), 1, 1, 0),
('春节营业时间调整（已过期）', '春节期间营业时间调整为 10:00 至 16:00，现正常营业。', 0, DATE_SUB(NOW(), INTERVAL 40 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), 1, 1, 0),
('会员积分活动（未发布）', '积分兑换活动方案草稿，暂未发布。', 0, NULL, NULL, 0, 1, 0);

-- 22. 审计日志
INSERT INTO audit_log (user_id, username, module, action, method, path, params_masked, ip, success, error_msg, duration_ms, create_time) VALUES
(2, 'test',  'MEMBER',    'DELETE',     'deleteMember',     '/api/members/10',      '[10]', '127.0.0.1', 1, NULL, 25, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(1, 'admin', 'ANNOUNCEMENT', 'CREATE',  'createAnnouncement', '/api/admin/announcements', '{"title":"冬至养生小贴士"}', '127.0.0.1', 1, NULL, 30, DATE_SUB(NOW(), INTERVAL 7 DAY)),
(1, 'admin', 'ADMIN_USER', 'DISABLE',  'updateStatus',     '/api/admin/users/3/status', '{"status":1}', '127.0.0.1', 1, NULL, 18, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 'test',  'ASSISTANT',  'EXECUTE',  'confirm',          '/api/assistant/actions/1/confirm', '{"actionId":1}', '127.0.0.1', 1, NULL, 42, DATE_SUB(NOW(), INTERVAL 2 DAY));

-- 23. 上传文件
INSERT INTO upload_file (user_id, original_name, stored_path, url, mime, size_bytes, create_time) VALUES
(2, 'huangqi.png', '202612/demo-huangqi.png', '/uploads/202612/demo-huangqi.png', 'image/png', 20480, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 'chahu.jpg',   '202612/demo-chahu.jpg',   '/uploads/202612/demo-chahu.jpg',   'image/jpeg', 35840, DATE_SUB(NOW(), INTERVAL 1 DAY));
