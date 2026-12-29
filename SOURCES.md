# Sources

Each rule in the code points here. EMV documents belong to EMVCo and are published on its [specifications page](https://www.emvco.com/specifications/). Its [terms of use](https://www.emvco.com/terms-of-use/) limit redistribution, so this repository describes the rules in its own words and contains no copies.

Section numbers refer to EMV version 4.3 (November 2011). A newer version, 4.4, exists, and its section numbers have not been compared.

**How it was checked** means:

- **Read:** the section or page itself was read. For EMV Book 3, this was a copy of version 4.3 hosted by a French teaching site, because the EMVCo page did not lead to a direct link.
- **Matched:** the section could not be opened. The code gives the same result as examples published by others who cite that section.

## Messages

| Rule | What it covers | Source | How it was checked | Code |
|---|---|---|---|---|
| S1 | Tag-length-value encoding | [ITU-T X.690](https://www.itu.int/rec/T-REC-X.690) (basic encoding rules); EMV Book 3, Annex B | Not opened. Implemented from general knowledge | `Tlv` |
| S2 | Data object lists: order, zeros for missing fields | EMV Book 3, section 5.4 | Read | `DataObjectList` |
| S3 | Names of the tags | [EMV tag list, University College London](https://emvlab.cs.ucl.ac.uk/emvtags/all) | Read | `Tag` |
| F1 | GET PROCESSING OPTIONS | EMV Book 3, section 6.5.8 | Read | `SimulatedCard` |
| F2 | READ RECORD and template 70 | EMV Book 3, sections 6.5.11 and 7.1 | Read | `SimulatedCard` |
| F3 | GENERATE AC and the meaning of AAC, TC and ARQC | EMV Book 3, section 6.5.5 | Read | `SimulatedCard`, `CryptogramType` |
| F4 | First and second GENERATE AC, tags 8A and 91 | [ID TECH: cryptogram and EMV transaction flow](https://idtechproducts.atlassian.net/wiki/spaces/KB/pages/71715019/Cryptogram+and+EMV+Transaction+Flow) | Read | `Terminal`, `SimulatedCard` |

## Cryptography

| Rule | What it covers | Source | How it was checked | Code |
|---|---|---|---|---|
| C1 | Card key from the master key, Option A | EMV Book 2, Annex A1.4 | Matched: AWS | `deriveCardKey` |
| C2 | Session key from the counter | EMV Book 2, Annex A1.3 | Matched: AWS, PayProbe, IDNTEQ | `deriveSessionKey` |
| C3 | Cryptogram and padding | EMV Book 2, section 8.1; ISO/IEC 9797-1, algorithm 3 | Matched: AWS, PayProbe, IDNTEQ | `cryptogram` |
| C4 | The bank's response cryptogram, method 1 | EMV Book 2, section 8.2.1 | Matched: pyemv | `responseCryptogram` |
| C5 | Which fields are signed, and in what order | [AWS example](https://docs.aws.amazon.com/payment-cryptography/latest/userguide/use-cases-issuers.generalfunctions.arqc.html), which refers to EMV 4.4 Book 2 | Matched: AWS | `AuthorizationRequest` |

The published examples:

- [AWS Payment Cryptography: verify an ARQC](https://docs.aws.amazon.com/payment-cryptography/latest/userguide/use-cases-issuers.generalfunctions.arqc.html). AWS shows the key's check value (08D7B4) but not the key. The IDNTEQ page gives the test key with that check value.
- [IDNTEQ: debugging an invalid ARQC](https://idnteq.net/articles/arqc-verification-failing-debugging-guide/)
- [PayProbe: ARQC calculator](https://payprobe.io/tools/arqc-calculator)
- [pyemv](https://github.com/knovichikhin/pyemv), an open source Python library. The example is in the documentation of `generate_arpc_1`, version 1.5.0.

## The bank's decision

| Rule | What it covers | Source | How it was checked | Code |
|---|---|---|---|---|
| A1 | Response codes 00, 14, 51, 54, 62, 63 and 88 | [Mastercard: network response codes](https://developer.mastercard.com/mastercard-send/documentation/implementation/network-response-codes/) | Read | `ResponseCode` |
| A2 | Declining a repeated transaction counter | [Pismo: application transaction counter](https://developers.pismo.io/pismo-docs/docs/application-transaction-counter-atc) | Read | `Issuer`, exercise 1 |

## Blocked funds and reversals

| Rule | What it covers | Source | How it was checked | Code |
|---|---|---|---|---|
| H1 | An approval holds the amount, and a later capture takes the money | [Stripe: issuing transactions](https://docs.stripe.com/issuing/purchases/transactions) | Read | `Issuer` |
| H2 | Code Z3, unable to go online | [Rapyd: terminal response codes](https://docs.rapyd.net/en/terminal-response-codes.html) | Read | `Terminal` |
| H3 | A reversal releases the held amount | [Visa: authorization and reversal best practices](https://usa.visa.com/content/dam/VCOM/regional/na/us/support-legal/documents/authorization-and-reversal-processing-best-practices-for-merchants.pdf) | Read, on another Visa site | `Issuer` |
| H4 | The terminal reverses when it cannot reach the bank, and can send a stored reversal before the next payment | [Viva: system reversal](https://developer.viva.com/apis-for-point-of-sale/card-terminal-apps/system-reversal) | Read | `Terminal` |

## Simplifications

These are choices made for this simulator, not rules from a specification.

- The terminal skips choosing an application on the card, offline card authentication, PIN entry and its own risk checks. Its verification results are therefore always zero.
- The card always asks the bank, and never approves offline.
- The counter goes up when the terminal sends GET PROCESSING OPTIONS.
- The second cryptogram signs the first one's data plus the response code. Real card brands define this themselves.
- A counter must be higher than the last one seen. Pismo describes a more forgiving window for real banks, because payments can arrive out of order.
- The mapping from each problem to a response code, and the order of the checks, are this project's choice. Mastercard's list notes that Visa does not use code 88.
- A reversal without a matching request is rejected but remembered, and a late request is then declined with code 05. This is the project's choice, and no source was found for it.
- Reversals are for the full amount and are not signed. Blocked amounts never expire.
- One terminal is assumed, so its reference is enough to find a request. Real systems combine several fields.
- The issuer key is in the source code. Real banks keep it in dedicated security hardware.
- Two-key Triple DES is used because the published examples use it.
