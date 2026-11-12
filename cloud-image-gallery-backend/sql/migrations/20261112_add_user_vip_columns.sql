-- ============================================================
-- 迁移脚本：user 表新增 VIP 会员字段
-- 对应代码变更：User 实体新增 vipExpireTime / vipCode / vipNumber，
--               后端新增 POST /user/exchange/vip 会员兑换接口
-- 适用范围：仅「已按旧版 create_table.sql 建库」的存量库。
--           新库直接执行 sql/create_table.sql 即可（其末尾已含本变更）。
-- 兼容性：MySQL 5.7+；使用 information_schema 判断，可重复执行（幂等）。
-- ============================================================

SET @schema := DATABASE();

-- 1. vipExpireTime：会员过期时间
SET @ddl := IF (
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = @schema AND TABLE_NAME = 'user' AND COLUMN_NAME = 'vipExpireTime') = 0,
    'ALTER TABLE `user` ADD COLUMN vipExpireTime datetime NULL COMMENT ''会员过期时间''',
    'SELECT ''skip: user.vipExpireTime already exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2. vipCode：会员兑换码
SET @ddl := IF (
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = @schema AND TABLE_NAME = 'user' AND COLUMN_NAME = 'vipCode') = 0,
    'ALTER TABLE `user` ADD COLUMN vipCode varchar(128) NULL COMMENT ''会员兑换码''',
    'SELECT ''skip: user.vipCode already exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3. vipNumber：会员编号（仅单体版实体使用，DDD 版实体暂未引入，列保留以共用库）
SET @ddl := IF (
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = @schema AND TABLE_NAME = 'user' AND COLUMN_NAME = 'vipNumber') = 0,
    'ALTER TABLE `user` ADD COLUMN vipNumber bigint NULL COMMENT ''会员编号''',
    'SELECT ''skip: user.vipNumber already exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
