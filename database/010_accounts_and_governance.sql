USE simple_wiki;

ALTER TABLE users MODIFY COLUMN role ENUM('USER', 'EDITOR', 'REVIEWER') NOT NULL DEFAULT 'USER',
    ADD email VARCHAR(254) NULL UNIQUE;

CREATE TABLE IF NOT EXISTS editor_applications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    display_name VARCHAR(64) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status ENUM('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN', 'REVOKED') NOT NULL DEFAULT 'PENDING',
    reviewer_username VARCHAR(64) NULL,
    reviewer_name VARCHAR(64) NULL,
    review_note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    reviewed_at DATETIME NULL,
    is_deleted TINYINT(1) NOT NULL DEFAULT 0,
    KEY idx_editor_apps_user_created (username, created_at),
    KEY idx_editor_apps_status_created (status, created_at)
) ENGINE=InnoDB;

CREATE TABLE favorite_groups (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    name VARCHAR(64) NOT NULL,
    UNIQUE KEY uk_favorite_group_name (username, name)
);

CREATE TABLE article_favorites (
    username VARCHAR(64) NOT NULL,
    article_id BIGINT NOT NULL,
    group_id BIGINT NULL,
    note VARCHAR(500) NOT NULL DEFAULT '',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (username, article_id),
    KEY idx_favorites_article (article_id)
);

CREATE TABLE article_views (
    username VARCHAR(64) NOT NULL,
    article_id BIGINT NOT NULL,
    viewed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (username, article_id),
    KEY idx_views_recency (username, viewed_at)
);

CREATE TABLE article_comments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    article_id BIGINT NOT NULL,
    username VARCHAR(64) NOT NULL,
    display_name VARCHAR(64) NOT NULL,
    content VARCHAR(500) NOT NULL,
    is_deleted TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_comments_article (article_id, is_deleted, id)
);

CREATE TABLE comment_likes (
    comment_id BIGINT NOT NULL,
    username VARCHAR(64) NOT NULL,
    PRIMARY KEY (comment_id, username)
);

CREATE TABLE article_reports (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    article_id BIGINT NOT NULL,
    username VARCHAR(64) NOT NULL,
    kind ENUM('CORRECTION', 'REPORT') NOT NULL,
    description VARCHAR(500) NOT NULL,
    status ENUM('PENDING', 'RESOLVED', 'DISMISSED') NOT NULL DEFAULT 'PENDING',
    feedback VARCHAR(500) NULL,
    reviewer VARCHAR(64) NULL,
    handled_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_reports_queue (status, id),
    KEY idx_reports_user (username, id)
);

CREATE TABLE user_notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    message VARCHAR(850) NOT NULL,
    destination ENUM('ARTICLE', 'SUBMISSIONS', 'QUALIFICATION', 'REPORTS') NOT NULL,
    article_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at DATETIME NULL,
    KEY idx_notifications_user (username, id)
);
