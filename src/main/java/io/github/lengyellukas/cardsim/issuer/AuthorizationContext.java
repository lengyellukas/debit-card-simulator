package io.github.lengyellukas.cardsim.issuer;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Everything the bank knows when it decides on a payment.
 *
 * @param cryptogramValid  whether the card's cryptogram matched the one the bank calculated
 * @param atc              the card's transaction counter in this payment
 * @param lastAtc          the highest counter that the bank has already seen from this card
 * @param cardBlocked      whether the card was reported lost or blocked
 * @param expiry           the last month in which the card is valid
 * @param transactionDate  the date of this payment
 * @param amountInCents    the amount to pay
 * @param balanceInCents   the money still available, without amounts that are already blocked
 */
public record AuthorizationContext(
        boolean cryptogramValid, int atc, int lastAtc, boolean cardBlocked,
        YearMonth expiry, LocalDate transactionDate, long amountInCents, long balanceInCents) {}
