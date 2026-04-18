SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS badminton_booking
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE badminton_booking;

CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(50) NOT NULL COMMENT '登录账号',
    password VARCHAR(100) NOT NULL COMMENT '登录密码',
    real_name VARCHAR(50) NOT NULL COMMENT '真实姓名',
    role VARCHAR(20) NOT NULL COMMENT '角色：STUDENT/ADMIN',
    student_no VARCHAR(30) DEFAULT NULL COMMENT '学号',
    phone VARCHAR(20) DEFAULT NULL COMMENT '手机号',
    email VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_sys_user_username (username),
    UNIQUE KEY uk_sys_user_student_no (student_no),
    UNIQUE KEY uk_sys_user_phone (phone),
    UNIQUE KEY uk_sys_user_email (email),
    KEY idx_user_role_status (role, status)
) COMMENT='系统用户表';

CREATE TABLE IF NOT EXISTS court (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '场地ID',
    court_no VARCHAR(30) NOT NULL COMMENT '场地编号',
    court_name VARCHAR(50) NOT NULL COMMENT '场地名称',
    court_type VARCHAR(30) NOT NULL DEFAULT 'BADMINTON' COMMENT '场地类型',
    location VARCHAR(100) DEFAULT NULL COMMENT '场地位置',
    open_status TINYINT NOT NULL DEFAULT 1 COMMENT '开放状态：1开放 0关闭',
    description VARCHAR(255) DEFAULT NULL COMMENT '备注',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_court_no (court_no),
    KEY idx_court_open_status (open_status)
) COMMENT='羽毛球场地表';

CREATE TABLE IF NOT EXISTS booking_order (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '预约ID',
    booking_no VARCHAR(50) NOT NULL COMMENT '预约编号',
    user_id BIGINT NOT NULL COMMENT '预约用户ID',
    court_id BIGINT NOT NULL COMMENT '场地ID',
    booking_date DATE NOT NULL COMMENT '预约日期',
    start_time TIME NOT NULL COMMENT '开始时间',
    end_time TIME NOT NULL COMMENT '结束时间',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/APPROVED/REJECTED/CANCELLED',
    audit_remark VARCHAR(255) DEFAULT NULL COMMENT '审核备注',
    check_in_status VARCHAR(20) NOT NULL DEFAULT 'NOT_CHECKED_IN' COMMENT '签到状态：NOT_CHECKED_IN/CHECKED_IN/NO_SHOW',
    check_in_time DATETIME DEFAULT NULL COMMENT '签到时间',
    ai_risk_score DECIMAL(5,2) DEFAULT NULL COMMENT 'AI风险分',
    ai_risk_tags VARCHAR(255) DEFAULT NULL COMMENT 'AI风险标签',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_booking_no (booking_no),
    KEY idx_booking_student_query (user_id, status, booking_date, created_at),
    KEY idx_booking_admin_query (status, booking_date, court_id, created_at),
    KEY idx_booking_court_conflict (court_id, booking_date, status, start_time, end_time),
    KEY idx_booking_attendance (check_in_status, booking_date, updated_at),
    KEY idx_booking_date_range (booking_date, user_id, start_time),
    CONSTRAINT fk_booking_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_booking_court FOREIGN KEY (court_id) REFERENCES court(id)
) COMMENT='预约订单表';

CREATE TABLE IF NOT EXISTS booking_notice (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '通知ID',
    user_id BIGINT NOT NULL COMMENT '接收用户ID',
    booking_id BIGINT NOT NULL COMMENT '预约ID',
    notice_title VARCHAR(100) NOT NULL COMMENT '通知标题',
    notice_content VARCHAR(255) NOT NULL COMMENT '通知内容',
    is_read TINYINT NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    KEY idx_notice_user_read (user_id, is_read, created_at),
    CONSTRAINT fk_notice_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_notice_booking FOREIGN KEY (booking_id) REFERENCES booking_order(id)
) COMMENT='预约结果通知表';

