package com.qwenchat.translate;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import org.springframework.util.StringUtils;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TranslateRequest(
    @JsonProperty("q") @JsonAlias({"text", "query", "content"}) String q,
    @JsonAlias({"from", "from_lang", "source_lang", "sl", "sourceLanguage"}) String source,
    @JsonAlias({"to", "to_lang", "target_lang", "tl", "targetLanguage"}) String target,
    @JsonAlias({"textType"}) String format,
    String model,
    @JsonProperty("api_key") @JsonAlias({"apiKey", "key"}) String apiKey,
    List<ChatMessage> messages
) {

  public static TranslateRequest fromMap(Map<String, ?> params) {
    return new TranslateRequest(
        stringValue(params, "q", "text", "query", "content"),
        stringValue(params, "source", "from", "from_lang", "source_lang", "sl", "sourceLanguage"),
        stringValue(params, "target", "to", "to_lang", "target_lang", "tl", "targetLanguage"),
        stringValue(params, "format", "textType"),
        stringValue(params, "model"),
        stringValue(params, "api_key", "apiKey", "key"),
        null
    );
  }

  public TranslateRequest merge(Map<String, ?> params) {
    TranslateRequest paramRequest = fromMap(params);
    return new TranslateRequest(
        hasMessages() ? q : firstNonBlank(q, paramRequest.q),
        firstNonBlank(source, paramRequest.source),
        firstNonBlank(target, paramRequest.target),
        firstNonBlank(format, paramRequest.format),
        firstNonBlank(model, paramRequest.model),
        firstNonBlank(apiKey, paramRequest.apiKey),
        messages
    );
  }

  public String normalizedText() {
    return q == null ? "" : q.trim();
  }

  public String normalizedSource() {
    return StringUtils.hasText(source) ? source.trim() : "auto";
  }

  public String normalizedTarget() {
    return target == null ? "" : target.trim();
  }

  public String normalizedFormat() {
    return StringUtils.hasText(format) ? format.trim().toLowerCase() : "text";
  }

  public String normalizedModel() {
    return StringUtils.hasText(model) ? model.trim() : null;
  }

  public boolean hasMessages() {
    return messages != null
        && messages.stream().anyMatch(message -> message != null && StringUtils.hasText(message.content()));
  }

  public List<ChatMessage> normalizedMessages() {
    if (messages == null || messages.isEmpty()) {
      return List.of();
    }

    return messages.stream()
        .filter(message -> message != null && StringUtils.hasText(message.content()))
        .map(message -> new ChatMessage(normalizeRole(message.role()), message.content().trim()))
        .toList();
  }

  public String latestUserMessage() {
    List<ChatMessage> normalizedMessages = normalizedMessages();
    for (int index = normalizedMessages.size() - 1; index >= 0; index--) {
      ChatMessage message = normalizedMessages.get(index);
      if ("user".equals(message.role())) {
        return message.content();
      }
    }

    return normalizedMessages.isEmpty() ? "" : normalizedMessages.get(normalizedMessages.size() - 1).content();
  }

  private static String stringValue(Map<String, ?> params, String... keys) {
    for (String key : keys) {
      Object value = params.get(key);
      if (value instanceof String stringValue && StringUtils.hasText(stringValue)) {
        return stringValue.trim();
      }
    }

    return null;
  }

  private static String firstNonBlank(String primary, String fallback) {
    return StringUtils.hasText(primary) ? primary.trim() : fallback;
  }

  private static String normalizeRole(String role) {
    if (!StringUtils.hasText(role)) {
      return "user";
    }

    String normalizedRole = role.trim().toLowerCase();
    return switch (normalizedRole) {
      case "system", "user", "assistant" -> normalizedRole;
      default -> "user";
    };
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ChatMessage(
      String role,
      String content
  ) {
  }
}
