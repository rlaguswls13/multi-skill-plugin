# Changelog

All notable changes to `multi-skill-plugin` are documented in this file.

## [v4.0.0] - 2026-12-23

### 🏆 Highlights — 1,000-Skill Master Roadmap 100% Complete
- **1,332 Single-Skill Modules** (`modules/*`): Expanded from `v3.0.0` (1,132 modules) by **+200 new zero-dependency Java 21 modules** (Batch 9 + Batch 10 across all 20 domain groups `G01`–`G20`, reaching **50 modules per group = 1,000 / 1,000 roadmap skills!**).
- **28 Domain Starter Bundles** (`starters/*`): 8 core starters + **20 domain starter plugins** (`G01`–`G20`, 50 modules each) = **1,360 Standalone JARs** (`*-4.0.0.jar`).
- **6,978 JUnit 5 `@Test` Methods**: Static audit verified `3rdPartyDeps=0`, `FqcnCollisions=0`, `MissingTests=0`, `LowTests(<3)=0`, `MissingStarterReadme=0`.
- **Public Usage Documentation Refreshed**: Updated root `README.md`, added comprehensive [`docs/USAGE_GUIDE.md`](docs/USAGE_GUIDE.md) quick-start cookbook covering all 28 starter bundles, and synced all 28 `starters/*/README.md` guides.

### Added — Batch 9 & Batch 10 (+200 Modules, `G01`–`G20` #41–#50)
- **Batch 9 (`+100`)**: JWS JSON Serialization, PASETO v4 Public Verifier, Signed Cookie/URL Guards, CSRF Double-Submit, SSRF/Host Guards, PlusCode/Maidenhead/KR TM, Composite Cursor, ANSI `MERGE INTO`, Maglev/EWMA LB, Naive Bayes/K-Means++/HNSW, Roman/NATO/Braille, Classfile/ZIP/GZIP Headers, KSUID/NanoID, Sqids, Watermark/Session/Tumbling Windows, FD Limit Probe, SWIFT MT, HL7 v2, GeoJSON↔WKT, SVG Path, CSS Inline Sanitizer, Change Feed, Command Dedup, Radix Sort, TimSort, Primitive Int Map, Rank/Select BitSet, ART, Trial Balance, Journal Template, Split-Bill, Prepaid Wallet, BiDi Trojan Guard, LDAP Escaper, Convex Hull 2D, Voronoi, 64-bit Miller-Rabin, `/etc/hosts`, SSH Config, Semver Changelog, Makefile Parser, Circuit Simulator, ReDoS Benchmark, Compliance Audit Exporter, Region Failover Planner, Cache Warmup, Batch Job Checkpoint.
- **Batch 10 (`+100`)**: BPE Subword Tokenizer, LLM Token Budget, Semantic Chunk Splitter, Patience Diff, ELF/PE Magic, Short UUID Base58, IEEE 754 FP16, BCD, EBCDIC CP037↔ASCII, Rate Ramp-Up, Cron Compressor, Birth Date Redactor, Overtime Splitter, Pipe Tee/Digest Stream, UStar TAR Writer, security.txt, CycloneDX 1.5 SBOM, SARIF v2.1.0, XXE-safe JUnit XML, LCOV/JaCoCo Parser, Dynamic Log Level Switcher, Cert Watchlist, Rate-Limit Rejection Auditor, JSON Log Query, Metric Cardinality Guard, Workflow DSL YAML, Visibility Timeout Queue, Cron Event Bridge, Replay Rate Controller, DLQ Summarizer, Bloom Block Skip, Delta-Varint Postings, Byte Slab Arena, Bounded String Interner, Wildcard Path Trie, GiftCard Generator, Bond YTM/Duration, Black-Scholes Option Calc, Prorated Salary, Financial Ratio Analyzer, IP Country Geofence, XPath Sanitizer, CSV Formula Guard, Open Redirect Guard, OPA-Lite Policy, Modular Combinatorics, BigInteger CRT, Savitzky-Golay, DTW, SI Dimensional Analysis, Gradle/Maven Coords, XXE-safe POM Reader, INI Interpolator, Template Variable Extractor, Safe Eval AST Guard, Latency CDF Plotter, Mock OAuth JWKS & Webhook Servers (`127.0.0.1:0`), Test Impact Graph, Chaos Disk-Full Stream, Distributed Cron Slot Elector, Dual-Key Secret Rotation, Build Info Git Metadata, Startup Banner, Release Checklist Auditor.

### Fixed & Hardened — CI/CD & Cross-Platform Reliability
- Fixed `FileDescriptorLimitProbeTest` Linux JDK 21 JPMS `InaccessibleObjectException` using public `com.sun.management.UnixOperatingSystemMXBean` (`9175f7f8`).
- Fixed `Pbkdf2TunedHasherTest` 1-in-16 unpadded Base64 trailing padding-bit collision by mutating a non-padding character (`a6829fbe`).
- Upgraded `.github/workflows/ci.yml` to **`actions/checkout@v7`** and **`actions/setup-java@v6`**, eliminating all Node.js 20 deprecation warnings, and added `starters/` standalone JAR count verification (`378804fc`, Run `#51253637732` **SUCCESS**, 0 annotations).

---

## [v3.0.0] - 2026-12-23

