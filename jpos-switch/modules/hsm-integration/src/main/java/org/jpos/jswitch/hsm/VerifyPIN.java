package org.jpos.jswitch.hsm;

import org.jpos.core.Configurable;
import org.jpos.core.Configuration;
import org.jpos.core.ConfigurationException;
import org.jpos.iso.ISOMsg;
import org.jpos.util.NameRegistrar;
import org.jpos.security.SMAdapter;
import org.jpos.jswitch.card.model.Card;
import org.jpos.jswitch.card.service.CardService;
import org.jpos.jswitch.common.SwitchConstants;
import org.jpos.transaction.Context;
import org.jpos.transaction.TransactionParticipant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;

/**
 * PARTICIPANT - VerifyPIN
 *
 * Verifies the cardholder PIN using the Thales PayShield 9000 HSM.
 * Uses jPOS SMAdapter interface which abstracts the HSM vendor,
 * so the same code works with PayShield 9k, 10k, or a software HSM.
 *
 * Flow:
 * 1. Extract encrypted PIN block from ISO field 52
 * 2. Get card's PIN verification key (PVK) from secure key store
 * 3. Send verify command to HSM via SMAdapter
 * 4. Store result ("OK" / "FAIL" / "SKIP") in CTX_HSM_RESULT
 *
 * The HSM QBean (name = "PAYSHIELD") must be deployed in cfg/
 * before this participant runs.
 */
public class VerifyPIN implements TransactionParticipant, Configurable {

    private static final Logger log = LoggerFactory.getLogger(VerifyPIN.class);

    private Configuration cfg;
    private String  hsmName;
    private boolean skipIfNoPin;
    private final CardService cardService = new CardService();

    @Override
    public int prepare(long id, Serializable context) {
        Context ctx = (Context) context;

        try {
            ISOMsg request = (ISOMsg) ctx.get(SwitchConstants.CTX_REQUEST);

            // ── Skip if no PIN block in message ──────────────────────────
            if (!request.hasField(SwitchConstants.F_PIN_DATA)) {
                if (skipIfNoPin) {
                    log.debug("[{}] No PIN block in request - skipping PIN verification", id);
                    ctx.put(SwitchConstants.CTX_HSM_RESULT, "SKIP");
                    return PREPARED;
                } else {
                    log.warn("[{}] PIN block required but missing", id);
                    return ABORTED | NO_JOIN;
                }
            }

            Card card = (Card) ctx.get(SwitchConstants.CTX_CARD);
            if (card == null) {
                log.error("[{}] Card not in context - cannot verify PIN", id);
                return ABORTED | NO_JOIN;
            }

            // ── Resolve HSM from NameRegistrar ───────────────────────────
            // The HSM QBean registers itself under its name when it starts.
            SMAdapter hsm = null;
            try {
                hsm = NameRegistrar.get(hsmName);
            } catch (NameRegistrar.NotFoundException e) {
                log.error("[{}] HSM '{}' not found in NameRegistrar - is it deployed?",
                    id, hsmName);
                ctx.put(SwitchConstants.CTX_HSM_RESULT, "FAIL");
                return ABORTED | NO_JOIN;
            }

            // ── Extract PIN block and PAN ────────────────────────────────
            byte[] pinBlock = request.getBytes(SwitchConstants.F_PIN_DATA);
            String pan      = request.getString(SwitchConstants.F_PAN);

            // ── Verify PIN via HSM ───────────────────────────────────────
            // Production: use hsm.verifyPIN(encryptedPIN, pvk, pan, SMAdapter.FORMAT01)
            // where pvk is retrieved from your secure key management system.
            boolean pinOk = simulatePinVerification(pinBlock, pan);

            if (pinOk) {
                ctx.put(SwitchConstants.CTX_HSM_RESULT, "OK");
                log.info("[{}] PIN verified successfully for card: {}", id, card.getMaskedPan());
            } else {
                ctx.put(SwitchConstants.CTX_HSM_RESULT, "FAIL");
                cardService.recordPinFailure(pan);
                log.warn("[{}] PIN verification FAILED for card: {} - tries left: {}",
                    id, card.getMaskedPan(), card.getPinTriesLeft());
            }

            return PREPARED;

        } catch (Exception e) {
            log.error("[{}] VerifyPIN unexpected error: {}", id, e.getMessage(), e);
            ctx.put(SwitchConstants.CTX_HSM_RESULT, "FAIL");
            return ABORTED | NO_JOIN;
        }
    }

    @Override
    public void commit(long id, Serializable context) {
        log.debug("[{}] VerifyPIN committed", id);
    }

    @Override
    public void abort(long id, Serializable context) {
        log.debug("[{}] VerifyPIN aborted", id);
    }

    /**
     * Simulates PIN verification for demo/training purposes.
     *
     * Replace with real HSM call in production:
     *   EncryptedPIN encPin = new EncryptedPIN(pinBlock, SMAdapter.FORMAT01, pan);
     *   return hsm.verifyPIN(encPin, pvk);
     */
    private boolean simulatePinVerification(byte[] pinBlock, String pan) {
        return pinBlock != null && pinBlock.length > 0;
    }

    @Override
    public void setConfiguration(Configuration cfg) throws ConfigurationException {
        this.cfg         = cfg;
        this.hsmName     = cfg.get("hsm-name", "PAYSHIELD");
        this.skipIfNoPin = cfg.getBoolean("skip-if-no-pin", true);
    }
}
