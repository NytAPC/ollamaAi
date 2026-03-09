package com.qwenchat.translate;

import java.util.List;

public record TranslateLanguage(
    String code,
    String name,
    List<String> targets
) {
}