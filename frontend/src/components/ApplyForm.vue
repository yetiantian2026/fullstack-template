<script setup>
import { ref } from 'vue'

defineProps({
  submitting: { type: Boolean, default: false },
  message: { type: String, default: '' },
  msgError: { type: String, default: '' },
})

const emit = defineEmits(['submit', 'save-draft'])

const purpose = ref('')
const amount = ref('')

function payload() {
  return { purpose: purpose.value, amount: amount.value }
}

function reset() {
  purpose.value = ''
  amount.value = ''
}

defineExpose({ reset })
</script>

<template>
  <section class="card">
    <h2>发起申请</h2>
    <div class="form-row">
      <input v-model="purpose" placeholder="用途，例如：采购温湿度传感器" />
      <input v-model="amount" placeholder="金额" type="number" step="0.01" />
      <button class="btn" :disabled="submitting" @click="emit('save-draft', payload())">
        保存草稿
      </button>
      <button class="btn btn-primary" :disabled="submitting" @click="emit('submit', payload())">
        {{ submitting ? '提交中…' : '提交申请' }}
      </button>
    </div>
    <p v-if="message" class="msg is-success">{{ message }}</p>
    <p v-if="msgError" class="msg is-error">{{ msgError }}</p>
  </section>
</template>

<style scoped>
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
</style>