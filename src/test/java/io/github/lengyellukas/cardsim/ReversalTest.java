package io.github.lengyellukas.cardsim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lengyellukas.cardsim.card.SimulatedCard;
import io.github.lengyellukas.cardsim.emv.EmvCrypto;
import io.github.lengyellukas.cardsim.issuer.AuthorizationRequest;
import io.github.lengyellukas.cardsim.issuer.AuthorizationResponse;
import io.github.lengyellukas.cardsim.issuer.BankConnection;
import io.github.lengyellukas.cardsim.issuer.Issuer;
import io.github.lengyellukas.cardsim.issuer.ResponseCode;
import io.github.lengyellukas.cardsim.issuer.Reversal;
import io.github.lengyellukas.cardsim.issuer.ReversalResult;
import io.github.lengyellukas.cardsim.terminal.Terminal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReversalTest {
    private static final LocalDate DATE = LocalDate.of(2027, 1, 4);

    /** A line to the bank that can lose messages in either direction. */
    private static final class UnreliableLine implements BankConnection {
        final Issuer issuer;
        AuthorizationRequest lastRequest;
        boolean loseRequest;
        boolean loseAnswer;
        boolean loseReversal;

        UnreliableLine(Issuer issuer) {
            this.issuer = issuer;
        }

        @Override
        public AuthorizationResponse authorize(AuthorizationRequest request) {
            lastRequest = request;
            if (loseRequest) {
                throw new NoAnswerException();
            }
            AuthorizationResponse answer = issuer.authorize(request);
            if (loseAnswer) {
                throw new NoAnswerException();
            }
            return answer;
        }

        @Override
        public ReversalResult reverse(Reversal reversal) {
            if (loseReversal) {
                throw new NoAnswerException();
            }
            return issuer.reverse(reversal);
        }
    }

    private final Issuer issuer = issuerThatAnswers(ResponseCode.APPROVED);
    private final UnreliableLine line = new UnreliableLine(issuer);
    private final Terminal terminal = new Terminal(line, text -> {});
    private final SimulatedCard card = new SimulatedCard(
            TestData.PAN, TestData.PAN_SEQUENCE_NUMBER, TestData.EXPIRY, EmvCrypto.deriveCardKey(
                    TestData.issuerMasterKey(), TestData.PAN, TestData.PAN_SEQUENCE_NUMBER));

    private static Issuer issuerThatAnswers(ResponseCode code) {
        Issuer issuer = new Issuer(TestData.issuerMasterKey(), context -> code);
        issuer.openAccount(TestData.PAN, TestData.EXPIRY, 60_00);
        return issuer;
    }

    private Reversal reversalOfLastRequest() {
        return new Reversal(TestData.PAN, line.lastRequest.reference());
    }

    @Test
    void lostApprovalIsReversedAndTheRetryBlocksTheAmountOnce() {
        line.loseAnswer = true;
        Terminal.Result first = terminal.pay(card, 25_00, DATE);
        assertFalse(first.approved());
        assertEquals(ResponseCode.UNABLE_TO_GO_ONLINE, first.bankDecision());
        assertEquals(60_00, issuer.available(TestData.PAN));

        line.loseAnswer = false;
        assertTrue(terminal.pay(card, 25_00, DATE).approved());
        assertEquals(35_00, issuer.available(TestData.PAN));
    }

    @Test
    void unansweredReversalIsSentAgainBeforeTheNextPayment() {
        line.loseAnswer = true;
        line.loseReversal = true;
        terminal.pay(card, 25_00, DATE);
        assertEquals(35_00, issuer.available(TestData.PAN));

        line.loseAnswer = false;
        line.loseReversal = false;
        terminal.pay(card, 10_00, DATE);
        assertEquals(50_00, issuer.available(TestData.PAN));
    }

    @Test
    void reversalWithoutAnAuthorizationIsRejected() {
        assertEquals(ReversalResult.NO_AUTHORIZATION, issuer.reverse(new Reversal(TestData.PAN, "999999")));
        assertEquals(60_00, issuer.available(TestData.PAN));
    }

    @Test
    void requestThatArrivesAfterItsReversalIsDeclined() {
        line.loseRequest = true;
        terminal.pay(card, 25_00, DATE);
        // The request was only slow. It reaches the bank now, after its reversal.
        assertEquals(ResponseCode.DO_NOT_HONOR, issuer.authorize(line.lastRequest).code());
        assertEquals(60_00, issuer.available(TestData.PAN));
    }

    @Test
    void secondReversalChangesNothing() {
        terminal.pay(card, 25_00, DATE);
        assertEquals(ReversalResult.REVERSED, issuer.reverse(reversalOfLastRequest()));
        assertEquals(ReversalResult.ALREADY_REVERSED, issuer.reverse(reversalOfLastRequest()));
        assertEquals(60_00, issuer.available(TestData.PAN));
    }

    @Test
    void reversalOfADeclinedPaymentHasNothingToRelease() {
        Issuer declining = issuerThatAnswers(ResponseCode.INSUFFICIENT_FUNDS);
        UnreliableLine decliningLine = new UnreliableLine(declining);
        new Terminal(decliningLine, text -> {}).pay(card, 25_00, DATE);
        assertEquals(ReversalResult.NOTHING_BLOCKED,
                declining.reverse(new Reversal(TestData.PAN, decliningLine.lastRequest.reference())));
    }

    @Test
    void sameRequestSentTwiceBlocksTheAmountOnce() {
        terminal.pay(card, 25_00, DATE);
        assertEquals(ResponseCode.DO_NOT_HONOR, issuer.authorize(line.lastRequest).code());
        assertEquals(35_00, issuer.available(TestData.PAN));
    }
}
