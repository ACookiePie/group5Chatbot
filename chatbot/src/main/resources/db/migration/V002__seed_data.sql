-- 初始配置与演示数据，可重复执行
SET NAMES utf8mb4;

INSERT IGNORE INTO platform_config (config_key, config_value, description) VALUES
('default_model', '', '平台默认模型'),
('models', '', '可选模型 JSON 数组，每项含 name、label、vision、tools'),
('register_enabled', 'true', '是否开放注册'),
('platform_base_url', '', '平台模型 base_url'),
('platform_api_key_enc', '', '平台 API Key 密文'),
('platform_api_key_mask', '', '平台 API Key 脱敏展示'),
('token_epoch', '', '服务启动标识，启动时自动更新');

INSERT IGNORE INTO rate_limit_rule (dimension, limit_count, window_seconds, enabled, description) VALUES
('chat:perMinute', 20, 60, 1, '每分钟发送消息次数'),
('chat:perDay', 200, 86400, 1, '每用户每日模型调用次数');

INSERT IGNORE INTO herb_knowledge (name, alias, category, nature, meridian, effects, notes, contraindication, source, status) VALUES
('黄芪', '绵芪、炙黄芪', '补虚药', '甘，微温', '归肺、脾经', '补气升阳，固表止汗，利水消肿，生津养血', '表实邪盛、气滞湿阻者慎用', '阴虚阳亢、疮疡初起者不宜单用', '《中国药典》2020年版（科普整理）', 1),
('枸杞子', '枸杞、甘杞', '补虚药', '甘，平', '归肝、肾经', '滋补肝肾，益精明目', '脾虚便溏者不宜过量', '外邪实热、脾虚有湿者慎用', '《中国药典》2020年版（科普整理）', 1),
('当归', '秦归、云归', '补虚药', '甘、辛，温', '归肝、心、脾经', '补血活血，调经止痛，润肠通便', '湿盛中满、大便溏泄者慎用', '孕妇慎用', '《中国药典》2020年版（科普整理）', 1),
('甘草', '国老、甜草', '补虚药', '甘，平', '归心、肺、脾、胃经', '补脾益气，清热解毒，祛痰止咳，缓急止痛，调和诸药', '不宜与海藻、大戟、甘遂同用', '湿盛胀满、水肿者慎用', '《中国药典》2020年版（科普整理）', 1),
('金银花', '忍冬花、双花', '清热药', '甘，寒', '归肺、心、胃经', '清热解毒，疏散风热', '脾胃虚寒者慎用', '不宜久服', '《中国药典》2020年版（科普整理）', 1);