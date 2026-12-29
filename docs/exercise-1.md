# Exercise 1: should the bank approve this payment?

You write one method: `decide` in `src/main/java/io/github/lengyellukas/cardsim/issuer/AuthorizationRules.java`.

The hard part is done before your code runs. The bank has already recalculated the cryptogram and looked up the account. You receive the facts in an `AuthorizationContext` and return a `ResponseCode`.

## Setup

1. Install Git, a Java JDK (21 or newer) and an editor. IntelliJ IDEA includes Maven, so you can run everything from there.
2. Clone the repository and open its folder in the editor.
3. Create a branch: `git switch -c exercise-1`
4. Run `mvn test -Pexercise-1`. You should see 7 errors. That is the starting point.

In IntelliJ without a separate Maven, open `AuthorizationRulesExerciseTest` and click the green arrow beside the class name.

## The rules

Check them in this order and return at the first problem.

| # | Question | If there is a problem | Why it matters |
|---|---|---|---|
| 1 | Is the cryptogram valid? | `CRYPTOGRAPHIC_FAILURE` | If not, the card may be fake or the payment details were changed. Nothing else can be trusted. |
| 2 | Is the counter higher than the last one seen? | `SECURITY_VIOLATION` | Every payment raises the card's counter. An old number suggests that someone is replaying an earlier payment. |
| 3 | Is the card free to use? | `RESTRICTED_CARD` | It may have been reported lost. |
| 4 | Is the card still in date? | `EXPIRED_CARD` | A card works until the last day of its expiry month. |
| 5 | Is there enough money? | `INSUFFICIENT_FUNDS` | Spending the exact balance is allowed. |
| | No problems | `APPROVED` | |

The response codes come from [Mastercard's list](https://developer.mastercard.com/mastercard-send/documentation/implementation/network-response-codes/). The counter check follows [Pismo's description](https://developers.pismo.io/pismo-docs/docs/application-transaction-counter-atc) in a stricter form. The order is this project's choice. See [SOURCES.md](../SOURCES.md).

## How to go about it

1. Remove the `throw` line and return `APPROVED`. Run the tests. Test 1 now passes.
2. Add rule 1 above that line and run the tests again.
3. Add the other rules one at a time, in order. Test 7 checks the order, so it passes last.

<details>
<summary>Hint 1: reading the facts</summary>

`AuthorizationContext` is a Java record, so each fact is a method with the same name, such as `context.cryptogramValid()`.
</details>

<details>
<summary>Hint 2: the shape of the method</summary>

Use one `if` with a `return` for each rule. You don't need `else`.
</details>

<details>
<summary>Hint 3: comparing a date with a month</summary>

`YearMonth.from(date)` turns a date into its month, and `YearMonth` has `isAfter` and `isBefore`.
</details>

## Then add your own tests

Add two or three to `AuthorizationRulesExerciseTest`. Some ideas:

- What if a counter jumps from 4 to 400? The current rules approve it. Would you?
- What if the amount is zero?
- What if the card is used on the first day of its expiry month?

## Finish

1. Run `mvn compile exec:java`. The first payment should be approved and the second declined with code 51.
2. Commit under your own name, push the branch and open a pull request for review.

## Questions an interviewer might ask

- Why check the cryptogram before the balance?
- What does the counter protect against that the cryptogram alone does not?
- Why does the bank sign its answer too?
