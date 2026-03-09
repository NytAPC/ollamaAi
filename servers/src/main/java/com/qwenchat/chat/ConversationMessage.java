package com.qwenchat.chat;

import java.util.List;

public record ConversationMessage(
    String role,
    String content,
    List<String> images,
    String createdAt
) {

  public List<String> safeImages() {
    return images == null ? List.of() : images;
  }
}