package com.msp.prob.naivebayes;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultinomialNaiveBayesClassifierTest {

    @Test
    void classifiesSpamVsHamAccurately() {
        var nb = new MultinomialNaiveBayesClassifier(1.0);
        nb.train("spam", List.of("win", "free", "prize", "money"));
        nb.train("spam", List.of("free", "cash", "click", "now"));
        nb.train("ham", List.of("meeting", "schedule", "project", "report"));
        nb.train("ham", List.of("team", "review", "code", "project"));

        assertEquals("spam", nb.predict(List.of("free", "prize", "now")));
        assertEquals("ham", nb.predict(List.of("project", "meeting", "report")));
    }

    @Test
    void handlesUnseenTokensViaLaplaceSmoothing() {
        var nb = new MultinomialNaiveBayesClassifier(1.0);
        nb.train("tech", List.of("java", "jvm"));
        nb.train("food", List.of("pizza", "pasta"));
        var scores = nb.scoreLogProbabilities(List.of("java", "unseen_word_xyz"));
        assertTrue(scores.get("tech") > scores.get("food"));
    }

    @Test
    void rejectsUntrainedPredictionOrNonPositiveAlpha() {
        assertThrows(IllegalArgumentException.class, () -> new MultinomialNaiveBayesClassifier(0.0));
        assertThrows(IllegalStateException.class, () -> new MultinomialNaiveBayesClassifier(1.0).predict(List.of("a")));
    }
}
