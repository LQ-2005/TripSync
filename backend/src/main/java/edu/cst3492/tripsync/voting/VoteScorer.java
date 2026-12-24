package edu.cst3492.tripsync.voting;

/**
 * A2 preference score and turnout.
 *
 * <p>score = (100 * interested + 50 * neutral) / votes, turnout = votes / members. While fewer than
 * half of the members voted the grade stays WAITING even for a high score. Grades compare the
 * numerator with the thresholds multiplied by the vote count, so no rounding decides a grade.
 */
public final class VoteScorer {

    public enum Grade {
        WAITING,
        HIGH,
        RECOMMENDED,
        DISCUSS,
        LOW
    }

    public record Tally(int interested, int neutral, int against, int memberCount) {

        public int votes() {
            return interested + neutral + against;
        }
    }

    public record Score(double turnout, Double score, Grade grade) {
    }

    private VoteScorer() {
    }

    public static Score score(Tally tally) {
        int votes = tally.votes();
        int members = tally.memberCount();
        double turnout = members <= 0 ? 0.0 : (double) votes / members;
        if (votes == 0) {
            return new Score(turnout, null, Grade.WAITING);
        }
        int numerator = 100 * tally.interested() + 50 * tally.neutral();
        double score = (double) numerator / votes;

        if (2 * votes < members) {
            return new Score(turnout, score, Grade.WAITING);
        }
        Grade grade;
        if (numerator >= 80 * votes) {
            grade = Grade.HIGH;
        } else if (numerator >= 60 * votes) {
            grade = Grade.RECOMMENDED;
        } else if (numerator >= 40 * votes) {
            grade = Grade.DISCUSS;
        } else {
            grade = Grade.LOW;
        }
        return new Score(turnout, score, grade);
    }
}
