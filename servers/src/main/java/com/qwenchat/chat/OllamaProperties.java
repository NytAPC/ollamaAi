package com.qwenchat.chat;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "app.ollama")
public record OllamaProperties(
    String baseUrl,
    String model,
    Duration timeout,
    String systemPrompt,
    Integer maxOutputTokens,
    Integer contextTokens
) {

  public OllamaProperties {
    baseUrl = StringUtils.hasText(baseUrl) ? baseUrl : "http://127.0.0.1:11434";
    model = StringUtils.hasText(model) ? model : "qwen3.5:0.8b";
    timeout = timeout != null ? timeout : Duration.ofSeconds(600);
    systemPrompt = StringUtils.hasText(systemPrompt)
        ? systemPrompt.trim()
        : "永远使用中文回复用户，包括思考过程和最终回答都必须使用中文。思考过程必须简洁、聚焦、避免重复，优先快速得出结论；除非用户明确要求详细推理，否则不要长篇推演。";
    maxOutputTokens = maxOutputTokens != null ? maxOutputTokens : 2048;
    contextTokens = contextTokens != null ? contextTokens : 8192;
  }
}