package com.msp.text.tfidf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TfIdfVectorizerTest {

    @Test
    void ranksSimilarDocumentsHigherThanUnrelatedOnes() {
        var vec = new TfIdfVectorizer();
        vec.addDocument("java virtual thread concurrency pool");
        vec.addDocument("java stream collector concurrency");
        vec.addDocument("korean kimchi stew recipe");

        var q = vec.vectorize("java concurrency");
        double simJava = TfIdfVectorizer.cosineSimilarity(q, vec.vectorize("java stream collector concurrency"));
        double simFood = TfIdfVectorizer.cosineSimilarity(q, vec.vectorize("korean kimchi stew recipe"));
        assertTrue(simJava > 0.3);
        assertEquals(0.0, simFood, 1e-9);
    }

    @Test
    void givesRareTermsHigherWeightThanCommonTerms() {
        var vec = new TfIdfVectorizer();
        vec.addDocument("java core");
        vec.addDocument("java web");
        vec.addDocument("java quantum");
        var v = vec.vectorize("java quantum");
        assertTrue(v.get("quantum") > v.get("java"));
    }

    @Test
    void returnsZeroCosineForEmptyVectors() {
        var vec = new TfIdfVectorizer();
        assertEquals(0.0, TfIdfVectorizer.cosineSimilarity(vec.vectorize(""), vec.vectorize("abc")));
    }
}