INSERT INTO sys_user (username, password, real_name, role, student_no, phone, email, status)
VALUES
('admin', 'admin123', '校园体育中心管理员', 'ADMIN', NULL, '13800000000', 'admin@campus.edu.cn', 1),
('student01', '123456', '陈一凡', 'STUDENT', '202221010118', '13679446459', 'student01@campus.edu.cn', 1),
('student02', '123456', '李梦琪', 'STUDENT', '202221010136', '13918880002', 'student02@campus.edu.cn', 1),
('student03', '123456', '王泽恺', 'STUDENT', '202321020214', '13918880003', 'student03@campus.edu.cn', 1),
('student04', '123456', '赵欣然', 'STUDENT', '202321010305', '13918880004', 'student04@campus.edu.cn', 1)
ON DUPLICATE KEY UPDATE
password = VALUES(password),
real_name = VALUES(real_name),
role = VALUES(role),
student_no = VALUES(student_no),
phone = VALUES(phone),
email = VALUES(email),
status = VALUES(status);

INSERT INTO court (court_no, court_name, court_type, location, open_status, description)
VALUES
('A01', '主馆一号场', 'BADMINTON', '东校区体育馆一层东侧', 1, '标准比赛场地，靠近东门入口'),
('A02', '主馆二号场', 'BADMINTON', '东校区体育馆一层中区', 1, '晚高峰开放给学生预约'),
('A03', '主馆三号场', 'BADMINTON', '东校区体育馆一层西侧', 1, '靠近看台，适合双打训练'),
('A04', '主馆四号场', 'BADMINTON', '东校区体育馆一层东侧', 1, '适合单打训练'),
('A05', '主馆五号场', 'BADMINTON', '东校区体育馆一层中区', 1, '标准学生练习场地'),
('A06', '主馆六号场', 'BADMINTON', '东校区体育馆一层西侧', 1, '临近器材室，便于借用球拍'),
('A07', '主馆七号场', 'BADMINTON', '东校区体育馆一层东侧', 1, '晚间照明条件较好'),
('A08', '主馆八号场', 'BADMINTON', '东校区体育馆一层中区', 1, '适合双打对抗'),
('B01', '副馆一号场', 'BADMINTON', '东校区体育馆二层北侧', 1, '工作日晚间开放'),
('B02', '副馆二号场', 'BADMINTON', '东校区体育馆二层南侧', 1, '适合社团活动与日常练习'),
('B03', '副馆三号场', 'BADMINTON', '东校区体育馆二层北侧', 1, '适合周末自由练习'),
('B04', '副馆四号场', 'BADMINTON', '东校区体育馆二层中区', 1, '馆内人流较少，适合教学训练'),
('B05', '副馆五号场', 'BADMINTON', '东校区体育馆二层南侧', 1, '工作日中午开放'),
('B06', '副馆六号场', 'BADMINTON', '东校区体育馆二层中区', 1, '可用于班级活动预约'),
('C01', '南区风雨馆一号场', 'BADMINTON', '南区综合体育馆一层', 0, '本周地胶养护，暂时停用'),
('C02', '南区风雨馆二号场', 'BADMINTON', '南区综合体育馆一层', 1, '雨天优先开放的备用场地'),
('C03', '南区风雨馆三号场', 'BADMINTON', '南区综合体育馆二层', 1, '适合晚间训练预约'),
('C04', '南区风雨馆四号场', 'BADMINTON', '南区综合体育馆二层', 1, '适合双打训练与社团使用'),
('D01', '北区训练馆一号场', 'BADMINTON', '北区训练馆一层', 1, '面向院队与学生错峰开放'),
('D02', '北区训练馆二号场', 'BADMINTON', '北区训练馆二层', 1, '适合清晨训练与周末预约')
ON DUPLICATE KEY UPDATE
court_name = VALUES(court_name),
court_type = VALUES(court_type),
location = VALUES(location),
open_status = VALUES(open_status),
description = VALUES(description);

DELETE bn
FROM booking_notice bn
INNER JOIN booking_order bo ON bn.booking_id = bo.id
WHERE bo.booking_no LIKE 'DEMO-%' OR bo.booking_no LIKE 'BULK-%';

