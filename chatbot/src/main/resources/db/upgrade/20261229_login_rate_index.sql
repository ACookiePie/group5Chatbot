-- 已有 herb_store 库且不重建数据时执行一次，用于登录失败次数窗口查询。
ALTER TABLE login_log
  ADD INDEX idx_login_rate (username, ip, result, create_time);
