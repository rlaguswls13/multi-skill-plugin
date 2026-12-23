# 🔍 starter-text-search

> **Text, Search, NLP & Pattern Matching Starter Bundle — Korean Hangul Jamo Decomposer, Gitignore-Style Glob Pattern Compiler, BK-Tree Edit Distance Index, Logfmt Codec, and Natural Alphanumeric Comparator**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose text, search, Korean NLP, content safety, Unicode/emoji, terminal layout, and pattern matching modules behind the unified `TextSearchKit` facade.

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

### Batch 3 (Unicode Grapheme, Emoji, CJK Terminal Layout, Word Wrap & ANSI)
- `skill-text-grapheme-cluster-splitter` — Emoji (ZWJ), regional-indicator flag, Hangul Jamo, and combining-mark safe Unicode grapheme cluster splitter, counter, slicer, truncator, and reverser
- `skill-text-emoji-stripper-shortcode` — Unicode emoji detector, stripper, and bidirectional `emoji <-> :shortcode:` converter with custom shortcode registration
- `skill-text-cjk-width-display-calc` — Terminal East Asian display width (`wcwidth`) calculator (CJK/Hangul=2, ASCII/halfwidth=1, combining/zero-width=0) with ANSI-aware padding and truncation
- `skill-text-word-wrap-knuth-plass` — Knuth-Plass dynamic programming minimum-raggedness word wrapper minimizing squared slack penalties, with greedy fallback, long-word breaking, and pluggable width functions
- `skill-text-ansi-escape-stripper-styler` — ANSI terminal escape sequence stripper (CSI/OSC), SGR styled-span parser, and fluent 16-color/256-color/RGB styler builder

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

// 11. Emoji & Combining-Mark Safe Grapheme Cluster Splitter (Batch 3)
int gCount = TextSearchKit.countGraphemes("A👨‍👩‍👧‍👦🇰🇷e\u0301");           // 4
String gTrunc = TextSearchKit.truncateGraphemes("A👨‍👩‍👧‍👦🇰🇷", 3, "…");     // "A👨‍👩‍👧‍👦…"

// 12. Emoji Detector, Stripper & :shortcode: Codec (Batch 3)
String sc = TextSearchKit.emojisToShortcodes("Deploy 🚀 ✅");                   // "Deploy :rocket: :check:"
String em = TextSearchKit.shortcodesToEmojis(sc);                               // "Deploy 🚀 ✅"

// 13. CJK / East Asian Terminal Display Width Calculator (Batch 3)
int cols = TextSearchKit.displayWidth("\u001B[32m한글OK\u001B[0m");             // 6
String padded = TextSearchKit.padRightDisplay("한글", 8);                       // "한글    "

// 14. Knuth-Plass Balanced Word Wrapper (Batch 3)
String wrapped = TextSearchKit.wordWrap("aaa bbb cc dddddd eeeeeee", 10);       // "aaa bbb\ncc dddddd\neeeeeee"

// 15. ANSI Escape Stripper, Span Parser & Fluent Styler (Batch 3)
String badge = TextSearchKit.ansiStyle().bold().fgRgb(0, 200, 120).apply("OK");
String plain = TextSearchKit.stripAnsi(badge);                                  // "OK"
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

