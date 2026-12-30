<script setup lang="ts">
import AppRail from '@/components/AppRail.vue'
import AppTopbar from '@/components/AppTopbar.vue'
import AppFooter from '@/components/AppFooter.vue'
import AiAssistant from '@/components/AiAssistant.vue'
import ScrollProgress from '@/components/ScrollProgress.vue'
</script>

<template>
  <div class="app-shell">
    <AppRail class="app-rail" />
    <div class="app-body">
      <AppTopbar />
      <main class="app-main">
        <router-view />
      </main>
      <AppFooter />
    </div>
    <AiAssistant />
    <ScrollProgress />
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  align-items: flex-start;
  min-height: 100vh;
}

.app-rail {
  position: sticky;
  top: 0;
  flex: 0 0 226px;
  width: 226px;
  height: 100vh;
}

.app-body {
  flex: 1;
  min-width: 0;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.app-main {
  flex: 1;
  width: 100%;
  max-width: 1240px;
  margin: 0 auto;
  padding: 0 30px 72px;
}

@media (max-width: 1080px) {
  .app-rail {
    display: none;
  }

  .app-main {
    padding: 0 22px 56px;
  }
}

@media (max-width: 720px) {
  .app-main {
    padding: 0 16px 48px;
  }
}
</style>
