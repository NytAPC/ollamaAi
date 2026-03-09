<script setup lang="ts">
import { computed } from 'vue';
import MarkdownIt from 'markdown-it';
import type { ChatUiMessage } from '../../types/chat';

const props = defineProps<{
  message: ChatUiMessage;
}>();

const renderer = new MarkdownIt({
  html: false,
  breaks: true,
  linkify: true
});

const renderedContent = computed(() => renderer.render(props.message.content || ''));
const isAssistant = computed(() => props.message.role === 'assistant');
const timeLabel = computed(() => new Date(props.message.createdAt).toLocaleTimeString('zh-CN', {
  hour: '2-digit',
  minute: '2-digit'
}));
const streamingLabel = computed(() => props.message.statusText || '正在生成...');
const streamingClassName = computed(() => props.message.streamPhase ?? 'thinking');
</script>

<template>
  <article class="bubble-row" :class="props.message.role">
    <div class="bubble-meta">
      <span class="role-label">{{ isAssistant ? '助手' : '你' }}</span>
      <span class="time-label">{{ timeLabel }}</span>
      <span v-if="props.message.model" class="model-label">{{ props.message.model }}</span>
    </div>

    <div class="bubble-card" :class="{ assistant: isAssistant, user: !isAssistant }">
      <div v-if="props.message.images.length" class="image-grid">
        <figure v-for="image in props.message.images" :key="image.id" class="image-card">
          <img :src="image.previewUrl" :alt="image.name" />
          <figcaption>{{ image.name }}</figcaption>
        </figure>
      </div>

      <div v-if="props.message.content" class="markdown-body" v-html="renderedContent"></div>
      <div v-else-if="props.message.images.length" class="image-only">已发送图片</div>

      <div v-if="props.message.streaming" class="streaming-indicator" :class="streamingClassName">
        <span class="dot"></span>
        {{ streamingLabel }}
      </div>
      <div v-if="props.message.error" class="error-text">{{ props.message.error }}</div>
    </div>
  </article>
</template>

<style scoped>
.bubble-row {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.bubble-row.user {
  align-items: flex-end;
}

.bubble-row.assistant {
  align-items: flex-start;
}

.bubble-meta {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--muted-text);
  font-size: 12px;
}

.role-label,
.model-label {
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.05);
}

.bubble-card {
  width: min(100%, 820px);
  padding: 18px 20px;
  border-radius: 24px;
  border: 1px solid rgba(15, 23, 42, 0.08);
  box-shadow: 0 8px 20px rgba(15, 23, 42, 0.08);
}

.bubble-card.user {
  background: linear-gradient(135deg, rgba(15, 118, 110, 0.95), rgba(13, 148, 136, 0.92));
  color: #fff;
}

.bubble-card.assistant {
  background: rgba(255, 255, 255, 0.84);
}

.image-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: 12px;
  margin-bottom: 14px;
}

.image-card {
  margin: 0;
  border-radius: 18px;
  overflow: hidden;
  background: rgba(15, 23, 42, 0.04);
}

.image-card img {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
}

.image-card figcaption {
  padding: 10px 12px;
  font-size: 12px;
  color: var(--muted-text);
}

.markdown-body :deep(p),
.markdown-body :deep(ul),
.markdown-body :deep(ol),
.markdown-body :deep(pre) {
  margin: 0 0 12px;
}

.markdown-body :deep(p:last-child),
.markdown-body :deep(ul:last-child),
.markdown-body :deep(ol:last-child),
.markdown-body :deep(pre:last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(pre) {
  padding: 14px;
  border-radius: 16px;
  overflow: auto;
  background: rgba(15, 23, 42, 0.92);
  color: #f8fafc;
}

.markdown-body :deep(code) {
  font-family: 'Cascadia Code', 'Fira Code', monospace;
}

.markdown-body :deep(a) {
  color: inherit;
}

.streaming-indicator,
.image-only,
.error-text {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  font-size: 13px;
}

.streaming-indicator {
  width: fit-content;
  padding: 8px 12px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.06);
  color: #475569;
}

.streaming-indicator.answering {
  background: rgba(59, 130, 246, 0.12);
  color: #1d4ed8;
}

.streaming-indicator.finalizing {
  background: rgba(13, 148, 136, 0.12);
  color: #0f766e;
}

.error-text {
  color: #b91c1c;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: currentColor;
  animation: pulse 1s infinite ease-in-out;
}

@keyframes pulse {
  0%,
  100% {
    opacity: 0.35;
    transform: scale(0.85);
  }

  50% {
    opacity: 1;
    transform: scale(1);
  }
}
</style>