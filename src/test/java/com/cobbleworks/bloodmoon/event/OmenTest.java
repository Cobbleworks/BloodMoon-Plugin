package com.cobbleworks.bloodmoon.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OmenTest {

    @Test
    void theAnnouncedEnemyAlwaysComesAndNobodyComesTwice() {
        Random random = new Random(7);
        Set<EnemyKind> seen = new HashSet<>();
        for (int night = 0; night < 200; night++) {
            for (Omen omen : Omen.values()) {
                List<EnemyKind> lineUp = Omen.lineUp(List.of(EnemyKind.values()), omen.herald(), 4, random);
                assertTrue(lineUp.contains(omen.herald()));
                assertEquals(4, Set.copyOf(lineUp).size());
                seen.addAll(lineUp);
            }
        }
        assertEquals(EnemyKind.values().length, seen.size());
    }

    @Test
    void disabledEnemiesStayAway() {
        List<EnemyKind> available = List.of(EnemyKind.CLOWN, EnemyKind.GHOST);
        List<EnemyKind> lineUp = Omen.lineUp(available, EnemyKind.WITCH, 4, new Random(1));
        assertEquals(Set.copyOf(available), Set.copyOf(lineUp));
    }
}
