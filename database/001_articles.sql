CREATE DATABASE IF NOT EXISTS simple_wiki
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE simple_wiki;

CREATE TABLE IF NOT EXISTS articles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    slug VARCHAR(120) NOT NULL,
    title VARCHAR(180) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    body TEXT NOT NULL,
    status ENUM('PENDING', 'PUBLISHED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
    PRIMARY KEY (id),
    UNIQUE KEY uk_articles_slug (slug),
    KEY idx_articles_status_title (status, title)
);
