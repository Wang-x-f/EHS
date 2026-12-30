-- EHS 一体化管理平台 · 数据库结构（H2 MySQL 模式 / 可平滑迁移 MySQL 8）
CREATE TABLE IF NOT EXISTS sys_tenant (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(64) NOT NULL,
  name VARCHAR(128) NOT NULL,
  short_name VARCHAR(64),
  contact VARCHAR(64),
  phone VARCHAR(32),
  expire_date VARCHAR(20),
  status VARCHAR(32) DEFAULT '正常',
  quota_users INT DEFAULT 500,
  quota_storage_mb INT DEFAULT 10240,
  quota_ai_credit INT DEFAULT 100000,
  module_codes LONGTEXT,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_role (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(64) NOT NULL,
  name VARCHAR(64) NOT NULL,
  data_scope VARCHAR(32) DEFAULT 'ALL',
  permissions LONGTEXT,
  description VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS sys_user (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  username VARCHAR(64) NOT NULL,
  password VARCHAR(128) NOT NULL,
  real_name VARCHAR(64) NOT NULL,
  phone VARCHAR(32),
  id_card VARCHAR(64),
  role_code VARCHAR(64) NOT NULL,
  group_id BIGINT,
  group_name VARCHAR(128),
  position VARCHAR(64),
  status VARCHAR(32) DEFAULT '在职',
  activated INT DEFAULT 1,
  must_change_pwd INT DEFAULT 0,
  first_login_at TIMESTAMP,
  last_login_at TIMESTAMP,
  member_view INT DEFAULT 0,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted INT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_org_group (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  parent_id BIGINT DEFAULT 0,
  name VARCHAR(128) NOT NULL,
  color VARCHAR(32) DEFAULT '#165DFF',
  sort_no INT DEFAULT 0,
  leader_name VARCHAR(64),
  menu_codes LONGTEXT,
  deleted INT DEFAULT 0,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_dict (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  dict_type VARCHAR(64) NOT NULL,
  code VARCHAR(64) NOT NULL,
  label VARCHAR(128) NOT NULL,
  color VARCHAR(32),
  sort_no INT DEFAULT 0,
  extra_json LONGTEXT
);

CREATE TABLE IF NOT EXISTS biz_record (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  module VARCHAR(64) NOT NULL,
  code VARCHAR(64),
  title VARCHAR(512) NOT NULL,
  status VARCHAR(64) DEFAULT '待处理',
  level VARCHAR(64),
  group_id BIGINT,
  group_name VARCHAR(128),
  owner VARCHAR(128),
  owner_id BIGINT,
  area VARCHAR(128),
  location VARCHAR(255),
  source VARCHAR(64),
  tags VARCHAR(255),
  due_date VARCHAR(32),
  completed_at VARCHAR(32),
  overdue INT DEFAULT 0,
  created_by VARCHAR(64),
  created_by_name VARCHAR(64),
  payload_json LONGTEXT,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted INT DEFAULT 0,
  INDEX idx_record_module (module, tenant_id, status),
  INDEX idx_record_code (code)
);

CREATE TABLE IF NOT EXISTS record_event (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  record_id BIGINT NOT NULL,
  module VARCHAR(64),
  action VARCHAR(64),
  from_status VARCHAR(64),
  to_status VARCHAR(64),
  operator_id BIGINT,
  operator_name VARCHAR(64),
  comment LONGTEXT,
  extra_json LONGTEXT,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_event_record (record_id)
);

CREATE TABLE IF NOT EXISTS sys_todo (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  title VARCHAR(255),
  module VARCHAR(64),
  record_id BIGINT,
  type VARCHAR(64),
  assignee_id BIGINT,
  assignee_name VARCHAR(64),
  status VARCHAR(32) DEFAULT '待处理',
  priority VARCHAR(32) DEFAULT '普通',
  due_date VARCHAR(32),
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted INT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_message (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  user_id BIGINT,
  title VARCHAR(255),
  content LONGTEXT,
  type VARCHAR(32) DEFAULT '站内消息',
  channel VARCHAR(32) DEFAULT '站内',
  read_flag INT DEFAULT 0,
  link VARCHAR(255),
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted INT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS sys_audit_log (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  operator_id BIGINT,
  operator_name VARCHAR(64),
  module VARCHAR(64),
  action VARCHAR(64),
  target VARCHAR(255),
  before_json LONGTEXT,
  after_json LONGTEXT,
  entry VARCHAR(64) DEFAULT '企业后台',
  ip VARCHAR(64),
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_export_job (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  module VARCHAR(64),
  file_name VARCHAR(255),
  format VARCHAR(16) DEFAULT 'xlsx',
  status VARCHAR(32) DEFAULT '生成中',
  progress INT DEFAULT 0,
  row_count INT DEFAULT 0,
  params LONGTEXT,
  file_url VARCHAR(512),
  created_by VARCHAR(64),
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  finish_time TIMESTAMP,
  expire_time TIMESTAMP
);

CREATE TABLE IF NOT EXISTS sys_schedule (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tenant_id BIGINT NOT NULL,
  title VARCHAR(255),
  category VARCHAR(32) DEFAULT '会议',
  start_at VARCHAR(32),
  end_at VARCHAR(32),
  owner VARCHAR(64),
  status VARCHAR(32) DEFAULT '未完成',
  remark LONGTEXT,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  deleted INT DEFAULT 0
);
