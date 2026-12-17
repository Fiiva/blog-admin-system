-- V3: 建立查詢與統計索引（加速「文章列表」、「我的文章」、狀態摘要統計與標籤自動補全查詢）

CREATE INDEX IF NOT EXISTS idx_articles_author_status ON articles (author_id, status);
CREATE INDEX IF NOT EXISTS idx_articles_status_created_at ON articles (status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_article_tags_article_id ON article_tags (article_id);
CREATE INDEX IF NOT EXISTS idx_article_tags_tag ON article_tags (tag);
