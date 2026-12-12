# 🔍 starter-text-search

> **Text, Search, NLP & Pattern Matching Starter Bundle — Korean Hangul Jamo Decomposer, Gitignore-Style Glob Pattern Compiler, BK-Tree Edit Distance Index, Logfmt Codec, and Natural Alphanumeric Comparator**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose text, search, Korean NLP, content safety, and pattern matching modules behind the unified `TextSearchKit` facade.

## Included Modules
### Batch 1 (Core Search, Glob, BK-Tree, Logfmt & Natural Sort)
- `skill-text-korean-jamo-decomposer` — Korean Hangul syllable <-> Choseong/Jungseong/Jongseong Jamo decomposer, composer, Choseong extractor, and partial IME Jamo search matcher
- `skill-text-glob-pattern-compiler` — ReDoS-free gitignore-style glob matcher supporting `*`, `**`, `?`, `[a-z]`, `[!0-9]`, and `{a,b}` brace expansion
- `skill-text-bk-tree-edit-distance-index` — Burkhard-Keller Tree (BK-Tree) over Levenshtein edit distance for fast spell-checking and fuzzy dictionary lookup
- `skill-text-key-value-logfmt-codec` — Structured `logfmt` parser and serializer with quote/escape handling and insertion-order preservation
- `skill-text-natural-alphanum-comparator` — Human-friendly natural alphanumeric comparator (`item2 < item10`, `v1.2.0 < v1.10.0`, leading zero handling, case modes)

### Batch 2 (Korean NLP, Text Sanitization, Profanity & Unicode Security)
- `skill-text-korean-qwerty-typo-fixer` — Korean 2-beolsik QWERTY <-> Hangul bidirectional typo converter (`gksrmf` -> `한글`, `ㅗ디ㅣㅐ` -> `hello`) with compound vowels and double consonants
- `skill-text-korean-spacing-normalizer` — Korean/CJK whitespace collapser, full-width ASCII (`ＡＢＣ１２３`) to half-width converter, smart quote/dash normalizer, and invisible control character cleaner
- `skill-text-korean-hanja-hangul-mapper` — Common Korean Hanja -> Hangul reading converter with algorithmic Dueum-beopchik (두음법칙) initial-sound rules and custom dictionary extensions
- `skill-text-korean-profanity-trie-filter` — Evasion-resistant profanity/banned-word Trie filter detecting obfuscation (spaces, dots, digits, symbols) with allow-list, masking, and match span reporting
- `skill-text-unicode-nfkc-confusable-guard` — Unicode NFKC normalizer and UTS #39-style homoglyph/confusable spoofing detector (Cyrillic/Greek lookalikes, mixed-script detection, skeleton comparison)

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-text-search:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-text-search:2.0.0'
}
```

## Quick Start (`TextSearchKit`)
```java
import com.msp.starter.textsearch.TextSearchKit;
import com.msp.text.bktree.BkTree;
import com.msp.text.bktree.BkTreeMatch;
import com.msp.text.glob.GlobPattern;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 1. Korean Hangul Jamo Decomposer & Partial Search
String jamo = TextSearchKit.decomposeJamo("한글");            // "ㅎㅏㄴㄱㅡㄹ"
String composed = TextSearchKit.composeJamo(jamo);            // "한글"
String choseong = TextSearchKit.extractChoseong("대한민국");   // "ㄷㅎㅁㄱ"
boolean matched = TextSearchKit.matchesKoreanJamo("한글검색", "한글ㄱ"); // true

// 2. Gitignore-Style Glob Pattern Compiler (ReDoS-free)
GlobPattern glob = TextSearchKit.compileGlob("src/**/*.{java,kt}");
boolean isSource = glob.matches("src/com/msp/App.java");      // true

// 3. BK-Tree Levenshtein Edit Distance Index
BkTree dict = TextSearchKit.newCaseInsensitiveBkTree(List.of("Kubernetes", "Kafka", "Redis"));
List<BkTreeMatch> fuzzy = dict.search("kubernetis", 2);       // [BkTreeMatch[term=Kubernetes, distance=1]]

// 4. Structured Logfmt Parser & Serializer
Map<String, String> parsed = TextSearchKit.parseLogfmt("level=info msg=\"hello world\" latency_ms=12");
Map<String, Object> log = new LinkedHashMap<>();
log.put("level", "info");
log.put("msg", "hello world");
log.put("latency_ms", 12);
String line = TextSearchKit.formatLogfmt(log);                // level=info msg="hello world" latency_ms=12

// 5. Natural Alphanumeric Sorting
List<String> versions = TextSearchKit.naturalSort(List.of("v1.10.0", "v1.2.0", "v1.2.3"));
// ["v1.2.0", "v1.2.3", "v1.10.0"]

// 6. Korean 2-Beolsik QWERTY <-> Hangul Typo Fixer (Batch 2)
String fixedKr = TextSearchKit.qwertyToHangul("dkssudgktpdy"); // "안녕하세요"
String fixedEn = TextSearchKit.hangulToQwerty("ㅗ디ㅣㅐ");       // "hello"

// 7. Korean/CJK Spacing, Full-Width & Invisible Char Normalizer (Batch 2)
String clean = TextSearchKit.normalizeKoreanText("\uFEFF　“ＡＢＣ１２３”\u200B  —  한글"); // "\"ABC123\" - 한글"

// 8. Korean Hanja -> Hangul Converter with Dueum-beopchik (Batch 2)
String hangul = TextSearchKit.hanjaToHangul("大韓民國 歷史 勞動"); // "대한민국 역사 노동"

// 9. Evasion-Resistant Profanity / Banned-Word Trie Filter (Batch 2)
var profanity = TextSearchKit.profanityFilterBuilder()
        .addWord("불법도박")
        .build();
String masked = profanity.mask("여기는 불.법12도*박 금지");         // "여기는 ******** 금지"

// 10. Unicode NFKC & Confusable Homoglyph Guard (Batch 2)
boolean spoofed = TextSearchKit.areConfusable("paypal.com", "p\u0430ypal.com"); // true
boolean safe = TextSearchKit.isSafeLatinIdentifier("p\u0430ypal.com");          // false
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
# Batch 1
.\gradlew.bat :modules:skill-text-korean-jamo-decomposer:jar
.\gradlew.bat :modules:skill-text-glob-pattern-compiler:jar
.\gradlew.bat :modules:skill-text-bk-tree-edit-distance-index:jar
.\gradlew.bat :modules:skill-text-key-value-logfmt-codec:jar
.\gradlew.bat :modules:skill-text-natural-alphanum-comparator:jar

# Batch 2
.\gradlew.bat :modules:skill-text-korean-qwerty-typo-fixer:jar
.\gradlew.bat :modules:skill-text-korean-spacing-normalizer:jar
.\gradlew.bat :modules:skill-text-korean-hanja-hangul-mapper:jar
.\gradlew.bat :modules:skill-text-korean-profanity-trie-filter:jar
.\gradlew.bat :modules:skill-text-unicode-nfkc-confusable-guard:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
