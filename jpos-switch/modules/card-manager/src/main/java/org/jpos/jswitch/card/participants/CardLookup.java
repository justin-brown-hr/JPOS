package org.jpos.jswitch.card.participants;

import org.jpos.core.Configurable;
import org.jpos.core.Configuration;
import org.jpos.core.ConfigurationException;
import org.jpos.iso.ISOMsg;
import org.jpos.jswitch.card.model.Card;
import org.jpos.jswitch.card.service.CardService;
import org.jpos.jswitch.common.SwitchConstants;
import org.jpos.transaction.Context;
import org.jpos.transaction.TransactionParticipant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.util.Optional;

/**
 * PARTICIPANT 2 - CardLookup
 *
 * Looks up the card record from the card management database (JCard).
 * Populates CTX_CARD in the transaction context.
 *
 * If the card is not found or is not usable, the transaction is declined.
 */
public class CardLookup implements TransactionParticipant, Configurable {

    private static final Logger log = LoggerFactory.getLogger(CardLookup.class);

    private final CardService cardService = new CardService();
    private Configuration cfg;
    private long timeout;

    @Override
    public int prepare(long id, Serializable context) {
        Context ctx = (Context) context;

        try {
            ISOMsg request = (ISOMsg) ctx.get(SwitchConstants.CTX_REQUEST);
            String pan = request.getString(SwitchConstants.F_PAN);

            Optional<Card> cardOpt = cardService.findByPan(pan);

            if (cardOpt.isEmpty()) {
                log.warn("[{}] Card not found - declining", id);
                setDeclineResponse(ctx, request, SwitchConstants.RC_INVALID_CARD);
                return ABORTED | NO_JOIN;
            }

            Card card = cardOpt.get();

            if (card.isExpired()) {
                log.warn("[{}] Card expired: {}", id, card.getMaskedPan());
                setDeclineResponse(ctx, request, SwitchConstants.RC_EXPIRED_CARD);
                return ABORTED | NO_JOIN;
            }

            if (!card.isUsable()) {
                log.warn("[{}] Card not usable - status: {}", id, card.getStatus());
                setDeclineResponse(ctx, request, SwitchConstants.RC_DO_NOT_HONOR);
                return ABORTED | NO_JOIN;
            }

            // Validate expiry date from request matches card record
            if (request.hasField(SwitchConstants.F_EXP_DATE)) {
                String requestedExpiry = request.getString(SwitchConstants.F_EXP_DATE);
                if (!requestedExpiry.equals(card.getExpiryDate())) {
                    log.warn("[{}] Expiry date mismatch for card: {}", id, card.getMaskedPan());
                    setDeclineResponse(ctx, request, SwitchConstants.RC_EXPIRED_CARD);
                    return ABORTED | NO_JOIN;
                }
            }

            // Store card in context for downstream participants
            ctx.put(SwitchConstants.CTX_CARD, card);
            log.info("[{}] Card found and valid: {}", id, card.getMaskedPan());

            return PREPARED;

        } catch (Exception e) {
            log.error("[{}] CardLookup failed: {}", id, e.getMessage(), e);
            return ABORTED | NO_JOIN;
        }
    }

    @Override
    public void commit(long id, Serializable context) {
        log.debug("[{}] CardLookup committed", id);
    }

    @Override
    public void abort(long id, Serializable context) {
        log.debug("[{}] CardLookup aborted", id);
    }

    private void setDeclineResponse(Context ctx, ISOMsg request, String responseCode) {
        try {
            ISOMsg response = (ISOMsg) request.clone();
            response.setResponseMTI();
            response.set(SwitchConstants.F_RESPONSE_CODE, responseCode);
            ctx.put(SwitchConstants.CTX_RESPONSE, response);
        } catch (Exception e) {
            log.error("Failed to build decline response", e);
        }
    }

    @Override
    public void setConfiguration(Configuration cfg) throws ConfigurationException {
        this.cfg = cfg;
        this.timeout = cfg.getLong("timeout", 5000L);
    }
}
