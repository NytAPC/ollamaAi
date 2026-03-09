package com.qwenchat.chat;

public record ChatModelInfo(
    String name,
    String model,
    String family,
    String parameterSize,
    String quantizationLevel
) {
}

