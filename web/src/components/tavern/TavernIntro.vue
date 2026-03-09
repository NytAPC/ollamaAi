<template>
  <section class="glass-card tavern-intro">
    <div class="intro-copy">
      <span class="intro-badge">Tavern Preview</span>
      <h2>酒馆页骨架已经建好。</h2>
      <p>
        这里预留给角色设定、会话历史、沉浸式消息区和人设配置。下一步可以按你希望的交互继续细化。
      </p>
    </div>

    <div class="preview-grid">
      <div class="preview-card">
        <strong>角色面板</strong>
        <span>放置角色卡、开场白、系统设定</span>
      </div>
      <div class="preview-card">
        <strong>消息区域</strong>
        <span>放置 Markdown 消息、图片、上传入口</span>
      </div>
      <div class="preview-card">
        <strong>工具栏</strong>
        <span>放置模型切换、温度参数、记忆开关</span>
      </div>
    </div>
  </section>
</template>

<style scoped>
.tavern-intro {
  min-height: 100%;
  display: grid;
  grid-template-columns: 1fr;
  gap: 24px;
}

.intro-copy {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.intro-badge {
  display: inline-flex;
  width: fit-content;
  padding: 8px 14px;
  border-radius: 999px;
  background: rgba(249, 115, 22, 0.14);
  color: #c2410c;
  font-size: 13px;
  font-weight: 700;
}

.intro-copy h2,
.intro-copy p {
  margin: 0;
}

.intro-copy p {
  line-height: 1.8;
  color: var(--muted-text);
}

.preview-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.preview-card {
  padding: 18px;
  border-radius: 18px;
  border: 1px solid rgba(15, 23, 42, 0.08);
  background: rgba(255, 255, 255, 0.7);
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.preview-card span {
  color: var(--muted-text);
  line-height: 1.7;
}

@media (max-width: 980px) {
  .preview-grid {
    grid-template-columns: 1fr;
  }
}
</style>

