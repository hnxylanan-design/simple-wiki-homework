USE simple_wiki;

-- Run once, after 005. Preserve each existing article ID and slug.
ALTER TABLE articles
    MODIFY status ENUM('PENDING', 'PUBLISHED', 'REJECTED', 'DRAFT') NOT NULL DEFAULT 'PENDING',
    ADD aliases VARCHAR(500) NOT NULL DEFAULT '',
    ADD basic_info JSON NULL,
    ADD revision_of BIGINT NULL,
    ADD base_version INT NULL,
    ADD version INT NOT NULL DEFAULT 1,
    ADD change_note VARCHAR(500) NULL,
    ADD KEY idx_articles_revision (revision_of, status, is_deleted);

CREATE TABLE article_versions (
    article_id BIGINT NOT NULL,
    version INT NOT NULL,
    title VARCHAR(180) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    body MEDIUMTEXT NOT NULL,
    category_id BIGINT NOT NULL,
    source_url VARCHAR(500) NULL,
    aliases VARCHAR(500) NOT NULL,
    basic_info JSON NULL,
    author_name VARCHAR(64) NULL,
    reviewed_at DATETIME NOT NULL,
    change_note VARCHAR(500) NOT NULL,
    PRIMARY KEY (article_id, version)
);

INSERT INTO article_versions
    (article_id, version, title, summary, body, category_id, source_url, aliases, basic_info,
     author_name, reviewed_at, change_note)
SELECT id, version, title, summary, body, category_id, source_url, aliases, basic_info,
       author_name, COALESCE(reviewed_at, created_at), '已有公开版本'
FROM articles WHERE status = 'PUBLISHED';
