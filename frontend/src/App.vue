<script setup>
import { ref, onMounted, watch, computed } from 'vue'

const projectId = ref(null)
const projects = ref([])

const list = ref([])
const summary = ref(null)
const members = ref([])
const currentUserId = ref(null)
const loading = ref(true)
const error = ref('')
const message = ref('')
const msgError = ref('') 

const form = ref({ purpose: '', amount: '' })
const submitting = ref(false)
const filter = ref('all')

const filtered = computed(() => {
  if (filter.value === 'mine') {
    return list.value.filter(a => a.applicant?.id === currentUserId.value)
  }
  if (filter.value === 'pending') {
    return list.value.filter(a => a.state === 'PENDING_L1')
  }
  if (filter.value === 'settle') {
    return list.value.filter(a => a.state === 'APPROVED')
  }
  return list.value
})

const stateText = {
  DRAFT: '草稿',
  PENDING_L1: '待审批',
  APPROVED: '已批准',
  SETTLED: '已结算',
  REJECTED: '已拒绝',
  CANCELED: '已取消',
}

async function api(url, options = {}) {
  const res = await fetch(url, {
    ...options,
    headers: {
      'X-User-Id': String(currentUserId.value ?? ''),
      ...(options.headers || {}),
    },
  })
  const text = await res.text()
  const data = text ? JSON.parse(text) : null
  if (!res.ok) throw new Error(data?.error || `请求失败：${res.status}`)
  return data
}

async function loadProjectData() {
  if (projectId.value == null) return
  loading.value = true
  error.value = ''
  try {
    list.value = await api(`/api/applications?projectId=${projectId.value}`)
    summary.value = await api(`/api/projects/${projectId.value}/summary`)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    if (members.value.length === 0) {
      members.value = await api('/api/members')
      const saved = Number(localStorage.getItem('currentUserId'))
      currentUserId.value = saved || members.value[0]?.id || null
    }

    if (currentUserId.value == null) return

    projects.value = await api(`/api/projects?memberId=${currentUserId.value}`)

    // 当前选的项目不在新列表里，就选第一个
    if (!projects.value.some(p => p.id === projectId.value)) {
      projectId.value = projects.value[0]?.id ?? null
    }
    if (projectId.value == null) {
      await loadProjectData()
      return
    }

    list.value = await api(`/api/applications?projectId=${projectId.value}`)
    summary.value = await api(`/api/projects/${projectId.value}/summary`)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

watch(currentUserId, (v) => {
  if (v != null) localStorage.setItem('currentUserId', v)
  load()
})

async function submit() {
  message.value = ''
  msgError.value = ''
  if (!form.value.purpose.trim()) {
    msgError.value = '请填写用途'
    return
  }
  submitting.value = true
  msgError.value = ''
  try {
    await api('/api/applications', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        projectId: projectId.value,
        purpose: form.value.purpose,
        amount: form.value.amount,
      }),
    })
    message.value = '提交成功'
    form.value = { purpose: '', amount: '' }
    await load()
  } catch (e) {
    msgError.value = e.message
  } finally {
    submitting.value = false
  }
}

async function saveDraft() {
  message.value = ''
  msgError.value = ''
  if (!form.value.purpose.trim()) {
    msgError.value = '请填写用途'
    return
  }
  try {
    await api('/api/applications/drafts', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        projectId: projectId.value,
        purpose: form.value.purpose,
        amount: form.value.amount,
      }),
    })
    message.value = '已保存草稿'
    form.value = { purpose: '', amount: '' }
    await loadProjectData()
  } catch (e) {
    msgError.value = e.message
  }
}

async function submitDraft(a) {
  await run(a.id, 'submit', {}, '已提交')
}

