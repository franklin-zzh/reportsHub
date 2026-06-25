import { get, post, put } from './httpClient.js'

export function login(payload) {
  return post('/api/auth/login', payload)
}

export function refreshToken(refreshToken) {
  return post('/api/auth/refresh', { refreshToken })
}

export function getProfile() {
  return get('/api/auth/me')
}

export function updateProfile(payload) {
  return put('/api/auth/me', payload)
}

export function getMyMenus() {
  return get('/api/auth/menus')
}

export function logout() {
  return post('/api/auth/logout')
}

export function changePassword(payload) {
  return post('/api/auth/change-password', payload)
}


