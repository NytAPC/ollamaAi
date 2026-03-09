<script setup lang="ts">
import { useRouter } from 'vue-router';

const router = useRouter();

const cards = [
  {
    title: '首页工作台',
    description: '适合后续放置多模型对话、消息流和工具能力。',
    action: '进入首页',
    route: '/'
  },
  {
    title: '酒馆模式',
    description: '适合后续扩展角色卡、世界书、长对话记忆等能力。',
    action: '查看酒馆',
    route: '/tavern'
  }
];

function handleNavigate(path: string) {
  router.push(path);
}
</script>

<template>
  <section class="entry-column">
    <article v-for="card in cards" :key="card.title" class="glass-card entry-card">
      <div class="entry-content">
        <h3>{{ card.title }}</h3>
        <p>{{ card.description }}</p>
      </div>
      <a-button type="primary" size="large" @click="handleNavigate(card.route)">
        {{ card.action }}
      </a-button>
    </article>
  </section>
</template>

<style scoped>
.entry-column {
  display: grid;
  gap: 20px;
}

.entry-card {
  min-height: 150px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 18px;
}

.entry-content {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.entry-content h3 {
  margin: 0;
  font-size: 22px;
}

.entry-content p {
  margin: 0;
  color: var(--muted-text);
  line-height: 1.7;
}
</style>