DELETE FROM booking_order
WHERE booking_no LIKE 'DEMO-%' OR booking_no LIKE 'BULK-%';

DELETE FROM sys_user
WHERE username LIKE 'bulk_student_%';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-001', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '18:00:00', '19:00:00',
       'APPROVED', '体育中心审核通过，请提前10分钟到场', 'NOT_CHECKED_IN', NULL, 18.50, '高峰时段'
FROM sys_user u, court c
WHERE u.username = 'student01' AND c.court_no = 'A01';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-002', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '19:00:00', '20:00:00',
       'APPROVED', '审核通过，请携带校园卡入馆', 'NOT_CHECKED_IN', NULL, 21.00, '晚间热门'
FROM sys_user u, court c
WHERE u.username = 'student02' AND c.court_no = 'A02';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-003', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '20:00:00', '21:00:00',
       'PENDING', '等待管理员审核', 'NOT_CHECKED_IN', NULL, 33.00, '待复核'
FROM sys_user u, court c
WHERE u.username = 'student03' AND c.court_no = 'A03';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-004', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '14:00:00', '15:00:00',
       'APPROVED', '周末时段已保留，请准时入场', 'NOT_CHECKED_IN', NULL, 16.00, ''
FROM sys_user u, court c
WHERE u.username = 'student04' AND c.court_no = 'B01';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-005', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '18:00:00', '19:00:00',
       'REJECTED', '与院队训练时段冲突，请改约其他时段', 'NOT_CHECKED_IN', NULL, 44.50, '冲突风险'
FROM sys_user u, court c
WHERE u.username = 'student02' AND c.court_no = 'B02';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-006', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '07:00:00', '08:00:00',
       'APPROVED', '晨练时段审核通过', 'NOT_CHECKED_IN', NULL, 12.00, ''
FROM sys_user u, court c
WHERE u.username = 'student01' AND c.court_no = 'A02';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-007', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '16:00:00', '17:00:00',
       'CANCELLED', '用户主动取消预约', 'NOT_CHECKED_IN', NULL, 28.00, '取消记录'
FROM sys_user u, court c
WHERE u.username = 'student03' AND c.court_no = 'B01';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-008', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 4 DAY), '19:00:00', '20:00:00',
       'APPROVED', '审核通过，注意闭馆时间', 'NOT_CHECKED_IN', NULL, 25.00, '晚间热门'
FROM sys_user u, court c
WHERE u.username = 'student04' AND c.court_no = 'A01';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-009', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 4 DAY), '20:00:00', '21:00:00',
       'PENDING', '高峰时段待复核', 'NOT_CHECKED_IN', NULL, 36.50, '待复核'
FROM sys_user u, court c
WHERE u.username = 'student01' AND c.court_no = 'B02';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-010', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 5 DAY), '17:00:00', '18:00:00',
       'APPROVED', '审核通过，请按预约时间使用场地', 'NOT_CHECKED_IN', NULL, 19.00, ''
FROM sys_user u, court c
WHERE u.username = 'student02' AND c.court_no = 'A03';

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT 'DEMO-011', u.id, c.id, DATE_ADD(CURDATE(), INTERVAL 5 DAY), '18:00:00', '19:00:00',
       'REJECTED', '场地处于维护状态，暂不支持预约', 'NOT_CHECKED_IN', NULL, 48.00, '场地关闭'
FROM sys_user u, court c
WHERE u.username = 'student04' AND c.court_no = 'C01';

INSERT INTO booking_notice (user_id, booking_id, notice_title, notice_content, is_read)
SELECT bo.user_id, bo.id, '预约审核通过',
       CONCAT('您在 ', bo.booking_date, ' ', TIME_FORMAT(bo.start_time, '%H:%i'), '-', TIME_FORMAT(bo.end_time, '%H:%i'), ' 的预约已通过审核。'),
       0
FROM booking_order bo
WHERE bo.booking_no IN ('DEMO-001', 'DEMO-002', 'DEMO-004', 'DEMO-006', 'DEMO-008', 'DEMO-010');

