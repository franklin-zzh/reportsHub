<template>
  <div class="order-list-container">
    <!-- 搜索表单 -->
    <div class="search-section">
      <el-card class="search-card">
        <template #header>
          <div class="search-header">
            <div class="search-title">
              <el-icon><Search /></el-icon>
              订单查询
            </div>
            <div class="search-actions">
              <el-dropdown 
                v-if="auth.hasPermission('order:export')" 
                @command="handleExportCommand" 
                placement="bottom"
              >
                <el-button type="success" plain :loading="exportLoading">
                  <el-icon><Download /></el-icon>
                  导出订单 
                  <el-icon class="el-icon--right"><ArrowDown /></el-icon>
                </el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="exportAll">
                      <el-icon><DocumentCopy /></el-icon>
                      导出全部订单
                    </el-dropdown-item>
                    <el-dropdown-item 
                      command="exportSelected" 
                      :disabled="selectedOrderIds.length === 0"
                    >
                      <el-icon><Files /></el-icon>
                      导出选中订单 ({{ selectedOrderIds.length }})
                    </el-dropdown-item>
                    <el-dropdown-item command="exportByTime" divided>
                      <el-icon><Calendar /></el-icon>
                      按时间范围导出
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <el-button type="primary" @click="refreshList" :loading="loading">
                <el-icon><Refresh /></el-icon>
                刷新
              </el-button>
              <el-button 
                v-if="hasSearchCondition" 
                type="warning" 
                size="small" 
                @click="clearSearch"
                plain
              >
                <el-icon><Close /></el-icon>
                重置条件
              </el-button>
            </div>
          </div>
        </template>
        
        <el-form 
          :model="searchForm" 
          inline 
          class="search-form"
          @submit.prevent="handleSearch"
        >
          <el-form-item label="订单ID">
            <el-input
              v-model="searchForm.serviceBillId"
              placeholder="请输入订单ID"
              clearable
              @keyup.enter="handleSearch"
              style="width: 200px;"
              type="number"
            />
          </el-form-item>
          
          <el-form-item label="患者姓名">
            <el-input
              v-model="searchForm.patientName"
              placeholder="请输入患者姓名"
              clearable
              @keyup.enter="handleSearch"
              style="width: 200px;"
            />
          </el-form-item>
          
          <el-form-item>
            <el-button 
              type="primary" 
              @click="handleSearch"
              :loading="loading"
            >
              <el-icon><Search /></el-icon>
              {{ getSearchButtonText() }}
            </el-button>
            <el-button @click="clearSearch">
              <el-icon><RefreshLeft /></el-icon>
              重置
            </el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>

    <!-- 批量操作提示 -->
    <div v-if="selectedOrderIds.length > 0" class="batch-selection-info">
      <el-alert 
        :title="`已选中 ${selectedOrderIds.length} 个订单`" 
        type="info" 
        show-icon
        :closable="false"
      >
        <template #default>
          <div class="selection-actions">
            <el-button size="small" @click="clearSelection">取消选择</el-button>
            <el-button type="success" size="small" @click="exportSelectedOrders" :loading="exportLoading">
              <el-icon><Download /></el-icon>
              导出选中
            </el-button>
          </div>
        </template>
      </el-alert>
    </div>

    <!-- 订单列表 -->
    <div class="order-list">
      <el-table 
        :data="orderList || []" 
        row-key="serviceBillId"
        v-loading="loading"
        stripe
        border
        @selection-change="handleSelectionChange"
        style="width: 100%"
        empty-text="暂无订单数据"
      >
        <!-- 选择列 -->
        <el-table-column 
          type="selection" 
          width="55" 
          :selectable="() => true"
        />
        
        <!-- 订单号 -->
        <el-table-column prop="serviceBillId" label="订单号" width="120" sortable align="center">
          <template #default="scope">
            <el-link type="primary" @click="viewDetail(scope.row)">
              {{ scope.row.serviceBillId }}
            </el-link>
          </template>
        </el-table-column>
        
        <!-- 患者姓名 -->
        <el-table-column prop="patientName" label="患者姓名" width="120" align="center">
          <template #default="scope">
            {{ scope.row.patientName || '未填写' }}
          </template>
        </el-table-column>
        
        <!-- 性别 -->
        <el-table-column prop="sex" label="性别" width="80" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.sex === 1 ? 'primary' : 'danger'" size="small" plain>
              {{ getSexText(scope.row.sex) }}
            </el-tag>
          </template>
        </el-table-column>
        
        <!-- 出生日期 -->
        <el-table-column prop="timeBirthday" label="出生日期" width="140" align="center">
          <template #default="scope">
            {{ scope.row.timeBirthday || '未填写' }}
          </template>
        </el-table-column>
        
        <!-- 年龄 -->
        <el-table-column prop="patientAge" label="年龄" width="100" align="center">
          <template #default="scope">
            {{ scope.row.patientAge || '未知' }}
          </template>
        </el-table-column>
        
        <!-- 实验室 -->
        <el-table-column prop="labName" label="实验室" width="120" align="center">
          <template #default="scope">
            {{ scope.row.labName || '未指定' }}
          </template>
        </el-table-column>
        
        <!-- 订单状态 -->
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="scope">
            <el-tag :type="getStatusTagType(scope.row.status)" size="small">
              {{ getStatusText(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        
        <!-- 样本时间 -->
        <el-table-column prop="sampleTime" label="样本时间" width="160" align="center">
          <template #default="scope">
            {{ getExperimentSampleTime(scope.row) || '未设置' }}
          </template>
        </el-table-column>

        <!-- 出报告日期 -->
        <el-table-column prop="reportTime" label="出报告日期" width="160" sortable align="center">
          <template #default="scope">
            {{ formatReportTime(scope.row) }}
          </template>
        </el-table-column>

        <!-- 提交统计 -->
        <el-table-column label="提交次数/样本总数" width="150" align="center" header-align="center">
          <template #default="scope">
            <span>
              {{ (scope.row.submittedCount || 0) + '/' + (scope.row.totalSamples || 0) }}
            </span>
          </template>
        </el-table-column>
        
        <!-- 创建时间 -->
        <el-table-column prop="createdAt" label="创建时间" width="160" sortable align="center">
          <template #default="scope">
            {{ formatDate(scope.row.createdAt) || '未记录' }}
          </template>
        </el-table-column>
        
        <!-- 上一次修改时间 -->
        <el-table-column prop="updatedAt" label="上一次修改时间" width="160" sortable align="center">
          <template #default="scope">
            {{ formatDate(scope.row.updatedAt) || '未修改' }}
          </template>
        </el-table-column>
        
        <!-- 操作列 -->
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
            <div class="table-actions">
            <el-button type="primary" size="small" @click="viewDetail(scope.row)">
                查看详情
              </el-button>
            <el-button 
              v-if="auth.hasPermission('order:export')" 
              type="success" 
              size="small" 
              @click="exportSingleOrder(scope.row.serviceBillId)" 
              :loading="exportLoading"
            >
              <el-icon><Download /></el-icon>
              导出
            </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
      
      <!-- 分页组件 -->
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="pagination.current"
          v-model:page-size="pagination.pageSize"
          :page-sizes="pagination.pageSizes"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handlePageSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <!-- 详情对话框 -->
    <el-dialog
      v-model="dialogVisible"
      width="70%"
      :before-close="handleClose"
      top="6vh"
      :close-on-click-modal="false"
      append-to-body
      class="order-detail-dialog"
    >
      <template #header>
        <div class="dialog-header">
          <div class="header-title">
            <el-icon><DocumentCopy /></el-icon>
            <span>订单详情</span>
          </div>
          <div class="header-subtitle" v-if="selectedOrder">
            订单号：{{ selectedOrder.serviceBillId }} ｜ 更新时间：{{ formatDate(selectedOrder.updatedAt) || '-' }}
          </div>
        </div>
      </template>
      <div v-if="selectedOrder" class="order-detail">
        <!-- 订单基本信息 -->
        <el-card class="detail-section">
          <template #header>
            <div class="section-header">
              <h3><el-icon><DocumentCopy /></el-icon> 订单基本信息</h3>
            </div>
          </template>
          <el-descriptions :column="3" border>
            <el-descriptions-item label="订单号" label-class-name="desc-label">
              <el-tag type="primary" size="large">{{ selectedOrder.serviceBillId }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="订单状态" label-class-name="desc-label">
              <el-tag :type="getStatusTagType(selectedOrder.status)" size="large">
                {{ getStatusText(selectedOrder.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="创建时间" label-class-name="desc-label">
              {{ formatDate(selectedOrder.createdAt) || '未记录' }}
            </el-descriptions-item>
            <el-descriptions-item label="更新时间" label-class-name="desc-label">
              {{ formatDate(selectedOrder.updatedAt) || '未记录' }}
            </el-descriptions-item>
            <el-descriptions-item label="关联服务单" label-class-name="desc-label">
              {{ selectedOrder.associationServiceBillIds || '无关联' }}
            </el-descriptions-item>
            <el-descriptions-item></el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- 患者信息 -->
        <el-card class="detail-section">
          <template #header>
            <div class="section-header">
              <h3><el-icon><User /></el-icon> 患者信息</h3>
            </div>
          </template>
          <el-descriptions :column="3" border>
            <el-descriptions-item label="患者姓名" label-class-name="desc-label">
              <span class="patient-name">{{ selectedOrder.patientName || '未填写' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="性别" label-class-name="desc-label">
              <el-tag :type="selectedOrder.sex === 1 ? 'primary' : 'danger'" plain>
                {{ getSexText(selectedOrder.sex) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="出生日期" label-class-name="desc-label">
              {{ selectedOrder.timeBirthday || '未填写' }}
            </el-descriptions-item>
            <el-descriptions-item label="患者ID" label-class-name="desc-label">
              {{ selectedOrder.patientId || '未分配' }}
            </el-descriptions-item>
            <el-descriptions-item label="年龄" label-class-name="desc-label">
              {{ selectedOrder.patientAge || '未记录' }}
            </el-descriptions-item>
            <el-descriptions-item></el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- 医院信息 -->
        <el-card class="detail-section">
          <template #header>
            <div class="section-header">
              <h3><el-icon><House /></el-icon> 医院信息</h3>
            </div>
          </template>
          <el-descriptions :column="3" border>
            <el-descriptions-item label="医院ID" label-class-name="desc-label">
              {{ selectedOrder.hospitalId || '未填写' }}
            </el-descriptions-item>
            <el-descriptions-item label="医院订单号" label-class-name="desc-label">
              {{ selectedOrder.hospitalOrderId || '未提供' }}
            </el-descriptions-item>
            <el-descriptions-item label="订单类型" label-class-name="desc-label">
              <el-tag v-if="selectedOrder.orderType" :type="getOrderTypeTagType(selectedOrder.orderType)">
                {{ getOrderTypeText(selectedOrder.orderType) }}
              </el-tag>
              <span v-else>未指定</span>
            </el-descriptions-item>
            <el-descriptions-item label="科室名称" label-class-name="desc-label">
              {{ selectedOrder.officeName || selectedOrder.expFileds?.departmentName || '未填写' }}
            </el-descriptions-item>
            <el-descriptions-item label="申请医生" label-class-name="desc-label">
              {{ selectedOrder.doctor || selectedOrder.expFileds?.doctorName || '未填写' }}
            </el-descriptions-item>
            <el-descriptions-item label="患者病区" label-class-name="desc-label">
              {{ selectedOrder.patientArea || '未分配' }}
            </el-descriptions-item>
            <el-descriptions-item label="住院号" label-class-name="desc-label">
              {{ selectedOrder.hospitalNum || '无' }}
            </el-descriptions-item>
            <el-descriptions-item label="门诊号" label-class-name="desc-label">
              {{ selectedOrder.cardCode || '无' }}
            </el-descriptions-item>
            <el-descriptions-item label="床号" label-class-name="desc-label">
              {{ selectedOrder.bedNum || '未分配' }}
            </el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- 实验室信息 -->
        <el-card class="detail-section">
          <template #header>
            <div class="section-header">
              <h3><el-icon><DataAnalysis /></el-icon> 实验室信息</h3>
            </div>
          </template>
          <el-descriptions :column="3" border>
            <el-descriptions-item label="实验室名称" label-class-name="desc-label">
              <el-tag type="info" size="large">{{ selectedOrder.labName || '未指定' }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="实验室代码" label-class-name="desc-label">
              {{ selectedOrder.labCode || '未指定' }}
            </el-descriptions-item>
            <el-descriptions-item label="是否赠品" label-class-name="desc-label">
              <el-tag :type="selectedOrder.expFileds?.isGift ? 'warning' : 'success'" plain>
                {{ selectedOrder.expFileds?.isGift ? '是' : '否' }}
              </el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </el-card>

  
        <!-- 临床信息 -->
        <el-card class="detail-section">
          <template #header>
            <div class="section-header">
              <h3><el-icon><Notebook /></el-icon> 临床信息</h3>
            </div>
          </template>

          <div v-if="getClinicalInfoData(selectedOrder)" class="clinical-info-container">
            <el-descriptions :column="1" border>
              <el-descriptions-item 
                v-for="(value, key) in getClinicalInfoData(selectedOrder)"
                :key="key"
                :label="key"
                label-class-name="desc-label"
              >
                <div v-if="Array.isArray(value)" class="image-list">
                  <div v-for="(img, index) in value" :key="index" class="image-item">
                    <el-image
                      :src="img"
                      :preview-src-list="value"
                      :initial-index="index"
                      fit="cover"
                      style="width: 100px; height: 100px; margin-right: 10px; border-radius: 4px;"
                      :lazy="true"
                    >
                      <template #error>
                        <div class="image-error">
                          <el-icon><Picture /></el-icon>
                          <div>加载失败</div>
                        </div>
                      </template>
                    </el-image>
                  </div>
                </div>
                <span v-else class="clinical-value">{{ value || '未填写' }}</span>
              </el-descriptions-item>
            </el-descriptions>
          </div>
          <el-empty v-else description="暂无临床信息" />
        </el-card>

        <!-- 检测项目详情 -->
        <el-card class="detail-section" v-if="selectedOrder.serviceItemList && selectedOrder.serviceItemList.length > 0">
          <template #header>
            <div class="section-header">
              <h3><el-icon><List /></el-icon> 检测项目</h3>
            </div>
          </template>
          <div v-for="(item, index) in selectedOrder.serviceItemList" :key="index" class="service-item">
            <el-descriptions :column="2" border>
              <el-descriptions-item label="检测编码" label-class-name="desc-label">
                <el-tag type="primary">{{ item.limsTestCode || '未分配' }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="样本数量" label-class-name="desc-label">
                {{ item.sampleCount != null ? item.sampleCount : (item.samplerInfoList ? item.samplerInfoList.length : 0) }} 个
              </el-descriptions-item>
            </el-descriptions>
            
            <!-- 样本详细信息 -->
            <div v-if="item.samplerInfoList && item.samplerInfoList.length > 0" class="sample-details">
              <div class="sample-details-header">
                <h4>样本详细信息</h4>
              </div>
              <el-table
                :data="item.samplerInfoList"
                border
                size="small"
                :row-class-name="getRowClassName"
                :span-method="({ row, column, rowIndex, columnIndex }) => getSpanMethod(item, row, column, rowIndex, columnIndex)"
              >
                <el-table-column prop="samplerCode" label="样本编码" width="150" />
                <el-table-column label="样本用途" width="100">
                  <template #default="scope">
                    <el-tag :type="scope.row.samplePurpose ? 'success' : 'info'" size="small">
                      {{ scope.row.samplePurpose ? '实验' : '备用' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="sampleTypeName" label="样本类型" width="120" />
                <el-table-column label="取样方式" width="120">
                  <template #default="scope">
                    {{ getSamplingTypeText(scope.row.samplingType) }}
                  </template>
                </el-table-column>
                <el-table-column prop="timeSampling" label="取样时间" width="160" />
                <el-table-column prop="sampleReceiveTime" label="接收时间" width="160" />
                <el-table-column label="是否终止" width="100">
                  <template #default="scope">
                      <el-tag :type="(scope.row.submissionCount && scope.row.submissionCount > 0) ? 'success' : 'info'" size="small" style="display:flex;justify-content:center;">
                      {{ (scope.row.submissionCount && scope.row.submissionCount > 0) ? '已提交' : '否' }}
                      </el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="histologicOrigin" label="组织来源" min-width="150" />
                <el-table-column label="样本接收状态" width="120" align="center">
                  <template #default="scope">
                    <el-tag v-if="isSampleStopped(scope.row.samplerCode)" type="success" size="small">已完成</el-tag>
                    <el-tag v-else-if="isSampleConfirmed(scope.row.samplerCode)" type="success" size="small">已确认</el-tag>
                    <el-tag v-else type="info" size="small">待确认</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="样本接收确认" width="140" align="center">
                  <template #default="scope">
                    <div style="display: flex; flex-direction: column; justify-content: center; height: 100%;">
                      <el-button
                        v-if="!isOrderSamplesConfirmed(item) && !isOrderCompleted(item.limsTestCode)"
                        type="primary"
                        size="small"
                        :loading="isOrderConfirming(item)"
                        @click="confirmOrderSamples(item)"
                      >
                        确认接收
                      </el-button>
                      <el-tag v-else-if="isOrderSamplesConfirmed(item)" type="success" size="small">已确认</el-tag>
                      <el-tag v-else type="success" size="small">已完成</el-tag>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column label="实验结果提交" width="140" align="center">
                  <template #default="scope">
                    <div style="display: flex; flex-direction: column; justify-content: center; height: 100%;">
                      <!-- 单样本检测项目：直接提交 -->
                      <el-button
                        v-if="selectedOrder.status !== 2 && !hasMultipleSamples(item) && !isSampleStopped(scope.row.samplerCode) && isSampleConfirmed(scope.row.samplerCode) && !isReportSubmitted(scope.row.samplerCode) && item.status !== 3 && !isOrderCompleted(item.limsTestCode)"
                        type="warning"
                        size="small"
                        @click="showReportForm(item.limsTestCode, scope.row.samplerCode)"
                      >
                        提交实验结果
                      </el-button>
                      <!-- 多样本检测项目：合并提交按钮 -->
                      <el-button
                        v-if="selectedOrder.status !== 2 && hasMultipleSamples(item) && !isOrderReportsSubmitted(item) && !isOrderCompleted(item.limsTestCode) && isOrderSamplesConfirmed(item)"
                        type="warning"
                        size="small"
                        :loading="isOrderSubmittingReports(item)"
                        @click="submitOrderReports(item)"
                      >
                        提交实验结果
                      </el-button>
                      <el-tag v-else-if="isOrderReportsSubmitted(item)" type="success" size="small">已提交</el-tag>
                      <el-tag v-else-if="isOrderCompleted(item.limsTestCode)" type="success" size="small">已完成</el-tag>
                      <el-tag v-else-if="selectedOrder.status === 2" type="danger" size="small">已停止检测</el-tag>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column 
                  v-if="shouldShowResubmitColumn(item)" 
                  label="重新提交实验结果" 
                  width="160" 
                  align="center"
                >
                  <template #default="scope">
                    <div style="display: flex; flex-direction: column; justify-content: center; height: 100%;">
                      <!-- 重新提交实验结果（按检测项目级别，无论单样本还是多样本） -->
                      <el-button
                        v-if="selectedOrder.status !== 2 && (isOrderReportsSubmitted(item) || isOrderCompleted(item.limsTestCode))"
                        type="danger"
                        size="small"
                        :loading="isOrderSubmittingReports(item)"
                        @click="submitOrderReports(item, true)"
                      >
                        重新提交
                      </el-button>
                    </div>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </el-card>
        <el-empty v-else description="暂无检测项目" />
      </div>
      
      <template #footer>
        <span class="dialog-footer">
          <el-button type="success" @click="exportCurrentOrder" :loading="exportLoading" size="large">
            <el-icon><Download /></el-icon>
            导出此订单
          </el-button>
          <el-button @click="dialogVisible = false" size="large">关闭</el-button>
        </span>
       </template>
     </el-dialog>
     
   </div>

   <!-- 实验结果提交表单 -->
   <ReportSubmissionForm
     :visible="reportFormVisible"
     @update:visible="reportFormVisible = $event"
     :service-bill-id="selectedOrder?.serviceBillId"
     :goods-code="currentGoodsCode"
     :sample-code-list="currentSampleCodeList"
     :sample-info-list="currentSampleInfoList"
     @submit-success="handleReportSubmitted"
   />

   <!-- 按时间范围导出对话框 -->
   <el-dialog
     v-model="timeRangeDialogVisible"
     title="按时间范围导出订单"
     width="500px"
   >
     <el-form :model="timeRangeForm" label-width="120px">
       <el-form-item label="按月份导出">
         <el-date-picker
           v-model="timeRangeForm.yearMonth"
           type="month"
           placeholder="选择月份"
           format="YYYY-MM"
           value-format="YYYY-MM"
           style="width: 100%"
         />
         <div style="margin-top: 8px; color: #909399; font-size: 12px;">
           选择要导出的月份，例如：2024-01
         </div>
       </el-form-item>
       
       <el-divider>或</el-divider>
       
       <el-form-item label="按时间范围">
         <div style="display: flex; flex-direction: column; gap: 12px;">
           <el-date-picker
             v-model="timeRangeForm.startTime"
             type="datetime"
             placeholder="选择开始时间"
             format="YYYY-MM-DD HH:mm:ss"
             value-format="YYYY-MM-DD HH:mm:ss"
             style="width: 100%"
           />
           <el-date-picker
             v-model="timeRangeForm.endTime"
             type="datetime"
             placeholder="选择结束时间"
             format="YYYY-MM-DD HH:mm:ss"
             value-format="YYYY-MM-DD HH:mm:ss"
             style="width: 100%"
           />
         </div>
         <div style="margin-top: 8px; color: #909399; font-size: 12px;">
           选择开始时间和结束时间，导出该时间范围内的订单
         </div>
       </el-form-item>
     </el-form>
     
     <template #footer>
       <span class="dialog-footer">
         <el-button @click="timeRangeDialogVisible = false">取消</el-button>
         <el-button type="primary" @click="exportOrdersByTime" :loading="exportLoading">
           导出
         </el-button>
       </span>
     </template>
   </el-dialog>

 </template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { ElMessage } from 'element-plus'
import { 
  Refresh, 
  DocumentCopy, 
  User, 
  House, 
  DataAnalysis, 
  Files, 
  Notebook, 
  List, 
  Picture,
  Upload,
  Download,
  ArrowDown,
  Search,
  Close,
  RefreshLeft,
  Calendar
} from '@element-plus/icons-vue'
import { 
  getOrderListPage, 
  confirmSampleReceived as apiConfirmSampleReceived,
  exportSingleOrder as apiExportSingleOrder,
  exportBatchOrders as apiExportBatchOrders,
  exportAllOrders as apiExportAllOrders,
  exportOrdersByTime as apiExportOrdersByTime
} from '../api/orderApi.js'
import ReportSubmissionForm from './ReportSubmissionForm.vue'
import { 
  parseClinicalInfo, 
  parseClinicalInfoData, 
  getSexText, 
  getStatusText, 
  getStatusTagType,
  formatClinicalInfoForCard 
} from '../utils/clinicalInfoParser.js'
import websocketService from '../services/websocketService.js'
import { useAuthStore } from '../store/authStore.js'

// 权限 / 登录状态
const auth = useAuthStore()

// 响应式数据
const loading = ref(false)
const orderList = ref([])
const dialogVisible = ref(false)
const selectedOrder = ref(null)

// 分页相关状态
const pagination = reactive({
  current: 1,      // 当前页码
  pageSize: 20,    // 每页条数
  total: 0,        // 总数据量
  pageSizes: [20, 50, 100, 200], // 每页显示选项
  showSizeChanger: true,
  showQuickJumper: true,
  showTotal: true
})

// 搜索相关状态
const searchForm = reactive({
  serviceBillId: '',
  patientName: ''
})

 // 样本确认状态管理
 const confirmedSamples = ref(new Set()) // 已确认的样本编码集合
 const confirmingSet = ref(new Set()) // 正在确认中的样本编码集合
 
// 移除冗余的报告提交状态管理，使用后端的终止状态即可
 

// 订单选择状态管理
const selectedOrderIds = ref([]) // 选中的订单ID列表

// 导出状态管理
const exportLoading = ref(false)

 // 实验结果提交相关状态
const reportFormVisible = ref(false)
const currentGoodsCode = ref('')
const currentSampleCodeList = ref([])
const currentSampleInfoList = ref([])

// 获取订单列表（分页）
const fetchOrderList = async (serviceBillId = null, patientName = null) => {
  loading.value = true
  try {
    const response = await getOrderListPage(
      serviceBillId, 
      patientName, 
      pagination.current, 
      pagination.pageSize
    )
    
    // 匹配后端返回的数据结构：{code: 200, msg: "success", data: {records: [...], total: 100, ...}}
    if (response && response.code === 200) {
      const pageData = response.data || {}
      orderList.value = pageData.records || []
      pagination.total = pageData.total || 0
      
      // 构建查询描述
      let action = '查询所有订单'
      if (serviceBillId && patientName) {
        action = `查询订单ID ${serviceBillId} 且患者姓名包含 "${patientName}"`
      } else if (serviceBillId) {
        action = `查询订单ID ${serviceBillId}`
      } else if (patientName) {
        action = `查询患者姓名包含 "${patientName}"`
      }
      
      ElMessage.success(`${action}成功，共 ${pagination.total} 条记录`)
    } else {
      ElMessage.error(response?.msg || '获取订单列表失败')
      orderList.value = []
      pagination.total = 0
    }
  } catch (error) {
    ElMessage.error('网络请求失败，请检查后端服务')
    orderList.value = []
    pagination.total = 0
  } finally {
    loading.value = false
  }
}

// 刷新列表
const refreshList = () => {
  fetchOrderList()
}

// 执行搜索（直接调用后端API）
const handleSearch = async () => {
  try {
    // 搜索时重置到第一页
    pagination.current = 1
    const serviceBillId = searchForm.serviceBillId ? parseInt(searchForm.serviceBillId) : null
    const patientName = searchForm.patientName ? searchForm.patientName.trim() : null
    await fetchOrderList(serviceBillId, patientName)
  } catch (error) {
    ElMessage.error('查询失败: ' + error.message)
  }
}

// 清空搜索
const clearSearch = () => {
  // 重置搜索表单
  searchForm.serviceBillId = ''
  searchForm.patientName = ''
  
  // 重置分页到第一页
  pagination.current = 1
  
  // 重新获取所有订单
  fetchOrderList()
  
  ElMessage.success('查询条件已清空，重新获取所有订单')
}

// 分页相关方法
const handlePageChange = (page) => {
  pagination.current = page
  fetchOrderList(
    searchForm.serviceBillId ? parseInt(searchForm.serviceBillId) : null,
    searchForm.patientName ? searchForm.patientName.trim() : null
  )
}

const handlePageSizeChange = (size) => {
  pagination.pageSize = size
  pagination.current = 1 // 重置到第一页
  fetchOrderList(
    searchForm.serviceBillId ? parseInt(searchForm.serviceBillId) : null,
    searchForm.patientName ? searchForm.patientName.trim() : null
  )
}

// 计算属性：检查是否有搜索条件
const hasSearchCondition = computed(() => {
  return searchForm.serviceBillId || searchForm.patientName || searchForm.doctor
})

// 获取搜索按钮文本
const getSearchButtonText = () => {
  const hasServiceBillId = searchForm.serviceBillId && searchForm.serviceBillId.trim()
  const hasPatientName = searchForm.patientName && searchForm.patientName.trim()
  
  if (hasServiceBillId && hasPatientName) {
    return '多条件查询'
  } else if (hasServiceBillId) {
    return '查询指定订单'
  } else if (hasPatientName) {
    return '按患者姓名查询'
  } else {
    return '查询所有订单'
  }
}

// 查看详情
const viewDetail = async (order) => {
  try {
    // 使用分页接口获取指定订单的详细信息
    const response = await getOrderListPage(order.serviceBillId, null, 1, 1)
    
    // 匹配后端返回的数据结构：{code: 200, msg: "success", data: {records: [...], total: 1, ...}}
    if (response && response.code === 200 && response.data && response.data.records && response.data.records.length > 0) {
      selectedOrder.value = response.data.records[0]
      
      // 初始化已确认样本的状态
      initializeConfirmedSamples()
      
      dialogVisible.value = true
      ElMessage.success('订单详情加载成功')
    } else {
      ElMessage.error(response?.msg || '获取订单详情失败')
    }
  } catch (error) {
    ElMessage.error('获取订单详情失败：' + error.message)
  }
}

// 获取临床信息预览
const getClinicalPreview = (order) => {
  const clinicalData = parseClinicalInfoData(order.clinicalInfoData)
  return formatClinicalInfoForCard(clinicalData, 3)
}

// 获取详细临床信息
const getDetailedClinicalInfo = (order) => {
  const rawInfo = parseClinicalInfo(order.clinicalInfo)
  const structuredInfo = parseClinicalInfoData(order.clinicalInfoData)
  
  // 合并两种信息源
  return { ...structuredInfo, ...rawInfo }
}

// 格式化日期
const formatDate = (dateString) => {
  if (!dateString) return ''
  try {
    const date = new Date(dateString)
    return date.toLocaleString('zh-CN', {
      year: 'numeric',
      month: '2-digit', 
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit'
    })
  } catch (error) {
    return dateString
  }
}

// 格式化出报告日期（2月前的订单不显示"未出报告"）
const formatReportTime = (order) => {
  // 如果有reportTime，直接显示
  if (order.reportTime) {
    return formatDate(order.reportTime)
  }
  
  // 判断样本时间是否在2026年2月之前
  const sampleTime = getExperimentSampleTime(order)
  if (sampleTime) {
    try {
      const sampleDate = new Date(sampleTime)
      const feb2026 = new Date('2026-02-01')
      // 2月前的订单不显示"未出报告"
      if (sampleDate < feb2026) {
        return '-'
      }
    } catch (e) {
      // 解析失败，显示"未出报告"
    }
  }
  
  return '未出报告'
}

// 获取实验样本的接收时间
const getExperimentSampleTime = (order) => {
  if (!order.serviceItemList) return ''
  
  // 遍历所有检测项目，找到实验用途的样本
  for (const item of order.serviceItemList) {
    if (item.samplerInfoList) {
      for (const sample of item.samplerInfoList) {
        // 如果是实验样本（samplePurpose为truthy值）且有接收时间
        if (sample.samplePurpose && sample.sampleReceiveTime) {
          return formatDate(sample.sampleReceiveTime)
        }
      }
    }
  }
  
  // 如果没有找到实验样本的接收时间，则使用原有的sampleTime
  return formatDate(order.sampleTime)
}

// 获取临床信息数据
const getClinicalInfoData = (order) => {
  if (!order.clinicalInfoData) return null
  try {
    const data = typeof order.clinicalInfoData === 'string' 
      ? JSON.parse(order.clinicalInfoData) 
      : order.clinicalInfoData
    return data
  } catch (error) {
    return null
  }
}

// 获取样本取样方式文本
const getSamplingTypeText = (type) => {
  switch (type) {
    case 0: return '默认'
    case 1: return '手术组织'
    case 2: return '穿刺组织'
    default: return '未知'
  }
}

// 获取订单类型文本
const getOrderTypeText = (type) => {
  switch (type) {
    case 1: return '门诊'
    case 2: return '住院'
    case 7: return '其他'
    default: return '未知'
  }
}

// 获取订单类型标签类型
const getOrderTypeTagType = (type) => {
  switch (type) {
    case 1: return 'success'  // 门诊 - 绿色
    case 2: return 'warning'  // 住院 - 橙色
    case 7: return 'info'     // 其他 - 蓝色
    default: return 'danger'  // 未知 - 红色
  }
}

// 初始化已确认样本状态
const initializeConfirmedSamples = () => {
  // 清空现有状态
  confirmedSamples.value.clear()
  
  // 根据后端数据初始化已确认样本
  if (selectedOrder.value?.serviceItemList) {
    selectedOrder.value.serviceItemList.forEach(item => {
      if (item.samplerInfoList) {
        item.samplerInfoList.forEach(sample => {
          if (sample.confirmed === 1) {
            confirmedSamples.value.add(sample.samplerCode)
          }
        })
      }
    })
  }
}

// 检查是否为检测项目中的第一个样本
const isFirstSampleInOrder = (samplerCode, serviceItem) => {
  if (!serviceItem?.samplerInfoList || serviceItem.samplerInfoList.length === 0) return false
  
  // 返回是否是当前检测项目中的第一个样本
  return serviceItem.samplerInfoList[0].samplerCode === samplerCode
}

// 检查检测项目的所有样本是否已确认
// 只检查实验类型的样本（samplePurpose=true），备用样本不影响流程进度
const isOrderSamplesConfirmed = (serviceItem) => {
  if (!serviceItem?.samplerInfoList) return false
  
  // 过滤出实验类型的样本
  const experimentSamples = serviceItem.samplerInfoList.filter(sample => sample.samplePurpose === true)
  
  // 如果没有实验样本，认为已确认
  if (experimentSamples.length === 0) return true
  
  // 检查所有实验样本是否已确认或已终止
  for (const sample of experimentSamples) {
    if (!isSampleConfirmed(sample.samplerCode) && !isSampleStopped(sample.samplerCode)) {
      return false
    }
  }
  return true
}

// 检查检测项目是否正在确认中
const isOrderConfirming = (serviceItem) => {
  if (!serviceItem?.samplerInfoList) return false
  
  for (const sample of serviceItem.samplerInfoList) {
    if (isConfirming(sample.samplerCode)) {
      return true
    }
  }
  return false
}

// 确认整个订单的所有样本
const confirmOrderSamples = async (serviceItem) => {
  if (!serviceItem?.samplerInfoList || serviceItem.samplerInfoList.length === 0) return
  
  // 获取第一个样本的编码作为代表
  const firstSampleCode = serviceItem.samplerInfoList[0].samplerCode
  
  await confirmSampleReceived(serviceItem.limsTestCode, firstSampleCode)
}

// 样本确认相关方法
const confirmSampleReceived = async (limsTestCode, samplerCode) => {
  try {
    // 获取当前订单的所有样本编码，并将它们都添加到正在确认中的集合
    const allSampleCodes = []
    if (selectedOrder.value?.serviceItemList) {
      selectedOrder.value.serviceItemList.forEach(item => {
        if (item.samplerInfoList) {
          item.samplerInfoList.forEach(sample => {
            allSampleCodes.push(sample.samplerCode)
            // 将所有样本都标记为正在确认中
            confirmingSet.value.add(sample.samplerCode)
          })
        }
      })
    }
    
    // 获取服务单ID
    const serviceBillId = selectedOrder.value?.serviceBillId
    if (!serviceBillId) {
      ElMessage.error('服务单ID不能为空')
      return
    }
      
    // 调用 API，传递服务单ID、产品编码（即检测编码）和当前订单的所有样本编码列表
    const response = await apiConfirmSampleReceived(serviceBillId, limsTestCode, allSampleCodes)
    
    // 检查响应结果 - 适配统一的{code, msg, data}格式
    if (response && response.code == "0") {
      // 成功 - 由于LIMS会将整个订单的所有样本都一起接收，所以需要更新整个订单的样本状态
      const currentTime = new Date().toLocaleString()
      
      // 更新整个订单下所有样本的确认状态
      if (selectedOrder.value?.serviceItemList) {
        selectedOrder.value.serviceItemList.forEach(item => {
          if (item.samplerInfoList) {
            item.samplerInfoList.forEach(sample => {
              // 将所有样本添加到已确认集合
              confirmedSamples.value.add(sample.samplerCode)
              // 更新接收时间和确认状态
              sample.sampleReceiveTime = currentTime
              sample.confirmed = 1  // 更新确认状态为已确认
            })
          }
        })
      }

      ElMessage.success('样本确认接收成功（已接收该订单下所有样本）')
      
      // 重新获取最新的订单列表数据，确保缓存同步
      await fetchOrderList(
        searchForm.serviceBillId ? parseInt(searchForm.serviceBillId) : null,
        searchForm.patientName ? searchForm.patientName.trim() : null
      )
      
      // 🔥 关键修复：如果详情对话框是打开的，需要刷新详情数据
      if (dialogVisible.value && selectedOrder.value) {
        try {
          const detailResponse = await getOrderListPage(selectedOrder.value.serviceBillId, null, 1, 1)
          if (detailResponse && detailResponse.code === 200 && detailResponse.data && detailResponse.data.records && detailResponse.data.records.length > 0) {
            selectedOrder.value = detailResponse.data.records[0]
            // 重新初始化确认状态
            initializeConfirmedSamples()
            console.log('✅ 详情对话框数据已刷新')
          }
        } catch (error) {
          console.warn('刷新详情数据失败:', error)
        }
      }
    } else {
      // 失败 - 继续显示按钮，显示后端返回的具体错误信息
      const errorMessage = response?.msg || '确认样本接收失败'
      ElMessage.error(errorMessage)
    }
  } catch (error) {
    // 现在只有真正的网络错误或服务器错误才会到这里
    ElMessage.error('网络错误或服务器错误，请重试')
  } finally {
    // 从正在确认中的集合移除所有样本
    if (selectedOrder.value?.serviceItemList) {
      selectedOrder.value.serviceItemList.forEach(item => {
        if (item.samplerInfoList) {
          item.samplerInfoList.forEach(sample => {
            confirmingSet.value.delete(sample.samplerCode)
          })
        }
      })
    }
  }
}

// 获取样本及其所属检测项目
const findSampleContext = (samplerCode) => {
  if (!selectedOrder.value?.serviceItemList) return null

  for (const item of selectedOrder.value.serviceItemList) {
    if (item.samplerInfoList) {
      const sample = item.samplerInfoList.find(s => s.samplerCode === samplerCode)
      if (sample) {
        return { sample, item }
      }
    }
  }
  return null
}

// 检查样本是否已确认
const isSampleConfirmed = (samplerCode) => {
  // 首先检查内存中的确认状态（用于实时更新）
  if (confirmedSamples.value.has(samplerCode)) {
    return true
  }
  
  const context = findSampleContext(samplerCode)
  if (!context) return false

  // confirmed为1表示已确认
  return context.sample.confirmed === 1
}

// 检查样本是否正在确认中
const isConfirming = (samplerCode) => {
  return confirmingSet.value.has(samplerCode)
}

// 检查报告是否已提交：样本终止或检测项目已完成均视为已提交
const isReportSubmitted = (samplerCode) => {
  const context = findSampleContext(samplerCode)
  if (!context) return false
  // 使用 submissionCount 字段判断：>0 表示已提交
  // 同时检查 reportTime 字段：存在则表示已提交过报告（兼容旧数据）
  // 保留 item.status===3 的兼容判断
  return (context.sample.submissionCount != null && context.sample.submissionCount > 0) 
    || context.sample.reportTime 
    || context.item?.status === 3
}

// 检查样本是否已终止
const isSampleStopped = (samplerCode) => {
  const context = findSampleContext(samplerCode)
  if (!context) return false
  // stopBindSampleCode 字段保留于数据库，但当前逻辑不再依据该字段决定前端行为
  return false
}


// 检查订单是否已完成
const isOrderCompleted = (goodsCode) => {
  const currentOrder = orderList.value.find(order => 
    order.serviceItemList && order.serviceItemList.some(item => item.limsTestCode === goodsCode)
  )
  return currentOrder && currentOrder.status === 3
}

// 检查检测项目是否有多个样本
const hasMultipleSamples = (item) => {
  return item.samplerInfoList && item.samplerInfoList.length > 1
}

// 检查是否应该显示重新提交列
const shouldShowResubmitColumn = (item) => {
  // 只有当实验结果已完成时才显示重新提交列
  return isOrderReportsSubmitted(item) || isOrderCompleted(item.limsTestCode)
}

 // 显示实验结果提交表单
const showReportForm = (goodsCode, samplerCode, isResubmit = false) => {
  // 如果不是重新提交，检查样本是否已确认
  if (!isResubmit && !isSampleConfirmed(samplerCode)) {
    ElMessage.warning('请先确认样本接收后再提交实验结果')
    return
  }

  // 获取当前检测项目信息
  let currentItem = null
  for (const order of orderList.value) {
    if (order.serviceItemList) {
      currentItem = order.serviceItemList.find(item => item.limsTestCode === goodsCode)
      if (currentItem) break
    }
  }

  // 检查是否为多样本订单，如果是则不允许单个提交
  if (currentItem && hasMultipleSamples(currentItem) && !isResubmit) {
    ElMessage.warning('该检测项目包含多个样本，请使用批量提交功能')
    return
  }

  // 设置当前提交的信息
  currentGoodsCode.value = goodsCode
  currentSampleCodeList.value = [samplerCode]
  
  // 获取样本详细信息
  if (currentItem && currentItem.samplerInfoList) {
    currentSampleInfoList.value = currentItem.samplerInfoList.filter(sample => 
      sample.samplerCode === samplerCode
    )
  } else {
    currentSampleInfoList.value = []
  }
  
  reportFormVisible.value = true
}


// 获取行类名
const getRowClassName = ({ row }) => {
  return isSampleStopped(row.samplerCode) ? 'stopped-sample-row' : ''
}



// 实验结果提交状态管理
const submittingReportsSet = ref(new Set()) // 正在提交报告的检测项目集合

// 检查订单的实验结果是否已提交
// 只检查实验类型的样本（samplePurpose=true），备用样本不影响流程结束
const isOrderReportsSubmitted = (item) => {
  return !!(item && item.status === 3)
}

// 检查订单是否正在提交实验结果
const isOrderSubmittingReports = (item) => {
  return submittingReportsSet.value.has(item.limsTestCode)
}

// 合并提交订单的所有样本实验结果
const submitOrderReports = async (item, isResubmit = false) => {
  if (!item || !item.samplerInfoList || item.samplerInfoList.length === 0) {
    ElMessage.warning('没有可提交的样本')
    return
  }
  
  // 如果不是重新提交，检查是否有未确认的样本
  if (!isResubmit && !isOrderSamplesConfirmed(item)) {
    ElMessage.warning('请先确认所有样本的接收状态')
    return
  }
  
  // 如果不是重新提交，检查是否已经提交过
  if (!isResubmit && isOrderReportsSubmitted(item)) {
    ElMessage.warning('该检测项目的实验结果已全部提交')
    return
  }
  
  // 获取可提交的样本编码
  let submitableSamples
  if (isResubmit) {
    // 重新提交时，重新提交全部实验类型样本
    submitableSamples = item.samplerInfoList.filter(sample => 
      sample.samplePurpose === true // 只处理实验类型样本
    )
  } else {
    // 首次提交时，获取已确认且未终止的实验样本
    submitableSamples = item.samplerInfoList.filter(sample => 
      sample.samplePurpose === true && // 只处理实验类型样本
      isSampleConfirmed(sample.samplerCode) && 
      !isReportSubmitted(sample.samplerCode)
    )
  }
  
  if (submitableSamples.length === 0) {
    ElMessage.warning(isResubmit ? '没有可重新提交的样本' : '没有可提交的样本')
    return
  }
  
  submittingReportsSet.value.add(item.limsTestCode)
  
  try {
    // 使用批量提交功能，提交所有可提交的样本
    currentGoodsCode.value = item.limsTestCode
    currentSampleCodeList.value = submitableSamples.map(sample => sample.samplerCode)
    currentSampleInfoList.value = submitableSamples // 传递完整的样本信息
    reportFormVisible.value = true
    
    ElMessage.success(`准备提交 ${submitableSamples.length} 个样本的实验结果`)
  } catch (error) {
    ElMessage.error('提交失败: ' + error.message)
  } finally {
    submittingReportsSet.value.delete(item.limsTestCode)
  }
}

// 处理实验结果提交成功
const handleReportSubmitted = async (result) => {
  ElMessage.success('实验结果提交成功')
 
  // 刷新订单列表以获取最新的样本状态
  await fetchOrderList(
    searchForm.serviceBillId ? parseInt(searchForm.serviceBillId) : null,
    searchForm.patientName ? searchForm.patientName.trim() : null
  )
  
  // 🔥 关键修复：如果详情对话框是打开的，需要刷新详情数据
  if (dialogVisible.value && selectedOrder.value) {
    try {
      const detailResponse = await getOrderListPage(selectedOrder.value.serviceBillId, null, 1, 1)
      if (detailResponse && detailResponse.code === 200 && detailResponse.data && detailResponse.data.records && detailResponse.data.records.length > 0) {
        selectedOrder.value = detailResponse.data.records[0]
        // 重新初始化确认状态
        initializeConfirmedSamples()
        console.log('✅ 实验结果提交后详情对话框数据已刷新')
      }
    } catch (error) {
      console.warn('刷新详情数据失败:', error)
    }
  }
}


// 订单选择相关方法
const handleSelectionChange = (selection) => {
  selectedOrderIds.value = selection.map(order => order.serviceBillId)
}

const toggleOrderSelection = (serviceBillId) => {
  const index = selectedOrderIds.value.indexOf(serviceBillId)
  if (index > -1) {
    selectedOrderIds.value.splice(index, 1)
  } else {
    selectedOrderIds.value.push(serviceBillId)
  }
}

const handleOrderCheck = (serviceBillId, checked) => {
  if (checked) {
    if (!selectedOrderIds.value.includes(serviceBillId)) {
      selectedOrderIds.value.push(serviceBillId)
    }
  } else {
    const index = selectedOrderIds.value.indexOf(serviceBillId)
    if (index > -1) {
      selectedOrderIds.value.splice(index, 1)
    }
  }
}

const clearSelection = () => {
  selectedOrderIds.value = []
}

// 导出相关方法
const downloadFile = (blob, filename) => {
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.URL.revokeObjectURL(url)
}

const exportSingleOrder = async (serviceBillId) => {
  exportLoading.value = true
  try {
    const blob = await apiExportSingleOrder(serviceBillId)
    const filename = `订单详情_${serviceBillId}_${new Date().toISOString().slice(0, 19).replace(/:/g, '')}.xlsx`
    downloadFile(blob, filename)
    ElMessage.success('订单导出成功')
  } catch (error) {
    ElMessage.error('导出失败: ' + error.message)
  } finally {
    exportLoading.value = false
  }
}

const exportSelectedOrders = async () => {
  if (selectedOrderIds.value.length === 0) {
    ElMessage.warning('请先选择要导出的订单')
    return
  }
  
  exportLoading.value = true
  try {
    const blob = await apiExportBatchOrders(selectedOrderIds.value)
    const filename = `批量订单详情_${selectedOrderIds.value.length}个订单_${new Date().toISOString().slice(0, 19).replace(/:/g, '')}.xlsx`
    downloadFile(blob, filename)
    ElMessage.success(`成功导出 ${selectedOrderIds.value.length} 个订单`)
    clearSelection()
  } catch (error) {
    ElMessage.error('批量导出失败: ' + error.message)
  } finally {
    exportLoading.value = false
  }
}

const exportAllOrders = async () => {
  exportLoading.value = true
  try {
    const blob = await apiExportAllOrders()
    const filename = `全部订单详情_${new Date().toISOString().slice(0, 19).replace(/:/g, '')}.xlsx`
    downloadFile(blob, filename)
    ElMessage.success('全部订单导出成功')
  } catch (error) {
    ElMessage.error('导出全部订单失败: ' + error.message)
  } finally {
    exportLoading.value = false
  }
}

const exportCurrentOrder = async () => {
  if (!selectedOrder.value?.serviceBillId) {
    ElMessage.error('没有可导出的订单')
    return
  }
  await exportSingleOrder(selectedOrder.value.serviceBillId)
}

const handleExportCommand = (command) => {
  switch (command) {
    case 'exportAll':
      exportAllOrders()
      break
    case 'exportSelected':
      exportSelectedOrders()
      break
    case 'exportByTime':
      showTimeRangeDialog()
      break
  }
}

// 关闭对话框
const handleClose = (done) => {
  selectedOrder.value = null
  done()
}

// WebSocket消息处理器
const handleOrderNotification = (notification) => {
  
  // 如果是新增或修改订单通知，自动刷新订单列表
  if (notification.type === 1 || notification.type === 2) {
    setTimeout(() => {
      fetchOrderList()
    }, 1000) // 延迟1秒刷新，确保后端数据已更新
  }
}

// 处理打开订单详情的全局事件
const handleOpenOrderDetail = async (event) => {
  const { orderId } = event.detail
  if (!orderId) return
  
  try {
    // 查找对应的订单
    let targetOrder = orderList.value.find(order => order.serviceBillId == orderId)
    
    if (targetOrder) {
      // 如果在当前列表中找到了订单，直接打开详情
      await viewDetail(targetOrder)
    } else {
      // 如果在当前列表中没有找到，通过API查询
      const response = await getOrderListPage(parseInt(orderId), null, 1, 1)
      if (response && response.code === 200 && response.data && response.data.records && response.data.records.length > 0) {
        await viewDetail(response.data.records[0])
      } else {
        ElMessage.error(`订单 ${orderId} 不存在或已被删除`)
      }
    }
  } catch (error) {
    ElMessage.error(`打开订单 ${orderId} 详情失败：${error.message}`)
  }
}

// 组件挂载时获取数据
onMounted(async () => {
  // 初始化过滤列表
  
  // 获取订单列表
  fetchOrderList()
  
  // 监听打开订单详情的全局事件
  window.addEventListener('openOrderDetail', handleOpenOrderDetail)

  websocketService.addMessageHandler(handleOrderNotification)
})

// 组件卸载时断开连接
onUnmounted(() => {
  // 移除全局事件监听器
  window.removeEventListener('openOrderDetail', handleOpenOrderDetail)
  
  // 移除消息处理器
  websocketService.removeMessageHandler(handleOrderNotification)
})

// 表格单元格合并方法
const getSpanMethod = (item, row, column, rowIndex, columnIndex) => {
  // 获取样本接收确认列的索引（现在是第9列）
  const confirmColumnIndex = 9 // 样本接收确认列的索引（根据表格列数调整）
  // 获取实验结果提交列的索引（现在是第10列）
  const submitColumnIndex = 10 // 实验结果提交列的索引
  
  // 动态计算重新提交列的索引（如果显示的话是第11列）
  const resubmitColumnIndex = shouldShowResubmitColumn(item) ? 11 : -1
  
  // 需要合并的列：确认列、提交列、重新提交列（如果显示）
  const columnsToMerge = [confirmColumnIndex, submitColumnIndex]
  if (resubmitColumnIndex !== -1) {
    columnsToMerge.push(resubmitColumnIndex)
  }
  
  if (columnsToMerge.includes(columnIndex)) {
    // 只在第一行显示按钮，其他行隐藏
    if (rowIndex === 0) {
      return {
        rowspan: item.samplerInfoList?.length || 1,
        colspan: 1
      }
    } else {
      return {
        rowspan: 0,
        colspan: 0
      }
    }
  }
  
  // 其他列正常显示
  return {
    rowspan: 1,
    colspan: 1
  }
}

// 按时间范围导出相关状态
const timeRangeDialogVisible = ref(false)
const timeRangeForm = reactive({
  yearMonth: '',
  startTime: '',
  endTime: ''
})

// 显示时间范围选择对话框
const showTimeRangeDialog = () => {
  // 重置表单，默认设置为当前月份
  const now = new Date()
  timeRangeForm.yearMonth = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
  timeRangeForm.startTime = ''
  timeRangeForm.endTime = ''
  timeRangeDialogVisible.value = true
}

// 按时间范围导出订单
const exportOrdersByTime = async () => {
  exportLoading.value = true
  try {
    const yearMonth = timeRangeForm.yearMonth ? timeRangeForm.yearMonth.trim() : null
    const startTime = timeRangeForm.startTime ? timeRangeForm.startTime.trim() : null
    const endTime = timeRangeForm.endTime ? timeRangeForm.endTime.trim() : null
    
    if (!yearMonth && (!startTime || !endTime)) {
      ElMessage.warning('请选择月份或填写开始时间和结束时间')
      return
    }
    
    if (startTime && endTime && new Date(startTime) > new Date(endTime)) {
      ElMessage.warning('开始时间不能晚于结束时间')
      return
    }
    
    const blob = await apiExportOrdersByTime(yearMonth, startTime, endTime)
    const timeStr = yearMonth || `${startTime}_${endTime}`.replace(/[: ]/g, '')
    const filename = `订单导出_${timeStr}_${new Date().toISOString().slice(0, 19).replace(/:/g, '')}.xlsx`
    downloadFile(blob, filename)
    
    const successMsg = yearMonth 
      ? `成功导出 ${yearMonth} 的订单` 
      : `成功导出 ${startTime} 至 ${endTime} 的订单`
    ElMessage.success(successMsg)
    
    timeRangeDialogVisible.value = false
  } catch (error) {
    ElMessage.error('按时间范围导出失败: ' + error.message)
  } finally {
    exportLoading.value = false
  }
}

// 导出函数供模板使用
defineExpose({
  refreshList,
  getSexText,
  getStatusText,
  getStatusTagType,
  getOrderTypeText,
  getOrderTypeTagType,
  formatDate
})
</script>

<style scoped>
.order-list-container {
  padding: 24px;
  background: #f8fafc;
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 20px;
  box-sizing: border-box;
  min-height: 0;
}

/* 搜索区域样式 */
.search-section {
  flex-shrink: 0;
}

.search-card {
  border-radius: 12px;
  box-shadow: none;
  background: #fff;
  border: 1px solid #e2e8f0;
}

.search-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.search-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  color: #2d3748;
  font-size: 18px;
  font-weight: 600;
}

.search-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.search-form {
  margin-bottom: 0;
}

.search-form .el-form-item {
  margin-bottom: 12px;
}

.search-result-info {
  margin-top: 16px;
}


.order-list {
  background: #fff;
  border-radius: 12px;
  box-shadow: none;
  border: 1px solid #e2e8f0;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  width: 100%;
  margin: 0;
  padding: 0;
  overflow: hidden;
}

.order-list :deep(.el-table) {
  flex: 1;
  min-height: 0;
  margin-top: 0;
  border-radius: 12px;
  box-shadow: none;
}

.order-list :deep(.el-table__inner-wrapper),
.order-list :deep(.el-table__body-wrapper) {
  height: 100%;
}

.pagination-container {
  padding: 16px;
  display: flex;
  justify-content: center;
  background: #fff;
  border-top: 1px solid #f1f5f9;
  flex-shrink: 0;
}

.batch-selection-info {
  margin-bottom: 20px;
}

.selection-actions {
  display: flex;
  gap: 12px;
  align-items: center;
}

.order-detail {
  padding: 16px;
}

.order-detail-dialog :deep(.el-dialog__header) {
  border-bottom: none;
  padding: 20px 24px 10px;
}

.order-detail-dialog :deep(.el-dialog__body) {
  background: #f5f6fb;
  border-radius: 0 0 18px 18px;
  max-height: calc(100vh - 200px);
  overflow: auto;
  padding: 0 24px 24px;
}

.dialog-header {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.header-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 20px;
  font-weight: 600;
  color: #1f2a37;
}

.header-subtitle {
  font-size: 13px;
  color: #6b7280;
}

.detail-section {
  margin-bottom: 20px;
}

.detail-section:last-child {
  margin-bottom: 0;
}

.section-header {
  display: flex;
  align-items: center;
  gap: 8px;
}

.section-header h3 {
  margin: 0;
  color: #303133;
  font-size: 16px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.patient-name {
  font-weight: bold;
  font-size: 16px;
  color: #409EFF;
}

.clinical-info-container {
  min-height: 100px;
}

.clinical-value {
  font-size: 14px;
  line-height: 1.5;
  white-space: pre-wrap;
}

.image-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 8px;
}

.image-item {
  position: relative;
}

.image-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100px;
  height: 100px;
  background-color: #f5f7fa;
  border: 1px dashed #dcdfe6;
  border-radius: 4px;
  font-size: 12px;
  color: #909399;
}

.service-item {
  margin-bottom: 20px;
  padding: 16px;
  background-color: #f8f9fa;
  border-radius: 8px;
  border-left: 4px solid #409EFF;
}

.sample-details {
  margin-top: 16px;
}

.sample-details-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}


.sample-details h4 {
  margin: 0;
  color: #606266;
  font-size: 14px;
}

.dialog-footer {
  text-align: right;
}

:deep(.desc-label) {
  background-color: #f8f9fa !important;
  font-weight: 600 !important;
  color: #606266 !important;
  width: 140px !important;
}

/* 已终止样本行的样式 */
.stopped-sample-row {
  background-color: #fef0f0;
}

.stopped-sample-row .el-checkbox {
  pointer-events: none;
}

.stopped-sample-row .el-checkbox.is-disabled .el-checkbox__input {
  background-color: #f5f7fa;
  border-color: #dcdfe6;
}

.stopped-sample-row .el-checkbox.is-disabled .el-checkbox__input.is-checked {
  background-color: #f5f7fa;
  border-color: #dcdfe6;
}

.stopped-sample-row .el-checkbox.is-disabled .el-checkbox__input.is-indeterminate {
  background-color: #f5f7fa;
  border-color: #dcdfe6;
}

/* 空状态样式 */
.empty-state {
  text-align: center;
  padding: 60px 20px;
  color: #909399;
}

.empty-state .el-icon {
  font-size: 64px;
  margin-bottom: 16px;
  color: #c0c4cc;
}

.empty-state p {
  font-size: 16px;
  margin: 0;
}

/* 表格样式优化 - 现代简洁风格 */
.el-table {
  border-radius: 12px;
  overflow: hidden;
  --el-table-border-color: #f1f5f9;
  --el-table-header-bg-color: #fff;
}

.el-table th {
  background: #fff !important;
  color: #64748b !important;
  font-weight: 500;
  font-size: 13px;
  border-bottom: 1px solid #e2e8f0 !important;
  height: 48px;
  line-height: 48px;
  padding: 0 12px !important;
}

.el-table td {
  border-color: #f1f5f9;
  height: auto !important;
  padding: 16px 12px !important;
  vertical-align: middle;
  line-height: 1.6;
  font-size: 14px;
  color: #1e293b;
}

/* 强制覆盖Element-UI默认样式 */
.el-table .el-table__body-wrapper .el-table__body tbody tr td {
  height: auto !important;
  padding: 16px 12px !important;
}

.el-table .el-table__body-wrapper .el-table__body tbody tr {
  height: auto !important;
}

.el-table tbody tr {
  border-bottom: 1px solid #f1f5f9;
}

.el-table tbody tr:hover > td {
  background-color: #f8fafc !important;
  transition: all 0.2s ease;
}

.el-table tbody tr:last-child {
  border-bottom: none;
}

/* 表格内容对齐 */
.el-table .cell {
  padding-left: 8px;
  padding-right: 8px;
}

/* 订单号链接样式 */
.el-link {
  font-weight: 500;
  font-size: 14px;
}

/* 表格斑马纹效果 */
.el-table--striped .el-table__body tr.el-table__row--striped td {
  background-color: #fafafa;
}

.el-table--striped .el-table__body tr.el-table__row--striped:hover td {
  background-color: #f8fafc !important;
}

/* 状态标签样式 */
.el-tag {
  border-radius: 6px;
  font-weight: 500;
  margin: 2px 0;
  padding: 4px 8px;
}

.el-tag--small {
  padding: 2px 6px;
  font-size: 12px;
}

/* 按钮样式优化 */
.el-button {
  border-radius: 8px;
  font-weight: 500;
  transition: all 0.3s ease;
  margin: 0 2px;
}

.el-button:hover {
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(0,0,0,0.15);
}

.el-button--small {
  padding: 8px 12px;
  font-size: 12px;
}

/* 表格内按钮组样式 */
.table-actions {
  display: flex;
  gap: 4px;
  align-items: center;
  justify-content: flex-start;
  flex-wrap: wrap;
}

.table-actions .el-button {
  margin: 2px;
  min-width: 60px;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .order-list-container {
    padding: 8px;
  }
  
  .page-header {
    flex-direction: column;
    gap: 16px;
    text-align: center;
    padding: 16px;
  }
  
  .header-left {
    flex-direction: column;
    gap: 12px;
  }
  
  .header-actions {
    justify-content: center;
    flex-wrap: wrap;
  }
  
  .page-header h1 {
    font-size: 20px;
  }
  
  /* 搜索表单响应式 */
  .search-section {
    margin-bottom: 12px;
  }

  .search-card {
    border-radius: 8px;
  }

  .search-form {
    flex-direction: column;
  }
  
  .search-form .el-form-item {
    width: 100%;
    margin-bottom: 16px;
  }
  
  .search-form .el-input {
    width: 100% !important;
  }

  .search-header {
    flex-direction: column;
    gap: 12px;
    align-items: stretch;
  }

  .search-title {
    text-align: center;
  }

  .search-actions {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .search-actions .el-button {
    width: 100%;
    margin: 0;
  }
  
  /* 表格响应式 */
  .pagination-container {
    padding: 12px 8px;
  }

  .table-actions {
    flex-direction: column;
    gap: 4px;
  }

  .table-actions .el-button {
    width: 100%;
    margin: 0;
  }
}

@media (max-width: 480px) {
  .order-list-container {
    padding: 4px;
  }

  .search-card {
    padding: 12px;
  }

  .page-header {
    padding: 12px;
  }

  .page-header h1 {
    font-size: 18px;
  }
}

/* 触摸优化 */
@media (hover: none) and (pointer: coarse) {
  .search-actions .el-button,
  .table-actions .el-button {
    min-height: 44px;
    font-size: 16px;
  }

  .search-form .el-input__inner {
    min-height: 44px;
    font-size: 16px;
  }
}
</style>
