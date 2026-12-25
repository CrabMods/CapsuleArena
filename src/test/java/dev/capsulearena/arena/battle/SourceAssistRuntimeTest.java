package dev.capsulearena.arena.battle;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class SourceAssistRuntimeTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), VICTIM = new UUID(0, 9);
    private static final List<UUID> SEATS = List.of(A, B, C);
    private final SourceAssistRuntime assists = new SourceAssistRuntime();
    private void hit(UUID attacker, float amount) { assists.damaged(VICTIM, attacker, 0, amount); }
    private UUID defeat(UUID killer) { return assists.defeated(VICTIM, killer, 100, SEATS, p -> 0); }

    @Test void needsMoreThanHalfOfTheHealth() {
        hit(A, 50); hit(B, 50);
        assertNull(defeat(B));
        hit(A, 30); hit(A, 20.5f);
        assertEquals(A, defeat(B));
        assertEquals(1, assists.assists(A));
        assertEquals(0, assists.assists(B));
    }
    @Test void theKillerEarnsNoAssist() {
        hit(A, 80);
        assertNull(defeat(A));
        assertEquals(0, assists.assists(A));
    }
    @Test void aDefeatByABotStillCreditsTheOtherPilot() {
        hit(B, 60);
        assertEquals(B, defeat(null));
    }
    @Test void onlyTheFirstSeatStartsAgainAfterADefeat() {
        hit(A, 60); hit(C, 60);
        assertEquals(A, defeat(B));
        assertEquals(C, defeat(B));
        assertEquals(C, defeat(B));
    }
    @Test void countsTheCurrentUnitOfTheSortieList() {
        assists.damaged(VICTIM, A, 0, 60);
        assertNull(assists.defeated(VICTIM, B, 100, List.of(C, A, B), p -> 1));
        assertEquals(A, assists.defeated(VICTIM, B, 100, List.of(C, A, B), p -> 0));
    }
    @Test void clearsBetweenRounds() {
        hit(B, 60); defeat(A); assists.clear();
        assertNull(defeat(A));
        assertEquals(0, assists.assists(B));
    }
}
