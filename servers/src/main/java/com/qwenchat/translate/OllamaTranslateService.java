package com.qwenchat.translate;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qwenchat.chat.OllamaProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OllamaTranslateService {

  private static final Logger log = LoggerFactory.getLogger(OllamaTranslateService.class);
  private static final int PREVIEW_LIMIT = 160;
  private static final Pattern THINK_TAG_PATTERN = Pattern.compile("(?is)<think>.*?</think>");
  private static final Pattern CODE_FENCE_PATTERN = Pattern.compile("(?s)^```[a-zA-Z0-9_-]*\\s*(.*?)\\s*```$");

  private final ObjectMapper objectMapper;
  private final OllamaProperties properties;
  private final TranslationLanguageSupport languageSupport;
  private final HttpClient httpClient;

  public OllamaTranslateService(
      ObjectMapper objectMapper,
      OllamaProperties properties,
      TranslationLanguageSupport languageSupport
  ) {
    this.objectMapper = objectMapper;
    this.properties = properties;
    this.languageSupport = languageSupport;
    this.httpClient = HttpClient.newBuilder()
        .connectTimeout(properties.timeout())
        .build();
  }

  public Map<String, Object> ping() {
    try {
      return Map.of(
          "status", "ok",
          "message", "本地翻译 API 已连接到 Ollama，可供浏览器插件调用。",
          "baseUrl", properties.baseUrl(),
          "defaultModel", properties.model(),
          "availableModels", fetchModels()
      );
    } catch (ResponseStatusException exception) {
      log.warn("翻译健康检查降级：baseUrl={} message={}", properties.baseUrl(), exception.getReason());
      return Map.of(
          "status", "degraded",
          "message", "当前未连接到 Ollama，请先启动 1Panel 中的 Ollama 服务。",
          "baseUrl", properties.baseUrl(),
          "defaultModel", properties.model(),
          "availableModels", List.of(properties.model())
      );
    }
  }

  public List<TranslateLanguage> languages() {
    return languageSupport.listLanguages();
  }

  public List<LanguageDetection> detect(DetectRequest request) {
    String text = request == null ? "" : request.normalizedText();
    log.info("语言检测请求：textLength={} preview={}", text.length(), preview(text));
    LanguageDetection detection = languageSupport.detect(text);
    log.info("语言检测结果：language={} confidence={}", detection.language(), detection.confidence());
    return List.of(detection);
  }

  public TranslateResponse translate(TranslateRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求体不能为空");
    }

    String text = request.normalizedText();
    String model = resolveModel(request);
    if (!StringUtils.hasText(text) && request.hasMessages()) {
      return translateChatStyle(request, model);
    }

    if (!StringUtils.hasText(text)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "q/text 不能为空");
    }

    String targetInput = request.normalizedTarget();
    if (!StringUtils.hasText(targetInput)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "target/to 不能为空");
    }

    LanguageDetection detection = languageSupport.detect(text);
    String detectedSource = languageSupport.normalizeLanguageCode(
        "auto".equalsIgnoreCase(request.normalizedSource())
            ? detection.language()
            : request.normalizedSource(),
        "auto"
    );
    String target = languageSupport.normalizeLanguageCode(targetInput, targetInput);
    String format = request.normalizedFormat();

    log.info(
        "翻译请求：source={} detected={} target={} format={} model={} textLength={} preview={}",
        request.normalizedSource(),
        detectedSource,
        target,
        format,
        model,
        text.length(),
        preview(text)
    );

    if (StringUtils.hasText(detectedSource) && detectedSource.equalsIgnoreCase(target)) {
      log.info("跳过翻译：源语言与目标语言相同 source={} target={} model={}", detectedSource, target, model);
      return new TranslateResponse(text, new LanguageDetection(detectedSource, 100.0), model);
    }

    String prompt = buildTranslationPrompt(text, detectedSource, target, format);
    String translated = requestTranslation(prompt, model);

    log.info(
        "翻译完成：model={} detected={} target={} translatedLength={} preview={}",
        model,
        detectedSource,
        target,
        translated.length(),
        preview(translated)
    );

    return new TranslateResponse(
        translated,
        new LanguageDetection(detectedSource, detection.confidence()),
        model
    );
  }

  public OpenAiChatCompletionResponse completeOpenAi(TranslateRequest request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求体不能为空");
    }

    String model = resolveModel(request);
    String translated = request.hasMessages()
        ? executeChatStyle(request, model)
        : translate(request).translatedText();

    return new OpenAiChatCompletionResponse(
        "chatcmpl-" + UUID.randomUUID().toString().replace("-", ""),
        "chat.completion",
        Instant.now().getEpochSecond(),
        model,
        List.of(new OpenAiChatCompletionResponse.Choice(
            0,
            new OpenAiChatCompletionResponse.Message("assistant", translated),
            "stop"
        ))
    );
  }

  private TranslateResponse translateChatStyle(TranslateRequest request, String model) {
    String translated = executeChatStyle(request, model);
    return new TranslateResponse(translated, null, model);
  }

  private String executeChatStyle(TranslateRequest request, String model) {
    List<TranslateRequest.ChatMessage> requestMessages = request.normalizedMessages();
    if (requestMessages.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "messages 不能为空");
    }

    log.info(
        "检测到 chat 风格翻译请求：model={} messageCount={} lastUserPreview={}",
        model,
        requestMessages.size(),
        preview(request.latestUserMessage())
    );

    List<OllamaMessage> messages = new ArrayList<>();
    for (TranslateRequest.ChatMessage requestMessage : requestMessages) {
      messages.add(new OllamaMessage(requestMessage.role(), requestMessage.content(), null));
    }

    String translated = requestChat(messages, model, true);
    log.info(
        "chat 风格翻译完成：model={} messageCount={} translatedLength={} preview={}",
        model,
        requestMessages.size(),
        translated.length(),
        preview(translated)
    );

    return translated;
  }

  private String requestTranslation(String prompt, String model) {
    log.info("调用 Ollama 翻译：model={} promptLength={} baseUrl={}", model, prompt.length(), properties.baseUrl());
    return requestChat(
        List.of(
            new OllamaMessage("system", translationSystemPrompt(), null),
            new OllamaMessage("user", prompt, null)
        ),
        model,
        false
    );
  }

  private String requestChat(List<OllamaMessage> messages, String model, boolean chatStyle) {
    int contentLength = messages.stream()
        .map(OllamaMessage::content)
        .filter(StringUtils::hasText)
        .mapToInt(String::length)
        .sum();

    if (chatStyle) {
      log.info(
          "调用 Ollama 翻译(chat)：model={} messageCount={} contentLength={} baseUrl={}",
          model,
          messages.size(),
          contentLength,
          properties.baseUrl()
      );
    }

    OllamaChatRequest payload = new OllamaChatRequest(
        model,
        false,
        false,
        new OllamaOptions(Math.max(properties.maxOutputTokens(), 3072), properties.contextTokens()),
        messages
    );

    HttpRequest httpRequest = HttpRequest.newBuilder(buildUri("/api/chat"))
        .header("Content-Type", "application/json")
        .timeout(properties.timeout())
        .POST(writeBody(payload))
        .build();

    try {
      HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      ensureSuccess(response.statusCode(), response.body());

      OllamaChatResponse chatResponse = objectMapper.readValue(response.body(), OllamaChatResponse.class);
      if (chatResponse.message() == null || !StringUtils.hasText(chatResponse.message().content())) {
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "模型未返回译文");
      }

      String translated = sanitizeTranslation(chatResponse.message().content());
      if (!StringUtils.hasText(translated)) {
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "模型返回的译文为空");
      }

      return translated;
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      log.warn("调用 Ollama 翻译被中断：model={} message={}", model, exception.getMessage());
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "翻译请求被中断", exception);
    } catch (IOException exception) {
      log.warn("调用 Ollama 翻译失败：model={} message={}", model, exception.getMessage());
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "调用 Ollama 翻译失败，请确认模型已加载且服务可用", exception);
    }
  }

  private List<String> fetchModels() {
    HttpRequest request = HttpRequest.newBuilder(buildUri("/api/tags"))
        .GET()
        .timeout(properties.timeout())
        .build();

    try {
      HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      ensureSuccess(response.statusCode(), response.body());
      OllamaTagsResponse tags = objectMapper.readValue(response.body(), OllamaTagsResponse.class);
      if (tags.models() == null || tags.models().isEmpty()) {
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ollama 模型列表为空");
      }

      return tags.models().stream().map(OllamaTag::model).toList();
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "请求 Ollama 模型列表时被中断", exception);
    } catch (IOException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "无法连接到 Ollama，请检查 OLLAMA_BASE_URL", exception);
    }
  }

  private String buildTranslationPrompt(String text, String source, String target, String format) {
    String sourceName = "auto".equalsIgnoreCase(source) ? "自动检测" : languageSupport.languageName(source);
    String targetName = languageSupport.languageName(target);

    return "请将下面内容从" + sourceName + "翻译为" + targetName + "。\n"
        + "要求：\n"
        + "1. 只返回译文，不要解释，不要加引号，不要输出思考过程。\n"
        + "2. 保持原文的段落、换行、编号、占位符、URL、代码片段和专有名词格式稳定。\n"
        + "3. 如果输入已经是目标语言，只做必要润色后直接返回。\n"
        + ("html".equalsIgnoreCase(format)
            ? "4. 输入可能包含 HTML，请保留标签、属性和结构，只翻译可见文本。\n"
            : "4. 输入为纯文本，请保持原文语气和格式。\n")
        + "\n原文开始\n<<<TEXT\n"
        + text
        + "\nTEXT>>>\n原文结束";
  }

  private String translationSystemPrompt() {
    return "你是一个本地翻译引擎。你的唯一任务是输出高质量译文。"
        + "不要解释，不要总结，不要添加前后缀，不要输出思考过程。"
        + "输出必须完整、自然、忠实，并优先保留原文结构。";
  }

  private String sanitizeTranslation(String text) {
    String sanitized = THINK_TAG_PATTERN.matcher(text).replaceAll("").trim();
    sanitized = CODE_FENCE_PATTERN.matcher(sanitized).replaceAll("$1").trim();
    sanitized = sanitized.replaceFirst("^(译文[:：]\\s*)", "");
    sanitized = sanitized.replaceFirst("^(翻译结果[:：]\\s*)", "");
    return sanitized;
  }

  private String resolveModel(TranslateRequest request) {
    return StringUtils.hasText(request.normalizedModel()) ? request.normalizedModel() : properties.model();
  }

  private String preview(String text) {
    if (!StringUtils.hasText(text)) {
      return "";
    }

    String normalized = text.replaceAll("\\s+", " ").trim();
    if (normalized.length() <= PREVIEW_LIMIT) {
      return normalized;
    }
    return normalized.substring(0, PREVIEW_LIMIT) + "...";
  }

  private URI buildUri(String path) {
    String baseUrl = properties.baseUrl().endsWith("/")
        ? properties.baseUrl().substring(0, properties.baseUrl().length() - 1)
        : properties.baseUrl();
    return URI.create(baseUrl + path);
  }

  private HttpRequest.BodyPublisher writeBody(Object payload) {
    try {
      return HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8);
    } catch (IOException exception) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "序列化翻译请求失败", exception);
    }
  }

  private void ensureSuccess(int statusCode, String body) {
    if (statusCode >= 200 && statusCode < 300) {
      return;
    }

    throw new ResponseStatusException(
        HttpStatus.BAD_GATEWAY,
        "Ollama 请求失败，状态码=" + statusCode + (StringUtils.hasText(body) ? "，响应=" + body : "")
    );
  }

  private record OllamaChatRequest(
      String model,
      boolean stream,
      boolean think,
      OllamaOptions options,
      List<OllamaMessage> messages
  ) {
  }

  private record OllamaOptions(
      @JsonProperty("num_predict") Integer numPredict,
      @JsonProperty("num_ctx") Integer numCtx
  ) {
  }

  private record OllamaMessage(
      String role,
      String content,
      List<String> images
  ) {
  }

  private record OllamaChatResponse(
      String model,
      @JsonProperty("created_at") String createdAt,
      OllamaMessageResponse message,
      boolean done,
      @JsonProperty("done_reason") String doneReason
  ) {
  }

  private record OllamaMessageResponse(
      String role,
      String content,
      String thinking
  ) {
  }

  private record OllamaTagsResponse(
      List<OllamaTag> models
  ) {
  }

  private record OllamaTag(
      String name,
      String model,
      @JsonProperty("modified_at") OffsetDateTime modifiedAt,
      Long size,
      String digest,
      OllamaTagDetails details
  ) {
  }

  private record OllamaTagDetails(
      String family,
      @JsonProperty("parameter_size") String parameterSize,
      @JsonProperty("quantization_level") String quantizationLevel
  ) {
  }
}
