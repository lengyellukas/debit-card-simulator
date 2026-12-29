package io.github.lengyellukas.cardsim.terminal;

import io.github.lengyellukas.cardsim.card.CryptogramType;
import io.github.lengyellukas.cardsim.card.SimulatedCard;
import io.github.lengyellukas.cardsim.emv.DataObjectList;
import io.github.lengyellukas.cardsim.emv.Hex;
import io.github.lengyellukas.cardsim.emv.Tag;
import io.github.lengyellukas.cardsim.emv.Tlv;
import io.github.lengyellukas.cardsim.issuer.AuthorizationRequest;
import io.github.lengyellukas.cardsim.issuer.AuthorizationResponse;
import io.github.lengyellukas.cardsim.issuer.BankConnection;
import io.github.lengyellukas.cardsim.issuer.ResponseCode;
import io.github.lengyellukas.cardsim.issuer.Reversal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** The shop's card machine. It carries messages between the card and the bank. */
public final class Terminal {
    private static final byte[] FRANCE = Hex.decode("0250");
    private static final byte[] EURO = Hex.decode("0978");
    private static final byte[] PURCHASE = Hex.decode("00");

    private final BankConnection bank;
    private final Consumer<String> log;
    private final SecureRandom random = new SecureRandom();
    /** Reversals that still have to reach the bank. */
    private final Deque<Reversal> pendingReversals = new ArrayDeque<>();
    private int lastReference;

    /** What the customer sees: the card's final word and the bank's reason, or Z3 without an answer. */
    public record Result(CryptogramType cardDecision, ResponseCode bankDecision) {
        public boolean approved() {
            return cardDecision == CryptogramType.TC;
        }
    }

    public Terminal(BankConnection bank, Consumer<String> log) {
        this.bank = bank;
        this.log = log;
    }

    public Result pay(SimulatedCard card, long amountInCents, LocalDate date) {
        sendPendingReversals();
        Map<Integer, byte[]> options = Tlv.parse(template(
                send(card, "GET PROCESSING OPTIONS", Hex.decode("80A80000 02 8300 00")), Tag.RESPONSE_TEMPLATE));
        byte[] afl = options.get(Tag.AFL);
        byte[] read = {0x00, (byte) 0xB2, afl[1], (byte) (afl[0] | 0x04), 0x00};
        Map<Integer, byte[]> cardData = Tlv.parse(template(
                send(card, "READ RECORD", read), Tag.RECORD_TEMPLATE));

        byte[] unpredictableNumber = new byte[4];
        random.nextBytes(unpredictableNumber);
        Map<Integer, byte[]> fields = new HashMap<>(cardData);
        fields.put(Tag.AMOUNT_AUTHORISED, Hex.numeric(amountInCents, 6));
        fields.put(Tag.AMOUNT_OTHER, new byte[6]);
        fields.put(Tag.TERMINAL_COUNTRY_CODE, FRANCE);
        fields.put(Tag.TVR, new byte[5]);
        fields.put(Tag.CURRENCY_CODE, EURO);
        fields.put(Tag.TRANSACTION_DATE, Hex.decode(
                "%02d%02d%02d".formatted(date.getYear() % 100, date.getMonthValue(), date.getDayOfMonth())));
        fields.put(Tag.TRANSACTION_TYPE, PURCHASE);
        fields.put(Tag.UNPREDICTABLE_NUMBER, unpredictableNumber);

        byte[] cdol1Data = DataObjectList.parse(cardData.get(Tag.CDOL1)).build(fields);
        Map<Integer, byte[]> first = Tlv.parse(template(
                send(card, "GENERATE AC (ask the bank)", generateAc(CryptogramType.ARQC, cdol1Data)),
                Tag.RESPONSE_TEMPLATE));
        fields.putAll(options);
        fields.putAll(first);

        AuthorizationResponse answer = askBank(AuthorizationRequest.from("%06d".formatted(++lastReference), fields));
        log.accept("RESPONSE  " + answer.code().code() + " " + answer.code());

        byte[] responseCode = answer.code().bytes();
        fields.put(Tag.AUTHORISATION_RESPONSE_CODE, responseCode);
        fields.put(Tag.ISSUER_AUTHENTICATION_DATA, Hex.concat(answer.cryptogram(), responseCode));
        CryptogramType wanted = answer.code() == ResponseCode.APPROVED ? CryptogramType.TC : CryptogramType.AAC;
        byte[] cdol2Data = DataObjectList.parse(cardData.get(Tag.CDOL2)).build(fields);
        Map<Integer, byte[]> second = Tlv.parse(template(
                send(card, "GENERATE AC (final)", generateAc(wanted, cdol2Data)), Tag.RESPONSE_TEMPLATE));

        CryptogramType decision = CryptogramType.fromBits(second.get(Tag.CRYPTOGRAM_INFORMATION_DATA)[0]);
        return new Result(decision, answer.code());
    }

    private AuthorizationResponse askBank(AuthorizationRequest request) {
        try {
            return bank.authorize(request);
        } catch (BankConnection.NoAnswerException e) {
            // The bank may have approved and blocked the money, so ask it to undo the request.
            log.accept("TERMINAL  no answer from the bank, reversing request " + request.reference());
            pendingReversals.add(new Reversal(request.pan(), request.reference()));
            sendPendingReversals();
            return new AuthorizationResponse(ResponseCode.UNABLE_TO_GO_ONLINE, new byte[8]);
        }
    }

    /** Keeps a reversal until the bank has answered it. Anything left is sent before the next payment. */
    private void sendPendingReversals() {
        try {
            while (!pendingReversals.isEmpty()) {
                log.accept("BANK      reversal: " + bank.reverse(pendingReversals.peek()));
                pendingReversals.remove();
            }
        } catch (BankConnection.NoAnswerException e) {
            log.accept("TERMINAL  reversal not answered, will try again");
        }
    }

    private static byte[] generateAc(CryptogramType type, byte[] data) {
        return Hex.concat(
                new byte[] {(byte) 0x80, (byte) 0xAE, (byte) type.bits(), 0x00, (byte) data.length},
                data, new byte[] {0x00});
    }

    private byte[] send(SimulatedCard card, String name, byte[] command) {
        log.accept("TERMINAL  " + name + "\n          " + Hex.encode(command));
        byte[] response = card.transmit(command);
        log.accept("CARD      " + Hex.encode(response));
        int end = response.length - 2;
        if (response[end] != (byte) 0x90 || response[end + 1] != 0x00) {
            throw new IllegalStateException(name + " failed: " + Hex.encode(response));
        }
        return Arrays.copyOf(response, end);
    }

    private static byte[] template(byte[] response, int tag) {
        byte[] value = Tlv.parse(response).get(tag);
        if (value == null) {
            throw new IllegalStateException("Response has no template %X".formatted(tag));
        }
        return value;
    }
}
