package com.nullaccess.game;

import com.nullaccess.question.Question;
import com.nullaccess.question.QuestionType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One served question turn. The served option order may differ from the authored
 * order; correctOption always refers to the served list and never leaves the
 * server before resolution.
 */
public final class Turn {
    private final String playerId;
    private final Question question;
    private final List<String> options;
    private final int correctOption;
    private final Instant startedAt;
    private final Instant deadline;
    private final Set<Integer> disabledOptions = new HashSet<>();
    private final Set<String> requestIds = new HashSet<>();

    private boolean answered;
    private Integer submittedOption;
    private Double submittedValue;
    private Instant submittedAt;
    private boolean powerUpUsed;

    public Turn(String playerId, Question question, List<String> options, int correctOption,
                Instant startedAt, Instant deadline) {
        this.playerId = playerId;
        this.question = question;
        this.options = List.copyOf(options);
        this.correctOption = correctOption;
        this.startedAt = startedAt;
        this.deadline = deadline;
    }

    public String playerId() { return playerId; }
    public Question question() { return question; }
    public QuestionType type() { return question.type(); }
    public List<String> options() { return options; }
    public int correctOption() { return correctOption; }
    public Instant startedAt() { return startedAt; }
    public Instant deadline() { return deadline; }
    public Set<Integer> disabledOptions() { return Collections.unmodifiableSet(disabledOptions); }
    public void disableOption(int index) { disabledOptions.add(index); }
    public boolean answered() { return answered; }
    public void markAnswered() { this.answered = true; }
    public Integer submittedOption() { return submittedOption; }
    public void setSubmittedOption(Integer submittedOption) { this.submittedOption = submittedOption; }
    public Double submittedValue() { return submittedValue; }
    public void setSubmittedValue(Double submittedValue) { this.submittedValue = submittedValue; }
    public Instant submittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public boolean powerUpUsed() { return powerUpUsed; }
    public void setPowerUpUsed(boolean powerUpUsed) { this.powerUpUsed = powerUpUsed; }
    public Set<String> requestIds() { return Collections.unmodifiableSet(requestIds); }
    public boolean rememberRequest(String requestId) { return requestIds.add(requestId); }

    public long remainingSeconds(Instant now) {
        long millis = deadline.toEpochMilli() - now.toEpochMilli();
        return Math.max(0, (millis + 999) / 1000);
    }

    public List<Integer> availableWrongOptions() {
        List<Integer> wrong = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) {
            if (i != correctOption && !disabledOptions.contains(i)) wrong.add(i);
        }
        return wrong;
    }
}
