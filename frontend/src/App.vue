<template>
  <div class="app-shell">
    <AppHeader />
    <main class="main-content">
      <RouterView />
    </main>
    <SupportChat />
  </div>
</template>

<script setup>
import AppHeader from './components/AppHeader.vue'
import SupportChat from './components/SupportChat.vue'
</script>
