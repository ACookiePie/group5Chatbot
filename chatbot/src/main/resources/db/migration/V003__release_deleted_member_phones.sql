UPDATE member
SET phone = CONCAT('D', id)
WHERE deleted = 1
  AND phone <> CONCAT('D', id);
