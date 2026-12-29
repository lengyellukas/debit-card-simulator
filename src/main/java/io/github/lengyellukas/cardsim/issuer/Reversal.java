package io.github.lengyellukas.cardsim.issuer;

/**
 * "Cancel that request, whatever you decided."
 *
 * @param reference the terminal's own reference from the request. The bank's approval cannot be
 *                  used here, because the terminal may never have received it.
 */
public record Reversal(String pan, String reference) {}
