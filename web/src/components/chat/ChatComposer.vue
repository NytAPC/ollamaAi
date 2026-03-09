<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue';
import type { ChatImageInput } from '../../types/chat';

const props = defineProps<{
  loading: boolean;
}>();

const emit = defineEmits<{
  submit: [payload: { message: string; images: ChatImageInput[] }];
  stop: [];
}>();

const MAX_IMAGES = 4;
const MAX_IMAGE_SIZE = 5 * 1024 * 1024;

const fileInputRef = ref<HTMLInputElement | null>(null);
const message = shallowRef('');
const images = ref<ChatImageInput[]>([]);
const localError = shallowRef('');

const canSubmit = computed(() => !props.loading && (message.value.trim().length > 0 || images.value.length > 0));

function openFilePicker() {
  fileInputRef.value?.click();
}

async function handleFilesChange(event: Event) {
  const input = event.target as HTMLInputElement;
  const files = Array.from(input.files ?? []);

  if (!files.length) {
    return;
  }

  localError.value = '';

  for (const file of files) {
    if (!file.type.startsWith('image/')) {
      localError.value = '仅支持上传图片文件';
      continue;
    }

    if (file.size > MAX_IMAGE_SIZE) {
      localError.value = '单张图片请控制在 5MB 以内';
      continue;
    }

    if (images.value.length >= MAX_IMAGES) {
      localError.value = `最多上传 ${MAX_IMAGES} 张图片`;
      break;
    }

    const previewUrl = await readAsDataUrl(file);
    const data = previewUrl.includes(',') ? previewUrl.split(',')[1] : previewUrl;

    images.value = [
      ...images.value,
      {
        id: createId(),
        name: file.name,
        mediaType: file.type || 'image/png',
        data,
        previewUrl,
        size: file.size
      }
    ];
  }

  input.value = '';
}

function removeImage(imageId: string) {
  images.value = images.value.filter((image) => image.id !== imageId);
}

function handleSubmit() {
  if (!canSubmit.value) {
    return;
  }

  emit('submit', {
    message: message.value,
    images: images.value
  });

  message.value = '';
  images.value = [];
  localError.value = '';
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault();
    handleSubmit();
  }
}

function handleStop() {
  emit('stop');
}

function createId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }

  return `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

function readAsDataUrl(file: File) {
  return new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result ?? ''));
    reader.onerror = () => reject(new Error('读取图片失败'));
    reader.readAsDataURL(file);
  });
}
</script>

<template>
  <section class="composer-shell">
    <div v-if="images.length" class="upload-preview">
      <article v-for="image in images" :key="image.id" class="preview-card">
        <img :src="image.previewUrl" :alt="image.name" />
        <div class="preview-meta">
          <strong>{{ image.name }}</strong>
          <span>{{ (image.size / 1024 / 1024).toFixed(2) }} MB</span>
        </div>
        <a-button size="mini" @click="removeImage(image.id)">移除</a-button>
      </article>
    </div>

    <div class="composer-main">
      <a-textarea
        v-model="message"
        :auto-size="{ minRows: 2, maxRows: 6 }"
        :disabled="props.loading"
        placeholder="输入你的问题，支持 Shift + Enter 换行，也可以只上传图片让模型分析。"
        @keydown="handleKeydown"
      />

      <div class="composer-toolbar">
        <div class="toolbar-left">
          <input ref="fileInputRef" class="hidden-input" type="file" accept="image/*" multiple @change="handleFilesChange" />
          <a-button @click="openFilePicker">上传图片</a-button>
          <span class="toolbar-tip">最多 4 张，单张 5MB 内</span>
        </div>

        <div class="toolbar-right">
          <a-button v-if="props.loading" status="danger" @click="handleStop">停止生成</a-button>
          <a-button type="primary" :disabled="!canSubmit" @click="handleSubmit">发送</a-button>
        </div>
      </div>

      <p v-if="localError" class="local-error">{{ localError }}</p>
    </div>
  </section>
</template>

<style scoped>
.composer-shell {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 0;
  flex: 0 0 auto;
}

.upload-preview {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 12px;
  max-height: 180px;
  overflow: auto;
  overscroll-behavior: contain;
  padding-right: 4px;
}

.preview-card {
  padding: 12px;
  border-radius: 18px;
  border: 1px solid rgba(15, 23, 42, 0.08);
  background: rgba(255, 255, 255, 0.8);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preview-card img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: 14px;
  object-fit: cover;
}

.preview-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.preview-meta span,
.toolbar-tip,
.local-error {
  color: var(--muted-text);
  font-size: 13px;
}

.composer-main {
  padding: 18px;
  border-radius: 24px;
  background: rgba(255, 255, 255, 0.88);
  border: 1px solid rgba(15, 23, 42, 0.08);
  display: flex;
  flex-direction: column;
  gap: 14px;
  flex: 0 0 auto;
}

.composer-toolbar,
.toolbar-left,
.toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  min-width: 0;
}

.composer-toolbar {
  justify-content: space-between;
}

.hidden-input {
  display: none;
}

.local-error {
  margin: 0;
  color: #b91c1c;
}

@media (max-width: 768px) {
  .upload-preview {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    max-height: 148px;
  }

  .composer-main {
    padding: 14px;
    border-radius: 18px;
    gap: 12px;
  }

  .composer-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .toolbar-left,
  .toolbar-right {
    width: 100%;
  }

  .toolbar-right :deep(.arco-btn),
  .toolbar-left :deep(.arco-btn) {
    flex: 1 1 0;
  }
}
</style>