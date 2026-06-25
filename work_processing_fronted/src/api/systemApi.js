import { get, post, put, del } from './httpClient.js'

// 用户管理
export const fetchUsers = async (keyword = '') => {
  const params = {}
  if (keyword) params.keyword = keyword
  return get('/api/users', { params })
}

export const createUser = async (payload) => post('/api/users', payload)

export const updateUser = async (id, payload) => put(`/api/users/${id}`, payload)

export const deleteUser = async (id) => del(`/api/users/${id}`)

// 角色管理
export const fetchRoles = async () => get('/api/roles')

export const createRole = async (payload) => post('/api/roles', payload)

export const updateRole = async (id, payload) => put(`/api/roles/${id}`, payload)

export const deleteRole = async (id) => del(`/api/roles/${id}`)

// 权限管理
export const fetchPermissions = async () => get('/api/permissions')

export const fetchPermissionTree = async () => get('/api/permissions/tree')

export const createPermission = async (payload) => post('/api/permissions', payload)

export const updatePermission = async (id, payload) => put(`/api/permissions/${id}`, payload)

export const deletePermission = async (id) => del(`/api/permissions/${id}`)


