-- 已有数据库升级脚本：知识库房源隔离、预约时间类型和常用索引。
-- 新数据库直接执行各表脚本即可，无需重复执行本文件。

SET @knowledge_house_id_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge' AND COLUMN_NAME = 'house_id'
);
SET @sql = IF(@knowledge_house_id_exists = 0,
              'ALTER TABLE knowledge ADD COLUMN house_id BIGINT DEFAULT NULL COMMENT ''关联房源ID，为空表示公共知识''',
              'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @knowledge_house_index_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge' AND INDEX_NAME = 'idx_house'
);
SET @sql = IF(@knowledge_house_index_exists = 0,
              'ALTER TABLE knowledge ADD KEY idx_house (house_id)',
              'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @appointment_time_type = (
    SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'appointment' AND COLUMN_NAME = 'appointment_time'
);
SET @sql = IF(@appointment_time_type = 'varchar',
              'ALTER TABLE appointment MODIFY appointment_time DATETIME NULL',
              'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @house_index_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'house' AND INDEX_NAME = 'idx_house_status_time'
);
SET @sql = IF(@house_index_exists = 0,
              'ALTER TABLE house ADD INDEX idx_house_status_time (status, create_time)',
              'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @question_index_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'question' AND INDEX_NAME = 'idx_question_status_time'
);
SET @sql = IF(@question_index_exists = 0,
              'ALTER TABLE question ADD INDEX idx_question_status_time (status, create_time)',
              'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @appointment_index_exists = (
    SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'appointment' AND INDEX_NAME = 'idx_appointment_status_time'
);
SET @sql = IF(@appointment_index_exists = 0,
              'ALTER TABLE appointment ADD INDEX idx_appointment_status_time (status, appointment_time)',
              'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
