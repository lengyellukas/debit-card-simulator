package io.github.lengyellukas.cardsim.issuer;

/** The line from the shop to the bank. Either call can fail without an answer. */
public interface BankConnection {
    AuthorizationResponse authorize(AuthorizationRequest request);

    ReversalResult reverse(Reversal reversal);

    /** The terminal waited and heard nothing. It cannot know whether the bank got the message. */
    final class NoAnswerException extends RuntimeException {
        public NoAnswerException() {
            super("No answer from the bank");
        }
    }
}