INSERT INTO booking_notice (user_id, booking_id, notice_title, notice_content, is_read)
SELECT bo.user_id, bo.id, '预约审核未通过',
       CONCAT('您在 ', bo.booking_date, ' ', TIME_FORMAT(bo.start_time, '%H:%i'), '-', TIME_FORMAT(bo.end_time, '%H:%i'), ' 的预约未通过审核：', bo.audit_remark),
       0
FROM booking_order bo
WHERE bo.booking_no IN ('DEMO-005', 'DEMO-011');

INSERT INTO booking_notice (user_id, booking_id, notice_title, notice_content, is_read)
SELECT bo.user_id, bo.id, '预约已取消',
       CONCAT('您已取消 ', bo.booking_date, ' ', TIME_FORMAT(bo.start_time, '%H:%i'), '-', TIME_FORMAT(bo.end_time, '%H:%i'), ' 的预约记录。'),
       1
FROM booking_order bo
WHERE bo.booking_no = 'DEMO-007';

INSERT INTO booking_notice (user_id, booking_id, notice_title, notice_content, is_read)
SELECT bo.user_id, bo.id, '场馆服务提醒',
       '晚高峰时段预约较为集中，如需改签请至少提前2小时操作。',
       0
FROM booking_order bo
WHERE bo.booking_no IN ('DEMO-003', 'DEMO-009');

DROP TEMPORARY TABLE IF EXISTS tmp_seq_200;
CREATE TEMPORARY TABLE tmp_seq_200 AS
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 200
)
SELECT n FROM seq;

DROP TEMPORARY TABLE IF EXISTS tmp_bulk_users;
CREATE TEMPORARY TABLE tmp_bulk_users AS
SELECT
    n,
    CONCAT('bulk_student_', LOWER(HEX(CRC32(CONCAT('user-', n)))), '_', LPAD(n, 3, '0')) AS username,
    CONCAT('P@', LPAD(MOD(n * 7919 + 137, 1000000), 6, '0'), SUBSTRING(MD5(CONCAT('pwd-', n)), 1, 2)) AS password,
    CONCAT(
        ELT(MOD(n, 18) + 1, '赵', '钱', '孙', '李', '周', '吴', '郑', '王', '冯', '陈', '褚', '卫', '蒋', '沈', '韩', '杨', '朱', '秦'),
        ELT(MOD(n * 3, 20) + 1, '晨', '浩', '宇', '欣', '雅', '博', '睿', '琳', '泽', '萱', '嘉', '彤', '鑫', '雯', '可', '楠', '俊', '怡', '思', '源'),
        ELT(MOD(n * 7, 20) + 1, '轩', '宁', '文', '婷', '豪', '怡', '凡', '萌', '航', '静', '程', '雪', '阳', '莹', '涛', '悦', '凯', '璇', '博', '清')
    ) AS real_name,
    CONCAT('2026', LPAD(MOD(n * 7919 + 13579, 100000000), 8, '0')) AS student_no,
    CONCAT(
        ELT(MOD(n, 4) + 1, '136', '138', '156', '188'),
        LPAD(MOD(n * 48271 + 53197, 100000000), 8, '0')
    ) AS phone,
    CONCAT('bulk_student_', LOWER(HEX(CRC32(CONCAT('mail-', n)))), '_', LPAD(n, 3, '0'), '@campus.edu.cn') AS email,
    1 AS status
FROM tmp_seq_200;

INSERT INTO sys_user (username, password, real_name, role, student_no, phone, email, status)
SELECT
    username,
    password,
    real_name,
    'STUDENT',
    student_no,
    phone,
    email,
    status
FROM tmp_bulk_users;

DROP TEMPORARY TABLE IF EXISTS tmp_seq_400;
CREATE TEMPORARY TABLE tmp_seq_400 AS
WITH RECURSIVE seq AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 400
)
SELECT n FROM seq;

DROP TEMPORARY TABLE IF EXISTS tmp_open_courts;
CREATE TEMPORARY TABLE tmp_open_courts AS
SELECT
    id,
    court_no,
    court_name,
    ROW_NUMBER() OVER (ORDER BY id) AS rn
