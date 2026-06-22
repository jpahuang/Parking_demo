-- =================================================================
-- AI Parking Induction Platform - MySQL 8.0 schema
-- 共用 traffic 库,新表加 p_ 前缀避免与 V1 冲突
-- =================================================================

USE traffic;

-- 共享表(直接复用 V1 的,不再建):user, backup_record, system_config, operation_log, algorithm_task
-- V1 表名:user, backup_record, system_config, operation_log, algorithm_task
-- 我们的实体 @TableName 也带 p_ 前缀,所以仍然建独立表

-- -----------------------------------------------------------------
-- 1. p_parking_lot  (新)
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_parking_lot;
CREATE TABLE p_parking_lot (
  id                BIGINT PRIMARY KEY AUTO_INCREMENT,
  code              VARCHAR(32)  NOT NULL UNIQUE,
  name              VARCHAR(128) NOT NULL,
  longitude         DECIMAL(11, 7),
  latitude          DECIMAL(10, 7),
  address           VARCHAR(255),
  district          VARCHAR(32),
  total_spaces      INT          NOT NULL DEFAULT 0,
  available_spaces  INT          NOT NULL DEFAULT 0,
  hourly_rate       DECIMAL(8, 2) NOT NULL DEFAULT 0,
  type              VARCHAR(16)  NOT NULL DEFAULT 'indoor',
  status            VARCHAR(16)  NOT NULL DEFAULT 'open',
  strategy_id       BIGINT,
  has_ev_charging   TINYINT      NOT NULL DEFAULT 0,
  description       TEXT,
  created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted           TINYINT      NOT NULL DEFAULT 0,
  INDEX idx_status (status),
  INDEX idx_district (district),
  INDEX idx_strategy (strategy_id)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------
-- 2. p_parking_lot_live_state
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_parking_lot_live_state;
CREATE TABLE p_parking_lot_live_state (
  parking_lot_id    BIGINT PRIMARY KEY,
  occupancy_pct     INT          NOT NULL DEFAULT 0,
  available_spaces  INT          NOT NULL DEFAULT 0,
  entry_vph         INT          NOT NULL DEFAULT 0,
  exit_vph          INT          NOT NULL DEFAULT 0,
  turnover_rate     DECIMAL(6, 2) NOT NULL DEFAULT 0,
  waiting_count     INT          NOT NULL DEFAULT 0,
  active_strategy   VARCHAR(32)  NOT NULL DEFAULT 'greedy',
  ws_latency_ms     INT          NOT NULL DEFAULT 0,
  updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- -----------------------------------------------------------------
-- 3. p_parking_lot_kpi
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_parking_lot_kpi;
CREATE TABLE p_parking_lot_kpi (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  parking_lot_id  BIGINT       NOT NULL,
  ts              DATETIME     NOT NULL,
  occupancy_pct   DECIMAL(5, 2) NOT NULL DEFAULT 0,
  turnover_rate   DECIMAL(6, 2) NOT NULL DEFAULT 0,
  avg_park_min    DECIMAL(6, 2) NOT NULL DEFAULT 0,
  induction_count INT          NOT NULL DEFAULT 0,
  wait_s          INT          NOT NULL DEFAULT 0,
  INDEX idx_lot_ts (parking_lot_id, ts)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------
-- 4. p_induction_strategy
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_induction_strategy;
CREATE TABLE p_induction_strategy (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  code            VARCHAR(32)  NOT NULL UNIQUE,
  name            VARCHAR(128) NOT NULL,
  type            VARCHAR(16)  NOT NULL DEFAULT 'greedy',
  max_walk_m      INT          NOT NULL DEFAULT 500,
  weight_config   TEXT,
  time_windows    TEXT,
  active          TINYINT      NOT NULL DEFAULT 1,
  description     TEXT,
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted         TINYINT      NOT NULL DEFAULT 0,
  INDEX idx_type (type),
  INDEX idx_active (active)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------
-- 5. p_algorithm_task
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_algorithm_task;
CREATE TABLE p_algorithm_task (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  code            VARCHAR(32)  NOT NULL UNIQUE,
  parking_lot_id  BIGINT,
  algorithm       VARCHAR(32)  NOT NULL,
  trigger_type    VARCHAR(16),
  trigger_by      VARCHAR(64),
  parameters      TEXT,
  result          TEXT,
  duration_ms     INT,
  status          VARCHAR(16)  NOT NULL DEFAULT 'pending',
  error_msg       TEXT,
  started_at      DATETIME,
  finished_at     DATETIME,
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_status (status),
  INDEX idx_lot (parking_lot_id),
  INDEX idx_algo (algorithm)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------
-- 6. p_operation_log
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_operation_log;
CREATE TABLE p_operation_log (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id      BIGINT,
  username     VARCHAR(64),
  target_type  VARCHAR(32),
  target_id    BIGINT,
  action       VARCHAR(64),
  detail       TEXT,
  ip_address   VARCHAR(45),
  user_agent   VARCHAR(255),
  level        VARCHAR(16)  NOT NULL DEFAULT 'INFO',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user (username),
  INDEX idx_action (action),
  INDEX idx_level (level),
  INDEX idx_created (created_at)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------
-- 7. p_backup_record
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_backup_record;
CREATE TABLE p_backup_record (
  id            BIGINT PRIMARY KEY AUTO_INCREMENT,
  code          VARCHAR(64)  NOT NULL UNIQUE,
  type          VARCHAR(16)  NOT NULL DEFAULT 'manual',
  target        VARCHAR(16)  NOT NULL,
  path          VARCHAR(512) NOT NULL,
  size_bytes    BIGINT,
  note          VARCHAR(255),
  operator      VARCHAR(64),
  status        VARCHAR(16)  NOT NULL DEFAULT 'running',
  error_message TEXT,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_target (target),
  INDEX idx_status (status)
) ENGINE=InnoDB;

-- -----------------------------------------------------------------
-- 8. p_system_config
-- -----------------------------------------------------------------
DROP TABLE IF EXISTS p_system_config;
CREATE TABLE p_system_config (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  config_key   VARCHAR(64)  NOT NULL UNIQUE,
  config_value TEXT,
  description  VARCHAR(255),
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;
