package com.nullaccess.transport;

import com.nullaccess.game.GameConfig;
import com.nullaccess.game.GamePhase;
import com.nullaccess.game.Resolution;
import com.nullaccess.game.Turn;
import com.nullaccess.player.Player;
import com.nullaccess.question.Question;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class SnapshotFactory {

    private SnapshotFactory() {
    }

    public static RoomSnapshot snapshot(String code, GamePhase phase, String hostId, GameConfig config,
                                        List<Player> players, Turn turn, Resolution resolution,
                                        int round, int turnNumber, Instant startedAt, String winnerId,
                                        int poolSize, int protocolVersion, Instant now) {
        List<PlayerView> playerViews = players.stream().map(SnapshotFactory::player).toList();

        TurnView turnView = null;
        if (turn != null && (phase == GamePhase.QUESTION_ACTIVE
                || phase == GamePhase.ANSWER_RESOLUTION
                || phase == GamePhase.TURN_TRANSITION)) {
            Question q = turn.question();
            turnView = new TurnView(
                    turn.playerId(),
                    q.id(),
                    q.type().name(),
                    q.prompt(),
                    turn.options(),
                    turn.deadline().toEpochMilli(),
                    q.academicYear(),
                    q.semester(),
                    q.moduleId(),
                    q.moduleName(),
                    q.chapter(),
                    q.learningOutcome(),
                    q.category(),
                    q.difficulty(),
                    List.copyOf(turn.disabledOptions()),
                    turn.powerUpUsed(),
                    turn.answered(),
                    round,
                    turnNumber,
                    q.type() == com.nullaccess.question.QuestionType.NUMERIC ? q.tolerance() : null
            );
        }

        ResolutionView resolutionView = null;
        if (resolution != null && (phase == GamePhase.ANSWER_RESOLUTION
                || phase == GamePhase.TURN_TRANSITION
                || phase == GamePhase.MATCH_FINISHED)) {
            resolutionView = new ResolutionView(
                    resolution.playerId(),
                    resolution.playerName(),
                    resolution.questionId(),
                    resolution.questionType(),
                    resolution.options(),
                    resolution.correctOption(),
                    resolution.correctValue(),
                    resolution.tolerance(),
                    resolution.correctAnswerText(),
                    resolution.submittedOption(),
                    resolution.submittedValue(),
                    resolution.correct(),
                    resolution.timedOut(),
                    resolution.skipped(),
                    resolution.heartDelta(),
                    resolution.scoreDelta(),
                    resolution.eliminated(),
                    resolution.explanation(),
                    resolution.chapter(),
                    resolution.moduleName(),
                    resolution.learningOutcome(),
                    resolution.resolvedAt() == null ? null : resolution.resolvedAt().toEpochMilli()
            );
        }

        List<PlayerView> ranked = new ArrayList<>(playerViews);
        ranked.sort(Comparator
                .comparing((PlayerView p) -> p.eliminated())
                .thenComparingInt(p -> p.placement() == 0 ? Integer.MAX_VALUE : p.placement())
                .thenComparing(Comparator.comparingInt(PlayerView::score).reversed()));

        List<RankingView> rankings = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) {
            PlayerView p = ranked.get(i);
            rankings.add(new RankingView(i + 1, p.id(), p.name(), p.score(), p.hearts(),
                    p.correctAnswers(), p.eliminated(), p.placement()));
        }

        MatchView match = new MatchView(
                round,
                turnNumber,
                startedAt == null ? null : startedAt.toEpochMilli(),
                players.stream().filter(p -> !p.isEliminated()).count(),
                players.size(),
                poolSize,
                rankings
        );

        return new RoomSnapshot(
                "STATE",
                protocolVersion,
                now.toEpochMilli(),
                code,
                phase,
                hostId,
                new ConfigView(config.startingHearts(), config.turnSeconds(),
                        List.copyOf(config.years()), List.copyOf(config.semesters()),
                        List.copyOf(config.modules()), config.difficultyMin(), config.difficultyMax(),
                        config.allowRepeats(), config.powerUpsEnabled(), config.spectateEliminated(),
                        config.hostCanSkip(), config.solo()),
                playerViews,
                turnView,
                resolutionView,
                match,
                winnerId
        );
    }

    private static PlayerView player(Player p) {
        return new PlayerView(
                p.id(),
                p.name(),
                p.isHost(),
                p.isReady(),
                p.isConnected(),
                p.hearts(),
                p.maxHearts(),
                p.score(),
                p.correctAnswers(),
                p.wrongAnswers(),
                p.streak(),
                p.powerUps(),
                p.isEliminated(),
                p.placement()
        );
    }

    public record RoomSnapshot(
            String type,
            int protocolVersion,
            long serverTime,
            String code,
            GamePhase phase,
            String hostId,
            ConfigView config,
            List<PlayerView> players,
            TurnView turn,
            ResolutionView resolution,
            MatchView match,
            String winnerId
    ) {
    }

    public record ConfigView(
            int startingHearts,
            int turnSeconds,
            List<Integer> years,
            List<Integer> semesters,
            List<String> modules,
            int difficultyMin,
            int difficultyMax,
            boolean allowRepeats,
            boolean powerUpsEnabled,
            boolean spectateEliminated,
            boolean hostCanSkip,
            boolean solo
    ) {
    }

    public record PlayerView(
            String id,
            String name,
            boolean host,
            boolean ready,
            boolean connected,
            int hearts,
            int maxHearts,
            int score,
            int correctAnswers,
            int wrongAnswers,
            int streak,
            int powerUps,
            boolean eliminated,
            int placement
    ) {
    }

    public record TurnView(
            String playerId,
            String questionId,
            String questionType,
            String prompt,
            List<String> options,
            long deadlineEpochMillis,
            int academicYear,
            int semester,
            String moduleId,
            String moduleName,
            String chapter,
            String learningOutcome,
            String category,
            int difficulty,
            List<Integer> disabledOptions,
            boolean powerUpUsed,
            boolean answered,
            int round,
            int turnNumber,
            Double tolerance
    ) {
    }

    public record ResolutionView(
            String playerId,
            String playerName,
            String questionId,
            String questionType,
            List<String> options,
            Integer correctOption,
            Double correctValue,
            Double tolerance,
            String correctAnswerText,
            Integer submittedOption,
            Double submittedValue,
            boolean correct,
            boolean timedOut,
            boolean skipped,
            int heartDelta,
            int scoreDelta,
            boolean eliminated,
            String explanation,
            String chapter,
            String moduleName,
            String learningOutcome,
            Long resolvedAtEpochMillis
    ) {
    }

    public record RankingView(
            int rank,
            String playerId,
            String name,
            int score,
            int hearts,
            int correctAnswers,
            boolean eliminated,
            int placement
    ) {
    }

    public record MatchView(
            int round,
            int turnNumber,
            Long startedAtEpochMillis,
            long aliveCount,
            int playerCount,
            int questionPoolSize,
            List<RankingView> rankings
    ) {
    }
}
