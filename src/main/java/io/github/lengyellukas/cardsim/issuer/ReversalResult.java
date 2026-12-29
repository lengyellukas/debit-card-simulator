package io.github.lengyellukas.cardsim.issuer;

/** What the bank did with a reversal. See SOURCES.md, rule H3, and the simplifications. */
public enum ReversalResult {
    /** The blocked amount is free again. */
    REVERSED,
    /** This request was reversed before. Nothing changes. */
    ALREADY_REVERSED,
    /** The request had been declined, so no amount was blocked. */
    NOTHING_BLOCKED,
    /** Rejected: the bank does not know this request. It remembers the reversal in case the request is late. */
    NO_AUTHORIZATION
}
