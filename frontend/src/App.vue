<script setup>
import { ref, onMounted, watch } from 'vue'
import { request } from './api.js'
import SummaryCards from './components/SummaryCards.vue'
import ApplyForm from './components/ApplyForm.vue'
import ApplicationTable from './components/ApplicationTable.vue'

const projectId = ref(null)
const projects = ref([])
const members = ref([])
const currentUserId = ref(null)

const list = ref([])
const summary = ref(null)
const loading = ref(true)
const error = ref('')
const message = ref('')
const msgError = ref('')
const submitting = ref(false)
const filter = ref('all')

const formRef = ref(null)

async function loadProjectData() {
  if (projectId.value == null) return
  loading.value = true
  error.value = ''
  try {
    list.value = await request(`/api/applications?projectId=${projectId.value}`, {
      userId: currentUserId.value,
    })
    summary.value = await request(`/api/projects/${projectId.value}/summary`, {
      userId: currentUserId.value,
    })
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
      members.value = await request('/api/members')
      const saved = Number(localStorage.getItem('currentUserId'))
      currentUserId.value = saved || members.value[0]?.id || null
    }
    if (currentUserId.value == null) return

    projects.value = await request(`/api/projects?memberId=${currentUserId.value}`, {
      userId: currentUserId.value,
    })
    if (!projects.value.some(p => p.id === projectId.value)) {
      projectId.value = projects.value[0]?.id ?? null
    }
    await loadProjectData()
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

async function sendApplication({ purpose, amount }, isDraft) {
  message.value = ''
  msgError.value = ''
  if (!purpose.trim()) {
    msgError.value = '请填写用途'
    return
  }
  submitting.value = true
  try {
    await request(isDraft ? '/api/applications/drafts' : '/api/applications', {
      method: 'POST',
      userId: currentUserId.value,
      body: { projectId: projectId.value, purpose, amount },
    })
    message.value = isDraft ? '已保存草稿' : '提交成功'
    formRef.value?.reset()
    await loadProjectData()
  } catch (e) {
    msgError.value = e.message
  } finally {
    submitting.value = false
  }
}

function submit(payload) {
  sendApplication(payload, false)
}

function saveDraft(payload) {
  sendApplication(payload, true)
}

async function run(id, action, body, okText) {
  message.value = ''
  msgError.value = ''
  try {
    await request(`/api/applications/${id}/${action}`, {
      method: 'POST',
      userId: currentUserId.value,
      body,
    })
    message.value = okText
    await load()
  } catch (e) {
    msgError.value = e.message
  }
}

function approve(a) {
  const v = prompt('批准金额（不超过 ' + a.applyAmount + '）', a.applyAmount)
  if (v !== null) run(a.id, 'approve', { amount: v }, '已批准')
}
function settle(a) {
  const v = prompt('实际花费（不超过 ' + a.approvedAmount + '）', a.approvedAmount)
  if (v !== null) run(a.id, 'settle', { amount: v }, '已结算')
}
function reject(a) {
  const v = prompt('驳回原因')
  if (v !== null) run(a.id, 'reject', { reason: v }, '已驳回')
}
function cancel(a) {
  const v = prompt('取消原因')
  if (v !== null) run(a.id, 'cancel', { reason: v }, '已取消')
}
function submitDraft(a) {
  run(a.id, 'submit', {}, '已提交')
}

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
          <option v-for="m in members" :key="m.id" :value="m.id">{{ m.name }}（{{ m.role }}）</option>
        </select>
      </label>
    </header>

    <SummaryCards :summary="summary" />

    <ApplyForm
      ref="formRef"
      :submitting="submitting"
      :message="message"
      :msg-error="msgError"
      @submit="submit"
      @save-draft="saveDraft"
    />

    <ApplicationTable
      v-model:filter="filter"
      :list="list"
      :loading="loading"
      :error="error"
      :current-user-id="currentUserId"
      @approve="approve"
      @settle="settle"
      @reject="reject"
      @cancel="cancel"
      @submit-draft="submitDraft"
    />
  </div>
</template>

<style scoped>
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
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
</style>