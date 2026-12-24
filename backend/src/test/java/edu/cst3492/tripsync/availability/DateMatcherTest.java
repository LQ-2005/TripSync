package edu.cst3492.tripsync.availability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A1 continuous window matching against the fixtures of docs/requirements/acceptance.md.
 */
class DateMatcherTest {

    private static final LocalDate FIRST = LocalDate.of(2027, 6, 1);

    private static List<LocalDate> days(int count) {
        List<LocalDate> days = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            days.add(FIRST.plusDays(i));
        }
        return days;
    }

    private static Map<LocalDate, AnswerStatus> calendar(String pattern) {
        Map<LocalDate, AnswerStatus> answers = new LinkedHashMap<>();
        for (int i = 0; i < pattern.length(); i++) {
            char mark = pattern.charAt(i);
            AnswerStatus status = switch (mark) {
                case 'G' -> AnswerStatus.AVAILABLE;
                case 'Y' -> AnswerStatus.MAYBE;
                default -> AnswerStatus.UNAVAILABLE;
            };
            answers.put(FIRST.plusDays(i), status);
        }
        return answers;
    }

    @Test
    @DisplayName("AC-07 · the five calendars rank 3-5, 2-4, 4-6, 1-3, 5-7")
    void ranksTheDocumentedWindows() {
        Map<Long, Map<LocalDate, AnswerStatus>> replies = new LinkedHashMap<>();
        replies.put(1L, calendar("GGGGGRR"));
        replies.put(2L, calendar("RGGGYGG"));
        replies.put(3L, calendar("GGYGGGR"));
        replies.put(4L, calendar("YGGGGGG"));
        replies.put(5L, calendar("GRGGGYG"));

        DateMatcher.Result result = DateMatcher.match(days(7), 3, replies, 5);

        assertEquals(5, result.windows().size());
        assertFalse(result.provisional());
        assertNull(result.shorterDays());
        assertNull(result.shorterWindow());

        List<String> order = new ArrayList<>();
        for (DateMatcher.Window window : result.windows()) {
            order.add(window.start().getDayOfMonth() + "-" + window.end().getDayOfMonth());
        }
        assertEquals(List.of("3-5", "2-4", "4-6", "1-3", "5-7"), order);

        DateMatcher.Window best = result.windows().get(0);
        assertEquals(3, best.available());
        assertEquals(2, best.maybe());
        assertEquals(0, best.unavailable());
        assertEquals(80.0, best.score(), 0.001);
        assertEquals(DateMatcher.Grade.FLEXIBLE, best.grade());
        assertEquals(List.of(LocalDate.of(2027, 6, 3), LocalDate.of(2027, 6, 5)),
                best.coordinationDays());

        DateMatcher.Window second = result.windows().get(1);
        assertEquals(70.0, second.score(), 0.001);
        assertEquals(DateMatcher.Grade.PARTIAL, second.grade());

        DateMatcher.Window third = result.windows().get(2);
        assertEquals(60.0, third.score(), 0.001);

        assertEquals(40.0, result.windows().get(3).score(), 0.001);
        assertEquals(40.0, result.windows().get(4).score(), 0.001);
        assertEquals(LocalDate.of(2027, 6, 1), result.windows().get(3).start());
    }

    @Test
    @DisplayName("AC-08 · no replies, then provisional 100, then partial 50 with one member pending")
    void progressesWithPartialReplies() {
        Map<Long, Map<LocalDate, AnswerStatus>> replies = new LinkedHashMap<>();

        DateMatcher.Result none = DateMatcher.match(days(7), 3, replies, 3);
        assertTrue(none.windows().isEmpty());
        assertTrue(none.provisional());

        replies.put(1L, calendar("GGGGGGG"));
        DateMatcher.Result first = DateMatcher.match(days(7), 3, replies, 3);
        assertTrue(first.provisional());
        assertEquals(DateMatcher.Grade.PERFECT, first.windows().get(0).grade());
        assertEquals(100.0, first.windows().get(0).score(), 0.001);

        replies.put(2L, calendar("RRRRRRR"));
        DateMatcher.Result second = DateMatcher.match(days(7), 3, replies, 3);
        assertTrue(second.provisional());
        assertEquals(5, second.windows().size());
        for (DateMatcher.Window window : second.windows()) {
            assertEquals(DateMatcher.Grade.PARTIAL, window.grade());
            assertEquals(50.0, window.score(), 0.001);
        }
    }

    @Test
    @DisplayName("AC-10 · only two shared days suggest a shorter stay and a broader search")
    void suggestsShorterStay() {
        Map<Long, Map<LocalDate, AnswerStatus>> replies = new LinkedHashMap<>();
        replies.put(1L, calendar("GGRRR"));
        replies.put(2L, calendar("GGRRR"));

        DateMatcher.Result result = DateMatcher.match(days(5), 3, replies, 2);

        assertEquals(3, result.windows().size());
        for (DateMatcher.Window window : result.windows()) {
            assertEquals(DateMatcher.Grade.UNAVAILABLE, window.grade());
        }
        assertEquals(Integer.valueOf(2), result.shorterDays());
        assertTrue(result.expand());
        DateMatcher.Window shorter = result.shorterWindow();
        assertEquals(FIRST, shorter.start());
        assertEquals(FIRST.plusDays(1), shorter.end());
        assertEquals(DateMatcher.Grade.PERFECT, shorter.grade());
        assertEquals(100.0, shorter.score(), 0.001);
    }

    @Test
    @DisplayName("A partial only window points at the best shorter window instead of leaving the hint unusable")
    void suggestsTheBestShorterWindowWhenTheOnlyWindowIsPartial() {
        Map<Long, Map<LocalDate, AnswerStatus>> replies = new LinkedHashMap<>();
        replies.put(1L, calendar("RGG"));
        replies.put(2L, calendar("GGG"));

        DateMatcher.Result result = DateMatcher.match(days(3), 3, replies, 2);

        assertEquals(1, result.windows().size());
        assertEquals(DateMatcher.Grade.PARTIAL, result.windows().get(0).grade());
        assertEquals(50.0, result.windows().get(0).score(), 0.001);
        assertEquals(Integer.valueOf(2), result.shorterDays());

        DateMatcher.Window shorter = result.shorterWindow();
        assertEquals(FIRST.plusDays(1), shorter.start());
        assertEquals(FIRST.plusDays(2), shorter.end());
        assertEquals(DateMatcher.Grade.PERFECT, shorter.grade());
        assertEquals(100.0, shorter.score(), 0.001);
        assertTrue(result.expand());
    }

    @Test
    @DisplayName("One unavailable day rules out the whole window for that member")
    void oneUnavailableDayBlocksTheWindow() {
        Map<Long, Map<LocalDate, AnswerStatus>> replies = new LinkedHashMap<>();
        replies.put(1L, calendar("GGGGGGG"));
        replies.put(2L, calendar("GGGRGGG"));

        DateMatcher.Result result = DateMatcher.match(days(7), 3, replies, 2);

        DateMatcher.Window blocked = result.windows().stream()
                .filter(window -> window.start().equals(LocalDate.of(2027, 6, 2)))
                .findFirst()
                .orElseThrow();
        assertEquals(DateMatcher.Grade.PARTIAL, blocked.grade());
        assertEquals(1, blocked.unavailable());
        assertEquals(50.0, blocked.score(), 0.001);
    }
}
