package com.cobbleworks.bloodmoon.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LooksTest {

    /** Displays cost every client in sight, so one enemy may not wear more than this. */
    private static final int MOST_PIECES = 60;

    /** Names of all blocks, read without starting the registries a running server would provide. */
    private static final Set<String> BLOCKS = blockNames();

    private static Set<String> blockNames() {
        try {
            Class<?> types = Class.forName("org.bukkit.block.BlockType", false, LooksTest.class.getClassLoader());
            return Arrays.stream(types.getFields()).map(Field::getName).collect(Collectors.toSet());
        } catch (ClassNotFoundException missing) {
            throw new IllegalStateException(missing);
        }
    }

    private static Skeleton.State state(Stance stance, float yaw) {
        return new Skeleton.State(stance, yaw, yaw, 0.0F, 0.0F, 0.0F, false);
    }

    @ParameterizedTest
    @EnumSource(EnemyKind.class)
    void everyEnemyWearsAddOnsThatStayCloseInEveryStance(EnemyKind kind) {
        for (List<Piece> look : List.of(Looks.of(kind), Looks.variant(kind))) {
            assertFalse(look.isEmpty());
            look.forEach(piece -> assertTrue(BLOCKS.contains(piece.block().name()), kind + " " + piece));
            assertTrue(look.size() <= MOST_PIECES, kind + " wears " + look.size());
            for (Stance stance : Stance.values()) {
                var joints = Skeleton.pose(state(stance, 30.0F));
                for (Piece piece : look) {
                    Vector3f centre = Skeleton.centre(joints.get(piece.bone()), piece);
                    assertTrue(centre.isFinite() && centre.length() < 4.5F, kind + " " + stance + " " + piece);
                }
            }
        }
    }

    @Test
    void headPiecesFollowTheDirectionTheBodyFaces() {
        Piece nose = Piece.of(Bone.HEAD, org.bukkit.Material.STONE, 0, 4, 5, 1, 1, 1);
        // Yaw 0 looks along +Z, yaw 90 along -X.
        Vector3f south = Skeleton.centre(Skeleton.pose(state(Stance.IDLE, 0.0F)).get(Bone.HEAD), nose);
        Vector3f west = Skeleton.centre(Skeleton.pose(state(Stance.IDLE, 90.0F)).get(Bone.HEAD), nose);
        assertTrue(south.z > 0.25F && Math.abs(south.x) < 0.01F, south.toString());
        assertTrue(west.x < -0.25F && Math.abs(west.z) < 0.01F, west.toString());
        assertEquals(28.0F * Skeleton.PIXEL, south.y, 0.001F);
    }

    @Test
    void raisedArmPutsTheHandAboveTheHead() {
        Piece hand = Piece.of(Bone.RIGHT_ARM, org.bukkit.Material.STONE, 0, -10, 0, 1, 1, 1);
        float idle = Skeleton.centre(Skeleton.pose(state(Stance.IDLE, 0.0F)).get(Bone.RIGHT_ARM), hand).y;
        float raised = Skeleton.centre(Skeleton.pose(state(Stance.THROW, 0.0F)).get(Bone.RIGHT_ARM), hand).y;
        assertTrue(idle < 0.8F && raised > 1.8F, idle + " " + raised);
    }

    @Test
    void lyingEnemiesAreFlat() {
        Piece hat = Piece.of(Bone.HEAD, org.bukkit.Material.STONE, 0, 8, 0, 1, 1, 1);
        assertTrue(Skeleton.centre(Skeleton.pose(state(Stance.PRONE, 0.0F)).get(Bone.HEAD), hat).y < 0.9F);
        assertTrue(Skeleton.centre(Skeleton.pose(state(Stance.LIE, 0.0F)).get(Bone.HEAD), hat).y < 0.5F);
    }

    @Test
    void theBarShowsLifeUntilThereIsNone() {
        assertEquals("§7[§c■■■■■■■■■■§7]", Rig.segments(1.0D));
        assertEquals("§7[§c■§7□□□□□□□□□]", Rig.segments(0.01D));
        assertEquals("§7[§c§7□□□□□□□□□□]", Rig.segments(0.0D));
        assertEquals(Rig.segments(1.0D), Rig.segments(1.4D));
    }
}
