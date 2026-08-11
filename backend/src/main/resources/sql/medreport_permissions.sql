-- =====================================================================
-- MedReportSync 菜单/按钮权限初始化脚本（在权限表迁移到 db_report_bridge 后执行）
-- 可重复执行：所有插入都带 NOT EXISTS 判断
-- =====================================================================
USE db_report_bridge;

-- 1. 父菜单：报告同步
INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT NULL, '报告同步', 'medreport:menu', 'MENU', '/medreport', 'layout/RouterView', 'Files', 5, 0, 1, '第三方报告同步', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'medreport:menu');

SET @parent_menu_id = (SELECT id FROM sys_permission WHERE code = 'medreport:menu');

-- 2. 子菜单：报告管理
INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @parent_menu_id, '报告管理', 'medreport:report:menu', 'MENU', '/medreport/reports', 'medreport/ReportManagePage', 'Document', 1, 0, 1, '第三方报告上传/更新/删除/查询', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'medreport:report:menu');

SET @report_menu_id = (SELECT id FROM sys_permission WHERE code = 'medreport:report:menu');

-- 3. 按钮权限（挂在报告管理菜单下）
INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @report_menu_id, '报告查询', 'medreport:list', 'BUTTON', NULL, NULL, NULL, 1, 0, 1, '查询报告列表/下载', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'medreport:list');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @report_menu_id, '报告上传', 'medreport:upload', 'BUTTON', NULL, NULL, NULL, 2, 0, 1, '上传报告 PDF', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'medreport:upload');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @report_menu_id, '报告更新', 'medreport:update', 'BUTTON', NULL, NULL, NULL, 3, 0, 1, '更新/替换报告文件', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'medreport:update');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @report_menu_id, '报告删除', 'medreport:delete', 'BUTTON', NULL, NULL, NULL, 4, 0, 1, '删除报告', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'medreport:delete');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @report_menu_id, '医院配置管理', 'medreport:hospital:manage', 'BUTTON', NULL, NULL, NULL, 5, 0, 1, '维护第三方医院配置', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'medreport:hospital:manage');

-- 4. 给 ROLE_ADMIN(role_id=1) 关联全部 MedReportSync 权限
INSERT INTO sys_role_permission (role_id, permission_id, created_at)
SELECT 1, p.id, NOW()
FROM sys_permission p
WHERE p.code IN ('medreport:menu', 'medreport:report:menu', 'medreport:list',
                 'medreport:upload', 'medreport:update', 'medreport:delete', 'medreport:hospital:manage')
  AND NOT EXISTS (SELECT 1 FROM sys_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);
