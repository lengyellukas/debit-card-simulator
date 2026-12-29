package io.github.lengyellukas.cardsim.issuer;

import io.github.lengyellukas.cardsim.emv.EmvCrypto;
import java.security.MessageDigest;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

/** The cardholder's bank. It checks the cryptogram, asks the decision rule, and moves the money. */
public final class Issuer {
    private static final class Account {
        final YearMonth expiry;
        long balanceInCents;
        boolean blocked;
        int lastAtc;

        Account(YearMonth expiry, long balanceInCents) {
            this.expiry = expiry;
            this.balanceInCents = balanceInCents;
        }
    }

    private final byte[] masterKey;
    private final DecisionRule rule;
    private final Map<String, Account> accounts = new HashMap<>();

    public Issuer(byte[] masterKey, DecisionRule rule) {
        this.masterKey = masterKey.clone();
        this.rule = rule;
    }

    public void openAccount(String pan, YearMonth expiry, long balanceInCents) {
        accounts.put(pan, new Account(expiry, balanceInCents));
    }

    public void block(String pan) {
        accounts.get(pan).blocked = true;
    }

    public long balance(String pan) {
        return accounts.get(pan).balanceInCents;
    }

    public AuthorizationResponse authorize(AuthorizationRequest request) {
        byte[] cardKey = EmvCrypto.deriveCardKey(masterKey, request.pan(), request.panSequenceNumber());
        byte[] sessionKey = EmvCrypto.deriveSessionKey(cardKey, request.atc());

        ResponseCode code = decide(request, sessionKey);
        byte[] cryptogram = EmvCrypto.responseCryptogram(sessionKey, request.cryptogram(), code.bytes());
        return new AuthorizationResponse(code, cryptogram);
    }

    private ResponseCode decide(AuthorizationRequest request, byte[] sessionKey) {
        Account account = accounts.get(request.pan());
        if (account == null) {
            return ResponseCode.INVALID_CARD_NUMBER;
        }
        byte[] expected = EmvCrypto.cryptogram(sessionKey, request.signedData());
        int atc = ((request.atc()[0] & 0xFF) << 8) | (request.atc()[1] & 0xFF);

        boolean genuine = MessageDigest.isEqual(expected, request.cryptogram());

        ResponseCode code = rule.decide(new AuthorizationContext(
                genuine, atc, account.lastAtc,
                account.blocked, account.expiry, request.date(),
                request.amountInCents(), account.balanceInCents));
        if (code == ResponseCode.APPROVED) {
            account.balanceInCents -= request.amountInCents();
        }
        if (genuine) {
            // Remembered for declined payments too, so that they cannot be sent again later.
            account.lastAtc = Math.max(account.lastAtc, atc);
        }
        return code;
    }
}
