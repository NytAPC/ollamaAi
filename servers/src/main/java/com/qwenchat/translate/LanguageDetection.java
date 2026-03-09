package com.qwenchat.translate;

public record LanguageDetection(
    String language,
    Double confidence
) {
}