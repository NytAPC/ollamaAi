# Qwen Chat Servers

当前后端使用以下技术栈：
- Spring Boot 3.3.2
- Spring Web / Validation / Actuator
- Ollama HTTP API
- 内存会话上下文
- NDJSON 流式输出
- 本地翻译 API（兼容 LibreTranslate 常见接口风格）

默认对接本机 Ollama 中的 `qwen3.5:0.8b`。

## 默认配置
- `SERVER_PORT=19003`
- `OLLAMA_BASE_URL=http://127.0.0.1:11434`
- `OLLAMA_MODEL=qwen3.5:0.8b`
- `OLLAMA_TIMEOUT=600s`

如果后端不是直接跑在宿主机上，而是跑在别的机器或容器里，可以改成当前机器的局域网地址，例如：
- `OLLAMA_BASE_URL=http://192.168.5.88:11434`

## 聊天接口
- `GET /api/chat/ping`
- `GET /api/chat/models`
- `POST /api/chat/completions`
- `POST /api/chat/stream`
- `DELETE /api/chat/conversations/{conversationId}`

聊天请求体示例：

```json
{
  "message": "请描述这张图片里有什么？",
  "model": "qwen3.5:0.8b",
  "conversationId": "demo-1",
  "images": [
    {
      "name": "cat.png",
      "mediaType": "image/png",
      "data": "base64..."
    }
  ]
}
```

## 翻译接口
为了方便浏览器插件接入，后端同时提供两套路径：
- 通用路径：`/api/translate`
- 兼容路径：`/translate`、`/languages`、`/detect`

### 健康检查
- `GET /api/translate`
- `GET /api/translate/ping`

### 获取支持语言
- `GET /api/translate/languages`
- `GET /languages`

### 文本翻译
- `POST /api/translate`
- `POST /translate`

请求体兼容 JSON 与 `application/x-www-form-urlencoded`。

JSON 示例：

```json
{
  "q": "Hello, how are you?",
  "source": "auto",
  "target": "zh",
  "format": "text",
  "model": "qwen3.5:0.8b"
}
```

返回示例：

```json
{
  "translatedText": "你好，你怎么样？",
  "detectedLanguage": {
    "language": "en",
    "confidence": 35.0
  },
  "model": "qwen3.5:0.8b"
}
```

### 语言检测
- `POST /api/translate/detect`
- `POST /detect`

请求示例：

```json
{
  "q": "Hello world"
}
```

返回示例：

```json
[
  {
    "language": "en",
    "confidence": 35.0
  }
]
```

## 浏览器插件接入建议
如果插件支持 LibreTranslate 自定义服务器，通常可以直接配置：
- 基础地址：`http://127.0.0.1:19003`
- 翻译接口：`/translate`
- 语言列表：`/languages`
- 语言检测：`/detect`

如果插件支持自定义完整 URL，也可以直接使用：
- `http://127.0.0.1:19003/api/translate`

## 说明
- 翻译接口默认关闭思考，只返回最终译文。
- `format=html` 时会提示模型尽量保留 HTML 标签与结构。
- 浏览器插件调用跨域时，当前服务已对 `/api/**`、`/translate`、`/languages`、`/detect` 放开 CORS。