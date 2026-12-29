package io.github.lengyellukas.cardsim.issuer;

/** Decides whether the bank approves a payment. */
@FunctionalInterface
public interface DecisionRule {
    ResponseCode decide(AuthorizationContext context);
}
