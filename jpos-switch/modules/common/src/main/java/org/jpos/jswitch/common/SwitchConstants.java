package org.jpos.jswitch.common;

/**
 * Shared constants used across the switch modules.
 * Covers ISO 8583 field references, response codes, and context keys.
 */
public final class SwitchConstants {

    private SwitchConstants() {}

    // ── ISO 8583 Field Numbers ──────────────────────────────────────────────
    public static final int F_PAN              = 2;
    public static final int F_PROC_CODE        = 3;
    public static final int F_AMOUNT           = 4;
    public static final int F_TRANSMISSION_DT  = 7;
    public static final int F_STAN             = 11;
    public static final int F_LOCAL_TIME       = 12;
    public static final int F_LOCAL_DATE       = 13;
    public static final int F_EXP_DATE         = 14;
    public static final int F_SETTLEMENT_DATE  = 15;
    public static final int F_MCC              = 18;
    public static final int F_COUNTRY_CODE     = 19;
    public static final int F_PAN_ENTRY_MODE   = 22;
    public static final int F_NII              = 24;
    public static final int F_POS_CONDITION    = 25;
    public static final int F_ACQ_INST_ID      = 32;
    public static final int F_TRACK2           = 35;
    public static final int F_RRN              = 37;
    public static final int F_AUTH_ID          = 38;
    public static final int F_RESPONSE_CODE    = 39;
    public static final int F_TERMINAL_ID      = 41;
    public static final int F_MERCHANT_ID      = 42;
    public static final int F_ADDITIONAL_DATA  = 48;
    public static final int F_CURRENCY_CODE    = 49;
    public static final int F_PIN_DATA         = 52;
    public static final int F_SECURITY_INFO    = 53;
    public static final int F_ADDITIONAL_AMTS  = 54;
    public static final int F_ICC_DATA         = 55;
    public static final int F_ISS_INST_ID      = 100;
    public static final int F_AUTH_AGENT_ID    = 123;

    // ── Response Codes ──────────────────────────────────────────────────────
    public static final String RC_APPROVED          = "00";
    public static final String RC_REFER_TO_ISSUER   = "01";
    public static final String RC_INVALID_MERCHANT  = "03";
    public static final String RC_PICKUP_CARD       = "04";
    public static final String RC_DO_NOT_HONOR      = "05";
    public static final String RC_INVALID_TXN       = "12";
    public static final String RC_INVALID_AMOUNT    = "13";
    public static final String RC_INVALID_CARD      = "14";
    public static final String RC_NOT_SUFFICIENT    = "51";
    public static final String RC_EXPIRED_CARD      = "54";
    public static final String RC_INCORRECT_PIN     = "55";
    public static final String RC_SYSTEM_ERROR      = "96";

    // ── TransactionManager Context Keys ────────────────────────────────────
    public static final String CTX_REQUEST          = "REQUEST";
    public static final String CTX_RESPONSE         = "RESPONSE";
    public static final String CTX_CARD             = "CARD";
    public static final String CTX_ACCOUNT          = "ACCOUNT";
    public static final String CTX_ROUTING_INFO     = "ROUTING_INFO";
    public static final String CTX_HSM_RESULT       = "HSM_RESULT";
    public static final String CTX_ORIGINAL_TXN     = "ORIGINAL_TXN";

    // ── Processing Codes ────────────────────────────────────────────────────
    public static final String PC_PURCHASE          = "000000";
    public static final String PC_CASH_ADVANCE      = "010000";
    public static final String PC_REFUND            = "200000";
    public static final String PC_BALANCE_INQUIRY   = "310000";
    public static final String PC_TRANSFER          = "400000";
}
