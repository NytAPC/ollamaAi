package com.qwenchat.translate;

public record TranslateResponse(
    String translatedText,
    LanguageDetection detectedLanguage,
    String model
) {
}