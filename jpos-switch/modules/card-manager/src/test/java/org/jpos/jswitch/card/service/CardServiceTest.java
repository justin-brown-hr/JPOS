package org.jpos.jswitch.card.service;

import org.jpos.jswitch.card.model.Card;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for CardService.
 * Verifies card lookup, blocking, PIN failure tracking, and sample data.
 */
class CardServiceTest {

    private CardService cardService;

    @BeforeEach
    void setUp() {
        cardService = new CardService();
    }

    // ── Sample card lookup ───────────────────────────────────────────────────

    @Test
    void findByPan_activeCard_returnsCard() {
        Optional<Card> result = cardService.findByPan("4111111111111111");
        assertTrue(result.isPresent());
        assertEquals(Card.Status.ACTIVE, result.get().getStatus());
        assertEquals("JOHN DOE", result.get().getCardholderName());
    }

    @Test
    void findByPan_unknownPan_returnsEmpty() {
        Optional<Card> result = cardService.findByPan("9999999999999999");
        assertFalse(result.isPresent());
    }

    @Test
    void findByPan_blockedCard_returnsBlockedStatus() {
        Optional<Card> result = cardService.findByPan("4111111111111234");
        assertTrue(result.isPresent());
        assertEquals(Card.Status.BLOCKED, result.get().getStatus());
    }

    @Test
    void findByPan_expiredCard_isExpired() {
        Optional<Card> result = cardService.findByPan("4111111111119999");
        assertTrue(result.isPresent());
        assertTrue(result.get().isExpired());
    }

    // ── Card lifecycle ───────────────────────────────────────────────────────

    @Test
    void issueCard_newCard_isActiveAndStored() {
        Card card = cardService.issueCard(
            "4000000000000001", "2912", "ACC-TEST", "TEST USER", "VISA_DEBIT");
        assertNotNull(card);
        assertEquals(Card.Status.ACTIVE, card.getStatus());
        assertEquals(3, card.getPinTriesLeft());

        Optional<Card> found = cardService.findByPan("4000000000000001");
        assertTrue(found.isPresent());
    }

    @Test
    void blockCard_activeCard_becomesBlocked() {
        boolean result = cardService.blockCard("4111111111111111", Card.Status.LOST);
        assertTrue(result);
        assertEquals(Card.Status.LOST,
            cardService.findByPan("4111111111111111").get().getStatus());
    }

    @Test
    void unblockCard_blockedCard_becomesActive() {
        cardService.blockCard("5500005555555559", Card.Status.BLOCKED);
        boolean result = cardService.unblockCard("5500005555555559");
        assertTrue(result);
        assertEquals(Card.Status.ACTIVE,
            cardService.findByPan("5500005555555559").get().getStatus());
    }

    @Test
    void unblockCard_expiredCard_returnsFalse() {
        boolean result = cardService.unblockCard("4111111111119999");
        assertFalse(result);
    }

    // ── PIN management ───────────────────────────────────────────────────────

    @Test
    void recordPinFailure_threeFailures_blocksCard() {
        String pan = "4111111111111111";
        cardService.recordPinFailure(pan);
        cardService.recordPinFailure(pan);
        cardService.recordPinFailure(pan);

        Card card = cardService.findByPan(pan).get();
        assertEquals(Card.Status.BLOCKED, card.getStatus());
        assertEquals(0, card.getPinTriesLeft());
    }

    @Test
    void recordPinFailure_oneFailure_decrementsTries() {
        String pan = "5500005555555559";
        cardService.recordPinFailure(pan);
        assertEquals(2, cardService.findByPan(pan).get().getPinTriesLeft());
    }

    @Test
    void updatePinOffset_validCard_updatesAndResetsTries() {
        String pan = "4111111111111111";
        cardService.recordPinFailure(pan); // reduce tries to 2
        boolean result = cardService.updatePinOffset(pan, "NEWOFFSET");
        assertTrue(result);
        Card card = cardService.findByPan(pan).get();
        assertEquals("NEWOFFSET", card.getPinOffset());
        assertEquals(3, card.getPinTriesLeft()); // reset after PIN change
    }
}
