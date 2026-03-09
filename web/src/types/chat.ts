export type ChatRole = 'user' | 'assistant' | 'system';
export type ChatStreamPhase = 'thinking' | 'answering' | 'finalizing';

export interface ChatImageInput {
  id: string;
  name: string;
  mediaType: string;
  data: string;
  previewUrl: string;
  size: number;
}

export interface ChatUiMessage {
  id: string;
  role: ChatRole;
  content: string;
  createdAt: string;
  model?: string;
  streaming?: boolean;
  error?: string;
  statusText?: string;
  streamPhase?: ChatStreamPhase;
  images: readonly ChatImageInput[];
}

export interface ChatModelInfo {
  name: string;
  model: string;
  family?: string | null;
  parameterSize?: string | null;
  quantizationLevel?: string | null;
}

export interface ChatRequestPayload {
  message?: string;
  model?: string;
  conversationId?: string;
  images?: Array<Pick<ChatImageInput, 'name' | 'mediaType' | 'data'>>;
}

export interface ChatResponse {
  conversationId: string;
  reply: string;
  model: string;
  createdAt: string;
}

export interface ChatPingResponse {
  status: string;
  message: string;
  baseUrl: string;
  defaultModel: string;
  availableModels: ChatModelInfo[];
}

export interface ChatStreamEvent {
  type: 'meta' | 'delta' | 'status' | 'done' | 'error';
  conversationId?: string;
  model?: string;
  content?: string | null;
  createdAt?: string | null;
  message?: string | null;
}