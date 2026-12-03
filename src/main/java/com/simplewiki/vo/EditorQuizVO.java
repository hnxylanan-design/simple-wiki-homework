package com.simplewiki.vo;

import java.time.LocalDateTime;
import java.util.List;

public final class EditorQuizVO {
    private EditorQuizVO() {}

    public record Question(long id, String topic, String question, String optionA, String optionB,
                           String optionC, String optionD) {}

    public record Status(boolean hasPassed, Integer latestScore, LocalDateTime latestPassedAt, Long latestAttemptId,
                         int passScore, int totalQuestions) {}

    public record Started(long attemptId, int totalQuestions, int passScore, List<Question> questions) {}

    public record Graded(long attemptId, int score, boolean passed, int correctCount, int totalQuestions, int passScore,
                         LocalDateTime submittedAt, List<Detail> details) {}

    public record Detail(long questionId, String selectedOption, String correctOption, boolean correct,
                         String explanation) {}
}
