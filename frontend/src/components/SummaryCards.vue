<script setup>
defineProps({
  summary: { type: Object, default: null },
})
</script>

<template>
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
</template>

<style scoped>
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
</style>