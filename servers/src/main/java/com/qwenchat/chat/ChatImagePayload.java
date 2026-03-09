package com.qwenchat.chat;

import org.springframework.util.StringUtils;

public record ChatImagePayload(
    String name,
    String mediaType,
    String data
) {

  public boolean hasData() {
    return StringUtils.hasText(data);
  }

  public String normalizedData() {
    if (!StringUtils.hasText(data)) {
      return "";
    }

    String trimmed = data.trim();
    if (trimmed.startsWith("data:")) {
      int commaIndex = trimmed.indexOf(',');
      if (commaIndex >= 0 && commaIndex < trimmed.length() - 1) {
        return trimmed.substring(commaIndex + 1);
      }
    }

    return trimmed;
  }
}