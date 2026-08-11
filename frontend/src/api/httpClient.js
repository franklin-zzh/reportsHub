import axios from 'axios'
import { getApiBaseUrl } from '../config/index.js'

// 创建 axios 实例
const apiClient = axios.create({
  baseURL: getApiBaseUrl(),
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json'
  }
})

// 简单重试机制
apiClient.defaults.retry = 2
apiClient.defaults.retryDelay = 1000

apiClient.interceptors.request.use(config => {
  // 自动加入认证头
  const token = localStorage.getItem('access_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

apiClient.interceptors.response.use(undefined, async (err) => {
  const config = err.config
  if (!config) return Promise.reject(err)

  // 网络或超时错误重试
  if (!config.__retryCount) config.__retryCount = 0
  if (config.__retryCount < (config.retry || apiClient.defaults.retry)) {
    config.__retryCount += 1
    await new Promise(res => setTimeout(res, config.retryDelay || apiClient.defaults.retryDelay))
    return apiClient(config)
  }

  // 返回统一错误对象
  return Promise.reject(err)
})

export default apiClient
// 简易内存缓存（用于 GET 请求的 TTL 缓存）
const cacheStore = new Map()

function makeCacheKey(path, opts = {}) {
  const params = opts.params || opts.query || null
  let key = path
  if (params) {
    try {
      key += '::' + JSON.stringify(params)
    } catch (e) {
      key += '::' + String(params)
    }
  }
  return key
}

function getFromCache(key) {
  const entry = cacheStore.get(key)
  if (!entry) return null
  if (entry.expiresAt && Date.now() > entry.expiresAt) {
    cacheStore.delete(key)
    return null
  }
  return entry.value
}

function setCache(key, value, ttlMs) {
  const expiresAt = ttlMs ? Date.now() + ttlMs : null
  cacheStore.set(key, { value, expiresAt })
}

export function clearCache(keyPrefix) {
  if (!keyPrefix) {
    cacheStore.clear()
    return
  }
  for (const key of cacheStore.keys()) {
    if (key.startsWith(keyPrefix)) cacheStore.delete(key)
  }
}

export const get = async (path, opts = {}) => {
  const cache = opts.cache || null // { ttl: 5000 }
  const key = makeCacheKey(path, opts)
  if (cache && cache.ttl && cache.ttl > 0) {
    const cached = getFromCache(key)
    if (cached !== null) {
      return Promise.resolve(cached)
    }
  }

  const response = await apiClient.get(path, opts)
  const data = response.data

  if (cache && cache.ttl && cache.ttl > 0) {
    setCache(key, data, cache.ttl)
  }
  return data
}

export const post = (path, data, opts = {}) => apiClient.post(path, data, opts).then(r => r.data)
export const put = (path, data, opts = {}) => apiClient.put(path, data, opts).then(r => r.data)
export const del = (path, opts = {}) => apiClient.delete(path, opts).then(r => r.data)


