<script setup>
import { computed } from 'vue'
import { STATE_TEXT } from '../constants.js'

const props = defineProps({
  list: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  filter: { type: String, default: 'all' },
  currentUserId: { type: Number, default: null },
})

const emit = defineEmits(['update:filter', 'approve', 'settle', 'reject', 'cancel', 'submit-draft'])

const TABS = [
  { key: 'all', label: '全部' },
  { key: 'mine', label: '我的申请' },
  { key: 'pending', label: '待审批' },
  { key: 'settle', label: '待结算' },
]

const filtered = computed(() => {
  if (props.filter === 'mine') {
    return props.list.filter(a => a.applicant?.id === props.currentUserId)
  }
  if (props.filter === 'pending') {
    return props.list.filter(a => a.state === 'PENDING_L1')
  }
  if (props.filter === 'settle') {
    return props.list.filter(a => a.state === 'APPROVED')
  }
  return props.list
})
</script>

<template>
  <section class="card">
    <h2>申请列表</h2>

    <div class="tabs">
      <button
        v-for="t in TABS"
        :key="t.key"
        :class="['tab', { active: filter === t.key }]"
        @click="emit('update:filter', t.key)"
      >
        {{ t.label }}
      </button>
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
          <td colspan="8" class="tip" style="text-align: center;">没有找到相关数据</td>
        </tr>
        <tr v-for="a in filtered" :key="a.id">
          <td class="muted">#{{ a.id }}</td>
          <td>{{ a.applicant?.name }}</td>
          <td>{{ a.purpose }}</td>
          <td class="num">{{ a.applyAmount ?? '—' }}</td>
          <td class="num">{{ a.approvedAmount ?? '—' }}</td>
          <td class="num">{{ a.actualAmount ?? '—' }}</td>
          <td>
            <span class="badge" :class="'badge-' + a.state">{{ STATE_TEXT[a.state] ?? a.state }}</span>
          </td>
          <td class="ops">
            <template v-if="a.state === 'DRAFT'">
              <button class="btn btn-sm btn-primary" @click="emit('submit-draft', a)">提交</button>
              <button class="btn btn-sm btn-ghost" @click="emit('cancel', a)">取消</button>
            </template>
            <template v-else-if="a.state === 'PENDING_L1'">
              <button class="btn btn-sm" @click="emit('approve', a)">批准</button>
              <button class="btn btn-sm" @click="emit('reject', a)">驳回</button>
              <button class="btn btn-sm btn-ghost" @click="emit('cancel', a)">取消</button>
            </template>
            <template v-else-if="a.state === 'APPROVED'">
              <button class="btn btn-sm btn-primary" @click="emit('settle', a)">结算</button>
              <button class="btn btn-sm btn-ghost" @click="emit('cancel', a)">取消</button>
            </template>
            <span v-else class="muted">—</span>
          </td>
        </tr>
      </tbody>
    </table>
  </section>
</template>

<style scoped>
.tabs { display: flex; gap: 4px; margin-bottom: 14px; }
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
</style>