<script setup>
defineProps({ citations: { type: Array, default: () => [] } })
</script>

<template>
  <div v-if="citations.length" class="citations">
    <span>引用出处</span>
    <details v-for="(c, i) in citations" :key="i">
      <summary>{{ c?.title || c?.document || '未命名文档' }}</summary>
      <small v-if="c?.title && c?.document && c.title !== c.document">{{ c.document }}</small>
      <p>{{ c?.excerpt || '暂无摘要' }}</p>
    </details>
  </div>
</template>

<style scoped>
.citations { margin-top: 6px; font-size: 13px; color: var(--muted); }
details { margin-top: 4px; padding: 6px 10px; background: #fff; border: 1px solid var(--border); border-radius: var(--radius); overflow-wrap: anywhere; }
summary { cursor: pointer; color: var(--primary); }
p { margin: 6px 0 0; white-space: pre-wrap; }
</style>
