package io.github.lengyellukas.cardsim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.lengyellukas.cardsim.card.CryptogramType;
import io.github.lengyellukas.cardsim.card.SimulatedCard;
import io.github.lengyellukas.cardsim.emv.EmvCrypto;
import io.github.lengyellukas.cardsim.issuer.AuthorizationContext;
import io.github.lengyellukas.cardsim.issuer.AuthorizationRequest;
import io.github.lengyellukas.cardsim.issuer.AuthorizationResponse;
import io.github.lengyellukas.cardsim.issuer.BankConnection;
import io.github.lengyellukas.cardsim.issuer.Issuer;
import io.github.lengyellukas.cardsim.issuer.ResponseCode;
import io.github.lengyellukas.cardsim.issuer.Reversal;
import io.github.lengyellukas.cardsim.issuer.ReversalResult;
import io.github.lengyellukas.cardsim.terminal.Terminal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

/** The whole payment, with a fixed bank decision so that it does not depend on exercise 1. */
class PaymentFlowTest {
    private static final LocalDate DATE = LocalDate.of(2027, 1, 4);
    private final List<AuthorizationContext> seen = new ArrayList<>();

    private Issuer issuerThatAnswers(ResponseCode code) {
        Issuer issuer = new Issuer(TestData.issuerMasterKey(), context -> {
            seen.add(context);
            return code;
        });
        issuer.openAccount(TestData.PAN, TestData.EXPIRY, 60_00);
        return issuer;
    }

    private static SimulatedCard card() {
        return new SimulatedCard(TestData.PAN, TestData.PAN_SEQUENCE_NUMBER, TestData.EXPIRY,
                EmvCrypto.deriveCardKey(
                        TestData.issuerMasterKey(), TestData.PAN, TestData.PAN_SEQUENCE_NUMBER));
    }

    /** A connection on which someone changes each request before the bank sees it. */
    private static BankConnection changing(Issuer issuer, UnaryOperator<AuthorizationRequest> change) {
        return new BankConnection() {
            @Override
            public AuthorizationResponse authorize(AuthorizationRequest request) {
                return issuer.authorize(change.apply(request));
            }

            @Override
            public ReversalResult reverse(Reversal reversal) {
                return issuer.reverse(reversal);
            }
        };
    }

    @Test
    void approvedPaymentBlocksTheAmountButDoesNotMoveTheMoney() {
        Issuer issuer = issuerThatAnswers(ResponseCode.APPROVED);
        Terminal.Result result = new Terminal(issuer, line -> {}).pay(card(), 25_00, DATE);
        assertTrue(result.approved());
        assertTrue(seen.getFirst().cryptogramValid());
        assertEquals(60_00, issuer.balance(TestData.PAN));
        assertEquals(35_00, issuer.available(TestData.PAN));
    }

    @Test
    void declinedPaymentBlocksNothing() {
        Issuer issuer = issuerThatAnswers(ResponseCode.INSUFFICIENT_FUNDS);
        Terminal.Result result = new Terminal(issuer, line -> {}).pay(card(), 25_00, DATE);
        assertEquals(CryptogramType.AAC, result.cardDecision());
        assertEquals(60_00, issuer.available(TestData.PAN));
    }

    @Test
    void cardUsesANewCounterForEachPayment() {
        Terminal terminal = new Terminal(issuerThatAnswers(ResponseCode.APPROVED), line -> {});
        SimulatedCard card = card();
        terminal.pay(card, 1_00, DATE);
        terminal.pay(card, 1_00, DATE);
        assertEquals(List.of(1, 2), seen.stream().map(AuthorizationContext::atc).toList());
        assertEquals(1, seen.get(1).lastAtc());
        assertEquals(59_00, seen.get(1).balanceInCents());
    }

    @Test
    void bankNoticesWhenTheSignedAmountWasChangedOnTheWay() {
        Issuer issuer = issuerThatAnswers(ResponseCode.CRYPTOGRAPHIC_FAILURE);
        new Terminal(changing(issuer, request -> {
            byte[] changed = request.signedData().clone();
            changed[4] = 0x01; // 25.00 EUR becomes 1.00 EUR
            return new AuthorizationRequest(
                    request.reference(), request.pan(), request.panSequenceNumber(), request.cryptogram(), changed);
        }), line -> {}).pay(card(), 25_00, DATE);
        assertEquals(1_00, seen.getFirst().amountInCents());
        assertFalse(seen.getFirst().cryptogramValid());
    }

    @Test
    void cardRefusesAnApprovalThatDidNotComeFromTheBank() {
        BankConnection impostor = new BankConnection() {
            @Override
            public AuthorizationResponse authorize(AuthorizationRequest request) {
                return new AuthorizationResponse(ResponseCode.APPROVED, new byte[8]);
            }

            @Override
            public ReversalResult reverse(Reversal reversal) {
                return ReversalResult.REVERSED;
            }
        };
        Terminal terminal = new Terminal(impostor, line -> {});
        assertFalse(terminal.pay(card(), 25_00, DATE).approved());
    }

    @Test
    void unknownCardIsDeclinedBeforeTheRuleIsAsked() {
        Issuer issuer = new Issuer(TestData.issuerMasterKey(), context -> ResponseCode.APPROVED);
        Terminal.Result result = new Terminal(issuer, line -> {}).pay(card(), 25_00, DATE);
        assertEquals(ResponseCode.INVALID_CARD_NUMBER, result.bankDecision());
    }
}
