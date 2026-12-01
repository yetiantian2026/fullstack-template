-- 演示数据

USE campus_erp;

INSERT INTO member (name, role) VALUES
('小林', '成员'),
('王老师', '老师'),
('李财务', '财务'),
('赵老师', '老师');

INSERT INTO project (name, total_amount) VALUES
('传感器采购', 1000.00),
('服务器采购', 5000.00);

-- 项目 1：全员参与（两个老师，王老师的申请可由赵老师审批）
-- 项目 2：只有王老师一个老师，用于演示"找不到审批人"
INSERT INTO project_member (project_id, member_id) VALUES
(1,1), (1,2), (1,3), (1,4),
(2,1), (2,2), (2,3);

-- 申请记录：覆盖五种状态
INSERT INTO application (project_id, applicant_id, purpose, apply_amount, approved_amount, actual_amount, state, reason) VALUES
(1, 1, '采购温湿度传感器', 600.00, 600.00, NULL,     'APPROVED',   NULL),
(1, 1, '购买数据线',        80.00,  80.00,  75.00,  'SETTLED',    NULL),
(1, 2, '订购实验耗材',     200.00, NULL,    NULL,    'PENDING_L1', NULL),
(1, 1, '打印会议资料',      50.00, NULL,    NULL,    'REJECTED',   '不属于设备采购范围'),
(2, 1, '租用云服务器',   3000.00, 3000.00, 2800.00, 'SETTLED',    NULL),
(2, 1, '购买固态硬盘',   1200.00, NULL,    NULL,    'PENDING_L1', NULL);