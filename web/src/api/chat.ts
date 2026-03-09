import http from './http';
import type {
  ChatModelInfo,
  ChatPingResponse,
  ChatRequestPayload,
  ChatResponse,
  ChatStreamEvent
} from '../types/chat';

export async function pingChat() {
  const { data } = await http.get<ChatPingResponse>('/chat/ping');
  return data;
}

export async function fetchModels() {
  const { data } = await http.get<ChatModelInfo[]>('/chat/models');
  return data;
}

export async function postChat(payload: ChatRequestPayload) {
  const { data } = await http.post<ChatResponse>('/chat/completions', payload);
  return data;
}

export async function deleteConversation(conversationId: string) {
  await http.delete(`/chat/conversations/${encodeURIComponent(conversationId)}`);
}

interface StreamChatOptions {
  signal?: AbortSignal;
  onEvent?: (event: ChatStreamEvent) => void;
}

export async function streamChat(payload: ChatRequestPayload, options: StreamChatOptions = {}) {
  const response = await fetch('/api/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify(payload),
    signal: options.signal
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(errorText || '聊天请求失败');
  }

  if (!response.body) {
    throw new Error('当前浏览器不支持流式读取');
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';

  while (true) {
    const { value, done } = await reader.read();
    if (done) {
      break;
    }

    buffer += decoder.decode(value, { stream: true });
    buffer = consumeBuffer(buffer, options.onEvent);
  }

  buffer += decoder.decode();
  consumeBuffer(buffer, options.onEvent, true);
}

function consumeBuffer(buffer: string, onEvent?: (event: ChatStreamEvent) => void, flush = false) {
  const lines = buffer.split('\n');
  const remainder = flush ? '' : lines.pop() ?? '';

  lines.forEach((line) => {
    const trimmed = line.trim();
    if (!trimmed) {
      return;
    }

    onEvent?.(JSON.parse(trimmed) as ChatStreamEvent);
  });

  return remainder;
}