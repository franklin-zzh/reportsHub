-- =====================================================================
-- ReportPush 报告推送模块 - 菜单/按钮权限/角色初始化脚本
-- 目标库：db_report_bridge；可重复执行（均带 NOT EXISTS 判断）
-- 角色约定：
--   生信（ROLE_BIOINFO）：查看所有机构订单 + 报告上传/推送/删除
--   销售（ROLE_SALES）：  仅查看绑定机构的订单 + 查看/下载报告
--   超级管理员（ROLE_ADMIN / sys_user.super_admin=1）：用户管理与生信全部功能
-- =====================================================================

USE db_report_bridge;

-- 1. 父菜单：报告推送
INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT NULL, '报告推送', 'reportpush:menu', 'MENU', '/reportpush', 'layout/RouterView', 'Promotion', 6, 0, 1, '本地订单报告推送（销售/生信/超管）', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'reportpush:menu');

SET @parent_menu_id = (SELECT id FROM sys_permission WHERE code = 'reportpush:menu');

-- 2. 子菜单：报告推送管理
INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @parent_menu_id, '报告推送管理', 'reportpush:page:menu', 'MENU', '/reportpush/list', 'reportpush/ReportPushPage', 'Document', 1, 0, 1, '订单列表/报告确认/推送', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'reportpush:page:menu');

SET @page_menu_id = (SELECT id FROM sys_permission WHERE code = 'reportpush:page:menu');

-- 3. 按钮权限（挂在报告推送管理菜单下）
INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @page_menu_id, '订单查看', 'reportpush:list', 'BUTTON', NULL, NULL, NULL, 1, 0, 1, '查看订单列表/机构与销售筛选/下载报告', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'reportpush:list');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @page_menu_id, '报告确认上传', 'reportpush:upload', 'BUTTON', NULL, NULL, NULL, 2, 0, 1, '确认服务器报告文件并上传 RustFS', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'reportpush:upload');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @page_menu_id, '报告推送', 'reportpush:push', 'BUTTON', NULL, NULL, NULL, 3, 0, 1, '调用医院接口推送报告（含重推）', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'reportpush:push');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @page_menu_id, '报告删除', 'reportpush:delete', 'BUTTON', NULL, NULL, NULL, 4, 0, 1, '删除报告记录与 RustFS 对象', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'reportpush:delete');

INSERT INTO sys_permission (parent_id, name, code, type, route_path, component, icon, sort, hidden, status, description, created_at, updated_at)
SELECT @page_menu_id, '机构绑定管理', 'reportpush:org:manage', 'BUTTON', NULL, NULL, NULL, 5, 0, 1, '维护销售用户↔机构绑定（超管）', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'reportpush:org:manage');

-- 4. 角色：生信 / 销售（超管复用 ROLE_ADMIN，不新建）
INSERT INTO sys_role (code, name, description, status, built_in, created_at, updated_at)
SELECT 'ROLE_BIOINFO', '生信', '查看所有机构订单，报告上传/推送/删除', 1, 1, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE code = 'ROLE_BIOINFO');

INSERT INTO sys_role (code, name, description, status, built_in, created_at, updated_at)
SELECT 'ROLE_SALES', '销售', '仅查看绑定机构的订单，可查看/下载报告', 1, 1, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE code = 'ROLE_SALES');

-- 5. 角色-权限关联
-- ROLE_ADMIN(1)：全部报告推送权限
INSERT INTO sys_role_permission (role_id, permission_id, created_at)
SELECT 1, p.id, NOW()
FROM sys_permission p
WHERE p.code IN ('reportpush:menu', 'reportpush:page:menu', 'reportpush:list',
                 'reportpush:upload', 'reportpush:push', 'reportpush:delete', 'reportpush:org:manage')
  AND NOT EXISTS (SELECT 1 FROM sys_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);

-- ROLE_BIOINFO：查看 + 上传 + 推送 + 删除
INSERT INTO sys_role_permission (role_id, permission_id, created_at)
SELECT r.id, p.id, NOW()
FROM sys_role r, sys_permission p
WHERE r.code = 'ROLE_BIOINFO'
  AND p.code IN ('reportpush:menu', 'reportpush:page:menu', 'reportpush:list',
                 'reportpush:upload', 'reportpush:push', 'reportpush:delete')
  AND NOT EXISTS (SELECT 1 FROM sys_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- ROLE_SALES：仅查看（列表 + 下载）
INSERT INTO sys_role_permission (role_id, permission_id, created_at)
SELECT r.id, p.id, NOW()
FROM sys_role r, sys_permission p
WHERE r.code = 'ROLE_SALES'
  AND p.code IN ('reportpush:menu', 'reportpush:page:menu', 'reportpush:list')
  AND NOT EXISTS (SELECT 1 FROM sys_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);
