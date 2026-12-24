package edu.cst3492.tripsync.collaboration;

import edu.cst3492.tripsync.shared.Views;
import java.util.List;

/** Response shapes of the collaboration endpoints (openapi.json Comment, Notice, Inbox). */
public final class CollaborationViews {

    private CollaborationViews() {
    }

    public static class Comment {
        public Long id;
        public Views.Member author;
        public String text;
        public String createdAt;
    }

    public static class Notice {
        public Long id;
        public String kind;
        public Long tripId;
        public String target;
        public String createdAt;
        public boolean read;
    }

    public static class Inbox {
        public long unread;
        public List<Notice> entries;
    }
}
