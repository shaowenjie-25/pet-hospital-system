-- ============================================================
-- 宠康 PawCare 宠物医院管理系统 · MySQL 8 建表脚本
-- 与 backend/src/main/java/com/pawcare/domain 下的 JPA 实体一一对应
-- 字符集 utf8mb4，引擎 InnoDB
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_user (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  username   VARCHAR(40)  NOT NULL COMMENT '登录账号',
  password   VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
  nickname   VARCHAR(40)  NOT NULL COMMENT '昵称',
  phone      VARCHAR(20)  NULL COMMENT '手机号',
  role       VARCHAR(16)  NOT NULL COMMENT 'OWNER/VET/ADMIN',
  status     INT          NOT NULL DEFAULT 1 COMMENT '1 正常 0 禁用',
  token_version INT       NOT NULL DEFAULT 0 COMMENT '令牌版本，改密/禁用后自增使旧 JWT 失效',
  avatar     VARCHAR(200) NULL,
  created_at DATETIME     NULL,
  updated_at DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '账号';

CREATE TABLE IF NOT EXISTS pet (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  owner_id   BIGINT      NOT NULL COMMENT '主人 ID',
  name       VARCHAR(40) NOT NULL,
  species    VARCHAR(16) NOT NULL COMMENT 'DOG/CAT/RABBIT/BIRD/OTHER',
  breed      VARCHAR(40) NULL,
  gender     VARCHAR(4)  NULL COMMENT 'M/F/U',
  birthday   DATE        NULL,
  weight_kg  DECIMAL(6, 2) NULL,
  sterilized BIT         NULL,
  allergy    VARCHAR(200) NULL,
  note       VARCHAR(300) NULL,
  avatar     VARCHAR(200) NULL,
  status     INT         NOT NULL DEFAULT 1,
  created_at DATETIME    NULL,
  updated_at DATETIME    NULL,
  PRIMARY KEY (id),
  KEY idx_pet_owner (owner_id),
  KEY idx_pet_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '宠物档案';

CREATE TABLE IF NOT EXISTS department (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  name        VARCHAR(40) NOT NULL,
  code        VARCHAR(20) NOT NULL COMMENT '科室编码',
  description VARCHAR(200) NULL,
  icon        VARCHAR(40) NULL,
  sort_no     INT         NOT NULL DEFAULT 0,
  status      INT         NOT NULL DEFAULT 1,
  created_at  DATETIME    NULL,
  updated_at  DATETIME    NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_dept_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '科室';

CREATE TABLE IF NOT EXISTS vet (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  user_id      BIGINT       NOT NULL COMMENT '关联账号',
  dept_id      BIGINT       NOT NULL,
  title        VARCHAR(40)  NULL COMMENT '职称',
  specialty    VARCHAR(200) NULL COMMENT '擅长方向',
  intro        VARCHAR(1000) NULL,
  consult_fee  DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '诊费',
  daily_quota  INT          NOT NULL DEFAULT 16,
  status       INT          NOT NULL DEFAULT 1,
  created_at   DATETIME     NULL,
  updated_at   DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_vet_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '医生';

CREATE TABLE IF NOT EXISTS vet_schedule (
  id         BIGINT     NOT NULL AUTO_INCREMENT,
  vet_id     BIGINT     NOT NULL,
  work_date  DATE       NOT NULL,
  period     VARCHAR(4) NOT NULL COMMENT 'AM/PM',
  capacity   INT        NOT NULL DEFAULT 8,
  booked     INT        NOT NULL DEFAULT 0,
  status     INT        NOT NULL DEFAULT 1 COMMENT '1 开放 0 停诊',
  created_at DATETIME   NULL,
  updated_at DATETIME   NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_schedule_slot (vet_id, work_date, period),
  KEY idx_schedule_date (work_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '排班与号源';

CREATE TABLE IF NOT EXISTS appointment (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  appt_no       VARCHAR(32)   NOT NULL COMMENT '预约号',
  owner_id      BIGINT        NOT NULL,
  pet_id        BIGINT        NOT NULL,
  vet_id        BIGINT        NOT NULL,
  dept_id       BIGINT        NOT NULL,
  schedule_id   BIGINT        NOT NULL,
  work_date     DATE          NOT NULL,
  period        VARCHAR(4)    NOT NULL,
  queue_no      INT           NOT NULL COMMENT '取号',
  symptom       VARCHAR(500)  NULL,
  status        VARCHAR(16)   NOT NULL COMMENT 'BOOKED/CHECKED_IN/IN_CONSULT/FINISHED/CANCELLED/NO_SHOW',
  fee           DECIMAL(10, 2) NULL COMMENT '诊费快照',
  source        VARCHAR(16)   NULL,
  checked_in_at DATETIME      NULL,
  started_at    DATETIME      NULL,
  finished_at   DATETIME      NULL,
  cancelled_at  DATETIME      NULL,
  cancel_reason VARCHAR(200)  NULL,
  created_at    DATETIME      NULL,
  updated_at    DATETIME      NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_appt_no (appt_no),
  KEY idx_appt_owner (owner_id),
  KEY idx_appt_vet_date (vet_id, work_date),
  KEY idx_appt_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '预约';

CREATE TABLE IF NOT EXISTS appointment_log (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  appointment_id BIGINT      NOT NULL,
  from_status    VARCHAR(16) NULL,
  to_status      VARCHAR(16) NOT NULL,
  operator_id    BIGINT      NULL,
  operator_role  VARCHAR(16) NULL,
  remark         VARCHAR(200) NULL,
  created_at     DATETIME    NULL,
  updated_at     DATETIME    NULL,
  PRIMARY KEY (id),
  KEY idx_appt_log (appointment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '预约状态日志';

CREATE TABLE IF NOT EXISTS medical_record (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  appointment_id  BIGINT       NOT NULL,
  pet_id          BIGINT       NOT NULL,
  vet_id          BIGINT       NOT NULL,
  owner_id        BIGINT       NOT NULL,
  chief_complaint VARCHAR(500) NULL,
  temperature     DECIMAL(4, 1) NULL,
  weight_kg       DECIMAL(6, 2) NULL,
  diagnosis       VARCHAR(500) NULL,
  treatment       VARCHAR(500) NULL,
  advice          VARCHAR(500) NULL,
  follow_up_date  DATE         NULL,
  created_at      DATETIME     NULL,
  updated_at      DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_record_appt (appointment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '电子病历';

CREATE TABLE IF NOT EXISTS prescription (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  record_id      BIGINT        NOT NULL,
  appointment_id BIGINT        NOT NULL,
  pet_id         BIGINT        NOT NULL,
  vet_id         BIGINT        NOT NULL,
  total_amount   DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  status         VARCHAR(16)   NOT NULL DEFAULT 'DISPENSED',
  created_at     DATETIME      NULL,
  updated_at     DATETIME      NULL,
  PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '处方';

CREATE TABLE IF NOT EXISTS prescription_item (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  prescription_id BIGINT        NOT NULL,
  medicine_id     BIGINT        NOT NULL,
  medicine_name   VARCHAR(60)   NOT NULL COMMENT '药品名称快照',
  spec            VARCHAR(60)   NULL,
  unit            VARCHAR(10)   NULL,
  qty             INT           NOT NULL,
  unit_price      DECIMAL(10, 2) NOT NULL,
  amount          DECIMAL(10, 2) NOT NULL,
  dosage          VARCHAR(100)  NULL,
  days            INT           NULL,
  created_at      DATETIME      NULL,
  updated_at      DATETIME      NULL,
  PRIMARY KEY (id),
  KEY idx_rx_item (prescription_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '处方明细';

CREATE TABLE IF NOT EXISTS medicine (
  id           BIGINT        NOT NULL AUTO_INCREMENT,
  name         VARCHAR(60)   NOT NULL,
  code         VARCHAR(30)   NOT NULL,
  category     VARCHAR(30)   NULL,
  spec         VARCHAR(60)   NULL,
  unit         VARCHAR(10)   NULL,
  price        DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  stock        INT           NOT NULL DEFAULT 0,
  warn_stock   INT           NOT NULL DEFAULT 10 COMMENT '预警线',
  manufacturer VARCHAR(60)   NULL,
  status       INT           NOT NULL DEFAULT 1,
  created_at   DATETIME      NULL,
  updated_at   DATETIME      NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_medicine_code (code),
  KEY idx_medicine_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '药品与库存';

CREATE TABLE IF NOT EXISTS bill (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  bill_no        VARCHAR(32)   NOT NULL,
  appointment_id BIGINT        NOT NULL,
  owner_id       BIGINT        NOT NULL,
  pet_id         BIGINT        NOT NULL,
  vet_id         BIGINT        NULL,
  consult_fee    DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  medicine_fee   DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  other_fee      DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  total_amount   DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
  status         VARCHAR(16)   NOT NULL DEFAULT 'UNPAID',
  pay_method     VARCHAR(16)   NULL,
  paid_at        DATETIME      NULL,
  remark         VARCHAR(200)  NULL,
  created_at     DATETIME      NULL,
  updated_at     DATETIME      NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_bill_no (bill_no),
  UNIQUE KEY uk_bill_appt (appointment_id),
  KEY idx_bill_owner (owner_id),
  KEY idx_bill_status_paid (status, paid_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '账单';

CREATE TABLE IF NOT EXISTS message (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  user_id    BIGINT       NOT NULL,
  type       VARCHAR(16)  NOT NULL COMMENT 'APPOINTMENT/BILL/SYSTEM',
  title      VARCHAR(60)  NOT NULL,
  content    VARCHAR(500) NOT NULL,
  biz_type   VARCHAR(16)  NULL,
  biz_id     BIGINT       NULL,
  is_read    BIT          NOT NULL DEFAULT 0,
  created_at DATETIME     NULL,
  updated_at DATETIME     NULL,
  PRIMARY KEY (id),
  KEY idx_msg_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '站内信';

CREATE TABLE IF NOT EXISTS notice (
  id         BIGINT        NOT NULL AUTO_INCREMENT,
  title      VARCHAR(80)   NOT NULL,
  content    VARCHAR(1000) NOT NULL,
  type       VARCHAR(16)   NULL COMMENT 'HEALTH/ACTIVITY/SYSTEM',
  status     INT           NOT NULL DEFAULT 1,
  created_at DATETIME      NULL,
  updated_at DATETIME      NULL,
  PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '公告';

-- 说明：
-- 1. 应用启动时会通过 Hibernate 的 ddl-auto=update 自动补建缺失的表，本脚本用于
--    需要提前建表、审计 DDL 或迁移到 MySQL 的场景。
-- 2. 演示数据由 DataInitializer 在首次启动时写入，无需手工 INSERT。
-- 3. 生产环境建议将 character_set_server 与 collation 统一为 utf8mb4 / utf8mb4_0900_ai_ci。
