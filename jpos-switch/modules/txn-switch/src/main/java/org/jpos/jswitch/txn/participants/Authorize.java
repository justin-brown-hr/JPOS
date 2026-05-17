package org.jpos.jswitch.txn.participants;

import org.jpos.core.Configurable;
import org.jpos.core.Configuration;
import org.jpos.core.ConfigurationException;
import org.jpos.iso.ISOMsg;
import org.jpos.jswitch.card.model.Card;
import org.jpos.jswitch.common.SwitchConstants;
import org.jpos.transaction.Context;
import org.jpos.transaction.TransactionParticipant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.security.SecureRandom;

/**
 * PARTICIPANT 3 - Authorize
 *
 * Core authorization participant. Applies stand-in business rules:
 *   - Card status check  (from CTX_CARD populated by CardLookup)
 *   - PIN result check   (from CTX_HSM_RESULT populated by VerifyPIN)
 *   - Expiry check       (from Card model)
 *   - Amount limit check (stand-in limit, configurable)
 *
 * In a full JPTS deployment this participant would also forward
 * the request online to the issuer host when above stand-in limit.
 */
public class Authorize implements TransactionParticipant, Configurable {

    private static final Logger log = LoggerFactory.getLogger(Authorize.class);
    private static final SecureRandom RNG = new SecureRandom();

    private Configuration cfg;
    // Stand-in limit in minor currency units (e.g. cents). Default = $50.00
    private long standInLimit = 5000L;

    @Override
    public int prepare(long id, Serializable context) {
        Context ctx = (Context) context;

        try {
            ISOMsg request  = (ISOMsg) ctx.get(SwitchConstants.CTX_REQUEST);
            ISOMsg response = (ISOMsg) request.clone();
            response.setResponseMTI();

            String procCode = request.getString(SwitchConstants.F_PROC_CODE);
            long   amount   = Long.parseLong(request.getString(SwitchConstants.F_AMOUNT));

            String responseCode;

            // ── 1. Card status check ──────────────────────────────────────
            if (isCardBlocked(ctx)) {
                responseCode = SwitchConstants.RC_DO_NOT_HONOR;
                log.warn("[{}] Card blocked - declining", id);

            // ── 2. PIN result check ───────────────────────────────────────
            } else if (isPinFailed(ctx)) {
                responseCode = SwitchConstants.RC_INCORRECT_PIN;
                log.warn("[{}] PIN verification failed - declining", id);

            // ── 3. Expiry check ───────────────────────────────────────────
            } else if (isCardExpired(ctx)) {
                responseCode = SwitchConstants.RC_EXPIRED_CARD;
                log.warn("[{}] Card expired - declining", id);

            // ── 4. Stand-in amount limit ──────────────────────────────────
            } else if (amount > standInLimit) {
                // In a real switch: forward online to issuer host here
                responseCode = SwitchConstants.RC_REFER_TO_ISSUER;
                log.info("[{}] Amount {} exceeds stand-in limit {} - refer to issuer",
                    id, amount, standInLimit);

            // ── 5. Approve ────────────────────────────────────────────────
            } else {
                responseCode = SwitchConstants.RC_APPROVED;
                response.set(SwitchConstants.F_AUTH_ID, generateAuthCode());
                log.info("[{}] APPROVED - amount:{} proc:{}", id, amount, procCode);
            }

            response.set(SwitchConstants.F_RESPONSE_CODE, responseCode);
            ctx.put(SwitchConstants.CTX_RESPONSE, response);

            return PREPARED;

        } catch (Exception e) {
            log.error("[{}] Authorize failed: {}", id, e.getMessage(), e);
            return ABORTED | NO_JOIN;
        }
    }

    @Override
    public void commit(long id, Serializable context) {
        log.debug("[{}] Authorize committed", id);
    }

    @Override
    public void abort(long id, Serializable context) {
        // If funds were reserved upstream, trigger reversal here
        log.debug("[{}] Authorize aborted", id);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    /**
     * Check card status from the Card object placed in context by CardLookup.
     * Returns true if the card should be declined.
     */
    private boolean isCardBlocked(Context ctx) {
        Card card = (Card) ctx.get(SwitchConstants.CTX_CARD);
        if (card == null) return false;
        return card.getStatus() == Card.Status.BLOCKED
            || card.getStatus() == Card.Status.LOST
            || card.getStatus() == Card.Status.STOLEN
            || card.getStatus() == Card.Status.CLOSED;
    }

    /**
     * Check HSM PIN result placed in context by VerifyPIN.
     * "SKIP" means no PIN was present (e.g. CNP transaction) — not a failure.
     */
    private boolean isPinFailed(Context ctx) {
        Object result = ctx.get(SwitchConstants.CTX_HSM_RESULT);
        return "FAIL".equals(result);
    }

    /**
     * Check card expiry using the Card model's built-in isExpired() logic.
     */
    private boolean isCardExpired(Context ctx) {
        Card card = (Card) ctx.get(SwitchConstants.CTX_CARD);
        if (card == null) return false;
        return card.isExpired();
    }

    /**
     * Generate a 6-digit numeric authorization code using SecureRandom.
     */
    private String generateAuthCode() {
        return String.format("%06d", RNG.nextInt(1_000_000));
    }

    @Override
    public void setConfiguration(Configuration cfg) throws ConfigurationException {
        this.cfg          = cfg;
        this.standInLimit = cfg.getLong("stand-in-limit", 5000L);
        log.info("Authorize configured - stand-in limit: {} minor units", standInLimit);
    }
}
