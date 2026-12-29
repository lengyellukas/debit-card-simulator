# Debit card simulator

A debit card payment in plain Java, from the chip in the card to the bank's decision. It is a learning project that follows public payment specifications.

It uses no real card data and connects to no payment network. It is not certified and must not be used to process payments.

## What works today

1. The shop's terminal asks the card what it supports and reads its data.
2. The card signs the payment details with a one-time key. The result is called a cryptogram.
3. The bank recreates the key, checks the cryptogram and decides.
4. An approval blocks the amount on the account. The money does not move yet.
5. The bank signs its answer, and the card checks that signature before it confirms.
6. If the answer is lost, the terminal sends a reversal and the bank releases the amount.

The bank's decision rules are [exercise 1](docs/exercise-1.md) and are not written yet.

## Run it

You need Java 21 or newer and Maven.

```
mvn test                    # tests for the finished parts
mvn compile exec:java       # the demo, with every message between terminal and card
mvn compile exec:java -Dexec.mainClass=io.github.lengyellukas.cardsim.LostAnswerDemo
                            # what happens when the bank's answer is lost
mvn test -Pexercise-1       # tests for exercise 1, which fail until it is written
```

## Where to start reading

| File | What it shows |
|---|---|
| `Demo.java` | Two payments from start to finish |
| `terminal/Terminal.java` | The order of the messages |
| `card/SimulatedCard.java` | How the card answers |
| `emv/EmvCrypto.java` | Keys and cryptograms |
| `issuer/Issuer.java` | What the bank checks |

## Sources and data

- [SOURCES.md](SOURCES.md) links every rule to where it comes from, and lists the simplifications.
- [TEST_DATA.md](TEST_DATA.md) states the origin of all sample data.

## Plan

1. Chip card payment (done, except exercise 1)
2. The bank side:
   - blocked funds and reversals (done)
   - submission: the shop sends its approved payments in one file, processed later
   - the checks an acquirer, the shop's bank, makes on that file
   - bank messages in the ISO 8583 format
3. Tokenization
4. Online payment with customer authentication under PSD2, with notes on PSD3

## Who wrote what

Claude, an AI assistant, writes the groundwork. Lukas chooses the design, writes the exercises and reviews the code. The commit history shows the author of each part.
