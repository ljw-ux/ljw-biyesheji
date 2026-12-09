<template>
  <div class="expense-page">
    <div class="page-banner">
      <h2>消费记账</h2>
      <p>收支记录 · 分类管理 · 预算执行 · 超支提醒</p>
    </div>
    <!-- 概览卡 -->
    <el-row :gutter="16" class="sum-row">
      <el-col :xs="24" :sm="8">
        <el-card shadow="never" class="summary-card">
          <div class="sum-flex">
            <div class="sum-icon icon-inc"><el-icon><Coin /></el-icon></div>
            <div class="sum-info">
              <div class="sum-label">{{ monthLabel }}收入</div>
              <div class="sum-value income">+{{ summary.income }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="8">
        <el-card shadow="never" class="summary-card">
          <div class="sum-flex">
            <div class="sum-icon icon-exp"><el-icon><ShoppingCart /></el-icon></div>
            <div class="sum-info">
              <div class="sum-label">{{ monthLabel }}支出</div>
              <div class="sum-value expense">-{{ summary.expense }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="8">
        <el-card shadow="never" class="summary-card">
          <div class="sum-flex">
            <div class="sum-icon icon-bud"><el-icon><Wallet /></el-icon></div>
            <div class="sum-info">
              <div class="sum-label">
                预算剩余（总预算 {{ summary.totalBudget }}）
                <el-button size="small" link type="primary" class="budget-set" @click="openBudget">设置</el-button>
              </div>
              <div class="sum-value" :class="summary.overTotal ? 'expense' : ''">{{ summary.remaining }}</div>
            </div>
          </div>
          <el-progress v-if="summary.totalBudget > 0" :percentage="usedPercent"
            :color="usedPercent >= 100 ? '#f56c6c' : usedPercent >= 80 ? '#e6a23c' : '#67c23a'" :stroke-width="6"
            style="margin-top: 8px" />
        </el-card>
      </el-col>
    </el-row>

    <div class="expense-grid">
      <!-- 左列：记一笔（含分类管理） -->
      <div class="left-col">
        <el-card shadow="never" class="quick-card">
          <template #header><b>记一笔</b></template>
          <el-form label-position="top" class="quick-form" @submit.prevent @keyup.enter="saveRecord">
            <el-form-item label="类型">
              <el-radio-group v-model="recordForm.type">
                <el-radio-button :value="2">支出</el-radio-button>
                <el-radio-button :value="1">收入</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="金额">
              <el-input-number v-model="recordForm.amount" :min="0.01" :max="9999999" :precision="2"
                :step="10" size="large" style="width: 100%" placeholder="0.00" />
            </el-form-item>
            <div class="form-grid">
              <el-form-item label="分类">
                <el-button plain class="cat-pick-btn" @click="catDialogVisible = true">
                  {{ categoryName(recordForm.categoryId) === '-' ? '选择分类' : categoryName(recordForm.categoryId) }}
                </el-button>
              </el-form-item>
              <el-form-item label="日期">
                <el-date-picker v-model="recordForm.recordDate" type="date" value-format="YYYY-MM-DD"
                  style="width: 100%" />
              </el-form-item>
            </div>
            <el-form-item label="备注">
              <el-input v-model="recordForm.note" placeholder="备注（可选）" maxlength="100" />
            </el-form-item>
            <el-button type="primary" :loading="saving" class="save-btn" @click="saveRecord">保存记录</el-button>
          </el-form>
        </el-card>
      </div>

      <!-- 右侧：收支明细 -->
      <el-card shadow="never" class="records-card">
        <template #header>
          <div class="card-head">
            <b>收支明细</b>
            <div>
              <el-date-picker v-model="filterMonth" type="month" value-format="YYYY-MM" placeholder="全部月份"
                clearable style="width: 130px" @change="onMonthChange" />
              <el-select v-model="filterType" placeholder="全部类型" clearable style="width: 110px; margin-left: 8px"
                @change="onFilterChange">
                <el-option label="支出" :value="2" />
                <el-option label="收入" :value="1" />
              </el-select>
            </div>
          </div>
        </template>
        <!-- 搜索筛选栏：关键词（备注/分类名）+ 分类 + 金额区间 -->
        <div class="filter-bar">
          <el-input v-model="filterKeyword" placeholder="关键词" clearable style="width: 190px"
            @keyup.enter="onFilterChange" @clear="onFilterChange">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-select v-model="filterCategoryId" placeholder="全部分类" clearable popper-class="select-cap6"
            style="width: 120px"
            @change="onFilterChange">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <el-input-number v-model="filterMinAmount" :min="0" :max="9999999" :controls="false" placeholder="最小金额"
            style="width: 110px" @change="onFilterChange" />
          <el-input-number v-model="filterMaxAmount" :min="0" :max="9999999" :controls="false" placeholder="最大金额"
            style="width: 110px" @change="onFilterChange" />
          <el-button size="small" plain @click="resetFilters">重置</el-button>
        </div>
        <el-table :data="records" height="100%" size="small">
          <el-table-column prop="recordDate" label="日期" width="110" />
          <el-table-column label="类型" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="row.type === 1 ? 'success' : 'danger'">
                {{ row.type === 1 ? '收入' : '支出' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="分类" width="110">
            <template #default="{ row }">{{ categoryName(row.categoryId) }}</template>
          </el-table-column>
          <el-table-column prop="note" label="备注" min-width="160">
            <template #default="{ row }">{{ row.note || '-' }}</template>
          </el-table-column>
          <el-table-column label="金额" width="120" align="right">
            <template #default="{ row }">
              <span class="amount" :class="row.type === 1 ? 'income' : 'expense'">
                {{ row.type === 1 ? '+' : '-' }}{{ row.amount }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="70" align="center">
            <template #default="{ row }">
              <el-button size="small" type="danger" link @click="removeRecord(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <span class="pager-total">共 {{ totalRecords }} 条</span>
          <el-pagination layout="prev, pager, next" :total="totalRecords" :page-size="15"
            :current-page="page" @current-change="(p: number) => { page = p; loadRecords() }" />
        </div>
      </el-card>
    </div>

    <!-- 分类设置对话框：点选分类用于记账，同时支持新增/改名/删除 -->
    <el-dialog v-model="catDialogVisible" title="分类设置" width="420px" align-center>
      <div class="cat-grid">
        <div v-for="c in categories" :key="c.id" class="cat-item"
          :class="{ active: recordForm.categoryId === c.id }" @click="selectCategory(c)">
          <span class="cat-name">{{ c.name }}</span>
          <span class="ops">
            <el-icon class="op" title="改名" @click.stop="renameCategory(c)"><Edit /></el-icon>
            <el-icon class="op danger" title="删除" @click.stop="removeCategory(c)"><Delete /></el-icon>
          </span>
        </div>
      </div>
      <div class="cat-add">
        <el-input v-model="newCategory" placeholder="新分类名" maxlength="10"
          @keyup.enter="addCategory" />
        <el-button type="primary" plain @click="addCategory">添加</el-button>
      </div>
      <div class="cat-tip">点击分类即可选中用于记账；点图标可改名/删除</div>
      <template #footer>
        <el-button type="primary" @click="catDialogVisible = false">完成</el-button>
      </template>
    </el-dialog>

    <!-- 预算设置对话框 -->
    <el-dialog v-model="budgetDialogVisible" title="预算设置（本月）" width="460px" align-center>
      <el-form label-width="90px">
        <el-form-item label="总预算">
          <el-input-number v-model="budgetForm.total" :min="0" :max="9999999" :precision="2" :step="100" style="width: 100%" />
        </el-form-item>
        <el-form-item v-for="c in categories" :key="c.id" :label="c.name">
          <el-input-number v-model="budgetForm.categories[c.id]" :min="0" :max="9999999" :precision="2"
            :step="50" style="width: 100%" placeholder="不设分类预算则留 0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="budgetDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveBudgetFn">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
defineOptions({ name: 'ExpenseView' })
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Coin, ShoppingCart, Wallet, Edit, Delete, Search } from '@element-plus/icons-vue'
import { confirmBox } from '../utils/confirm'
import {
  listCategories, createCategory, deleteCategory, updateCategory,
  listRecords, createRecord, deleteRecord,
  getBudget, saveBudget, getSummary,
  type ExpenseCategory, type ExpenseRecord, type MonthlySummary,
} from '../api/expense'

const categories = ref<ExpenseCategory[]>([])
const records = ref<ExpenseRecord[]>([])
const totalRecords = ref(0)
const page = ref(1)
const summary = ref<MonthlySummary>({
  month: '', income: 0, expense: 0, totalBudget: 0, remaining: 0, overTotal: false, categories: [],
})

const recordForm = reactive<{ type: number; amount: number | undefined; categoryId?: number; recordDate: string; note: string }>({
  type: 2, amount: undefined, recordDate: today(), note: '',
})
const newCategory = ref('')
const catDialogVisible = ref(false)
const filterMonth = ref<string | undefined>(undefined)
const filterType = ref<number | undefined>(undefined)
const filterKeyword = ref('')
const filterCategoryId = ref<number | undefined>(undefined)
const filterMinAmount = ref<number | undefined>(undefined)
const filterMaxAmount = ref<number | undefined>(undefined)
const saving = ref(false)
const budgetDialogVisible = ref(false)
const budgetForm = reactive<{ total: number; categories: Record<number, number> }>({ total: 0, categories: {} })

function today(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 概览卡月份标签：跟随 summary 返回月份（如 "12月"），与筛选联动 */
const monthLabel = computed(() => {
  const m = summary.value.month || today().slice(0, 7)
  return `${Number(m.slice(5))}月`
})

const usedPercent = computed(() => {
  if (!summary.value.totalBudget || summary.value.totalBudget <= 0) return 0
  return Math.min(Math.round((summary.value.expense / summary.value.totalBudget) * 100), 100)
})

function categoryName(id?: number) {
  if (!id) return '-'
  return categories.value.find((c) => c.id === id)?.name || '已删除'
}

async function loadAll() {
  categories.value = await listCategories()
  await loadSummary()
  await loadRecords()
}

async function loadSummary() {
  summary.value = await getSummary(filterMonth.value)
}

async function loadRecords() {
  const data = await listRecords({
    month: filterMonth.value,
    type: filterType.value,
    categoryId: filterCategoryId.value,
    keyword: filterKeyword.value.trim() || undefined,
    minAmount: filterMinAmount.value,
    maxAmount: filterMaxAmount.value,
    page: page.value,
  })
  records.value = data.list
  totalRecords.value = data.total
}

/** 月份变化联动概览卡与明细（概览按月份统计） */
function onMonthChange() {
  page.value = 1
  loadSummary()
  loadRecords()
}

/** 筛选变化时重置到第一页再加载 */
function onFilterChange() {
  page.value = 1
  loadRecords()
}

/** 清空全部搜索筛选条件并重新加载 */
function resetFilters() {
  filterKeyword.value = ''
  filterCategoryId.value = undefined
  filterMinAmount.value = undefined
  filterMaxAmount.value = undefined
  page.value = 1
  loadRecords()
}

async function saveRecord() {
  if (!recordForm.amount || recordForm.amount <= 0) {
    ElMessage.warning('请输入大于 0 的金额')
    return
  }
  saving.value = true
  try {
    await createRecord({ ...recordForm, amount: recordForm.amount })
    ElMessage.success('已记账')
    recordForm.amount = undefined
    recordForm.note = ''
    await loadSummary()
    await loadRecords()
  } finally {
    saving.value = false
  }
}

async function removeRecord(r: ExpenseRecord) {
  if (!(await confirmBox('删除这条记录？', '提示', { type: 'warning' }))) return
  await deleteRecord(r.id)
  ElMessage.success('已删除')
  await loadSummary()
  await loadRecords()
}

/** 弹窗内点选分类：回填记账表单并关闭弹窗 */
function selectCategory(c: ExpenseCategory) {
  recordForm.categoryId = c.id
  catDialogVisible.value = false
  ElMessage.success(`已选择分类「${c.name}」`)
}

async function addCategory() {
  const name = newCategory.value.trim()
  if (!name) return
  await createCategory(name)
  newCategory.value = ''
  categories.value = await listCategories()
}

/** 改名：prompt 输入新名，即时生效 */
async function renameCategory(c: ExpenseCategory) {
  const { value } = await ElMessageBox.prompt(`修改分类「${c.name}」的名称`, '改名', {
    inputValue: c.name,
    inputPattern: /\S+/,
    inputErrorMessage: '名称不能为空',
    inputValidator: (v: string) => v.trim().length <= 10 || '名称不能超过 10 个字',
  }).catch(() => ({ value: null }))
  const name = value?.trim()
  if (!name || name === c.name) return
  await updateCategory(c.id, name)
  ElMessage.success('已改名')
  categories.value = await listCategories()
}

async function removeCategory(c: ExpenseCategory) {
  if (!(await confirmBox(`删除分类「${c.name}」？已有记录的分类将显示为“已删除”`, '提示', { type: 'warning' }))) return
  await deleteCategory(c.id)
  if (recordForm.categoryId === c.id) recordForm.categoryId = undefined
  categories.value = await listCategories()
}

async function openBudget() {
  const b = await getBudget()
  budgetForm.total = b?.totalAmount || 0
  budgetForm.categories = {}
  if (b?.categoryJson) {
    try {
      const obj = JSON.parse(b.categoryJson) as Record<string, number>
      for (const [k, v] of Object.entries(obj)) {
        budgetForm.categories[Number(k)] = v
      }
    } catch {
      /* 忽略 */
    }
  }
  budgetDialogVisible.value = true
}

async function saveBudgetFn() {
  const catObj: Record<string, number> = {}
  for (const [k, v] of Object.entries(budgetForm.categories)) {
    if (v && v > 0) catObj[k] = v
  }
  // 各分类预算总和不得超过总预算
  const sum = Object.values(catObj).reduce((a, b) => a + b, 0)
  if (budgetForm.total > 0 && sum > budgetForm.total) {
    ElMessage.warning(`各分类预算总和（${sum.toFixed(2)}）不能超过总预算（${budgetForm.total.toFixed(2)}）`)
    return
  }
  saving.value = true
  try {
    await saveBudget({ total: budgetForm.total, categories: catObj })
    ElMessage.success('预算已保存')
    budgetDialogVisible.value = false
    await loadSummary()
  } finally {
    saving.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
/* 页面锁定视口高度：banner/概览固定 + 模块区填满剩余，页面不滚动 */
.expense-page {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 14px;
  overflow: hidden;
  padding: 4px;
}
.sum-row {
  flex-shrink: 0;
}
.expense-grid {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 16px;
}

/* ---- 概览卡：图标 + 金额 ---- */
.summary-card {
  min-height: 96px;
}
.sum-flex {
  display: flex;
  align-items: center;
  gap: 12px;
}
.sum-icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 19px;
  flex-shrink: 0;
}
.icon-inc {
  background: rgba(103, 194, 58, 0.12);
  color: #67c23a;
}
.icon-exp {
  background: rgba(245, 108, 108, 0.12);
  color: #f56c6c;
}
.icon-bud {
  background: rgba(99, 102, 241, 0.12);
  color: #6366f1;
}
.sum-info {
  flex: 1;
  min-width: 0;
}
.sum-label {
  font-size: 13px;
  color: var(--text-secondary);
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.sum-value {
  font-size: 24px;
  font-weight: 700;
  margin-top: 2px;
}
.income {
  color: #67c23a;
}
.expense {
  color: #f56c6c;
}

/* 预算卡：设置按钮与右侧悬浮图标同行排列，间隔 15px（图标右距16 + 宽40 + 15） */
.budget-set {
  position: absolute;
  right: 71px;
  top: 50%;
  transform: translateY(-50%);
  margin: 0;
}

/* ---- 左列：记一笔单卡（含分类管理区） ---- */
.left-col {
  width: 330px;
  flex-shrink: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
}
.quick-card {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}
.quick-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
}
.quick-form {
  flex-shrink: 0;
}
.quick-form :deep(.el-form-item) {
  margin-bottom: 12px;
}
.quick-form :deep(.el-form-item__label) {
  padding-bottom: 4px;
  line-height: 18px;
}
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 12px;
}
.save-btn {
  width: 100%;
}
/* 记一笔：分类选择按钮 */
.cat-pick-btn {
  width: 100%;
  max-width: 100%;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

/* 分类设置弹窗：点选网格 + 新增行 */
.cat-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  /* 限高两行：分类超过 6 个时出滚动条 */
  max-height: 78px;
  overflow-y: auto;
}
.cat-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
  padding: 7px 10px;
  border: 1px solid var(--border-light);
  border-radius: 8px;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
}
.cat-item:hover {
  background: var(--brand-light-9, #f5f7ff);
}
.cat-item.active {
  border-color: var(--brand-primary, #6366f1);
  background: var(--brand-light-9, #f5f7ff);
}
.cat-item.active .cat-name {
  color: var(--brand-primary, #6366f1);
  font-weight: 600;
}
.cat-name {
  font-size: 13px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.cat-item .ops {
  display: flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
}
.cat-item .op {
  font-size: 13px;
  color: var(--text-secondary);
  padding: 2px;
  border-radius: 4px;
}
.cat-item .op:hover {
  color: var(--brand-primary, #6366f1);
  background: rgba(99, 102, 241, 0.1);
}
.cat-item .op.danger:hover {
  color: #f56c6c;
  background: rgba(245, 108, 108, 0.1);
}
.cat-add {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}
.cat-tip {
  font-size: 12px;
  color: var(--text-placeholder);
  margin-top: 8px;
}

/* ---- 右侧明细卡：表格固定表头内部滚动，分页固定底部 ---- */
.records-card {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.records-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.records-card :deep(.el-table) {
  flex: 1;
  min-height: 0;
}
.filter-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  flex-shrink: 0;
}
.amount {
  font-weight: 600;
}
.pager {
  margin-top: 10px;
  flex-shrink: 0;
  display: flex;
  justify-content: flex-end;
  align-items: center;
}
.pager-total {
  font-size: 12px;
  color: var(--text-secondary);
  margin-right: 12px;
}
</style>
