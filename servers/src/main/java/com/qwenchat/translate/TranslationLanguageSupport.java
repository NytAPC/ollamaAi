package com.qwenchat.translate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class TranslationLanguageSupport {

  private static final List<LanguageSpec> LANGUAGE_SPECS = List.of(
      new LanguageSpec("ar", "阿拉伯语"),
      new LanguageSpec("cs", "捷克语"),
      new LanguageSpec("da", "丹麦语"),
      new LanguageSpec("de", "德语"),
      new LanguageSpec("el", "希腊语"),
      new LanguageSpec("en", "英语"),
      new LanguageSpec("es", "西班牙语"),
      new LanguageSpec("fi", "芬兰语"),
      new LanguageSpec("fr", "法语"),
      new LanguageSpec("he", "希伯来语"),
      new LanguageSpec("hi", "印地语"),
      new LanguageSpec("hu", "匈牙利语"),
      new LanguageSpec("id", "印尼语"),
      new LanguageSpec("it", "意大利语"),
      new LanguageSpec("ja", "日语"),
      new LanguageSpec("ko", "韩语"),
      new LanguageSpec("nl", "荷兰语"),
      new LanguageSpec("no", "挪威语"),
      new LanguageSpec("pl", "波兰语"),
      new LanguageSpec("pt", "葡萄牙语"),
      new LanguageSpec("ro", "罗马尼亚语"),
      new LanguageSpec("ru", "俄语"),
      new LanguageSpec("sv", "瑞典语"),
      new LanguageSpec("th", "泰语"),
      new LanguageSpec("tr", "土耳其语"),
      new LanguageSpec("uk", "乌克兰语"),
      new LanguageSpec("vi", "越南语"),
      new LanguageSpec("zh", "简体中文"),
      new LanguageSpec("zh-TW", "繁体中文")
  );

  private static final Map<String, String> LANGUAGE_NAMES = createLanguageNames();
  private static final Map<String, String> LANGUAGE_ALIASES = createAliases();

  private static final Pattern CHINESE_PATTERN = Pattern.compile("[\u4E00-\u9FFF]");
  private static final Pattern JAPANESE_PATTERN = Pattern.compile("[\u3040-\u30FF]");
  private static final Pattern KOREAN_PATTERN = Pattern.compile("[\uAC00-\uD7AF]");
  private static final Pattern CYRILLIC_PATTERN = Pattern.compile("[\u0400-\u04FF]");
  private static final Pattern ARABIC_PATTERN = Pattern.compile("[\u0600-\u06FF]");
  private static final Pattern HEBREW_PATTERN = Pattern.compile("[\u0590-\u05FF]");
  private static final Pattern THAI_PATTERN = Pattern.compile("[\u0E00-\u0E7F]");
  private static final Pattern DEVANAGARI_PATTERN = Pattern.compile("[\u0900-\u097F]");
  private static final Pattern GREEK_PATTERN = Pattern.compile("[\u0370-\u03FF]");
  private static final Pattern VIETNAMESE_PATTERN = Pattern.compile("[ăâđêôơưĂÂĐÊÔƠƯáàảãạắằẳẵặấầẩẫậéèẻẽẹếềểễệíìỉĩịóòỏõọốồổỗộớờởỡợúùủũụứừửữựýỳỷỹỵ]");
  private static final Pattern TURKISH_PATTERN = Pattern.compile("[çğıİöşüÇĞÖŞÜ]");
  private static final Pattern GERMAN_PATTERN = Pattern.compile("[äöüßÄÖÜ]");
  private static final Pattern FRENCH_PATTERN = Pattern.compile("[àâçéèêëîïôùûüÿœæÀÂÇÉÈÊËÎÏÔÙÛÜŸŒÆ]");
  private static final Pattern SPANISH_PATTERN = Pattern.compile("[ñÑ¿¡áéíóúüÁÉÍÓÚÜ]");
  private static final Pattern PORTUGUESE_PATTERN = Pattern.compile("[ãõçáàâêéíóôúÃÕÇÁÀÂÊÉÍÓÔÚ]");

  public List<TranslateLanguage> listLanguages() {
    List<String> allTargets = LANGUAGE_SPECS.stream()
        .map(LanguageSpec::code)
        .toList();

    return LANGUAGE_SPECS.stream()
        .map(spec -> new TranslateLanguage(
            spec.code(),
            spec.name(),
            allTargets.stream().filter(code -> !code.equals(spec.code())).toList()
        ))
        .toList();
  }

  public LanguageDetection detect(String text) {
    String normalized = text == null ? "" : text.trim();
    if (!StringUtils.hasText(normalized)) {
      return new LanguageDetection("auto", 0.0);
    }

    if (JAPANESE_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("ja", 100.0);
    }
    if (KOREAN_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("ko", 100.0);
    }
    if (CHINESE_PATTERN.matcher(normalized).find()) {
      return containsTraditionalChinese(normalized)
          ? new LanguageDetection("zh-TW", 100.0)
          : new LanguageDetection("zh", 100.0);
    }
    if (CYRILLIC_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("ru", 96.0);
    }
    if (ARABIC_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("ar", 98.0);
    }
    if (HEBREW_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("he", 98.0);
    }
    if (THAI_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("th", 98.0);
    }
    if (DEVANAGARI_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("hi", 96.0);
    }
    if (GREEK_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("el", 96.0);
    }
    if (VIETNAMESE_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("vi", 90.0);
    }
    if (TURKISH_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("tr", 88.0);
    }
    if (GERMAN_PATTERN.matcher(normalized).find()) {
      return new LanguageDetection("de", 86.0);
    }
    if (FRENCH_PATTERN.matcher(normalized).find() || containsKeyword(normalized, Set.of("bonjour", "merci", "avec", "être", "pour", "nous"))) {
      return new LanguageDetection("fr", 80.0);
    }
    if (SPANISH_PATTERN.matcher(normalized).find() || containsKeyword(normalized, Set.of("hola", "gracias", "para", "usted", "mañana", "buenos"))) {
      return new LanguageDetection("es", 80.0);
    }
    if (PORTUGUESE_PATTERN.matcher(normalized).find() || containsKeyword(normalized, Set.of("olá", "não", "você", "obrigado", "amanhã"))) {
      return new LanguageDetection("pt", 80.0);
    }
    if (containsKeyword(normalized, Set.of("ciao", "grazie", "perché", "questo", "buongiorno"))) {
      return new LanguageDetection("it", 74.0);
    }
    if (containsKeyword(normalized, Set.of("hallo", "dank", "goed", "morgen", "alsjeblieft"))) {
      return new LanguageDetection("nl", 72.0);
    }

    return new LanguageDetection("en", 35.0);
  }

  public String normalizeLanguageCode(String code, String defaultCode) {
    if (!StringUtils.hasText(code)) {
      return defaultCode;
    }

    String trimmed = code.trim();
    String normalizedKey = trimmed.toLowerCase(Locale.ROOT);
    if (LANGUAGE_NAMES.containsKey(trimmed)) {
      return trimmed;
    }

    if (LANGUAGE_ALIASES.containsKey(normalizedKey)) {
      return LANGUAGE_ALIASES.get(normalizedKey);
    }

    return trimmed;
  }

  public String languageName(String code) {
    String normalized = normalizeLanguageCode(code, code);
    return LANGUAGE_NAMES.getOrDefault(normalized, normalized);
  }

  private boolean containsTraditionalChinese(String text) {
    return Pattern.compile("[體臺萬與學會應語說發這為後開關點實機網頁翻譯瀏覽器設置對話圖片歷史]").matcher(text).find();
  }

  private boolean containsKeyword(String text, Set<String> keywords) {
    String normalized = text.toLowerCase(Locale.ROOT);
    return keywords.stream().anyMatch(normalized::contains);
  }

  private static Map<String, String> createLanguageNames() {
    Map<String, String> names = new LinkedHashMap<>();
    LANGUAGE_SPECS.forEach(spec -> names.put(spec.code(), spec.name()));
    return Map.copyOf(names);
  }

  private static Map<String, String> createAliases() {
    Map<String, String> aliases = new LinkedHashMap<>();
    aliases.put("auto", "auto");
    LANGUAGE_SPECS.forEach(spec -> aliases.put(spec.code().toLowerCase(Locale.ROOT), spec.code()));
    aliases.put("zh-cn", "zh");
    aliases.put("zh-hans", "zh");
    aliases.put("zh-sg", "zh");
    aliases.put("zh-tw", "zh-TW");
    aliases.put("zh-hant", "zh-TW");
    aliases.put("zh-hk", "zh-TW");
    aliases.put("en-us", "en");
    aliases.put("en-gb", "en");
    aliases.put("pt-br", "pt");
    aliases.put("pt-pt", "pt");
    aliases.put("nb", "no");
    aliases.put("nn", "no");
    return Map.copyOf(aliases);
  }

  private record LanguageSpec(
      String code,
      String name
  ) {
  }
}