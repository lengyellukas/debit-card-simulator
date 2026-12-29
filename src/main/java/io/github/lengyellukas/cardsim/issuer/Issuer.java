package io.github.lengyellukas.cardsim.issuer;

import io.github.lengyellukas.cardsim.emv.EmvCrypto;
import java.security.MessageDigest;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The cardholder's bank. An approval only blocks the amount. The money itself stays on the account
 * until the shop submits the payment, which is a later part of this project.
 * See SOURCES.md, rules H1 and H3.
 */
public final class Issuer implements BankConnection {
    private enum Status { BLOCKED, DECLINED, REVERSED }

    private static final class Authorization {
        final long amountInCents;
        Status status;

        Authorization(long amountInCents, Status status) {
            this.amountInCents = amountInCents;
            this.status = status;
        }
    }

    private static final class Account {
        final YearMonth expiry;
        final long balanceInCents;
        /** Every request the bank has answered, by the terminal's reference. */
        final Map<String, Authorization> authorizations = new HashMap<>();
        /** Reversals that arrived before their request. */
        final Set<String> earlyReversals = new HashSet<>();
        boolean cardBlocked;
        int lastAtc;

        Account(YearMonth expiry, long balanceInCents) {
            this.expiry = expiry;
            this.balanceInCents = balanceInCents;
        }

        long blockedInCents() {
            return authorizations.values().stream()
                    .filter(authorization -> authorization.status == Status.BLOCKED)
                    .mapToLong(authorization -> authorization.amountInCents)
                    .sum();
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

    public void blockCard(String pan) {
        accounts.get(pan).cardBlocked = true;
    }

    /** The money on the account, including amounts that are blocked. */
    public long balance(String pan) {
        return accounts.get(pan).balanceInCents;
    }

    /** What the customer can still spend. */
    public long available(String pan) {
        Account account = accounts.get(pan);
        return account.balanceInCents - account.blockedInCents();
    }

    @Override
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
        if (account.authorizations.containsKey(request.reference())) {
            return ResponseCode.DO_NOT_HONOR; // the first request with this reference stays as it is
        }

        byte[] expected = EmvCrypto.cryptogram(sessionKey, request.signedData());
        int atc = ((request.atc()[0] & 0xFF) << 8) | (request.atc()[1] & 0xFF);
        boolean genuine = MessageDigest.isEqual(expected, request.cryptogram());

        ResponseCode code;
        if (account.earlyReversals.contains(request.reference())) {
            code = ResponseCode.DO_NOT_HONOR; // the shop has already given up on this payment
        } else {
            code = rule.decide(new AuthorizationContext(
                    genuine, atc, account.lastAtc, account.cardBlocked, account.expiry, request.date(),
                    request.amountInCents(), available(request.pan())));
        }
        account.authorizations.put(request.reference(), new Authorization(
                request.amountInCents(), code == ResponseCode.APPROVED ? Status.BLOCKED : Status.DECLINED));
        if (genuine) {
            // Remembered for declined payments too, so that they cannot be sent again later.
            account.lastAtc = Math.max(account.lastAtc, atc);
        }
        return code;
    }

    @Override
    public ReversalResult reverse(Reversal reversal) {
        Account account = accounts.get(reversal.pan());
        if (account == null) {
            return ReversalResult.NO_AUTHORIZATION;
        }
        Authorization authorization = account.authorizations.get(reversal.reference());
        if (authorization == null) {
            account.earlyReversals.add(reversal.reference());
            return ReversalResult.NO_AUTHORIZATION;
        }
        return switch (authorization.status) {
            case BLOCKED -> {
                authorization.status = Status.REVERSED;
                yield ReversalResult.REVERSED;
            }
            case REVERSED -> ReversalResult.ALREADY_REVERSED;
            case DECLINED -> ReversalResult.NOTHING_BLOCKED;
        };
    }
}
