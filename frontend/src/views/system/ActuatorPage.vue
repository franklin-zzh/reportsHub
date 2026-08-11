<template>
  <div>
    <el-row :gutter="16" class="mb16">
      <el-col :span="16">
        <el-card>
          <div style="display:flex;justify-content:space-between;align-items:center">
            <div>
              <h3>Actuator 总览</h3>
            </div>
            <div>
              <el-button type="primary" size="small" @click="onRefresh">刷新缓存</el-button>
            </div>
          </div>
          <div v-if="health">
            <div style="display:flex;align-items:center;gap:12px;margin-bottom:12px">
              <el-tag :type="health.status==='UP' ? 'success' : 'danger'">{{ health.status }}</el-tag>
              <div style="font-weight:600">Actuator 总览</div>
            </div>

            <el-row :gutter="12">
              <el-col :span="6" v-for="(comp, name) in componentList" :key="name">
                <el-card>
                  <div style="display:flex;justify-content:space-between;align-items:center">
                    <div style="font-weight:600">{{ name }}</div>
                    <el-tag :type="comp.status==='UP' ? 'success' : 'danger'">{{ comp.status }}</el-tag>
                  </div>
                  <div style="margin-top:8px;font-size:12px;color:#666">
                    <div v-if="comp.details">
                      <div v-if="comp.details.database">DB: {{ comp.details.database }}</div>
                      <div v-if="comp.details.result">Result: {{ comp.details.result }}</div>
                      <div v-if="comp.details.version">Version: {{ comp.details.version }}</div>
                      <div v-if="comp.details.total">Disk total: {{ formatBytes(comp.details.total) }}</div>
                      <div v-if="comp.details.free">Disk free: {{ formatBytes(comp.details.free) }}</div>
                    </div>
                    <div v-else>无详细信息</div>
                  </div>
                </el-card>
              </el-col>
            </el-row>
          </div>
          <div v-else>加载中…</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card>
          <h4>常用指标</h4>
          <el-input v-model="metricName" placeholder="输入 metric 名称"></el-input>
          <el-button class="mt8" type="primary" @click="loadMetric">查看</el-button>
          <div v-if="metric">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <div>
                <div style="font-weight:700">{{ metric.name || metric['name'] }}</div>
                <div style="color:#666;font-size:13px">{{ metric.description || metric['description'] || '' }}</div>
              </div>
              <div>
                <el-button size="small" @click="metricRawVisible = !metricRawVisible">
                  {{ metricRawVisible ? '隐藏原始' : '原始 JSON' }}
                </el-button>
              </div>
            </div>

            <div style="margin-top:12px;">
              <el-row :gutter="12">
                <el-col :span="8">
                  <div style="color:#999;font-size:12px">当前值</div>
                  <div style="font-weight:600;font-size:18px">
                    {{ formatMetricValue(metric) }}
                  </div>
                </el-col>
                <el-col :span="8">
                  <div style="color:#999;font-size:12px">单位</div>
                  <div style="font-weight:600">{{ metric.baseUnit || metric['baseUnit'] || '-' }}</div>
                </el-col>
                <el-col :span="8">
                  <div style="color:#999;font-size:12px">标签</div>
                  <div style="font-size:12px;color:#444">
                    <span v-for="(tag, idx) in (metric.availableTags || metric['availableTags'] || [])" :key="idx">
                      <strong>{{ tag.tag }}:</strong> {{ (tag.values||[]).join(', ') }}
                      <span v-if="idx < metric.availableTags.length - 1">; </span>
                    </span>
                  </div>
                </el-col>
              </el-row>
            </div>

            <pre v-if="metricRawVisible" style="margin-top:12px">{{ json(metric) }}</pre>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card>
      <div style="display:flex;justify-content:space-between;align-items:center">
        <h3>审计日志</h3>
      </div>
      <el-table :data="logs" style="width:100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="username" label="用户名" width="140" />
        <el-table-column prop="endpoint" label="Endpoint" />
        <el-table-column prop="method" label="Method" width="80" />
        <el-table-column prop="ip" label="IP" width="140" />
        <el-table-column label="时间" width="180">
          <template #default="scope">
            {{ formatTime(scope.row.created_at) }}
          </template>
        </el-table-column>
      </el-table>
      <div class="mt8" style="text-align:right">
        <el-pagination :current-page="page" :page-size="size" :total="total" @current-change="onPageChange" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchActuatorHealth, fetchActuatorMetric, refreshActuatorCache, fetchActuatorAccessLogs } from '../../api/monitorApi.js'

const health = ref(null)
const metric = ref(null)
const metricName = ref('jvm.memory.used')

const logs = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const metricRawVisible = ref(false)

async function load() {
  try {
    const h = await fetchActuatorHealth()
    health.value = h && h.data ? h.data : h
  } catch (e) {
    ElMessage.error('获取 Actuator health 失败')
  }
  await loadLogs()
}

async function loadMetric() {
  try {
    const m = await fetchActuatorMetric(metricName.value)
    metric.value = m && m.data ? m.data : m
  } catch (e) {
    ElMessage.error('获取指标失败')
  }
}

function formatMetricValue(m) {
  if (!m) return '-'
  const measurements = m.measurements || m['measurements'] || []
  if (!measurements.length) return '-'
  const val = measurements[0].value
  const unit = m.baseUnit || m['baseUnit'] || ''
  if (unit && unit.toLowerCase().includes('byte')) return formatBytes(val)
  return (typeof val === 'number') ? val.toLocaleString() : String(val)
}

async function onRefresh() {
  try {
    await refreshActuatorCache()
    ElMessage.success('已刷新缓存')
    await load()
  } catch (e) {
    ElMessage.error('刷新失败')
  }
}

async function loadLogs() {
  try {
    const res = await fetchActuatorAccessLogs(page.value, size.value)
    const payload = res && res.data ? res.data : res
    logs.value = payload.items || []
    total.value = payload.total || 0
  } catch (e) {
    ElMessage.error('加载审计日志失败')
  }
}

function onPageChange(p) {
  page.value = p
  loadLogs()
}

onMounted(() => {
  load()
})

// simple json filter
const json = (v) => JSON.stringify(v, null, 2)

function formatTime(value) {
  if (value === null || value === undefined || value === '') return '-'
  // If it's a number (epoch ms)
  if (typeof value === 'number') {
    const d = new Date(value)
    if (!isNaN(d)) return d.toLocaleString()
    return String(value)
  }
  // If it's numeric string
  const num = Number(value)
  if (!isNaN(num) && String(value).length >= 10) {
    // interpret as seconds or milliseconds
    if (String(value).length === 10) {
      return new Date(num * 1000).toLocaleString()
    } else {
      return new Date(num).toLocaleString()
    }
  }
  // try Date parse
  const d = new Date(value)
  if (!isNaN(d)) return d.toLocaleString()
  return String(value)
}
function formatBytes(bytes) {
  if (!bytes && bytes !== 0) return '-'
  const thresh = 1024
  let b = Number(bytes)
  if (Math.abs(b) < thresh) return b + ' B'
  const units = ['KB','MB','GB','TB','PB','EB','ZB','YB']
  let u = -1
  do {
    b /= thresh
    ++u
  } while (Math.abs(b) >= thresh && u < units.length - 1)
  return b.toFixed(2) + ' ' + units[u]
}

// expose componentList computed-like helper
const componentList = computed(() => {
  if (!health.value || !health.value.components) return {}
  return health.value.components
})
</script>

<style scoped>
.mb16 { margin-bottom: 16px; }
.mt8 { margin-top: 8px; }
.mt8 .el-button { margin-left: 8px; }
</style>


