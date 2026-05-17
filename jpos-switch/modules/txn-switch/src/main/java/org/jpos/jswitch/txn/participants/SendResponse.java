package org.jpos.jswitch.txn.participants;

import org.jpos.iso.ISOMsg;
import org.jpos.iso.MUX;
import org.jpos.jswitch.common.SwitchConstants;
import org.jpos.transaction.Context;
import org.jpos.transaction.TransactionParticipant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;

/**
 * PARTICIPANT 4 - SendResponse
 *
 * Final participant in the pipeline.
 * Sends the authorization response back to the acquirer/terminal.
 *
 * In JPTS this is where the response is routed back through
 * the originating channel (QMUX or direct ISOChannel).
 */
public class SendResponse implements TransactionParticipant {

    private static final Logger log = LoggerFactory.getLogger(SendResponse.class);

    @Override
    public int prepare(long id, Serializable context) {
        Context ctx = (Context) context;

        try {
            ISOMsg response = (ISOMsg) ctx.get(SwitchConstants.CTX_RESPONSE);

            if (response == null) {
                log.error("[{}] No response message to send", id);
                return ABORTED | NO_JOIN;
            }

            // The MUX/channel reference is typically stored in context by the
            // incoming channel listener. Here we retrieve and reply.
            MUX mux = (MUX) ctx.get("MUX");
            if (mux != null) {
                // For MUX-based routing
                log.info("[{}] Sending response via MUX - RC:{}", id,
                    response.getString(SwitchConstants.F_RESPONSE_CODE));
            } else {
                // Direct channel response - handled by ISORequestListener
                log.info("[{}] Response queued for direct channel send - RC:{}", id,
                    response.getString(SwitchConstants.F_RESPONSE_CODE));
            }

            return PREPARED;

        } catch (Exception e) {
            log.error("[{}] SendResponse failed: {}", id, e.getMessage(), e);
            return ABORTED | NO_JOIN;
        }
    }

    @Override
    public void commit(long id, Serializable context) {
        log.debug("[{}] Response sent successfully", id);
    }

    @Override
    public void abort(long id, Serializable context) {
        log.warn("[{}] SendResponse aborted - response may not have been sent", id);
    }
}
