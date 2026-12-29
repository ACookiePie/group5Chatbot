-- 旧库若由旧版 V001__init.sql 初始化，5 条演示用量最初以 request_type = 'chat' 写入。
-- 先执行下面的 SELECT 核对记录 id，确认与真实调用数据无混淆后，替换 <ids> 并执行 UPDATE；
-- 不要按用户或时间范围批量猜测。

SELECT id, user_id, model, prompt_tokens, completion_tokens, total_tokens,
       status, error_msg, request_type, create_time
FROM usage_log
WHERE request_type = 'chat'
  AND model = 'qwen-plus'
  AND (
    (user_id = 2 AND prompt_tokens = 120 AND completion_tokens = 82 AND total_tokens = 202)
    OR (user_id = 2 AND prompt_tokens = 98 AND completion_tokens = 31 AND total_tokens = 129)
    OR (user_id = 2 AND prompt_tokens = 110 AND completion_tokens = 70 AND total_tokens = 180)
    OR (user_id = 2 AND prompt_tokens = 160 AND completion_tokens = 45 AND total_tokens = 205)
    OR (user_id = 3 AND prompt_tokens = 0 AND completion_tokens = 0 AND total_tokens = 0 AND error_msg = '模型响应超时')
  );

-- 核对 id 后执行（示例）：
-- UPDATE usage_log SET request_type = 'demo' WHERE id IN (<ids>) AND request_type = 'chat';
