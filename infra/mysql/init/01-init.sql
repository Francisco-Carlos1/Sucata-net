-- ============================================
-- SUCATA.net - MySQL Initialization Script
-- ============================================
-- This script runs only on first database creation.
-- Flyway migrations handle schema evolution after that.
-- ============================================

-- Ensure UTF-8
ALTER DATABASE IF EXISTS sucatanet
    CHARACTER SET = utf8mb4
    COLLATE = utf8mb4_unicode_ci;

-- Grant privileges to application user
GRANT ALL PRIVILEGES ON sucatanet.* TO 'sucatanet'@'%';
FLUSH PRIVILEGES;
