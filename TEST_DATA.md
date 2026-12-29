# Test data

No real cardholder data is used in this repository. Nothing comes from a bank, a statement, a receipt or a physical card.

| Data | Value | Origin |
|---|---|---|
| Card number and expiry | 4111 1120 1426 7661, 12/2030 | Published by Adyen as a [Visa debit test card for France](https://docs.adyen.com/development-resources/test-cards-and-credentials/test-card-numbers) |
| Issuer master key | `0123456789ABCDEFFEDCBA9876543210` | A widely published test pattern, also used in the [IDNTEQ example](https://idnteq.net/articles/arqc-verification-failing-debugging-guide/) |
| Card sequence number | 01 | Made up |
| Amounts, dates and balances | see `Demo.java` and the tests | Made up |
| Issuer application data | `0101` | Made up. Real issuers define their own content |
| Values in `EmvCryptoTest` | see the test | Published examples, linked in [SOURCES.md](SOURCES.md) |

## Rules

- Use only card numbers that a payment company publishes for testing. A random number that passes the check digit test could belong to a real person.
- Never add your own card number, statements or receipts, even for a quick test.
- Never send this data to a live payment system.
