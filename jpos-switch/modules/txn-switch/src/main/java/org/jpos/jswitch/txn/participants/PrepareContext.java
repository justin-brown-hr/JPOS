package org.jpos.jswitch.txn.participants;

import org.jpos.core.Configurable;
import org.jpos.core.Configuration;
import org.jpos.core.ConfigurationException;
import org.jpos.iso.ISOMsg;
import org.jpos.jswitch.common.SwitchConstants;
import org.jpos.transaction.Context;
import org.jpos.transaction.TransactionParticipant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;

/**
 * PARTICIPANT 1 - PrepareContext
 *
 * First participant in the transaction pipeline.
 * Validates the incoming ISO message and populates the context
 * with key fields needed by downstream participants.
 *
 * Equivalent to the initial validation stage in JPTS.
 */
public class PrepareContext implements TransactionParticipant, Configurable {

    private static final Logger log = LoggerFactory.getLogger(PrepareContext.class);
    private Configuration cfg;

    @Override
    public int prepare(long id, Serializable context) {
        Context ctx = (Context) context;

        try {
            ISOMsg request = (ISOMsg) ctx.get(SwitchConstants.CTX_REQUEST);

            if (request == null) {
                log.error("[{}] No request message in context", id);
                ctx.put(SwitchConstants.CTX_RESPONSE, buildErrorResponse(null, SwitchConstants.RC_SYSTEM_ERROR));
                return ABORTED | NO_JOIN;
            }

            // Validate mandatory fields
            if (!request.hasField(SwitchConstants.F_PAN)) {
                log.warn("[{}] Missing PAN in request", id);
                ctx.put(SwitchConstants.CTX_RESPONSE, buildErrorResponse(request, SwitchConstants.RC_INVALID_CARD));
                return ABORTED | NO_JOIN;
            }

            if (!request.hasField(SwitchConstants.F_PROC_CODE)) {
                log.warn("[{}] Missing processing code", id);
                ctx.put(SwitchConstants.CTX_RESPONSE, buildErrorResponse(request, SwitchConstants.RC_INVALID_TXN));
                return ABORTED | NO_JOIN;
            }

            if (!request.hasField(SwitchConstants.F_AMOUNT)) {
                log.warn("[{}] Missing amount", id);
                ctx.put(SwitchConstants.CTX_RESPONSE, buildErrorResponse(request, SwitchConstants.RC_INVALID_AMOUNT));
                return ABORTED | NO_JOIN;
            }

            log.info("[{}] Context prepared - MTI:{} PAN:{}****{} PROC:{}",
                id,
                request.getMTI(),
                request.getString(SwitchConstants.F_PAN).substring(0, 6),
                request.getString(SwitchConstants.F_PAN).substring(request.getString(SwitchConstants.F_PAN).length() - 4),
                request.getString(SwitchConstants.F_PROC_CODE)
            );

            return PREPARED;

        } catch (Exception e) {
            log.error("[{}] PrepareContext failed: {}", id, e.getMessage(), e);
            return ABORTED | NO_JOIN;
        }
    }

    @Override
    public void commit(long id, Serializable context) {
        // Nothing to commit for this participant
    }

    @Override
    public void abort(long id, Serializable context) {
        log.debug("[{}] PrepareContext aborted", id);
    }

    private ISOMsg buildErrorResponse(ISOMsg request, String responseCode) {
        try {
            ISOMsg response = request != null ? (ISOMsg) request.clone() : new ISOMsg();
            if (request != null) {
                response.setResponseMTI();
            }
            response.set(SwitchConstants.F_RESPONSE_CODE, responseCode);
            return response;
        } catch (Exception e) {
            log.error("Failed to build error response", e);
            return null;
        }
    }

    @Override
    public void setConfiguration(Configuration cfg) throws ConfigurationException {
        this.cfg = cfg;
    }
}
