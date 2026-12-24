package edu.cst3492.tripsync.voting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A2 preference score and turnout against AC-13 of docs/requirements/acceptance.md.
 */
class VoteScorerTest {

    @Test
    @DisplayName("AC-13 · 75 at 50% participation is Recommended")
    void recommendedAtHalfParticipation() {
        VoteScorer.Score score = VoteScorer.score(new VoteScorer.Tally(1, 1, 0, 4));

        assertEquals(0.5, score.turnout(), 0.001);
        assertEquals(75.0, score.score(), 0.001);
        assertEquals(VoteScorer.Grade.RECOMMENDED, score.grade());
    }

    @Test
    @DisplayName("AC-13 · 100 at 25% participation stays Waiting")
    void waitingBelowHalfParticipation() {
        VoteScorer.Score score = VoteScorer.score(new VoteScorer.Tally(1, 0, 0, 4));

        assertEquals(0.25, score.turnout(), 0.001);
        assertEquals(100.0, score.score(), 0.001);
        assertEquals(VoteScorer.Grade.WAITING, score.grade());
    }

    @Test
    @DisplayName("AC-13 · zero votes give no score")
    void noVotesGiveNoScore() {
        VoteScorer.Score score = VoteScorer.score(new VoteScorer.Tally(0, 0, 0, 4));

        assertEquals(0.0, score.turnout(), 0.001);
        assertNull(score.score());
        assertEquals(VoteScorer.Grade.WAITING, score.grade());
    }

    @Test
    @DisplayName("Grades follow the thresholds compared with the vote count")
    void thresholdsUseTheNumerator() {
        assertEquals(VoteScorer.Grade.HIGH, VoteScorer.score(new VoteScorer.Tally(4, 0, 0, 4)).grade());
        assertEquals(VoteScorer.Grade.HIGH, VoteScorer.score(new VoteScorer.Tally(3, 2, 0, 5)).grade());
        assertEquals(VoteScorer.Grade.RECOMMENDED, VoteScorer.score(new VoteScorer.Tally(2, 0, 1, 4)).grade());
        assertEquals(VoteScorer.Grade.DISCUSS, VoteScorer.score(new VoteScorer.Tally(1, 1, 1, 3)).grade());
        assertEquals(VoteScorer.Grade.LOW, VoteScorer.score(new VoteScorer.Tally(0, 1, 2, 3)).grade());
    }

    @Test
    @DisplayName("Non voters never change the score")
    void nonVotersAreExcluded() {
        VoteScorer.Score twoOfEight = VoteScorer.score(new VoteScorer.Tally(2, 0, 0, 8));
        VoteScorer.Score twoOfTwo = VoteScorer.score(new VoteScorer.Tally(2, 0, 0, 2));

        assertEquals(100.0, twoOfEight.score(), 0.001);
        assertEquals(100.0, twoOfTwo.score(), 0.001);
        assertEquals(VoteScorer.Grade.WAITING, twoOfEight.grade());
        assertEquals(VoteScorer.Grade.HIGH, twoOfTwo.grade());
    }
}
