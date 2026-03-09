<script setup lang="ts">
import { computed, onMounted } from 'vue';
import ChatComposer from './ChatComposer.vue';
import ChatMessageList from './ChatMessageList.vue';
import ChatSidebar from './ChatSidebar.vue';
import { useChatSession } from '../../composables/useChatSession';

const props = defineProps<{
  mode: 'home' | 'tavern';
}>();

const session = useChatSession();

const pageTitle = computed(() => props.mode === 'tavern' ? '酒馆对话' : '智能问答');
const pageDescription = '';

onMounted(() => {
  session.initialize();
});
</script>

<template>
  <section class="chat-workspace">
    <ChatSidebar
      :mode="props.mode"
      :models="session.models.value"
      :selected-model="session.selectedModel.value"
      :status="session.status.value"
      :status-message="session.statusMessage.value"
      :conversation-id="session.conversationId.value"
      :message-count="session.messageCount.value"
      :is-streaming="session.isStreaming.value"
      @update:model="session.updateSelectedModel"
      @new-chat="session.resetConversation"
    />

    <section class="glass-card chat-panel">
      <header class="panel-header">
        <div class="panel-copy">
          <p class="panel-eyebrow">{{ pageTitle }}</p>
          <h2>{{ pageDescription }}</h2>
        </div>
        <div class="panel-meta">
          <a-tag color="arcoblue">流式输出</a-tag>
          <a-tag color="green">图片理解</a-tag>
          <a-tag color="gold">上下文记忆</a-tag>
        </div>
      </header>

      <p v-if="session.errorMessage.value" class="global-error">{{ session.errorMessage.value }}</p>

      <ChatMessageList :messages="session.messages.value" :loading="session.isStreaming.value" />

      <ChatComposer :loading="session.isStreaming.value" @submit="session.sendMessage" @stop="session.stopStreaming" />
    </section>
  </section>
</template>

<style scoped>
.chat-workspace {
  flex: 1;
  min-width: 0;
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(280px, 320px) minmax(0, 1fr);
  gap: 20px;
  overflow: hidden;
}

.chat-panel {
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 20px;
  overflow: hidden;
}

.panel-header {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
  flex-wrap: wrap;
  flex: 0 0 auto;
}

.panel-copy {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
  flex: 1 1 420px;
}

.panel-copy h2,
.panel-copy p,
.global-error {
  margin: 0;
}

.panel-eyebrow {
  color: var(--accent);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.panel-copy h2 {
  font-size: 24px;
  line-height: 1.4;
}

.panel-meta {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  flex: 0 0 auto;
}

.global-error {
  flex: 0 0 auto;
  padding: 12px 14px;
  border-radius: 16px;
  background: rgba(239, 68, 68, 0.1);
  color: #b91c1c;
}

@media (max-width: 1100px) {
  .chat-workspace {
    grid-template-columns: 1fr;
    grid-template-rows: minmax(220px, 34vh) minmax(0, 1fr);
    gap: 16px;
  }
}

@media (max-width: 768px) {
  .chat-panel {
    gap: 14px;
  }

  .panel-copy h2 {
    font-size: 20px;
    line-height: 1.5;
  }

  .chat-workspace {
    grid-template-rows: minmax(200px, 32vh) minmax(0, 1fr);
    gap: 12px;
  }
}
</style>