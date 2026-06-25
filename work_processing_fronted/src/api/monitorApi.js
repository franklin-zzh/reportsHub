import { get, post } from './httpClient.js'

export const fetchMonitorSummary = () => get('/api/monitor/connections')
export const fetchMysqlStatus = () => get('/api/monitor/mysql')
export const fetchRedisStatus = () => get('/api/monitor/redis')
export const fetchRabbitStatus = () => get('/api/monitor/rabbitmq')
export const fetchThreadStatus = () => get('/api/monitor/threadpool')

// Actuator proxy endpoints
export const fetchActuatorHealth = () => get('/api/actuator/health')
export const fetchActuatorMetric = (metric) => get(`/api/actuator/metrics/${encodeURIComponent(metric)}`)
export const refreshActuatorCache = (endpoint = null) => post('/api/actuator/refresh', endpoint ? { endpoint } : {})
export const fetchActuatorAccessLogs = (page = 1, size = 20) => get('/api/actuator/access-logs', { params: { page, size } })


