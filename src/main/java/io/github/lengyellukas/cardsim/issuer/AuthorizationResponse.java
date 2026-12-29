package io.github.lengyellukas.cardsim.issuer;

/** The bank's decision, plus a cryptogram that proves to the card who sent it. */
public record AuthorizationResponse(ResponseCode code, byte[] cryptogram) {}
