USE simple_wiki;

ALTER TABLE users
    MODIFY role ENUM('USER', 'EDITOR', 'REVIEWER', 'ADMIN') NOT NULL DEFAULT 'USER';

ALTER TABLE categories
    ADD parent_id BIGINT NULL,
    ADD KEY idx_categories_parent (parent_id, is_deleted);

ALTER TABLE articles
    ADD merged_into BIGINT NULL,
    ADD KEY idx_articles_merged_into (merged_into);

CREATE TABLE maintenance_operations (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    operation VARCHAR(32) NOT NULL,
    actor VARCHAR(64) NOT NULL,
    detail TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
