UPDATE member_profile
SET user_id = NULL
WHERE deleted = 1
  AND user_id IS NOT NULL;
