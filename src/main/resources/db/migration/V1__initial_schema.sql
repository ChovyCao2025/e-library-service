CREATE TABLE category (
  category_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  name VARCHAR(50) NOT NULL,
  parent_id BIGINT UNSIGNED NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE book (
  book_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  isbn VARCHAR(20) NULL,
  title VARCHAR(200) NOT NULL,
  subtitle VARCHAR(200) NULL,
  authors JSON NOT NULL,
  publisher VARCHAR(100) NULL,
  category_id BIGINT UNSIGNED NOT NULL,
  language VARCHAR(10) NOT NULL,
  description TEXT NULL,
  cover_url VARCHAR(500) NULL,
  published_date DATE NULL,
  format VARCHAR(10) NOT NULL,
  status VARCHAR(10) NOT NULL,
  version BIGINT NOT NULL DEFAULT 1,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  UNIQUE KEY uk_book_isbn (isbn),
  KEY idx_book_category_status (category_id, status, book_id),
  KEY idx_book_status_id (status, book_id),
  KEY idx_book_title_status_id (title, status, book_id),
  CONSTRAINT ck_book_status CHECK (status IN ('DRAFT','PUBLISHED','OFFLINE')),
  CONSTRAINT ck_book_format CHECK (format IN ('EBOOK','JOURNAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE members (
  member_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  status VARCHAR(10) NOT NULL,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  KEY idx_member_status (status, member_id),
  CONSTRAINT ck_member_status CHECK (status IN ('ACTIVE','SUSPENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE lending_capacity (
  book_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  capacity_type VARCHAR(10) NOT NULL,
  licensed_seats INT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  updated_at DATETIME(3) NOT NULL,
  CONSTRAINT ck_capacity_type CHECK (capacity_type IN ('LIMITED','UNLIMITED')),
  CONSTRAINT ck_capacity_value CHECK (
    (capacity_type = 'LIMITED' AND licensed_seats BETWEEN 0 AND 100000)
    OR (capacity_type = 'UNLIMITED' AND licensed_seats IS NULL)
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE borrow_request (
  request_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  idem_key VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  book_id BIGINT UNSIGNED NOT NULL,
  created_at DATETIME(3) NOT NULL,
  UNIQUE KEY uk_request_user_idem (user_id, idem_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE loan (
  loan_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  request_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  book_id BIGINT UNSIGNED NOT NULL,
  status VARCHAR(10) NOT NULL,
  active_key TINYINT GENERATED ALWAYS AS (CASE WHEN status = 'BORROWED' THEN 1 ELSE NULL END) STORED,
  borrowed_at DATETIME(3) NOT NULL,
  due_at DATETIME(3) NOT NULL,
  closed_at DATETIME(3) NULL,
  return_reason VARCHAR(10) NULL,
  policy_version VARCHAR(32) NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(3) NOT NULL,
  updated_at DATETIME(3) NOT NULL,
  UNIQUE KEY uk_loan_request (request_id),
  UNIQUE KEY uk_user_book_active (user_id, book_id, active_key),
  KEY idx_user_status_id (user_id, status, loan_id),
  KEY idx_book_active (book_id, active_key, loan_id),
  KEY idx_status_due (status, due_at, loan_id),
  CONSTRAINT ck_loan_status CHECK (status IN ('BORROWED','RETURNED','EXPIRED')),
  CONSTRAINT ck_loan_dates CHECK (due_at > borrowed_at),
  CONSTRAINT ck_loan_close CHECK (
    (status = 'BORROWED' AND closed_at IS NULL AND return_reason IS NULL)
    OR (status = 'RETURNED' AND closed_at IS NOT NULL AND return_reason = 'MANUAL')
    OR (status = 'EXPIRED' AND closed_at IS NOT NULL AND return_reason = 'EXPIRED')
  )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE outbox_event (
  id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
  aggregate_type VARCHAR(30) NOT NULL,
  aggregate_id BIGINT UNSIGNED NOT NULL,
  event_type VARCHAR(50) NOT NULL,
  aggregate_version BIGINT NOT NULL,
  payload JSON NOT NULL,
  status VARCHAR(12) NOT NULL DEFAULT 'NEW',
  owner_token VARCHAR(80) NULL,
  lease_until DATETIME(3) NULL,
  next_attempt_at DATETIME(3) NOT NULL,
  attempts INT NOT NULL DEFAULT 0,
  created_at DATETIME(3) NOT NULL,
  sent_at DATETIME(3) NULL,
  last_error VARCHAR(1000) NULL,
  KEY idx_outbox_ready (status, next_attempt_at, id),
  KEY idx_outbox_lease (status, lease_until, id),
  CONSTRAINT ck_outbox_aggregate_type CHECK (aggregate_type IN ('Book','Loan','LendingCapacity')),
  CONSTRAINT ck_outbox_event_type CHECK (event_type IN (
    'BookCreated','BookUpdated','BookPublished','BookOfflined',
    'BookBorrowed','BookReturned','LoanExpired','CapacityChanged'
  )),
  CONSTRAINT ck_outbox_status CHECK (status IN ('NEW','CLAIMED','SENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO category(category_id, name, parent_id) VALUES
  (1, 'Computer Science', 0),
  (2, 'Literature', 0),
  (3, 'Business', 0);

INSERT INTO book(book_id, isbn, title, subtitle, authors, publisher, category_id, language, description, cover_url, published_date, format, status, version, created_at, updated_at)
WITH RECURSIVE seq(n) AS (
  SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 100
)
SELECT 1000000 + n,
       CONCAT('9780000', LPAD(n, 6, '0')),
       CONCAT('E-Library Demo Book ', n),
       NULL,
       JSON_ARRAY(CONCAT('Author ', ((n - 1) MOD 10) + 1)),
       'E-Library Press',
       ((n - 1) MOD 3) + 1,
       IF(n MOD 4 = 0, 'zh-CN', 'en'),
       CONCAT('Seeded catalog item ', n, ' for local development and query tests.'),
       NULL,
       DATE_ADD('2020-01-01', INTERVAL n DAY),
       IF(n MOD 8 = 0, 'JOURNAL', 'EBOOK'),
       'PUBLISHED', 1, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)
FROM seq;

INSERT INTO lending_capacity(book_id, capacity_type, licensed_seats, version, updated_at)
SELECT book_id,
       CASE WHEN format = 'JOURNAL' THEN 'UNLIMITED' ELSE 'LIMITED' END,
       CASE WHEN format = 'JOURNAL' THEN NULL ELSE 5 END,
       0,
       UTC_TIMESTAMP(3)
FROM book;

INSERT INTO book(book_id, isbn, title, subtitle, authors, publisher, category_id, language, description, cover_url, published_date, format, status, version, created_at, updated_at)
VALUES (2000001, '9780000999999', 'Hotspot Lending Demo', 'Concurrency test title', JSON_ARRAY('E-Library Team'), 'E-Library Press', 1, 'en', 'A single-seat title for contention and idempotency tests.', NULL, '2026-01-01', 'EBOOK', 'PUBLISHED', 1, UTC_TIMESTAMP(3), UTC_TIMESTAMP(3));

INSERT INTO lending_capacity(book_id, capacity_type, licensed_seats, version, updated_at)
VALUES (2000001, 'LIMITED', 1, 0, UTC_TIMESTAMP(3));

INSERT INTO members(member_id, name, status, created_at, updated_at) VALUES
  (10001, 'Demo Member', 'ACTIVE', UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)),
  (10002, 'Demo Administrator', 'ACTIVE', UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)),
  (10003, 'Suspended Member', 'SUSPENDED', UTC_TIMESTAMP(3), UTC_TIMESTAMP(3));

INSERT INTO members(member_id, name, status, created_at, updated_at)
WITH RECURSIVE seq(n) AS (
  SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 20
)
SELECT 50000 + n, CONCAT('Load Member ', n), 'ACTIVE', UTC_TIMESTAMP(3), UTC_TIMESTAMP(3)
FROM seq;
