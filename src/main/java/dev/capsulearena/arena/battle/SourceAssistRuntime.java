package dev.capsulearena.arena.battle;

import java.util.*;
import java.util.function.ToIntFunction;

/**
 * Who assisted in a defeat, as the original battle server counts it (47DA90).
 * <ul>
 * <li>Each unit records the health every opponent took from it, apart for each unit of the opponent's
 * sortie list (510010 adds, 50FA50 selects the list position).</li>
 * <li>When it is destroyed, the seats are read in order. The first one whose current unit took more than
 * half of the maximum health is the candidate (50F0B0 with the constant 0.5, 510030). A candidate who
 * also destroyed the unit earns no assist (47DBB3).</li>
 * <li>Afterwards only the first occupied seat's record is cleared, because the loop in 50F2C0 stops at
 * the first record that reports success and 50FAA0 always does. The other records last for the match.</li>
 * </ul>
 */
public final class SourceAssistRuntime {
    private record Source(UUID attacker, int bank) {}
    private final Map<UUID, Map<Source, Float>> taken = new HashMap<>();
    private final Map<UUID, Integer> assists = new HashMap<>();

    public void damaged(UUID victim, UUID attacker, int bank, float healthLost) {
        if (healthLost > 0) taken.computeIfAbsent(victim, v -> new HashMap<>()).merge(new Source(attacker, bank), healthLost, Float::sum);
    }

    /** @return the pilot credited with the assist, or null */
    public UUID defeated(UUID victim, UUID killer, float maximumHealth, List<UUID> seats, ToIntFunction<UUID> bank) {
        var records = taken.getOrDefault(victim, Map.of());
        UUID candidate = null;
        for (var seat : seats)
            if (records.getOrDefault(new Source(seat, bank.applyAsInt(seat)), 0f) > maximumHealth * .5f) { candidate = seat; break; }
        if (!seats.isEmpty() && !records.isEmpty()) records.keySet().removeIf(s -> s.attacker().equals(seats.getFirst()));
        if (candidate == null || candidate.equals(killer)) return null;
        assists.merge(candidate, 1, Integer::sum);
        return candidate;
    }

    public int assists(UUID pilot) { return assists.getOrDefault(pilot, 0); }
    public void clear() { taken.clear(); assists.clear(); }
}
