<script setup lang="ts">
import { nextTick, ref, watch } from 'vue';
import ChatMessageBubble from './ChatMessageBubble.vue';
import type { ChatUiMessage } from '../../types/chat';

const props = defineProps<{
  messages: readonly ChatUiMessage[];
  loading: boolean;
}>();

const containerRef = ref<HTMLElement | null>(null);

watch(
  () => props.messages
    .map((message) => {
      const statusText = message.statusText ?? '';
      const streamPhase = message.streamPhase ?? '';
      return `${message.id}:${message.content.length}:${message.streaming ? '1' : '0'}:${statusText}:${streamPhase}`;
    })
    .join('|'),
  async () => {
    await nextTick();
    if (containerRef.value) {
      containerRef.value.scrollTop = containerRef.value.scrollHeight;
    }
  },
  { immediate: true }
);
</script>

<template>
  <section ref="containerRef" class="message-list">
    <div v-if="!props.messages.length" class="empty-state">
      <a-empty description="开始一段新的多模态对话吧">
        <template #image>
          <div class="empty-icon">✦</div>
        </template>
      </a-empty>
      <p class="empty-tip">你可以直接提问，也可以附带图片，让模型一起理解上下文。</p>
    </div>

    <div v-else class="message-stack">
      <ChatMessageBubble v-for="message in props.messages" :key="message.id" :message="message" />
    </div>

    <div v-if="props.loading" class="loading-mask">
      <a-spin dot />
    </div>
  </section>
</template>

<style scoped>
.message-list {
  position: relative;
  flex: 1;
  min-height: 0;
  min-width: 0;
  overflow: auto;
  overscroll-behavior: contain;
  padding-right: 6px;
}

.message-stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-width: 0;
}

.empty-state {
  min-height: 100%;
  display: grid;
  place-items: center;
  gap: 12px;
  text-align: center;
  color: var(--muted-text);
}

.empty-icon {
  width: 76px;
  height: 76px;
  border-radius: 24px;
  display: grid;
  place-items: center;
  font-size: 36px;
  color: var(--accent);
  background: rgba(15, 118, 110, 0.12);
}

.empty-tip {
  margin: 0;
}

.loading-mask {
  position: sticky;
  bottom: 16px;
  display: flex;
  justify-content: center;
  pointer-events: none;
}
</style>