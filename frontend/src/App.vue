<script setup lang="ts">
import Nav from '@/components/Nav.vue'
import AppFooter from '@/components/AppFooter.vue'
import AiAssistant from '@/components/AiAssistant.vue'
</script>

<template>
  <div class="app-shell">
    <Nav />
    <main class="app-main">
      <router-view />
    </main>
    <AppFooter />
    <AiAssistant />
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.app-main {
  flex: 1;
  padding: 24px 0 60px;
}
</style>
