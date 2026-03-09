package com.qwenchat.chat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OllamaChatService {

  private static final String THINKING_HEADER = "### 思考过程\n";
  private static final String ANSWER_HEADER = "### 最终回答\n";
  private static final String DIRECT_ANSWER_PROMPT =
      "请直接给出完整最终回答，不要输出思考过程，不要重复分析，答案保持简洁、完整、一次说完。";
  private static final Pattern THINK_TAG_PATTERN = Pattern.compile("(?is)<think>.*?</think>");

  private final ObjectMapper objectMapper;
  private final OllamaProperties properties;
  private final ConversationMemoryService memoryService;
  private final HttpClient httpClient;

  public OllamaChatService(
      ObjectMapper objectMapper,
      OllamaProperties properties,
      ConversationMemoryService memoryService
  ) {
    this.objectMapper = objectMapper;
    this.properties = properties;
    this.memoryService = memoryService;
    this.httpClient = HttpClient.newBuilder()
        .connectTimeout(properties.timeout())
        .build();
  }

  public Map<String, Object> ping() {
    try {
      List<ChatModelInfo> models = fetchModelsFromOllama();

      return Map.of(
          "status", "ok",
          "message", "Qwen Chat 后端已接入本地 Ollama，多模态与流式接口可用",
          "baseUrl", properties.baseUrl(),
          "defaultModel", properties.model(),
          "systemPrompt", properties.systemPrompt(),
          "thinking", true,
          "maxOutputTokens", properties.maxOutputTokens(),
          "contextTokens", properties.contextTokens(),
          "availableModels", models
      );
    } catch (ResponseStatusException exception) {
      return Map.of(
          "status", "degraded",
          "message", "当前未连接到 Ollama，请先启动 1Panel 中的 Ollama 服务，然后刷新页面。",
          "baseUrl", properties.baseUrl(),
          "defaultModel", properties.model(),
          "systemPrompt", properties.systemPrompt(),
          "thinking", true,
          "maxOutputTokens", properties.maxOutputTokens(),
          "contextTokens", properties.contextTokens(),
          "availableModels", fallbackModels()
      );
    }
  }

  public List<ChatModelInfo> listModels() {
    try {
      return fetchModelsFromOllama();
    } catch (ResponseStatusException exception) {
      return fallbackModels();
    }
  }

  private List<ChatModelInfo> fetchModelsFromOllama() {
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

      return tags.models().stream()
          .map(model -> new ChatModelInfo(
              model.name(),
              model.model(),
              model.details() != null ? model.details().family() : null,
              model.details() != null ? model.details().parameterSize() : null,
              model.details() != null ? model.details().quantizationLevel() : null
          ))
          .toList();
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "请求 Ollama 模型列表时被中断", exception);
    } catch (IOException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "无法连接到 Ollama，请检查 OLLAMA_BASE_URL", exception);
    }
  }

  private List<ChatModelInfo> fallbackModels() {
    return List.of(new ChatModelInfo(properties.model(), properties.model(), "Ollama", null, null));
  }

  public ChatResponse chat(ChatRequest request) {
    PreparedChat preparedChat = prepareChat(request);

    try {
      AssistantReply primaryReply = requestChatReply(preparedChat.model(), preparedChat.ollamaMessages(), true);
      AssistantReply finalReply = resolveSyncReply(preparedChat, primaryReply);

      if (!finalReply.hasAnswer()) {
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "模型未生成最终回答，请稍后重试");
      }

      memoryService.appendExchange(
          preparedChat.conversationId(),
          preparedChat.userMessage(),
          new ConversationMessage("assistant", finalReply.memoryText(), List.of(), finalReply.createdAt())
      );

      return new ChatResponse(
          preparedChat.conversationId(),
          finalReply.displayText(),
          preparedChat.model(),
          finalReply.createdAt()
      );
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "调用 Ollama 时被中断", exception);
    } catch (IOException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "调用 Ollama 失败，请确认模型已加载且服务可用", exception);
    }
  }

  public void streamChat(ChatRequest request, OutputStream outputStream) throws IOException {
    PreparedChat preparedChat = prepareChat(request);
    writeEvent(outputStream, ChatStreamEvent.meta(preparedChat.conversationId(), preparedChat.model()));

    StringBuilder displayReply = new StringBuilder();
    StringBuilder answerOnly = new StringBuilder();
    String createdAt = OffsetDateTime.now().toString();
    StreamingRenderState renderState = new StreamingRenderState();

    try {
      HttpResponse<InputStream> response = httpClient.send(
          buildChatHttpRequest(preparedChat.model(), preparedChat.ollamaMessages(), true, true),
          HttpResponse.BodyHandlers.ofInputStream()
      );
      if (response.statusCode() < 200 || response.statusCode() >= 300) {
        try (InputStream errorStream = response.body()) {
          String body = new String(errorStream.readAllBytes(), StandardCharsets.UTF_8);
          ensureSuccess(response.statusCode(), body);
        }
      }

      try (InputStream bodyStream = response.body();
           BufferedReader reader = new BufferedReader(new InputStreamReader(bodyStream, StandardCharsets.UTF_8))) {
        String line;
        while ((line = reader.readLine()) != null) {
          if (!StringUtils.hasText(line)) {
            continue;
          }

          OllamaChatResponse chunk = objectMapper.readValue(line, OllamaChatResponse.class);
          if (StringUtils.hasText(chunk.createdAt())) {
            createdAt = chunk.createdAt();
          }

          if (chunk.message() == null) {
            continue;
          }

          String thinking = sanitizeChunk(chunk.message().thinking());
          if (thinking != null) {
            String renderedThinkingDelta = renderThinkingDelta(renderState, thinking);
            displayReply.append(renderedThinkingDelta);
            writeEvent(outputStream, ChatStreamEvent.delta(preparedChat.conversationId(), preparedChat.model(), renderedThinkingDelta));
          }

          String content = sanitizeChunk(chunk.message().content());
          if (content != null) {
            String renderedAnswerDelta = renderAnswerDelta(renderState, content);
            displayReply.append(renderedAnswerDelta);
            answerOnly.append(content);
            writeEvent(outputStream, ChatStreamEvent.delta(preparedChat.conversationId(), preparedChat.model(), renderedAnswerDelta));
          }
        }
      }

      if (shouldRetryStream(answerOnly.toString())) {
        writeEvent(
            outputStream,
            ChatStreamEvent.status(preparedChat.conversationId(), preparedChat.model(), "思考完成，正在整理最终回答...")
        );

        AssistantReply fallbackReply = requestDirectAnswer(preparedChat);
        if (!fallbackReply.hasAnswer()) {
          throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "模型思考过长且未补出最终回答");
        }

        createdAt = fallbackReply.createdAt();
        String renderedAnswerDelta = renderAnswerDelta(renderState, fallbackReply.answerText());
        displayReply.append(renderedAnswerDelta);
        answerOnly.append(fallbackReply.answerText());
        writeEvent(outputStream, ChatStreamEvent.delta(preparedChat.conversationId(), preparedChat.model(), renderedAnswerDelta));
      }

      String memoryReply = answerOnly.toString().trim();
      if (!StringUtils.hasText(memoryReply)) {
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "模型未生成最终回答，请稍后重试");
      }

      memoryService.appendExchange(
          preparedChat.conversationId(),
          preparedChat.userMessage(),
          new ConversationMessage("assistant", memoryReply, List.of(), createdAt)
      );

      writeEvent(outputStream, ChatStreamEvent.done(preparedChat.conversationId(), preparedChat.model(), createdAt));
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      writeEvent(outputStream, ChatStreamEvent.error(preparedChat.conversationId(), preparedChat.model(), "生成被中断"));
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "流式请求被中断", exception);
    } catch (IOException exception) {
      throw exception;
    } catch (Exception exception) {
      writeEvent(outputStream, ChatStreamEvent.error(preparedChat.conversationId(), preparedChat.model(), "调用 Ollama 失败"));
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "调用 Ollama 失败，请确认模型已加载且服务可用", exception);
    }
  }

  public void clearConversation(String conversationId) {
    memoryService.clear(conversationId);
  }

  private PreparedChat prepareChat(ChatRequest request) {
    String conversationId = StringUtils.hasText(request.conversationId())
        ? request.conversationId().trim()
        : UUID.randomUUID().toString();
    String model = StringUtils.hasText(request.model()) ? request.model().trim() : properties.model();
    List<String> images = request.safeImages().stream()
        .map(ChatImagePayload::normalizedData)
        .filter(StringUtils::hasText)
        .toList();
    String normalizedMessage = request.normalizedMessage();

    ConversationMessage userMessage = new ConversationMessage(
        "user",
        normalizedMessage,
        images,
        OffsetDateTime.now().toString()
    );

    List<OllamaMessage> allMessages = new ArrayList<>();
    if (StringUtils.hasText(properties.systemPrompt())) {
      allMessages.add(new OllamaMessage("system", properties.systemPrompt(), null));
    }

    allMessages.addAll(memoryService.getMessages(conversationId).stream()
        .map(message -> new OllamaMessage(
            message.role(),
            stripThinkingSections(message.content()),
            message.safeImages().isEmpty() ? null : message.safeImages()
        ))
        .toList());
    allMessages.add(new OllamaMessage(
        userMessage.role(),
        userMessage.content(),
        userMessage.safeImages().isEmpty() ? null : userMessage.safeImages()
    ));

    return new PreparedChat(conversationId, model, userMessage, List.copyOf(allMessages));
  }

  private AssistantReply requestChatReply(String model, List<OllamaMessage> messages, boolean think)
      throws IOException, InterruptedException {
    HttpResponse<String> response = httpClient.send(
        buildChatHttpRequest(model, messages, think, false),
        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
    );
    ensureSuccess(response.statusCode(), response.body());

    OllamaChatResponse ollamaResponse = objectMapper.readValue(response.body(), OllamaChatResponse.class);
    return extractReply(ollamaResponse);
  }

  private HttpRequest buildChatHttpRequest(
      String model,
      List<OllamaMessage> messages,
      boolean think,
      boolean stream
  ) {
    OllamaChatRequest payload = new OllamaChatRequest(
        model,
        stream,
        think,
        new OllamaOptions(properties.maxOutputTokens(), properties.contextTokens()),
        messages
    );

    return HttpRequest.newBuilder(buildUri("/api/chat"))
        .header("Content-Type", "application/json")
        .timeout(properties.timeout())
        .POST(writeBody(payload))
        .build();
  }

  private AssistantReply requestDirectAnswer(PreparedChat preparedChat)
      throws IOException, InterruptedException {
    return requestChatReply(preparedChat.model(), buildDirectAnswerMessages(preparedChat.ollamaMessages()), false);
  }

  private List<OllamaMessage> buildDirectAnswerMessages(List<OllamaMessage> baseMessages) {
    List<OllamaMessage> messages = new ArrayList<>(baseMessages.size() + 1);
    if (!baseMessages.isEmpty() && "system".equals(baseMessages.get(0).role())) {
      OllamaMessage systemMessage = baseMessages.get(0);
      String mergedSystemPrompt = StringUtils.hasText(systemMessage.content())
          ? systemMessage.content().trim() + "\n\n" + DIRECT_ANSWER_PROMPT
          : DIRECT_ANSWER_PROMPT;
      messages.add(new OllamaMessage("system", mergedSystemPrompt, null));
      messages.addAll(baseMessages.subList(1, baseMessages.size()));
    } else {
      messages.add(new OllamaMessage("system", DIRECT_ANSWER_PROMPT, null));
      messages.addAll(baseMessages);
    }
    return List.copyOf(messages);
  }

  private AssistantReply resolveSyncReply(PreparedChat preparedChat, AssistantReply primaryReply)
      throws IOException, InterruptedException {
    if (!shouldRetrySync(primaryReply)) {
      return primaryReply;
    }

    try {
      return mergeReply(primaryReply, requestDirectAnswer(preparedChat));
    } catch (ResponseStatusException exception) {
      if (primaryReply.hasAnswer()) {
        return primaryReply;
      }
      throw exception;
    } catch (IOException exception) {
      if (primaryReply.hasAnswer()) {
        return primaryReply;
      }
      throw exception;
    } catch (InterruptedException exception) {
      if (primaryReply.hasAnswer()) {
        return primaryReply;
      }
      throw exception;
    }
  }

  private AssistantReply mergeReply(AssistantReply primaryReply, AssistantReply fallbackReply) {
    String thinkingText = primaryReply.thinkingText();
    String answerText = fallbackReply.hasAnswer() ? fallbackReply.answerText() : primaryReply.answerText();
    String createdAt = StringUtils.hasText(fallbackReply.createdAt())
        ? fallbackReply.createdAt()
        : primaryReply.createdAt();
    String doneReason = StringUtils.hasText(fallbackReply.doneReason())
        ? fallbackReply.doneReason()
        : primaryReply.doneReason();

    return createAssistantReply(thinkingText, answerText, createdAt, doneReason);
  }

  private boolean shouldRetrySync(AssistantReply reply) {
    return !reply.hasAnswer() || reply.isTruncated();
  }

  private boolean shouldRetryStream(String answer) {
    return !StringUtils.hasText(answer);
  }

  private AssistantReply extractReply(OllamaChatResponse response) {
    if (response == null || response.message() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ollama 返回内容为空");
    }

    String thinking = sanitizeChunk(response.message().thinking());
    String content = sanitizeChunk(response.message().content());

    if (thinking == null && content == null) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Ollama 返回内容为空");
    }

    return createAssistantReply(thinking, content, response.createdAt(), response.doneReason());
  }

  private AssistantReply createAssistantReply(
      String thinking,
      String answer,
      String createdAt,
      String doneReason
  ) {
    String normalizedThinking = trimToNull(thinking);
    String normalizedAnswer = trimToNull(answer);
    String normalizedCreatedAt = StringUtils.hasText(createdAt)
        ? createdAt
        : OffsetDateTime.now().toString();
    String displayText = buildDisplayText(normalizedThinking, normalizedAnswer);
    String memoryText = normalizedAnswer != null ? normalizedAnswer : "";

    return new AssistantReply(
        normalizedThinking,
        normalizedAnswer,
        displayText,
        memoryText,
        normalizedCreatedAt,
        doneReason
    );
  }

  private String buildDisplayText(String thinking, String answer) {
    StringBuilder displayText = new StringBuilder();
    if (StringUtils.hasText(thinking)) {
      displayText.append(THINKING_HEADER).append(thinking);
    }
    if (StringUtils.hasText(answer)) {
      if (displayText.length() > 0) {
        displayText.append("\n\n");
      }
      displayText.append(ANSWER_HEADER).append(answer);
    }
    return displayText.toString();
  }

  private String renderThinkingDelta(StreamingRenderState state, String thinking) {
    StringBuilder delta = new StringBuilder();
    if (!state.hasThinkingStarted()) {
      state.startThinking();
      delta.append(THINKING_HEADER);
    }
    delta.append(thinking);
    return delta.toString();
  }

  private String renderAnswerDelta(StreamingRenderState state, String content) {
    StringBuilder delta = new StringBuilder();
    if (!state.hasAnswerStarted()) {
      if (state.hasThinkingStarted()) {
        delta.append("\n\n");
      }
      state.startAnswer();
      delta.append(ANSWER_HEADER);
    }
    delta.append(content);
    return delta.toString();
  }

  private String sanitizeChunk(String text) {
    if (text == null) {
      return null;
    }

    String sanitized = THINK_TAG_PATTERN.matcher(text).replaceAll("");
    return sanitized.trim().isEmpty() ? null : sanitized;
  }

  private String trimToNull(String text) {
    if (!StringUtils.hasText(text)) {
      return null;
    }

    String trimmed = text.trim();
    return StringUtils.hasText(trimmed) ? trimmed : null;
  }

  private String stripThinkingSections(String text) {
    if (!StringUtils.hasText(text)) {
      return "";
    }

    String sanitized = THINK_TAG_PATTERN.matcher(text).replaceAll("");
    sanitized = sanitized.replace(THINKING_HEADER, "");
    sanitized = sanitized.replace(ANSWER_HEADER, "");
    return sanitized;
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
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "序列化请求失败", exception);
    }
  }

  private void writeEvent(OutputStream outputStream, ChatStreamEvent event) throws IOException {
    outputStream.write(objectMapper.writeValueAsBytes(event));
    outputStream.write('\n');
    outputStream.flush();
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

  private record PreparedChat(
      String conversationId,
      String model,
      ConversationMessage userMessage,
      List<OllamaMessage> ollamaMessages
  ) {
  }

  private record AssistantReply(
      String thinkingText,
      String answerText,
      String displayText,
      String memoryText,
      String createdAt,
      String doneReason
  ) {

    private boolean hasAnswer() {
      return StringUtils.hasText(answerText);
    }

    private boolean isTruncated() {
      return "length".equalsIgnoreCase(doneReason);
    }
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
      OllamaTagDetails details
  ) {
  }

  private record OllamaTagDetails(
      String family,
      @JsonProperty("parameter_size") String parameterSize,
      @JsonProperty("quantization_level") String quantizationLevel
  ) {
  }

  private static final class StreamingRenderState {

    private boolean thinkingStarted;
    private boolean answerStarted;

    private boolean hasThinkingStarted() {
      return thinkingStarted;
    }

    private boolean hasAnswerStarted() {
      return answerStarted;
    }

    private void startThinking() {
      this.thinkingStarted = true;
    }

    private void startAnswer() {
      this.answerStarted = true;
    }
  }
}
