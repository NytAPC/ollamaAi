<script setup lang="ts">
import { computed } from 'vue';

const stackItems = computed(() => [
  'Vue 3 + Vite',
  'Vue Router + Pinia',
  'Arco Design',
  'Axios / Markdown 渲染',
  'Spring Boot API 代理'
]);
</script>

<template>
  <section class="glass-card hero-panel">
    <div class="hero-copy">
      <span class="hero-badge">初始化完成</span>
      <h2>先把项目跑起来，再逐步接入真实对话能力。</h2>
      <p>
        当前首页保留参考项目的玻璃拟态和柔和渐变风格，后续可以继续接聊天布局、会话侧栏和模型切换。
      </p>
    </div>

    <div class="hero-grid">
      <div v-for="item in stackItems" :key="item" class="hero-chip">
        {{ item }}
      </div>
    </div>
  </section>
</template>

<style scoped>
.hero-panel {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-height: 320px;
  gap: 28px;
}

.hero-copy {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.hero-badge {
  display: inline-flex;
  width: fit-content;
  padding: 8px 14px;
  border-radius: 999px;
  color: #0f766e;
  background: rgba(15, 118, 110, 0.12);
  font-size: 13px;
  font-weight: 700;
}

.hero-copy h2 {
  margin: 0;
  font-size: clamp(30px, 4vw, 46px);
  line-height: 1.12;
}

.hero-copy p {
  margin: 0;
  font-size: 15px;
  line-height: 1.8;
  color: var(--muted-text);
  max-width: 58ch;
}

.hero-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.hero-chip {
  padding: 12px 16px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(15, 23, 42, 0.08);
  font-weight: 600;
}
</style>

