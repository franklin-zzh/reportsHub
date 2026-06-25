<template>
  <div class="monitor-page">
    <!-- 页面标题区域 -->
    <div class="page-header">
      <div class="header-left">
        <h1 class="page-title">系统监控</h1>
        <p class="page-desc">查看系统运行状态和资源使用情况</p>
      </div>
    </div>

    <el-row :gutter="20" class="summary-row">
      <el-col :span="6" v-for="card in summaryCards" :key="card.title">
        <div class="summary-card">
          <div class="card-header">
            <div class="card-title">{{ card.title }}</div>
            <el-tag :type="card.tagType" size="small">{{ card.status }}</el-tag>
          </div>
          <div class="card-value">{{ card.value }}</div>
          <div class="card-desc">{{ card.desc }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card shadow="hover" class="detail-card">
          <template #header>
            <div class="card-header">
              <span>MySQL 连接池</span>
              <el-tag size="small" :type="mysqlStatus.available ? 'success' : 'danger'">
                {{ mysqlStatus.available ? '在线' : '离线' }}
              </el-tag>
            </div>
          </template>
          <el-descriptions :column="2" v-if="mysqlStatus.available">
            <el-descriptions-item label="类型">{{ mysqlStatus.type }}</el-descriptions-item>
            <el-descriptions-item label="活动连接">{{ mysqlStatus.numActive ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="空闲连接">{{ mysqlStatus.numIdle ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="最大连接">{{ mysqlStatus.maxActive ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="使用率">{{ mysqlStatus.usageRate ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="等待请求">{{ mysqlStatus.waitCount ?? '-' }}</el-descriptions-item>
          </el-descriptions>
          <div v-else class="empty-tip">{{ mysqlStatus.error || '暂无法获取 MySQL 状态' }}</div>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="hover" class="detail-card">
          <template #header>
            <div class="card-header">
              <span>Redis</span>
              <el-tag size="small" :type="redisStatus.available ? 'success' : 'danger'">
                {{ redisStatus.available ? '在线' : '离线' }}
              </el-tag>
            </div>
          </template>
          <el-descriptions :column="2" v-if="redisStatus.available">
            <el-descriptions-item label="地址">
              {{ redisStatus.host }}:{{ redisStatus.port }}
            </el-descriptions-item>
            <el-descriptions-item label="数据库">{{ redisStatus.database }}</el-descriptions-item>
            <el-descriptions-item label="超时">{{ redisStatus.timeout }}</el-descriptions-item>
            <el-descriptions-item label="连接池">
              {{ redisStatus.poolingEnabled ? '启用' : '未启用' }}
            </el-descriptions-item>
            <el-descriptions-item label="测试连接">{{ redisStatus.testConnection }}</el-descriptions-item>
          </el-descriptions>
          <div v-else class="empty-tip">{{ redisStatus.error || '暂无法获取 Redis 状态' }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt16">
      <el-col :span="12">
        <el-card shadow="hover" class="detail-card">
          <template #header>
            <div class="card-header">
              <span>RabbitMQ</span>
              <el-tag size="small" :type="rabbitStatus.available ? 'success' : 'danger'">
                {{ rabbitStatus.available ? '在线' : '离线' }}
              </el-tag>
            </div>
          </template>
          <el-descriptions :column="2" v-if="rabbitStatus.available">
            <el-descriptions-item label="地址">
              {{ rabbitStatus.host }}:{{ rabbitStatus.port }}
            </el-descriptions-item>
            <el-descriptions-item label="虚拟主机">{{ rabbitStatus.virtualHost }}</el-descriptions-item>
            <el-descriptions-item label="用户名">{{ rabbitStatus.username }}</el-descriptions-item>
            <el-descriptions-item label="连接缓存">{{ rabbitStatus.connectionCacheSize }}</el-descriptions-item>
            <el-descriptions-item label="通道缓存">{{ rabbitStatus.channelCacheSize }}</el-descriptions-item>
            <el-descriptions-item label="测试">{{ rabbitStatus.testConnection }}</el-descriptions-item>
          </el-descriptions>
          <div v-else class="empty-tip">{{ rabbitStatus.error || '暂无法获取 RabbitMQ 状态' }}</div>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="hover" class="detail-card">
          <template #header>
            <div class="card-header">
              <span>线程池</span>
            </div>
          </template>
          <el-descriptions :column="2">
            <el-descriptions-item label="JVM 线程数">
              {{ threadStatus.jvmThreadCount ?? '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="峰值线程">
              {{ threadStatus.jvmPeakThreadCount ?? '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="Daemon">
              {{ threadStatus.jvmDaemonThreadCount ?? '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="总创建线程">
              {{ threadStatus.jvmTotalStartedThreadCount ?? '-' }}
            </el-descriptions-item>
          </el-descriptions>
          <div class="sub-section" v-if="threadStatus.taskExecutor">
            <h4>任务线程池</h4>
            <el-descriptions :column="2" size="small">
              <el-descriptions-item label="核心线程">
                {{ threadStatus.taskExecutor.corePoolSize }}
              </el-descriptions-item>
              <el-descriptions-item label="最大线程">
                {{ threadStatus.taskExecutor.maximumPoolSize }}
              </el-descriptions-item>
              <el-descriptions-item label="活动线程">
                {{ threadStatus.taskExecutor.activeCount }}
              </el-descriptions-item>
              <el-descriptions-item label="队列长度">
                {{ threadStatus.taskExecutor.queueSize }}
              </el-descriptions-item>
            </el-descriptions>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  fetchMonitorSummary,
  fetchMysqlStatus,
  fetchRedisStatus,
  fetchRabbitStatus,
  fetchThreadStatus,
} from '../../api/monitorApi.js'

const summaryData = ref({})
const mysqlStatus = ref({})
const redisStatus = ref({})
const rabbitStatus = ref({})
const threadStatus = ref({})

const summaryCards = computed(() => [
  {
    title: '整体健康',
    value: summaryData.value.overallHealth || '-',
    desc: '监控时间',
    status: summaryData.value.overallHealth === 'HEALTHY' ? '正常' : '异常',
    tagType: summaryData.value.overallHealth === 'HEALTHY' ? 'success' : 'danger',
  },
  {
    title: '数据库',
    value: mysqlStatus.value.available ? '可用' : '不可用',
    desc: mysqlStatus.value.type || '--',
    status: mysqlStatus.value.available ? '在线' : '离线',
    tagType: mysqlStatus.value.available ? 'success' : 'danger',
  },
  {
    title: 'Redis',
    value: redisStatus.value.available ? '可用' : '不可用',
    desc: redisStatus.value.host ? `${redisStatus.value.host}:${redisStatus.value.port}` : '--',
    status: redisStatus.value.available ? '在线' : '离线',
    tagType: redisStatus.value.available ? 'success' : 'danger',
  },
  {
    title: 'RabbitMQ',
    value: rabbitStatus.value.available ? '可用' : '不可用',
    desc: rabbitStatus.value.virtualHost || '--',
    status: rabbitStatus.value.available ? '在线' : '离线',
    tagType: rabbitStatus.value.available ? 'success' : 'danger',
  },
])

const loadData = async () => {
  try {
    const [summary, mysql, redis, rabbit, thread] = await Promise.all([
      fetchMonitorSummary(),
      fetchMysqlStatus(),
      fetchRedisStatus(),
      fetchRabbitStatus(),
      fetchThreadStatus(),
    ])

    if (summary.code === 200) summaryData.value = summary.data || {}
    if (mysql.code === 200) mysqlStatus.value = mysql.data || {}
    if (redis.code === 200) redisStatus.value = redis.data || {}
    if (rabbit.code === 200) rabbitStatus.value = rabbit.data || {}
    if (thread.code === 200) threadStatus.value = thread.data || {}
  } catch (error) {
    ElMessage.error(error.message || '获取监控信息失败')
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.monitor-page {
  padding: 24px;
  background: #f8fafc;
  min-height: calc(100vh - 60px);
}

.page-header {
  margin-bottom: 24px;
}

.page-title {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
  color: #1e293b;
}

.page-desc {
  margin: 4px 0 0 0;
  font-size: 14px;
  color: #64748b;
}

.summary-row {
  margin-bottom: 24px;
}

.summary-card {
  background: #fff;
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  padding: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 500;
  font-size: 14px;
  color: #64748b;
}

.card-title {
  color: #64748b;
}

.card-value {
  font-size: 28px;
  font-weight: 700;
  margin: 12px 0 4px;
  color: #1e293b;
}

.card-desc {
  color: #94a3b8;
  font-size: 12px;
}

.detail-card {
  border-radius: 12px;
  border: 1px solid #e2e8f0;
  margin-bottom: 20px;
  min-height: 220px;
}

.empty-tip {
  color: #94a3b8;
  text-align: center;
  padding: 20px 0;
}

.sub-section {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid #f1f5f9;
}

.sub-section h4 {
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
}

.mt16 {
  margin-top: 20px;
}

@media (max-width: 768px) {
  .monitor-page { padding: 16px; }
  .summary-row .el-col { margin-bottom: 16px; }
}
</style>


