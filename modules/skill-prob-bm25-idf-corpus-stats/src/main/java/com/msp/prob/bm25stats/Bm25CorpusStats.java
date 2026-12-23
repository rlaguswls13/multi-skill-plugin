package com.msp.prob.bm25stats;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Online BM25 corpus statistics tracker maintaining document count, DF, Lucene IDF, and avgdl.
 */
public final class Bm25CorpusStats {

    private long documentCount = 0;
    private long totalTokenLength = 0;
    private final Map<String, Long> docFreq = new HashMap<>();

    public synchronized void addDocument(Collection<String> tokens) {
        Objects.requireNonNull(tokens, "tokens must not be null");
        documentCount++;
        totalTokenLength += tokens.size();
        Set<String> unique = new HashSet<>(tokens);
        for (String term : unique) {
            if (term != null) {
                docFreq.merge(term, 1L, Long::sum);
            }
        }
    }

    public synchronized long documentCount() {
        return documentCount;
    }

    public synchronized double averageDocumentLength() {
        return documentCount == 0 ? 0.0 : (double) totalTokenLength / documentCount;
    }

    public synchronized long documentFrequency(String term) {
        return docFreq.getOrDefault(term, 0L);
    }

    /**
     * Lucene-style non-negative BM25 IDF: ln(1 + (N - df + 0.5) / (df + 0.5)).
     */
    public synchronized double idf(String term) {
        long df = docFreq.getOrDefault(term, 0L);
        return Math.log(1.0 + (documentCount - df + 0.5) / (df + 0.5));
    }

    public synchronized double bm25TermScore(String term, int termFreq, int docLength, double k1, double b) {
        if (termFreq <= 0 || documentCount == 0) return 0.0;
        double avgdl = averageDocumentLength();
        double denom = termFreq + k1 * (1.0 - b + b * (docLength / Math.max(1e-9, avgdl)));
        return idf(term) * (termFreq * (k1 + 1.0)) / denom;
    }
}