FROM court
WHERE open_status = 1;

SET @court_count := (SELECT COUNT(*) FROM tmp_open_courts);

DROP TEMPORARY TABLE IF EXISTS tmp_bulk_booking_seed;
CREATE TEMPORARY TABLE tmp_bulk_booking_seed AS
SELECT
    n,
    MOD(n * 37 + 11, 200) + 1 AS user_seq,
    MOD(n * 19 + 5, @court_count) + 1 AS court_rn,
    MOD(n * 7 + 3, 31) - 10 AS day_offset,
    MOD(n * 13 + 9, 12) AS slot_idx,
    MOD(n * 17 + 23, 100) AS random_bucket
FROM tmp_seq_400;

INSERT INTO booking_order (
    booking_no,
    user_id,
    court_id,
    booking_date,
    start_time,
    end_time,
    status,
    audit_remark,
    check_in_status,
    check_in_time,
    ai_risk_score,
    ai_risk_tags
)
SELECT
    CONCAT('BULK-', DATE_FORMAT(CURDATE(), '%Y%m%d'), '-', LPAD(seed.n, 4, '0')) AS booking_no,
    user_row.id AS user_id,
    court_row.id AS court_id,
    DATE_ADD(CURDATE(), INTERVAL seed.day_offset DAY) AS booking_date,
    CASE seed.slot_idx
        WHEN 0 THEN '07:00:00'
        WHEN 1 THEN '08:00:00'
        WHEN 2 THEN '09:00:00'
        WHEN 3 THEN '10:00:00'
        WHEN 4 THEN '13:00:00'
        WHEN 5 THEN '14:00:00'
        WHEN 6 THEN '15:00:00'
        WHEN 7 THEN '16:00:00'
        WHEN 8 THEN '17:00:00'
        WHEN 9 THEN '18:00:00'
        WHEN 10 THEN '19:00:00'
        ELSE '20:00:00'
    END AS start_time,
    CASE seed.slot_idx
        WHEN 0 THEN '08:00:00'
        WHEN 1 THEN '09:00:00'
        WHEN 2 THEN '10:00:00'
        WHEN 3 THEN '11:00:00'
        WHEN 4 THEN '14:00:00'
        WHEN 5 THEN '15:00:00'
        WHEN 6 THEN '16:00:00'
        WHEN 7 THEN '17:00:00'
        WHEN 8 THEN '18:00:00'
        WHEN 9 THEN '19:00:00'
        WHEN 10 THEN '20:00:00'
        ELSE '21:00:00'
    END AS end_time,
    CASE
        WHEN seed.random_bucket < 54 THEN 'APPROVED'
        WHEN seed.random_bucket < 76 THEN 'PENDING'
        WHEN seed.random_bucket < 90 THEN 'REJECTED'
        ELSE 'CANCELLED'
    END AS status,
    CASE
        WHEN seed.random_bucket < 10 THEN '体育中心审核通过，请提前10分钟热身'
        WHEN seed.random_bucket < 20 THEN '审核通过，请按预约时段准时到场'
        WHEN seed.random_bucket < 30 THEN '审核通过，请携带校园卡入馆'
        WHEN seed.random_bucket < 40 THEN '审核通过，晚高峰请配合现场调度'
        WHEN seed.random_bucket < 54 THEN '审核通过，请注意闭馆时间'
        WHEN seed.random_bucket < 66 THEN '等待管理员审核'
        WHEN seed.random_bucket < 76 THEN '高峰时段待复核，请留意通知'
        WHEN seed.random_bucket < 84 THEN '与教学活动冲突，建议更换下午时段'
        WHEN seed.random_bucket < 90 THEN '当前场地维护中，请改约其他场地'
        ELSE '用户主动取消预约'
    END AS audit_remark,
    CASE
        WHEN seed.random_bucket < 54 AND seed.day_offset < 0 AND MOD(seed.n, 5) = 0 THEN 'CHECKED_IN'
        WHEN seed.random_bucket < 54 AND seed.day_offset < 0 AND MOD(seed.n, 11) = 0 THEN 'NO_SHOW'
        ELSE 'NOT_CHECKED_IN'
    END AS check_in_status,
    CASE
        WHEN seed.random_bucket < 54 AND seed.day_offset < 0 AND MOD(seed.n, 5) = 0 THEN
            DATE_ADD(
                TIMESTAMP(
                    DATE_ADD(CURDATE(), INTERVAL seed.day_offset DAY),
                    CASE seed.slot_idx
                        WHEN 0 THEN '07:00:00'
                        WHEN 1 THEN '08:00:00'
                        WHEN 2 THEN '09:00:00'
                        WHEN 3 THEN '10:00:00'
                        WHEN 4 THEN '13:00:00'
                        WHEN 5 THEN '14:00:00'
                        WHEN 6 THEN '15:00:00'
                        WHEN 7 THEN '16:00:00'
                        WHEN 8 THEN '17:00:00'
                        WHEN 9 THEN '18:00:00'
                        WHEN 10 THEN '19:00:00'
                        ELSE '20:00:00'
                    END
                ),
                INTERVAL MOD(seed.n * 7, 18) MINUTE
            )
        ELSE NULL
    END AS check_in_time,
    ROUND(12 + MOD(seed.n * 17, 73) + (seed.slot_idx * 0.85), 2) AS ai_risk_score,
    CASE
        WHEN MOD(seed.n, 21) = 0 THEN '短时多次申请,同日占用多个时段'
        WHEN MOD(seed.n, 16) = 0 THEN '临近开场取消,短时多次申请'
        WHEN MOD(seed.n, 12) = 0 THEN '同日占用多个时段'
        WHEN MOD(seed.n, 9) = 0 THEN '存在爽约风险'
        WHEN MOD(seed.n, 7) = 0 THEN '短时多次申请'
        ELSE ''
    END AS ai_risk_tags
