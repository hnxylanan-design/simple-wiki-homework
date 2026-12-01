USE simple_wiki;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) UNIQUE NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(64) NOT NULL,
    role ENUM('EDITOR', 'REVIEWER') NOT NULL,
    is_deleted TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS categories (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(64) UNIQUE NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    is_deleted TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 固定分类编号，使旧词条和未指定分类的新词条均归入综合百科。
INSERT INTO categories (id, name, sort_order) VALUES
    (1, '自然科学', 1),
    (2, '物理天文', 2),
    (3, '计算机科学', 3),
    (4, '历史文化', 4),
    (5, '综合百科', 5)
ON DUPLICATE KEY UPDATE id = categories.id;

-- 本段结构迁移在完成 002 后执行一次。
-- 正文允许两万个 Unicode 字符，使用 MEDIUMTEXT 容纳四字节字符。
ALTER TABLE articles
    MODIFY COLUMN body MEDIUMTEXT NOT NULL,
    ADD COLUMN category_id BIGINT NOT NULL DEFAULT 5 AFTER status,
    ADD COLUMN source_url VARCHAR(500) NULL AFTER body,
    ADD COLUMN is_deleted TINYINT(1) NOT NULL DEFAULT 0 AFTER reviewed_at,
    ADD KEY idx_articles_category_status (category_id, status, is_deleted);
