package io.github.lengyellukas.cardsim;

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

/** The bank approves 25.00 EUR, but the answer is lost. The terminal reverses it and tries again. */
public final class LostAnswerDemo {
    private LostAnswerDemo() {}

    public static void main(String[] args) {
        // Always approves, so that this demo does not depend on exercise 1.
        Issuer issuer = new Issuer(TestData.issuerMasterKey(), context -> ResponseCode.APPROVED);
        issuer.openAccount(TestData.PAN, TestData.EXPIRY, 60_00);
        SimulatedCard card = new SimulatedCard(TestData.PAN, TestData.PAN_SEQUENCE_NUMBER, TestData.EXPIRY,
                EmvCrypto.deriveCardKey(
                        TestData.issuerMasterKey(), TestData.PAN, TestData.PAN_SEQUENCE_NUMBER));

        BankConnection losesFirstAnswer = new BankConnection() {
            private boolean lost;

            @Override
            public AuthorizationResponse authorize(AuthorizationRequest request) {
                AuthorizationResponse answer = issuer.authorize(request);
                if (!lost) {
                    lost = true;
                    show("The bank approved, but the answer is lost", issuer);
                    throw new NoAnswerException();
                }
                return answer;
            }

            @Override
            public ReversalResult reverse(Reversal reversal) {
                return issuer.reverse(reversal);
            }
        };

        // Prints only the lines about the lost answer, not every card message.
        Terminal terminal = new Terminal(losesFirstAnswer, line -> {
            if (line.contains("answer") || line.startsWith("BANK")) {
                System.out.println(line);
            }
        });
        show("Before", issuer);
        terminal.pay(card, 25_00, LocalDate.of(2027, 1, 4));
        show("After the reversal", issuer);
        terminal.pay(card, 25_00, LocalDate.of(2027, 1, 4));
        show("After the second try", issuer);
    }

    private static void show(String moment, Issuer issuer) {
        long balance = issuer.balance(TestData.PAN);
        long available = issuer.available(TestData.PAN);
        System.out.printf("%-42s balance %d.%02d, blocked %d.%02d, available %d.%02d%n", moment,
                balance / 100, balance % 100, (balance - available) / 100, (balance - available) % 100,
                available / 100, available % 100);
    }
}
