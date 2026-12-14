<template>
  <details class="citations">
    <summary>引用出处（{{ citations.length }}）</summary>
    <ul>
      <li v-for="(item, index) in citations" :key="index">
        <strong>{{ item.title || item.document || '未命名文档' }}</strong>
        <span v-if="item.title && item.document" class="doc">{{ item.document }}</span>
        <p v-if="item.excerpt">{{ item.excerpt }}</p>
      </li>
    </ul>
  </details>
</template>

<script setup>
defineProps({
  citations: { type: Array, required: true }
})
</script>

<style scoped>
.citations {
  border: 1px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  font-size: 13px;
}
summary { padding: 8px 12px; color: var(--primary); cursor: pointer; }
ul { margin: 0; padding: 0 12px 6px; list-style: none; }
li { padding: 8px 0; border-top: 1px solid var(--border); overflow-wrap: anywhere; }
strong, .doc { display: block; }
.doc { color: var(--text-secondary); font-size: 12px; }
p { margin: 4px 0 0; color: var(--text-secondary); white-space: pre-wrap; }
</style>