FROM tmp_bulk_booking_seed seed
INNER JOIN tmp_bulk_users user_seed ON user_seed.n = seed.user_seq
INNER JOIN sys_user user_row ON user_row.username = user_seed.username
INNER JOIN tmp_open_courts court_row ON court_row.rn = seed.court_rn;

INSERT INTO booking_notice (user_id, booking_id, notice_title, notice_content, is_read)
SELECT
    bo.user_id,
    bo.id,
    CASE bo.status
        WHEN 'APPROVED' THEN ELT(MOD(bo.id, 3) + 1, '预约审核通过', '场地预约已通过', '预约结果通知')
        WHEN 'REJECTED' THEN ELT(MOD(bo.id, 2) + 1, '预约审核未通过', '预约申请被驳回')
        WHEN 'CANCELLED' THEN ELT(MOD(bo.id, 2) + 1, '预约已取消', '预约取消提醒')
        ELSE ELT(MOD(bo.id, 3) + 1, '预约申请已提交', '预约待审核', '预约处理中')
    END AS notice_title,
    CASE bo.status
        WHEN 'APPROVED' THEN CONCAT('您的预约已通过审核：', bo.booking_date, ' ', TIME_FORMAT(bo.start_time, '%H:%i'), '-', TIME_FORMAT(bo.end_time, '%H:%i'))
        WHEN 'REJECTED' THEN CONCAT('您的预约未通过审核，原因：', bo.audit_remark)
        WHEN 'CANCELLED' THEN CONCAT('您的预约已取消：', bo.booking_date, ' ', TIME_FORMAT(bo.start_time, '%H:%i'), '-', TIME_FORMAT(bo.end_time, '%H:%i'))
        ELSE CONCAT('您已提交预约申请：', bo.booking_date, ' ', TIME_FORMAT(bo.start_time, '%H:%i'), '-', TIME_FORMAT(bo.end_time, '%H:%i'), '，请等待审核')
    END AS notice_content,
    CASE
        WHEN MOD(bo.id, 5) IN (0, 1, 2) THEN 0
        ELSE 1
    END AS is_read
FROM booking_order bo
WHERE bo.booking_no LIKE 'BULK-%';
