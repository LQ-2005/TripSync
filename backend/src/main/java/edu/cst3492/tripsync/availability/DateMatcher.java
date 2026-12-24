package edu.cst3492.tripsync.availability;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * A1 continuous date matching.
 *
 * <p>Only submitted members are scored; a member who submitted nothing does not take part. For a
 * window of D consecutive candidate days a member counts as available when every day is AVAILABLE,
 * as negotiable when no day is UNAVAILABLE but at least one is MAYBE, and as unavailable as soon as
 * one day is UNAVAILABLE. Each member counts once.
 */
public final class DateMatcher {

    public enum Grade {
        PERFECT,
        FLEXIBLE,
        PARTIAL,
        UNAVAILABLE
    }

    public record Window(LocalDate start, LocalDate end, int available, int maybe, int unavailable,
                         double score, Grade grade, List<String> reasons, List<LocalDate> coordinationDays) {
    }

    public record Result(List<Window> windows, boolean provisional, Integer shorterDays,
                         Window shorterWindow, boolean expand) {
    }

    private static final Comparator<Window> ORDER = Comparator
            .comparingInt((Window window) -> window.grade().ordinal())
            .thenComparing(Comparator.comparingDouble(Window::score).reversed())
            .thenComparing(Window::start);

    private DateMatcher() {
    }

    /**
     * @param candidateDays ordered candidate days of the trip
     * @param duration      requested trip length D
     * @param replies       submitted answers per member, keyed by member id
     * @param totalMembers  current member count including the organiser
     */
    public static Result match(List<LocalDate> candidateDays, int duration,
                               Map<Long, Map<LocalDate, AnswerStatus>> replies, int totalMembers) {
        if (candidateDays == null || duration < 1 || duration > candidateDays.size()) {
            throw new IllegalArgumentException("The requested duration is outside the candidate range.");
        }
        int replied = replies.size();
        boolean provisional = replied < totalMembers;

        if (replied == 0) {
            return new Result(List.of(), provisional, null, null, true);
        }

        List<Window> windows = new ArrayList<>();
        for (int start = 0; start + duration <= candidateDays.size(); start++) {
            List<LocalDate> days = candidateDays.subList(start, start + duration);
            windows.add(score(days, replies, replied));
        }

        windows.sort(ORDER);

        Integer shorter = longestRunWithoutUnavailable(candidateDays, replies);
        boolean expand = windows.stream().noneMatch(w -> w.grade() == Grade.PERFECT || w.grade() == Grade.FLEXIBLE);
        Integer shorterDays = shorter != null && shorter < duration ? shorter : null;
        Window shorterWindow = null;
        if (shorterDays != null) {
            List<Window> options = new ArrayList<>();
            for (int start = 0; start + shorterDays <= candidateDays.size(); start++) {
                options.add(score(candidateDays.subList(start, start + shorterDays), replies, replied));
            }
            options.sort(ORDER);
            shorterWindow = options.get(0);
        }

        return new Result(List.copyOf(windows), provisional, shorterDays, shorterWindow, expand);
    }

    private static Window score(List<LocalDate> days, Map<Long, Map<LocalDate, AnswerStatus>> replies, int replied) {
        int available = 0;
        int maybe = 0;
        int unavailable = 0;
        List<LocalDate> coordination = new ArrayList<>();

        for (Map<LocalDate, AnswerStatus> answers : replies.values()) {
            boolean blocked = false;
            boolean negotiable = false;
            for (LocalDate day : days) {
                AnswerStatus status = answers.get(day);
                if (status == AnswerStatus.UNAVAILABLE) {
                    blocked = true;
                    break;
                }
                if (status == AnswerStatus.MAYBE) {
                    negotiable = true;
                    coordination.add(day);
                }
            }
            if (blocked) {
                unavailable++;
            } else if (negotiable) {
                maybe++;
            } else {
                available++;
            }
        }

        Grade grade;
        if (unavailable == replied) {
            grade = Grade.UNAVAILABLE;
        } else if (unavailable > 0) {
            grade = Grade.PARTIAL;
        } else if (maybe > 0) {
            grade = Grade.FLEXIBLE;
        } else {
            grade = Grade.PERFECT;
        }

        double score = (100.0 * available + 50.0 * maybe) / replied;
        List<String> reasons = new ArrayList<>();
        reasons.add(available + " of " + replied + " replied members are available for the whole window");
        if (maybe > 0) {
            reasons.add(maybe + " member(s) need coordination");
        }
        if (unavailable > 0) {
            reasons.add(unavailable + " member(s) cannot attend the whole window");
        }

        List<LocalDate> coordinationDays = coordination.stream().distinct().sorted().toList();
        return new Window(days.get(0), days.get(days.size() - 1), available, maybe, unavailable,
                score, grade, List.copyOf(reasons), coordinationDays);
    }

    /** Longest consecutive run of days on which no replied member marked UNAVAILABLE. */
    private static Integer longestRunWithoutUnavailable(List<LocalDate> candidateDays,
                                                        Map<Long, Map<LocalDate, AnswerStatus>> replies) {
        int best = 0;
        int current = 0;
        for (LocalDate day : candidateDays) {
            boolean blocked = false;
            for (Map<LocalDate, AnswerStatus> answers : replies.values()) {
                if (answers.get(day) == AnswerStatus.UNAVAILABLE) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) {
                current = 0;
            } else {
                current++;
                best = Math.max(best, current);
            }
        }
        return best == 0 ? null : best;
    }
}