# Batch 3
.\gradlew.bat :modules:skill-text-grapheme-cluster-splitter:jar
.\gradlew.bat :modules:skill-text-emoji-stripper-shortcode:jar
.\gradlew.bat :modules:skill-text-cjk-width-display-calc:jar
.\gradlew.bat :modules:skill-text-word-wrap-knuth-plass:jar
.\gradlew.bat :modules:skill-text-ansi-escape-stripper-styler:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-text-wildcard-dp-matcher` (`com.msp.text.wildcard`) — ReDoS-safe O(N*M) DP wildcard matcher (`*`, `?`)
- `skill-text-z-algorithm-pattern-search` (`com.msp.text.zalgo`) — Linear O(N+M) Z-Algorithm pattern search
- `skill-text-manacher-palindrome-finder` (`com.msp.text.manacher`) — Linear O(N) Manacher longest palindrome & counter
- `skill-text-symspell-fast-typo-corrector` (`com.msp.text.symspell`) — Symmetric Delete (SymSpell) fast typo corrector
- `skill-text-double-array-trie-compact` (`com.msp.text.datrie`) — Compact `base[]`/`check[]` Double-Array Trie


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-text-ternary-search-tree-dict` | `TernarySearchTreeDict` | 메모리 효율 Ternary Search Tree 사전 및 자동완성 |
| 22 | `skill-text-dawg-minimal-automaton` | `DawgMinimalAutomaton` | 접미사 공유 최소화 유향 비순환 단어 그래프(DAWG) |
| 23 | `skill-text-porter-stemmer-english` | `PorterStemmerEnglish` | 영어 Porter Stemmer 어간 추출기 |
| 24 | `skill-text-stopword-multilang-filter` | `MultilangStopwordFilter` | 한·영 불용어(Stopword) 필터 및 토큰 정제기 |
| 25 | `skill-text-tfidf-document-vectorizer` | `TfIdfVectorizer` | TF-IDF 문서 벡터화 및 코사인 유사도 계산기 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-text-textrank-sentence-summarizer`: 단어 중첩 그래프·PageRank 기반 추출형 문장 요약기 (`TextSearchKit.summarizeTextRank()`)
- `skill-text-rake-keyword-extractor`: RAKE(Rapid Automatic Keyword Extraction) 핵심 구문 추출기 (`TextSearchKit.extractRakeKeywords()`)
- `skill-text-sentence-boundary-splitter`: 약어(`Dr.`, `e.g.`)·소수점 안전 문장 경계 분리기 (`TextSearchKit.splitSentences()`)
- `skill-text-language-trigram-detector`: 유니코드 스크립트 + 트라이그램 기반 언어 감지기 (`TextSearchKit.detectLanguage()`)
- `skill-text-readability-score-analyzer`: Flesch Reading Ease / Flesch-Kincaid / ARI 가독성 분석기 (`TextSearchKit.analyzeReadability()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-text-markdown-frontmatter-parser`: `TextSearchKit.parseMarkdownFrontmatter(md)` — Markdown YAML/TOML Frontmatter 분리 및 메타 파서
- `skill-text-markdown-to-plain-stripper`: `TextSearchKit.stripMarkdownToPlain(md)` — Markdown 서식 제거 순수 텍스트 추출기
- `skill-text-markdown-link-auditor`: `TextSearchKit.auditMarkdownLinks(md)` — Markdown 링크·앵커·이미지 참조 추출 및 깨진 앵커 검증기
- `skill-text-html-text-excerpt-generator`: `TextSearchKit.generateHtmlExcerpt(html, query, maxLen)` — HTML 본문 추출 및 검색어 스니펫 하이라이터
- `skill-text-pii-regex-scanner-redactor`: `TextSearchKit.redactPii(text)` — 이메일·전화·주민번호·카드·IP 통합 PII 탐지·치환기


## Batch 8 Expansion (Modules #36–#40)
- `skill-text-secret-token-leak-scanner`: `TextSearchKit.redactLeakedSecrets(...)` — AWS/GitHub/JWT/Stripe/PEM 비밀키 유출 탐지·마스킹기
- `skill-text-log-grok-pattern-matcher`: `TextSearchKit.compileGrok(...)` — Logstash Grok 스타일 명명된 패턴 로그 파서
- `skill-text-log-drain-template-miner`: `TextSearchKit.newDrainTemplateMiner(...)` — Drain 기반 비정형 로그 템플릿 온라인 클러스터러
- `skill-text-csv-dialect-auto-sniffer`: `TextSearchKit.sniffCsvDialect(...)` — CSV 구분자/인용부호/헤더 자동 추론기
- `skill-text-pluralize-singularize-en`: `TextSearchKit.pluralizeEnglish(...)` / `singularizeEnglish(...)` — 영어 명사 단수↔복수 변환기

## Batch 9 Expansion (Modules #41–#45)
- `skill-text-human-number-word-parser`: `TextSearchKit.parseKoreanNumberWords(...)` — 영어/한국어 자연어 숫자 표현(삼천오백→3500) 파서
- `skill-text-roman-numeral-codec`: `TextSearchKit.toRomanNumeral(n)` — 로마 숫자(I~MMMCMXCIX) ↔ 아라비아 숫자 양방향 코덱
- `skill-text-morse-prosign-extended`: `TextSearchKit.encodeExtendedMorse(...)` — 확장 국제 모스 부호(`<SOS>` 등 프로사인 포함) 타이밍 코덱
- `skill-text-nato-phonetic-alphabet`: `TextSearchKit.encodeNatoPhonetic(...)` — ICAO/NATO 음성 알파벳(Alfa/Bravo) 변환 및 복원기
- `skill-text-braille-unicode-codec`: `TextSearchKit.encodeBraille(...)` — 영문/숫자 ↔ 유니코드 점자(Braille) 변환 코덱

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-text-bpe-subword-tokenizer-lite`: `TextSearchKit.trainBpeTokenizer(...)` — 경량 Byte-Pair Encoding(BPE) 서브워드 학습·인코더/디코더
- `skill-text-llm-token-budget-estimator`: `TextSearchKit.estimateLlmTokens(...)` — 한/영/코드 가중치 LLM 토큰 예산 추정·절삭기
- `skill-text-semantic-chunk-splitter`: `TextSearchKit.splitSemanticChunks(...)` — RAG용 문단·문장 경계 인식 오버랩 청크 분할기
- `skill-text-longest-common-substring`: `TextSearchKit.longestCommonSubstring(...)` — 공간 최적화 DP 최장 공통 부분 문자열(LCS) 매처
- `skill-text-diff-patience-algorithm`: `TextSearchKit.patienceDiff(...)` — 고유 라인 앵커(LIS) 기반 Patience Diff 알고리즘
