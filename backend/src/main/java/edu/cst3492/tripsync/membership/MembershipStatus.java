package edu.cst3492.tripsync.membership;

/**
 * Membership lifecycle. Leaving and removal both revoke access but keep the record for history and
 * re-entry restrictions.
 */
public enum MembershipStatus {
    ACTIVE,
    LEFT,
    REMOVED
}
