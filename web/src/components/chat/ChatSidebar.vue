<script setup lang="ts">
import type { ChatModelInfo } from '../../types/chat';

defineProps<{
  mode: 'home' | 'tavern';
  models: readonly ChatModelInfo[];
  selectedModel: string;
  status: 'loading' | 'ready' | 'error';
  statusMessage: string;
  conversationId: string;
  messageCount: number;
  isStreaming: boolean;
}>();

const emit = defineEmits<{
  'update:model': [model: string];
  'new-chat': [];
}>();

function handleModelChange(value: string | number | Record<string, unknown> | undefined) {
  if (typeof value === 'string') {
    emit('update:model', value);
  }
}

function handleReset() {
  emit('new-chat');
}
</script>

<template>
  <aside class="glass-card chat-sidebar">
    <section class="sidebar-section">
      <p class="sidebar-eyebrow">{{ mode === 'tavern' ? 'Tavern Mode' : 'Chat Mode' }}</p>
      <h2>{{ mode === 'tavern' ? '沉浸式酒馆' : '多模态工作台' }}</h2>
      <p class="sidebar-copy">
        {{ mode === 'tavern'
          ? '保留同一个会话上下文，适合长对话、角色扮演和连续剧情。'
          : '支持多轮上下文、图片输入和流式回复，适合日常问答与视觉理解。' }}
      </p>
    </section>

    <section class="sidebar-section">
      <div class="section-title">模型</div>
      <a-select
        :model-value="selectedModel"
        placeholder="选择模型"
        size="large"
        allow-search
        @change="handleModelChange"
      >
        <a-option v-for="model in models" :key="model.model" :value="model.model">
          {{ model.model }}
        </a-option>
      </a-select>
      <div class="model-list">
        <div v-for="model in models" :key="model.name" class="model-card">
          <strong>{{ model.model }}</strong>
          <span>{{ model.family || '未知家族' }} · {{ model.parameterSize || '未知参数规模' }}</span>
        </div>
      </div>
    </section>

    <section class="sidebar-section status-section">
      <div class="section-title">状态</div>
      <div class="status-row">
        <span>连接</span>
        <a-tag :color="status === 'ready' ? 'green' : status === 'error' ? 'red' : 'arcoblue'">
          {{ status === 'ready' ? '已连接' : status === 'error' ? '异常' : '初始化中' }}
        </a-tag>
      </div>
      <p class="status-text">{{ statusMessage }}</p>
      <div class="status-grid">
        <div class="status-card">
          <span>会话 ID</span>
          <strong>{{ conversationId }}</strong>
        </div>
        <div class="status-card">
          <span>消息数</span>
          <strong>{{ messageCount }}</strong>
        </div>
      </div>
      <a-button long size="large" :disabled="isStreaming" @click="handleReset">新建会话</a-button>
    </section>
  </aside>
</template>

<style scoped>
.chat-sidebar {
  min-width: 0;
  min-height: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 20px;
  overflow: auto;
  overscroll-behavior: contain;
}

.sidebar-section {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
  flex: 0 0 auto;
}

.sidebar-eyebrow {
  margin: 0;
  color: var(--accent);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.sidebar-section h2,
.sidebar-copy,
.status-text {
  margin: 0;
}

.sidebar-section h2 {
  font-size: 28px;
  line-height: 1.2;
}

.sidebar-copy,
.status-text,
.model-card span,
.status-card span {
  color: var(--muted-text);
  line-height: 1.7;
}

.section-title {
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.05em;
  text-transform: uppercase;
}

.model-list,
.status-grid {
  display: grid;
  gap: 12px;
}

.model-card,
.status-card {
  padding: 14px 16px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid rgba(15, 23, 42, 0.08);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.status-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.status-section {
  margin-top: auto;
}

@media (max-width: 1100px) {
  .chat-sidebar {
    gap: 16px;
  }

  .sidebar-section h2 {
    font-size: 24px;
  }
}

@media (max-width: 768px) {
  .chat-sidebar {
    gap: 14px;
  }

  .sidebar-section h2 {
    font-size: 20px;
  }

  .model-card,
  .status-card {
    padding: 12px 14px;
    border-radius: 14px;
  }
}
</style>
