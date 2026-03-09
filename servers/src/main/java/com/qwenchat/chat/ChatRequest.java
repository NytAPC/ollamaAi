package com.qwenchat.chat;

import jakarta.validation.constraints.AssertTrue;
import java.util.List;
import org.springframework.util.StringUtils;

public record ChatRequest(
    String message,
    String model,
    String conversationId,
    List<ChatImagePayload> images
) {

  @AssertTrue(message = "message 和 images 不能同时为空")
  public boolean hasInput() {
    return StringUtils.hasText(message)
        || (images != null && images.stream().anyMatch(ChatImagePayload::hasData));
  }

  public String normalizedMessage() {
    if (StringUtils.hasText(message)) {
      return message.trim();
    }

    return safeImages().isEmpty() ? "" : "请阅读这张图片并描述重点内容。";
  }

  public List<ChatImagePayload> safeImages() {
    if (images == null) {
      return List.of();
    }

    return images.stream()
        .filter(ChatImagePayload::hasData)
        .toList();
  }
}