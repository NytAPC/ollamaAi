package com.qwenchat.chat;

public record ChatResponse(
    String conversationId,
    String reply,
    String model,
    String createdAt
) {
}