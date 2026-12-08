# 🔍 starter-text-search

> **Text, Search, NLP & Pattern Matching Starter Bundle — Korean Hangul Jamo Decomposer, Gitignore-Style Glob Pattern Compiler, BK-Tree Edit Distance Index, Logfmt Codec, and Natural Alphanumeric Comparator**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose text, search, and pattern matching modules behind the unified `TextSearchKit` facade.

## Included Modules
- `skill-text-korean-jamo-decomposer` — Korean Hangul syllable <-> Choseong/Jungseong/Jongseong Jamo decomposer, composer, Choseong extractor, and partial IME Jamo search matcher
- `skill-text-glob-pattern-compiler` — ReDoS-free gitignore-style glob matcher supporting `*`, `**`, `?`, `[a-z]`, `[!0-9]`, and `{a,b}` brace expansion
- `skill-text-bk-tree-edit-distance-index` — Burkhard-Keller Tree (BK-Tree) over Levenshtein edit distance for fast spell-checking and fuzzy dictionary lookup
- `skill-text-key-value-logfmt-codec` — Structured `logfmt` parser and serializer with quote/escape handling and insertion-order preservation
- `skill-text-natural-alphanum-comparator` — Human-friendly natural alphanumeric comparator (`item2 < item10`, `v1.2.0 < v1.10.0`, leading zero handling, case modes)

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
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-text-korean-jamo-decomposer:jar
.\gradlew.bat :modules:skill-text-glob-pattern-compiler:jar
.\gradlew.bat :modules:skill-text-bk-tree-edit-distance-index:jar
.\gradlew.bat :modules:skill-text-key-value-logfmt-codec:jar
.\gradlew.bat :modules:skill-text-natural-alphanum-comparator:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
