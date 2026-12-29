package io.github.lengyellukas.cardsim;

import io.github.lengyellukas.cardsim.card.SimulatedCard;
import io.github.lengyellukas.cardsim.emv.EmvCrypto;
import io.github.lengyellukas.cardsim.issuer.AuthorizationRules;
import io.github.lengyellukas.cardsim.issuer.Issuer;
import io.github.lengyellukas.cardsim.terminal.Terminal;
import java.time.LocalDate;

/** Pays 25.00 EUR and then 100.00 EUR from an account that holds 60.00 EUR. */
public final class Demo {
    private Demo() {}

    public static void main(String[] args) {
        Issuer issuer = new Issuer(TestData.issuerMasterKey(), new AuthorizationRules());
        issuer.openAccount(TestData.PAN, TestData.EXPIRY, 60_00);
        SimulatedCard card = new SimulatedCard(TestData.PAN, TestData.PAN_SEQUENCE_NUMBER, TestData.EXPIRY,
                EmvCrypto.deriveCardKey(
                        TestData.issuerMasterKey(), TestData.PAN, TestData.PAN_SEQUENCE_NUMBER));
        Terminal terminal = new Terminal(issuer, System.out::println);

        try {
            for (long amount : new long[] {25_00, 100_00}) {
                System.out.printf("%n=== Paying %d.%02d EUR ===%n", amount / 100, amount % 100);
                Terminal.Result result = terminal.pay(card, amount, LocalDate.of(2027, 1, 4));
                long available = issuer.available(TestData.PAN);
                System.out.printf("RESULT    %s, %d.%02d EUR still available%n",
                        result.approved() ? "approved" : "declined", available / 100, available % 100);
            }
        } catch (UnsupportedOperationException e) {
            System.out.println("\nThe card has signed the payment, and the bank now has to decide.");
            System.out.println(e.getMessage());
        }
    }
}
