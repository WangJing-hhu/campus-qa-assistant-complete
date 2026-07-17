DROP TABLE IF EXISTS qa_record;
DROP TABLE IF EXISTS qa_conversation;
DROP TABLE IF EXISTS kb_document;
DROP TABLE IF EXISTS sys_user;

CREATE TABLE sys_user (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(50) NOT NULL UNIQUE,
  password VARCHAR(100) NOT NULL,
  email VARCHAR(100) NOT NULL UNIQUE,
  role VARCHAR(20) NOT NULL DEFAULT 'user',
  status TINYINT NOT NULL DEFAULT 1,
  deleted TINYINT NOT NULL DEFAULT 0,
  create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE kb_document (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(255) NOT NULL,
  original_name VARCHAR(255) NOT NULL,
  stored_name VARCHAR(255) NOT NULL,
  file_path VARCHAR(1000) NOT NULL,
  file_type VARCHAR(20) NOT NULL,
  file_size BIGINT NOT NULL DEFAULT 0,
  chunk_count INT NOT NULL DEFAULT 0,
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  process_stage VARCHAR(30) DEFAULT 'UPLOADED',
  error_message VARCHAR(1000),
  source_url VARCHAR(1024),
  source_site VARCHAR(100),
  source_domain VARCHAR(255),
  category VARCHAR(50),
  published_at DATE,
  crawled_at TIMESTAMP,
  source_updated_at TIMESTAMP,
  review_status VARCHAR(20),
  validity_status VARCHAR(20),
  create_user_id BIGINT NOT NULL,
  deleted TINYINT NOT NULL DEFAULT 0,
  create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE qa_conversation (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  title VARCHAR(200) NOT NULL DEFAULT '新会话',
  create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0
);

CREATE TABLE qa_record (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  question CLOB NOT NULL,
  answer CLOB,
  source_docs CLOB,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  model VARCHAR(50),
  top_k INT NOT NULL DEFAULT 5,
  score_threshold DOUBLE PRECISION NOT NULL DEFAULT 0.70,
  latency_ms INT,
  error_message VARCHAR(500),
  create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_user_role_status ON sys_user(role, status);
CREATE INDEX idx_doc_status ON kb_document(status);
CREATE INDEX idx_conv_user ON qa_conversation(user_id, deleted);
CREATE INDEX idx_record_conv_user ON qa_record(conversation_id, user_id, deleted);