async function run(id, action, body, okText) {
  message.value = ''
  msgError.value = ''

  try {
    await api(`/api/applications/${id}/${action}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
    message.value = okText
    await load()
  } catch (e) {
    msgError.value = e.message
  }
}

function approve(a) {
  const v = prompt('批准金额（不超过 ' + a.applyAmount + '）', a.applyAmount)
  if (v === null) return
  run(a.id, 'approve', { amount: v }, '已批准')
}

function settle(a) {
  const v = prompt('实际花费（不超过 ' + a.approvedAmount + '）', a.approvedAmount)
  if (v === null) return
  run(a.id, 'settle', { amount: v }, '已结算')
}

function reject(a) {
  const v = prompt('驳回原因')
  if (v === null) return
  run(a.id, 'reject', { reason: v }, '已驳回')
}

function cancel(a) {
  const v = prompt('取消原因')
  if (v === null) return
  run(a.id, 'cancel', { reason: v }, '已取消')
}

watch(currentUserId, (v) => {
  if (v != null) localStorage.setItem('currentUserId', v)
})

onMounted(load)
</script>

<template>
  <div class="page">
    <header class="header">
      <div>
        <h1>经费申请</h1>
        <p class="subtitle">{{ summary?.name ?? '未选择项目' }}</p>
      </div>
      <label class="identity">
        <span>当前项目</span>
        <select v-model="projectId" @change="loadProjectData">
          <option v-for="p in projects" :key="p.id" :value="p.id">{{ p.name }}</option>
        </select>
      </label>
      <label class="identity">
        <span>当前身份</span>
        <select v-model="currentUserId">
          <option v-for="m in members" :key="m.id" :value="m.id">
            {{ m.name }}（{{ m.role }}）
          </option>
        </select>
      </label>
    </header>

    <section v-if="summary" class="stats">
      <div class="stat">
        <span class="stat-label">总预算</span>
        <span class="stat-value">{{ summary.total }}</span>
      </div>
      <div class="stat">
        <span class="stat-label">可用</span>
        <span class="stat-value is-available">{{ summary.available }}</span>
      </div>
      <div class="stat">
        <span class="stat-label">冻结</span>
        <span class="stat-value is-frozen">{{ summary.frozen }}</span>
      </div>
      <div class="stat">
        <span class="stat-label">已使用</span>
        <span class="stat-value is-used">{{ summary.used }}</span>
      </div>
    </section>

    <section class="card">
      <h2>发起申请</h2>
      <div class="form-row">
        <input v-model="form.purpose" placeholder="用途，例如：采购温湿度传感器" />
        <input v-model="form.amount" placeholder="金额" type="number" step="0.01" />
        <button class="btn" :disabled="submitting" @click="saveDraft">保存草稿</button>
        <button class="btn btn-primary" :disabled="submitting" @click="submit">
          {{ submitting ? '提交中…' : '提交申请' }}
        </button>
      </div>
      <p v-if="message" class="msg is-success">{{ message }}</p>
      <p v-if="msgError" class="msg is-error">{{ msgError }}</p>
    </section>

    <section class="card">
      <h2>申请列表</h2>
      <div class="tabs">
        <button :class="['tab', { active: filter === 'all' }]" @click="filter = 'all'">全部</button>
        <button :class="['tab', { active: filter === 'mine' }]" @click="filter = 'mine'">我的申请</button>
        <button :class="['tab', { active: filter === 'pending' }]" @click="filter = 'pending'">待审批</button>
        <button :class="['tab', { active: filter === 'settle' }]" @click="filter = 'settle'">待结算</button>
      </div>
      <p v-if="loading" class="tip">加载中…</p>
      <p v-else-if="error" class="msg is-error">{{ error }}</p>
      <table v-else>
        <thead>
          <tr>
            <th>编号</th>
            <th>申请人</th>
            <th>用途</th>
            <th class="num">申请</th>
            <th class="num">批准</th>
            <th class="num">实际</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="filtered.length === 0">
            <td colspan="7" style="text-align: center; padding: 20px;">没有找到相关数据哦~</td>
          </tr>
          <tr v-for="a in filtered" :key="a.id">
            <td class="muted">#{{ a.id }}</td>
            <td>{{ a.applicant?.name }}</td>
            <td>{{ a.purpose }}</td>
            <td class="num">{{ a.applyAmount ?? '—' }}</td>
            <td class="num">{{ a.approvedAmount ?? '—' }}</td>
            <td class="num">{{ a.actualAmount ?? '—' }}</td>
            <td>
              <span class="badge" :class="'badge-' + a.state">{{ stateText[a.state] ?? a.state }}</span>
            </td>
            <td class="ops">
              <template v-if="a.state === 'DRAFT'">
                <button class="btn btn-sm btn-primary" @click="submitDraft(a)">提交</button>
                <button class="btn btn-sm btn-ghost" @click="cancel(a)">取消</button>
              </template>
              <template v-if="a.state === 'PENDING_L1'">
                <button class="btn btn-sm" @click="approve(a)">批准</button>
                <button class="btn btn-sm" @click="reject(a)">驳回</button>
                <button class="btn btn-sm btn-ghost" @click="cancel(a)">取消</button>
              </template>
              <template v-else-if="a.state === 'APPROVED'">
                <button class="btn btn-sm btn-primary" @click="settle(a)">结算</button>
                <button class="btn btn-sm btn-ghost" @click="cancel(a)">取消</button>
              </template>
              <span v-else class="muted">—</span>
            </td>
          </tr>
          <tr v-if="list.length === 0">
            <td colspan="8" class="tip">还没有申请</td>
          </tr>
        </tbody>
      </table>
    </section>
  </div>
</template>

<style scoped>
.tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 14px;
}
.tab {
  padding: 6px 14px;
  border: none;
  background: transparent;
  border-radius: 6px;
  font-size: 13px;
  color: #6b7280;
  cursor: pointer;
}
.tab:hover { background: #f3f4f6; }
.tab.active { background: #eef2ff; color: #2563eb; font-weight: 500; }
/* 整体：居中的内容区 + 浅灰背景 */
.page {
  max-width: 1100px;
  margin: 0 auto;
  padding: 32px 24px 64px;
  font-family: system-ui, -apple-system, "Segoe UI", "Microsoft YaHei", sans-serif;
  color: #1f2328;
  background: #f6f7f9;
  min-height: 100vh;
}
h1 { font-size: 22px; margin: 0 0 4px; }
h2 { font-size: 15px; margin: 0 0 16px; color: #4b5563; font-weight: 600; }

/* 顶部：标题在左，身份选择在右 */
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}
.subtitle { margin: 0; font-size: 13px; color: #6b7280; }
.identity { font-size: 13px; color: #4b5563; }
.identity select {
  margin-left: 8px;
  padding: 6px 10px;
  border: 1px solid #d0d7de;
  border-radius: 6px;
  background: #fff;
  font-size: 13px;
}

/* 四个数字块：等宽排列 */
.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin-bottom: 20px;
}
.stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
}
.stat-label { font-size: 12px; color: #6b7280; }
.stat-value { font-size: 22px; font-weight: 600; font-variant-numeric: tabular-nums; }
.is-available { color: #15803d; }
.is-frozen { color: #b45309; }
.is-used { color: #4b5563; }

/* 卡片：白底 + 圆角 + 轻阴影 */
.card {
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 10px;
  padding: 20px;
  margin-bottom: 16px;
  box-shadow: 0 1px 2px rgba(16, 24, 40, .04);
}

/* 表单一行排开 */
.form-row { display: flex; gap: 10px; }
.form-row input {
  padding: 8px 12px;
  border: 1px solid #d0d7de;
  border-radius: 6px;
  font-size: 14px;
  outline: none;
}
.form-row input:first-child { flex: 1; }
.form-row input:nth-child(2) { width: 140px; font-variant-numeric: tabular-nums; }
.form-row input:focus { border-color: #2563eb; box-shadow: 0 0 0 3px rgba(37, 99, 235, .12); }

/* 按钮：主次分明 */
.btn {
  padding: 8px 14px;
  border: 1px solid #d0d7de;
  background: #fff;
  border-radius: 6px;
  font-size: 13px;
  cursor: pointer;
  transition: background .15s;
}
.btn:hover { background: #f3f4f6; }
.btn:disabled { opacity: .5; cursor: default; }
.btn-primary { background: #2563eb; border-color: #2563eb; color: #fff; }
.btn-primary:hover { background: #1d4ed8; }
.btn-ghost { border-color: transparent; color: #6b7280; }
.btn-ghost:hover { background: #f3f4f6; color: #374151; }
.btn-sm { padding: 4px 10px; font-size: 12px; }

/* 表格 */
table { width: 100%; border-collapse: collapse; font-size: 13px; }
th {
  text-align: left;
  font-weight: 600;
  color: #6b7280;
  font-size: 12px;
  padding: 10px 12px;
  border-bottom: 1px solid #e5e7eb;
  background: #fafbfc;
}
td { padding: 12px; border-bottom: 1px solid #f0f1f3; }
tbody tr:last-child td { border-bottom: none; }
tbody tr:hover { background: #fafbfc; }
.num { text-align: right; font-variant-numeric: tabular-nums; }
.muted { color: #9ca3af; }
.ops { display: flex; gap: 6px; }

/* 状态标签：用颜色区分六种状态 */
.badge {
  display: inline-block;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
}
.badge-DRAFT      { background: #f3f4f6; color: #4b5563; }
.badge-PENDING_L1 { background: #fef3c7; color: #92400e; }
.badge-APPROVED   { background: #dbeafe; color: #1e40af; }
.badge-SETTLED    { background: #dcfce7; color: #166534; }
.badge-REJECTED   { background: #fee2e2; color: #991b1b; }
.badge-CANCELED   { background: #f3f4f6; color: #6b7280; }

/* 提示 */
.msg { margin: 12px 0 0; font-size: 13px; }
.msg.is-success { color: #15803d; }
.msg.is-error { color: #b91c1c; }
.tip { color: #9ca3af; font-size: 13px; padding: 12px 0; }
</style>