package com.qwenchat.chat;

public record ChatStreamEvent(
    String type,
    String conversationId,
    String model,
    String content,
    String createdAt,
    String message
) {

  public static ChatStreamEvent meta(String conversationId, String model) {
    return new ChatStreamEvent("meta", conversationId, model, null, null, null);
  }

  public static ChatStreamEvent delta(String conversationId, String model, String content) {
    return new ChatStreamEvent("delta", conversationId, model, content, null, null);
  }

  public static ChatStreamEvent status(String conversationId, String model, String message) {
    return new ChatStreamEvent("status", conversationId, model, null, null, message);
  }

  public static ChatStreamEvent done(String conversationId, String model, String createdAt) {
    return new ChatStreamEvent("done", conversationId, model, null, createdAt, null);
  }

  public static ChatStreamEvent error(String conversationId, String model, String message) {
    return new ChatStreamEvent("error", conversationId, model, null, null, message);
  }
}