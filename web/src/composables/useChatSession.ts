import { computed, readonly, ref, shallowRef } from 'vue';
import { deleteConversation, fetchModels, pingChat, streamChat } from '../api/chat';
import type {
  ChatImageInput,
  ChatModelInfo,
  ChatRequestPayload,
  ChatStreamEvent,
  ChatUiMessage
} from '../types/chat';

interface SendChatInput {
  message: string;
  images: ChatImageInput[];
}

const THINKING_STATUS = '正在思考...';
const ANSWERING_STATUS = '正在生成回答...';
const FINALIZING_STATUS = '思考完成，正在整理最终回答...';
const ANSWER_HEADER = '### 最终回答';

function createId(prefix: string) {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `${prefix}-${crypto.randomUUID()}`;
  }

  return `${prefix}-${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

export function useChatSession() {
  const messages = ref<ChatUiMessage[]>([]);
  const models = ref<ChatModelInfo[]>([]);
  const selectedModel = shallowRef('');
  const conversationId = shallowRef(createId('conv'));
  const status = shallowRef<'loading' | 'ready' | 'error'>('loading');
  const statusMessage = shallowRef('正在连接本地聊天服务...');
  const errorMessage = shallowRef('');
  const isStreaming = shallowRef(false);
  const abortController = shallowRef<AbortController | null>(null);

  const messageCount = computed(() => messages.value.length);
  const hasMessages = computed(() => messages.value.length > 0);

  async function initialize() {
    status.value = 'loading';
    errorMessage.value = '';

    try {
      const pingResult = await pingChat();
      let modelList: ChatModelInfo[] = [];

      try {
        modelList = await fetchModels();
      } catch {
        modelList = [];
      }

      models.value = modelList.length > 0 ? modelList : pingResult.availableModels;
      selectedModel.value = pingResult.defaultModel || models.value[0]?.model || 'qwen3.5:0.8b';
      status.value = pingResult.status === 'ok' ? 'ready' : 'error';
      statusMessage.value = pingResult.message;
      if (pingResult.status !== 'ok') {
        errorMessage.value = pingResult.message;
      }
    } catch (error) {
      status.value = 'error';
      statusMessage.value = '聊天服务连接失败';
      errorMessage.value = normalizeError(error, '初始化聊天服务失败');
    }
  }

  async function sendMessage(input: SendChatInput) {
    if (isStreaming.value) {
      return;
    }

    const trimmedMessage = input.message.trim();
    if (!trimmedMessage && input.images.length === 0) {
      return;
    }

    errorMessage.value = '';

    const userMessage: ChatUiMessage = {
      id: createId('user'),
      role: 'user',
      content: trimmedMessage,
      createdAt: new Date().toISOString(),
      images: input.images
    };

    const assistantMessageId = createId('assistant');
    const assistantMessage: ChatUiMessage = {
      id: assistantMessageId,
      role: 'assistant',
      content: '',
      createdAt: new Date().toISOString(),
      model: selectedModel.value,
      streaming: true,
      statusText: THINKING_STATUS,
      streamPhase: 'thinking',
      images: []
    };

    messages.value = [...messages.value, userMessage, assistantMessage];

    const controller = new AbortController();
    abortController.value = controller;
    isStreaming.value = true;

    const payload: ChatRequestPayload = {
      conversationId: conversationId.value,
      model: selectedModel.value,
      message: trimmedMessage,
      images: input.images.map((image) => ({
        name: image.name,
        mediaType: image.mediaType,
        data: image.data
      }))
    };

    try {
      await streamChat(payload, {
        signal: controller.signal,
        onEvent: (event) => handleStreamEvent(event, assistantMessageId)
      });
    } catch (error) {
      const message = controller.signal.aborted
        ? '已停止生成'
        : normalizeError(error, '流式请求失败');
      errorMessage.value = message;
      patchMessage(assistantMessageId, (current) => ({
        ...current,
        content: current.content || message,
        streaming: false,
        statusText: undefined,
        streamPhase: undefined,
        error: controller.signal.aborted ? undefined : message
      }));
    } finally {
      isStreaming.value = false;
      abortController.value = null;
    }
  }

  function handleStreamEvent(event: ChatStreamEvent, assistantMessageId: string) {
    switch (event.type) {
      case 'meta':
        if (event.conversationId) {
          conversationId.value = event.conversationId;
        }
        if (event.model) {
          patchMessage(assistantMessageId, (current) => ({
            ...current,
            model: event.model ?? current.model
          }));
        }
        break;
      case 'delta':
        patchMessage(assistantMessageId, (current) => {
          const nextContent = `${current.content}${event.content ?? ''}`;
          const hasAnswerStarted = nextContent.includes(ANSWER_HEADER);

          return {
            ...current,
            content: nextContent,
            streaming: true,
            statusText: hasAnswerStarted
              ? ANSWERING_STATUS
              : current.streamPhase === 'finalizing'
                ? current.statusText ?? FINALIZING_STATUS
                : THINKING_STATUS,
            streamPhase: hasAnswerStarted
              ? 'answering'
              : current.streamPhase === 'finalizing'
                ? 'finalizing'
                : 'thinking'
          };
        });
        break;
      case 'status':
        patchMessage(assistantMessageId, (current) => ({
          ...current,
          streaming: true,
          statusText: event.message ?? FINALIZING_STATUS,
          streamPhase: 'finalizing'
        }));
        break;
      case 'done':
        patchMessage(assistantMessageId, (current) => ({
          ...current,
          createdAt: event.createdAt ?? current.createdAt,
          model: event.model ?? current.model,
          streaming: false,
          statusText: undefined,
          streamPhase: undefined
        }));
        break;
      case 'error':
        errorMessage.value = event.message ?? '聊天服务返回异常';
        patchMessage(assistantMessageId, (current) => ({
          ...current,
          content: current.content || event.message || '聊天服务返回异常',
          streaming: false,
          statusText: undefined,
          streamPhase: undefined,
          error: event.message ?? '聊天服务返回异常'
        }));
        break;
      default:
        break;
    }
  }

  function patchMessage(messageId: string, updater: (message: ChatUiMessage) => ChatUiMessage) {
    messages.value = messages.value.map((message) => {
      if (message.id !== messageId) {
        return message;
      }

      return updater(message);
    });
  }

  function updateSelectedModel(model: string) {
    selectedModel.value = model;
  }

  async function resetConversation() {
    if (conversationId.value && hasMessages.value) {
      try {
        await deleteConversation(conversationId.value);
      } catch {
      }
    }

    if (abortController.value) {
      abortController.value.abort();
    }

    messages.value = [];
    conversationId.value = createId('conv');
    errorMessage.value = '';
    isStreaming.value = false;
  }

  function stopStreaming() {
    abortController.value?.abort();
  }

  return {
    messages: readonly(messages),
    models: readonly(models),
    selectedModel: readonly(selectedModel),
    conversationId: readonly(conversationId),
    status: readonly(status),
    statusMessage: readonly(statusMessage),
    errorMessage: readonly(errorMessage),
    isStreaming: readonly(isStreaming),
    messageCount,
    hasMessages,
    initialize,
    sendMessage,
    updateSelectedModel,
    resetConversation,
    stopStreaming
  };
}

function normalizeError(error: unknown, fallback: string) {
  if (error instanceof Error && error.message) {
    return error.message;
  }

  return fallback;
}
