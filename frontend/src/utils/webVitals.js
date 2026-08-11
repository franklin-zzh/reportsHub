import { getCLS, getFID, getLCP, getTTFB, getFCP } from 'web-vitals'
import { post } from '../api/httpClient.js'
import config, { getAppTitle } from '../config/index.js'

function sendMetric(metric) {
  try {
    const payload = {
      name: metric.name,
      value: metric.value,
      id: metric.id,
      delta: metric.delta,
      entries: metric.entries || null,
      page: location.pathname,
      title: document.title || getAppTitle(),
      appVersion: config.APP_VERSION,
      userAgent: navigator.userAgent,
      timestamp: Date.now()
    }
    // Best-effort, don't block UI
    post('/api/monitor/rum', payload).catch((e) => {
      // ignore network errors
      console.debug('RUM metric post failed', e)
    })
  } catch (e) {
    // ignore
  }
}

export function initWebVitals() {
  if (typeof window === 'undefined') return
  getCLS(sendMetric)
  getFID(sendMetric)
  getLCP(sendMetric)
  getTTFB(sendMetric)
  getFCP(sendMetric)
}