### Highlights
- **1,132 Single-Skill Modules** (`modules/*`): Expanded from `v2.0.0` (332 modules) by **+800 new zero-dependency Java 21 modules** across 20 domain groups (`G01`–`G20`, 40 modules per group — 80% of the 1,000-Skill Master Roadmap).
- **28 Domain Starter Bundles** (`starters/*`): Added 20 new domain starter plugins (`G01`–`G20`) with unified `*Kit` facades and 40 usage guides (`README.md` + Central SSOT Wiki).
- **1,160 Standalone JARs** (`multi-skill-plugin-v3.0.0-standalone-jars.zip`, `7.18MB`), **6,338 `@Test` methods**, JitPack `v3.0.0` `BUILD SUCCESSFUL in 25s`.

---

## [v2.0.0] - 2026-11-19

### Highlights
- **332 Single-Skill Modules** (`modules/*`): Expanded from 102 modules (`v1.0.0`) by **+230 new zero-dependency Java 21 modules** across Sprint #6 through Sprint #28.
- **8 Domain Starter Bundles** (`starters/*`): Added 4 new domain starter bundles on top of the original 4 starters (total **340 Standalone JARs**).
- **100% Cross-Platform CI Green**: Verified on Windows and Linux (`ubuntu-latest`, JDK 21 Temurin) via GitHub Actions.

### Added — 2nd-Wave Domain Starter Bundles (`starters/*`)
- `starter-http-network` (`HttpNetworkKit`): RFC 7807 Problem Details, CORS Preflight, ETag Conditional Evaluator, RFC 8288 Link Header, IP Bogon/SSRF Classifier, CIDR Subnet Calculator.
- `starter-sql-data` (`SqlDataKit`): SQL Builder Lite, Identifier Sanitizer, SQL Injection Detector, Keyset Seek Pagination, Sharding Key Router, JSON Path Predicate Builder.
- `starter-probabilistic-algo` (`ProbabilisticAlgoKit`): Bloom Filter, HyperLogLog++, T-Digest Quantile Estimator, Count-Min Sketch, Roaring Bitmap, Consistent Hashing.
- `starter-string-codec` (`StringCodecKit`): Aho-Corasick Multi-Pattern, KMP Automaton, Suffix Array & LCP, VarInt/LEB128 Codec, z-base-32 Codec, BER-TLV/ASN.1 Stream Codec.

### Added — +230 Single-Skill Modules (Sprint #6 ~ #28)
- **Security & Auth**: JWK/JWKS/Thumbprint (RFC 7638), JWE (RFC 7516), JWS Detached (RFC 7515), PASETO v3.local, DPoP, COSE Key, X.509/CRL/OCSP (RFC 6960), TOTP (RFC 6238), NIST Password Entropy, K-Anonymity, `@Mask`.
- **HTTP, IP & Geo**: RFC 7807 Problem Details, RFC 8941 Structured Fields, RFC 8288 Link Header, RFC 7616 Digest Auth, RFC 6265 CookieJar, CORS, HPACK, SSE Client/Emitter, CIDR Radix Trie LPM, BGP Prefix Aggregator, Bogon/SSRF Guard, DNS Wire Parser, Geohash, QuadKey, Encoded Polyline, Polygon Geofence.
- **Concurrency & Resilience**: GCRA / Sliding Log / Sliding Counter / Dual Leaky-Token / Distributed Redis Lua / TCP Vegas Adaptive Rate Limiters, Hedged Request Executor, Bulkhead Gate, Retry DLQ, Striped ReadWriteLock, Event Ring Sequencer.
- **Probabilistic & Sketching**: Counting/Scalable/Partitioned/Cuckoo/Quotient Bloom Filters, HyperLogLog++, T-Digest, Count-Min Sketch, SimHash, MinHash-LSH, Roaring Bitmap, Ketama Consistent Hash Ring.
- **SQL & Data**: SQL Lexer/Clause Splitter/AST Visitor, Named Parameter Binder, Identifier Sanitizer, Injection Detector, Window/CTE/Upsert/JSON Path Builders, Keyset Seek Paginator, Sharding Router, DDL Generator, POI-Free `.xlsx` Reader.
- **String, Codec & Process**: Aho-Corasick, KMP, Boyer-Moore-Horspool, Rabin-Karp, Suffix Array/LCP, BM25, Inverted Index, ReDoS Guard, VarInt/LEB128, MsgPack, CBOR, BER-TLV, Bencode, Base91/62/58/32/z-base-32, PTY Emulator, cgroups Monitor, PID Lockfile Guard, Resource Quota Watchdog, POSIX/Windows CLI Tokenizer.

### Fixed — Cross-Platform Determinism & CI Stability
- Sorted `Files.walkFileTree` paths in `skill-file-content-searcher` for deterministic traversal on Linux `ext4`.
- Switched Base64 tamper assertions in `skill-password-hasher` and `skill-jwt-lite` to mutate the first character (avoiding 2-bit trailing padding collisions).
- Added OS-aware command selection (`cmd.exe /c` vs `sh -c`) in `skill-process-std-stream-multiplexer`.
- Fixed race condition in `skill-priority-queue-flow` (`PriorityWorkQueueTest`) by awaiting `WorkerPool` termination before asserting `processedCount`.

---

## [v1.0.0] - 2026-10-30
- Initial public release with 102 single-skill modules (`modules/*`), 4 domain starter bundles (`starters/*`), JitPack integration, and GitHub Actions CI.
