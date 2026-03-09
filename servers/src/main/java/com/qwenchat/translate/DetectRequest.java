package com.qwenchat.translate;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;
import org.springframework.util.StringUtils;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DetectRequest(
    @JsonProperty("q") @JsonAlias({"text", "query", "content"}) String q,
    @JsonProperty("api_key") @JsonAlias({"apiKey", "key"}) String apiKey
) {

  public static DetectRequest fromMap(Map<String, ?> params) {
    return new DetectRequest(
        stringValue(params, "q", "text", "query", "content"),
        stringValue(params, "api_key", "apiKey", "key")
    );
  }

  public String normalizedText() {
    return q == null ? "" : q.trim();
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
}
