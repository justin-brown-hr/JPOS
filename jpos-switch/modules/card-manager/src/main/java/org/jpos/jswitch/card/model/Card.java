package org.jpos.jswitch.card.model;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Card entity - represents a payment card in the JCard-like card manager.
 *
 * In a real JCard deployment this would be a JPA @Entity mapped to
 * the card management database. Simplified here for clarity.
 */
public class Card {

    public enum Status {
        ACTIVE,
        BLOCKED,
        EXPIRED,
        LOST,
        STOLEN,
        CLOSED
    }

    private String pan;           // Primary Account Number (stored encrypted in prod)
    private String maskedPan;     // e.g. 411111******1111
    private String expiryDate;    // YYMM format
    private String cvv2;          // Card Verification Value (hashed in prod)
    private String pinOffset;     // PIN offset or encrypted PIN block
    private Status status;
    private String accountId;     // Link to account
    private String cardholderName;
    private int    pinTriesLeft;  // Typically 3
    private LocalDate issueDate;
    private String productCode;   // e.g. VISA_CLASSIC, MC_GOLD

    // ── Constructors ────────────────────────────────────────────────────────

    public Card() {
        this.pinTriesLeft = 3;
        this.status = Status.ACTIVE;
    }

    // ── Business Logic ──────────────────────────────────────────────────────

    public boolean isExpired() {
        if (expiryDate == null || expiryDate.length() != 4) return true;
        try {
            int yy = Integer.parseInt(expiryDate.substring(0, 2));
            int mm = Integer.parseInt(expiryDate.substring(2, 4));
            YearMonth expiry = YearMonth.of(2000 + yy, mm);
            return YearMonth.now().isAfter(expiry);
        } catch (NumberFormatException e) {
            return true;
        }
    }

    public boolean isUsable() {
        return status == Status.ACTIVE && !isExpired() && pinTriesLeft > 0;
    }

    public void decrementPinTries() {
        if (pinTriesLeft > 0) {
            pinTriesLeft--;
        }
        if (pinTriesLeft == 0) {
            this.status = Status.BLOCKED;
        }
    }

    public void resetPinTries() {
        this.pinTriesLeft = 3;
    }

    // ── Getters & Setters ───────────────────────────────────────────────────

    public String getPan()                    { return pan; }
    public void   setPan(String pan)          { this.pan = pan; }

    public String getMaskedPan()              { return maskedPan; }
    public void   setMaskedPan(String m)      { this.maskedPan = m; }

    public String getExpiryDate()             { return expiryDate; }
    public void   setExpiryDate(String e)     { this.expiryDate = e; }

    public String getCvv2()                   { return cvv2; }
    public void   setCvv2(String cvv2)        { this.cvv2 = cvv2; }

    public String getPinOffset()              { return pinOffset; }
    public void   setPinOffset(String p)      { this.pinOffset = p; }

    public Status getStatus()                 { return status; }
    public void   setStatus(Status status)    { this.status = status; }

    public String getAccountId()              { return accountId; }
    public void   setAccountId(String a)      { this.accountId = a; }

    public String getCardholderName()         { return cardholderName; }
    public void   setCardholderName(String n) { this.cardholderName = n; }

    public int    getPinTriesLeft()           { return pinTriesLeft; }
    public void   setPinTriesLeft(int t)      { this.pinTriesLeft = t; }

    public LocalDate getIssueDate()           { return issueDate; }
    public void      setIssueDate(LocalDate d){ this.issueDate = d; }

    public String getProductCode()            { return productCode; }
    public void   setProductCode(String p)    { this.productCode = p; }

    @Override
    public String toString() {
        return "Card{pan=" + maskedPan + ", status=" + status +
               ", expiry=" + expiryDate + ", pinTriesLeft=" + pinTriesLeft + "}";
    }
}
