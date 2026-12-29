package io.github.lengyellukas.cardsim.issuer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Exercise 1. These fail until AuthorizationRules is written. Run: mvn test -Pexercise-1 */
@Tag("exercise-1")
class AuthorizationRulesExerciseTest {
    private static final YearMonth EXPIRY = YearMonth.of(2030, 12);
    private static final LocalDate TODAY = LocalDate.of(2027, 1, 4);

    private static ResponseCode decide(boolean cryptogramValid, int atc, int lastAtc, boolean blocked,
            LocalDate date, long amount, long balance) {
        return new AuthorizationRules().decide(new AuthorizationContext(
                cryptogramValid, atc, lastAtc, blocked, EXPIRY, date, amount, balance));
    }

    @Test
    @DisplayName("1. A normal payment is approved")
    void normalPayment() {
        assertEquals(ResponseCode.APPROVED, decide(true, 5, 4, false, TODAY, 25_00, 60_00));
    }

    @Test
    @DisplayName("2. A wrong cryptogram is a cryptographic failure")
    void wrongCryptogram() {
        assertEquals(ResponseCode.CRYPTOGRAPHIC_FAILURE, decide(false, 5, 4, false, TODAY, 25_00, 60_00));
    }

    @Test
    @DisplayName("3. A counter that was already used is a security violation")
    void repeatedCounter() {
        assertEquals(ResponseCode.SECURITY_VIOLATION, decide(true, 4, 4, false, TODAY, 25_00, 60_00));
        assertEquals(ResponseCode.SECURITY_VIOLATION, decide(true, 3, 4, false, TODAY, 25_00, 60_00));
    }

    @Test
    @DisplayName("4. A blocked card is restricted")
    void blockedCard() {
        assertEquals(ResponseCode.RESTRICTED_CARD, decide(true, 5, 4, true, TODAY, 25_00, 60_00));
    }

    @Test
    @DisplayName("5. A card works until the last day of its expiry month")
    void expiry() {
        assertEquals(ResponseCode.APPROVED,
                decide(true, 5, 4, false, LocalDate.of(2030, 12, 31), 25_00, 60_00));
        assertEquals(ResponseCode.EXPIRED_CARD,
                decide(true, 5, 4, false, LocalDate.of(2031, 1, 1), 25_00, 60_00));
    }

    @Test
    @DisplayName("6. The full balance can be spent, but not one cent more")
    void balance() {
        assertEquals(ResponseCode.APPROVED, decide(true, 5, 4, false, TODAY, 60_00, 60_00));
        assertEquals(ResponseCode.INSUFFICIENT_FUNDS, decide(true, 5, 4, false, TODAY, 60_01, 60_00));
    }

    @Test
    @DisplayName("7. When several things are wrong, the first rule in the guide wins")
    void orderOfRules() {
        LocalDate late = LocalDate.of(2031, 1, 1);
        assertEquals(ResponseCode.CRYPTOGRAPHIC_FAILURE, decide(false, 4, 4, true, late, 99_00, 60_00));
        assertEquals(ResponseCode.SECURITY_VIOLATION, decide(true, 4, 4, true, late, 99_00, 60_00));
        assertEquals(ResponseCode.RESTRICTED_CARD, decide(true, 5, 4, true, late, 99_00, 60_00));
        assertEquals(ResponseCode.EXPIRED_CARD, decide(true, 5, 4, false, late, 99_00, 60_00));
    }
}
