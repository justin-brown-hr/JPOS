package org.jpos.jswitch.card.service;

import org.jpos.jswitch.card.model.Card;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CardService - JCard-like card management service.
 *
 * Handles the full card lifecycle:
 *   - Issue / close cards
 *   - Block / unblock (lost, stolen, fraud)
 *   - PIN offset storage after HSM-driven PIN change
 *   - PIN failure tracking with auto-block after 3 failures
 *
 * Storage: thread-safe in-memory ConcurrentHashMap for demo/training.
 * In production replace with a JPA repository backed by PostgreSQL/Oracle,
 * with PAN stored as a token or encrypted value (PCI DSS requirement).
 *
 * Pre-loaded with sample cards so the switch runs end-to-end out of the box.
 */
public class CardService {

    private static final Logger log = LoggerFactory.getLogger(CardService.class);

    // Thread-safe card store: PAN → Card
    private final Map<String, Card> store = new ConcurrentHashMap<>();

    public CardService() {
        loadSampleCards();
    }

    // ── Card Lookup ──────────────────────────────────────────────────────────

    /**
     * Look up a card by PAN.
     * In production: query by tokenized/encrypted PAN index.
     */
    public Optional<Card> findByPan(String pan) {
        if (pan == null || pan.isBlank()) return Optional.empty();
        Card card = store.get(pan.trim());
        if (card == null) {
            log.warn("Card not found: {}****{}", pan.substring(0, Math.min(6, pan.length())),
                pan.length() > 4 ? pan.substring(pan.length() - 4) : "");
        }
        return Optional.ofNullable(card);
    }

    // ── Card Lifecycle ───────────────────────────────────────────────────────

    /**
     * Issue a new card and add it to the store.
     */
    public Card issueCard(String pan, String expiryDate, String accountId,
                          String cardholderName, String productCode) {
        Card card = new Card();
        card.setPan(pan);
        card.setMaskedPan(maskPan(pan));
        card.setExpiryDate(expiryDate);
        card.setAccountId(accountId);
        card.setCardholderName(cardholderName);
        card.setProductCode(productCode);
        card.setStatus(Card.Status.ACTIVE);
        card.setIssueDate(LocalDate.now());

        store.put(pan, card);
        log.info("Card issued: {} account: {} product: {}",
            card.getMaskedPan(), accountId, productCode);
        return card;
    }

    /**
     * Block a card. Reason must be BLOCKED, LOST, STOLEN, or CLOSED.
     */
    public boolean blockCard(String pan, Card.Status reason) {
        return findByPan(pan).map(card -> {
            card.setStatus(reason);
            log.info("Card blocked: {} reason: {}", card.getMaskedPan(), reason);
            return true;
        }).orElse(false);
    }

    /**
     * Unblock a card and reset PIN tries.
     * Cannot unblock an expired or closed card.
     */
    public boolean unblockCard(String pan) {
        return findByPan(pan).map(card -> {
            if (card.isExpired()) {
                log.warn("Cannot unblock expired card: {}", card.getMaskedPan());
                return false;
            }
            if (card.getStatus() == Card.Status.CLOSED) {
                log.warn("Cannot unblock closed card: {}", card.getMaskedPan());
                return false;
            }
            card.setStatus(Card.Status.ACTIVE);
            card.resetPinTries();
            log.info("Card unblocked: {}", card.getMaskedPan());
            return true;
        }).orElse(false);
    }

    /**
     * Close a card permanently.
     */
    public boolean closeCard(String pan) {
        return findByPan(pan).map(card -> {
            card.setStatus(Card.Status.CLOSED);
            log.info("Card closed: {}", card.getMaskedPan());
            return true;
        }).orElse(false);
    }

    // ── PIN Management ───────────────────────────────────────────────────────

    /**
     * Store the new PIN offset after a PIN change.
     * The actual PIN derivation/encryption is done by the HSM (PayShield).
     * This method only persists the resulting offset/encrypted PIN block.
     */
    public boolean updatePinOffset(String pan, String newPinOffset) {
        return findByPan(pan).map(card -> {
            card.setPinOffset(newPinOffset);
            card.resetPinTries();
            log.info("PIN offset updated for: {}", card.getMaskedPan());
            return true;
        }).orElse(false);
    }

    /**
     * Record a failed PIN attempt.
     * Automatically blocks the card after 3 consecutive failures.
     */
    public void recordPinFailure(String pan) {
        findByPan(pan).ifPresent(card -> {
            card.decrementPinTries();
            if (card.getStatus() == Card.Status.BLOCKED) {
                log.warn("Card auto-blocked after PIN failures: {}", card.getMaskedPan());
            } else {
                log.warn("PIN failure for: {} - tries remaining: {}",
                    card.getMaskedPan(), card.getPinTriesLeft());
            }
        });
    }

    // ── Sample Data ──────────────────────────────────────────────────────────

    /**
     * Pre-load sample cards for demo and training sessions.
     * Covers: active card, blocked card, expired card.
     */
    private void loadSampleCards() {
        // Active VISA card - will be approved for amounts <= stand-in limit
        Card visa = new Card();
        visa.setPan("4111111111111111");
        visa.setMaskedPan("411111******1111");
        visa.setExpiryDate("2812");   // Dec 2028
        visa.setAccountId("ACC-001");
        visa.setCardholderName("JOHN DOE");
        visa.setProductCode("VISA_CLASSIC");
        visa.setStatus(Card.Status.ACTIVE);
        visa.setPinOffset("1234OFFSET");
        visa.setIssueDate(LocalDate.of(2024, 1, 1));
        store.put(visa.getPan(), visa);

        // Active Mastercard
        Card mc = new Card();
        mc.setPan("5500005555555559");
        mc.setMaskedPan("550000******5559");
        mc.setExpiryDate("2712");   // Dec 2027
        mc.setAccountId("ACC-002");
        mc.setCardholderName("JANE SMITH");
        mc.setProductCode("MC_GOLD");
        mc.setStatus(Card.Status.ACTIVE);
        mc.setPinOffset("5678OFFSET");
        mc.setIssueDate(LocalDate.of(2024, 3, 1));
        store.put(mc.getPan(), mc);

        // Blocked card - will be declined with DO_NOT_HONOR
        Card blocked = new Card();
        blocked.setPan("4111111111111234");
        blocked.setMaskedPan("411111******1234");
        blocked.setExpiryDate("2812");
        blocked.setAccountId("ACC-003");
        blocked.setCardholderName("BLOCKED USER");
        blocked.setProductCode("VISA_CLASSIC");
        blocked.setStatus(Card.Status.BLOCKED);
        blocked.setIssueDate(LocalDate.of(2024, 1, 1));
        store.put(blocked.getPan(), blocked);

        // Expired card - will be declined with EXPIRED_CARD
        Card expired = new Card();
        expired.setPan("4111111111119999");
        expired.setMaskedPan("411111******9999");
        expired.setExpiryDate("2201");   // Jan 2022 - expired
        expired.setAccountId("ACC-004");
        expired.setCardholderName("EXPIRED USER");
        expired.setProductCode("VISA_CLASSIC");
        expired.setStatus(Card.Status.ACTIVE);
        expired.setIssueDate(LocalDate.of(2020, 1, 1));
        store.put(expired.getPan(), expired);

        log.info("CardService initialized with {} sample cards", store.size());
    }

    // ── Utilities ────────────────────────────────────────────────────────────

    private String maskPan(String pan) {
        if (pan == null || pan.length() < 10) return pan;
        return pan.substring(0, 6)
            + "*".repeat(pan.length() - 10)
            + pan.substring(pan.length() - 4);
    }
}
