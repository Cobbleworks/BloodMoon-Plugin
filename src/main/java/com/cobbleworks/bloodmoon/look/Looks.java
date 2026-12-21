package com.cobbleworks.bloodmoon.look;

import static com.cobbleworks.bloodmoon.look.Bone.*;
import static org.bukkit.Material.*;

import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import org.bukkit.Material;

/** Every enemy's 3D add-ons. Numbers are skin pixels around the bone; see {@link Piece}. */
public final class Looks {

    /** Tears off when the Vampire is wounded. */
    public static final String CAPE_HEM = "cape-hem";
    public static final String EYES = "eyes";
    public static final String HAT = "hat";
    public static final String CLAWS = "claws";
    public static final String LAMP_FLAME = "lamp-flame";
    public static final String CROW = "crow";
    public static final String POST = "post";
    public static final String SCYTHE = "scythe";
    public static final String HALO_RING = "halo-ring";

    private Looks() { }

    public static List<Piece> of(EnemyKind kind) {
        return switch (kind) {
            case VAMPIRE -> vampire();
            case CLOWN -> clown();
            case ZOMBIE -> zombie();
            case WITCH -> witch();
            case SCARECROW -> scarecrow();
            case GHOST -> ghost();
            case WEREWOLF -> werewolf();
        };
    }

    /** Model size compared with a player. */
    public static float scale(EnemyKind kind) {
        return kind == EnemyKind.WEREWOLF ? 1.12F : 1.0F;
    }

    /** Rare variants wear the same pieces in other colours. */
    public static List<Piece> variant(EnemyKind kind) {
        Map<Material, Material> dye = switch (kind) {
            case VAMPIRE -> Map.of(BLACK_WOOL, WHITE_WOOL, RED_CONCRETE, LIGHT_GRAY_WOOL, RED_WOOL, LIGHT_GRAY_WOOL);
            case CLOWN -> Map.of(PURPLE_CONCRETE, BLACK_CONCRETE, PURPLE_WOOL, GRAY_WOOL, PURPLE_CONCRETE_POWDER, BLACK_WOOL,
                RED_WOOL, BLACK_WOOL);
            case ZOMBIE -> Map.of(COARSE_DIRT, PACKED_ICE, MOSS_BLOCK, SNOW_BLOCK, DARK_OAK_PLANKS, STRIPPED_PALE_OAK_LOG);
            case WITCH -> Map.of(NETHER_BRICKS, WARPED_HYPHAE, RED_NETHER_BRICKS, WARPED_WART_BLOCK, GOLD_BLOCK, OXIDIZED_COPPER);
            case SCARECROW -> Map.of(HAY_BLOCK, CHARCOAL_STRAW, YELLOW_TERRACOTTA, BLACK_TERRACOTTA, BLACK_WOOL, WHITE_WOOL);
            case GHOST -> Map.of(WHITE_STAINED_GLASS, RED_STAINED_GLASS, LIGHT_GRAY_STAINED_GLASS, PINK_STAINED_GLASS);
            case WEREWOLF -> Map.of(GRAY_WOOL, WHITE_WOOL, GRAY_CONCRETE, LIGHT_GRAY_WOOL, CYAN_TERRACOTTA, SNOW_BLOCK,
                BLACK_WOOL, LIGHT_GRAY_CONCRETE);
        };
        return of(kind).stream().map(piece -> piece.made(dye.getOrDefault(piece.block(), piece.block()))).toList();
    }

    private static final Material CHARCOAL_STRAW = BROWN_TERRACOTTA;

    private static List<Piece> vampire() {
        List<Piece> out = cape(BLACK_WOOL, RED_CONCRETE);
        both(s -> {
            out.add(Piece.of(BODY, BLACK_WOOL, s * 5, 13.6, -1.4, .7, 5.4, 5).turned(0, s * 14, s * -30));
            out.add(Piece.of(BODY, RED_WOOL, s * 4.5, 13.4, -1.2, .5, 4.8, 4.6).turned(0, s * 14, s * -30));
            out.add(Piece.of(BODY, BLACK_WOOL, s * 6.6, 16.2, -2.6, .7, 2.4, 2.4).turned(0, s * 14, s * -30));
            out.add(Piece.of(BODY, GOLD_BLOCK, s * 3.2, 11.2, 2.3, 1.2, 1.2, .6).turned(0, 0, 45));
            out.add(Piece.of(HEAD, REDSTONE_BLOCK, s * 2, 3.6, 4.5, 1.3, .7, .3).glowing().tagged(EYES));
        });
        out.add(Piece.of(BODY, BLACK_WOOL, 0, 13.6, -3.7, 8.4, 4.6, .7).turned(-22, 0, 0));
        out.add(Piece.of(BODY, RED_WOOL, 0, 13.5, -3.2, 7.8, 4.2, .5).turned(-22, 0, 0));
        out.add(Piece.of(BODY, GOLD_BLOCK, 0, 10.8, 2.5, 2.2, 2.2, .5).turned(0, 0, 45));
        out.add(Piece.of(BODY, REDSTONE_BLOCK, 0, 10.8, 2.9, 1.2, 1.2, .5).turned(0, 0, 45).glowing());
        return out;
    }

    private static List<Piece> cape(Material outside, Material lining) {
        List<Piece> out = new ArrayList<>();
        Bone[] bones = {CAPE_0, CAPE_1, CAPE_2};
        double[] widths = {10, 12.5, 15};
        double[] heights = {5, 6, 6};
        for (int i = 0; i < 3; i++) {
            String tag = i == 2 ? CAPE_HEM : "";
            out.add(Piece.of(bones[i], outside, 0, -heights[i] / 2, -.35, widths[i], heights[i] + .6, .6).tagged(tag));
            out.add(Piece.of(bones[i], lining, 0, -heights[i] / 2, .2, widths[i] - .5, heights[i] + .6, .5).tagged(tag));
        }
        for (int i = 0; i < 5; i++) {
            boolean odd = i % 2 == 1;
            out.add(Piece.of(CAPE_2, odd ? lining : outside, -6 + i * 3, -7 - (odd ? .4 : 1.2), 0, 2, odd ? 2 : 3.6, .7)
                .tagged(CAPE_HEM));
        }
        return out;
    }

    private static List<Piece> clown() {
        List<Piece> out = new ArrayList<>();
        both(s -> {
            out.add(Piece.of(HEAD, PURPLE_CONCRETE, s * 5, 5.4, -.3, 3.2, 3.6, 4.2).turned(0, 0, s * -10));
            out.add(Piece.of(HEAD, PURPLE_CONCRETE_POWDER, s * 6.6, 6.6, .4, 2.6, 2.6, 2.8).turned(0, 0, s * 12));
            out.add(Piece.of(HEAD, PURPLE_WOOL, s * 6, 3.6, -.8, 2.4, 2.2, 3).turned(0, 0, s * 8));
            out.add(Piece.of(HEAD, PURPLE_CONCRETE_POWDER, s * 4.4, 8.1, -.6, 2.4, 2, 2.6).turned(0, 0, s * -20));
        });
        out.add(Piece.of(HEAD, MAGENTA_WOOL, 0, 3.6, 4.7, 1.8, 1.8, 1.6));
        out.add(Piece.of(HEAD, BLACK_WOOL, -1, 9, 0, 4.4, 2, 4.4).turned(0, 0, 10).tagged(HAT));
        out.add(Piece.of(HEAD, WHITE_WOOL, -1.3, 10.6, 0, 3.2, 1.8, 3.2).turned(0, 0, 10).tagged(HAT));
        out.add(Piece.of(HEAD, PURPLE_CONCRETE, -1.6, 12.2, 0, 2, 1.8, 2).turned(0, 0, 10).tagged(HAT));
        out.add(Piece.of(HEAD, YELLOW_WOOL, -1.9, 13.6, 0, 1.4, 1.4, 1.4).turned(0, 0, 10).tagged(HAT));
        for (int i = 0; i < 8; i++) {
            double angle = Math.toRadians(i * 45);
            out.add(Piece.of(BODY, i % 2 == 1 ? WHITE_WOOL : PURPLE_CONCRETE, Math.sin(angle) * 5, 11.6, Math.cos(angle) * 3.6,
                3.4, 1, 2.6).turned(14, i * 45, 0));
        }
        out.add(Piece.of(BALLOON, RED_WOOL, 0, 0, 0, 5, 6, 5).tagged("balloon"));
        out.add(Piece.of(BALLOON, PINK_WOOL, -1.2, 1.4, 2.4, 1.4, 1.8, .6).tagged("balloon"));
        out.add(Piece.of(BALLOON, WHITE_WOOL, 0, -8.6, 0, .3, 11, .3).tagged("balloon"));
        return out;
    }

    private static List<Piece> zombie() {
        List<Piece> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            out.add(Piece.of(BODY, BONE_BLOCK, 2.6 - i * .2, 6.6 - i * 2, 2.7, 3.6, .8, 1.1).turned(0, -16, -12));
            out.add(Piece.of(BODY, BONE_BLOCK, 4.5, 6.2 - i * 2, 1, .9, .8, 3.2));
        }
        out.add(Piece.of(BODY, NETHER_WART_BLOCK, 2.2, 4.6, 2.1, 3, 5, .5));
        out.add(Piece.of(BODY, DARK_OAK_PLANKS, -1.5, 5, -3, 5.4, 13, 1).turned(0, 0, 14));
        out.add(Piece.of(BODY, SPRUCE_PLANKS, -1.5, 5, -3.6, 6.2, 1.2, .8).turned(0, 0, 14));
        out.add(Piece.of(BODY, SPRUCE_PLANKS, -.4, 9.4, -3.6, 5.8, 1.2, .8).turned(0, 0, 14));
        out.add(Piece.of(BODY, COARSE_DIRT, -4.8, 12, -.4, 4, 1.8, 4.2).turned(0, 14, 0));
        out.add(Piece.of(BODY, MOSS_BLOCK, -5, 13, -.4, 3, .7, 3.2).turned(0, 14, 0));
        out.add(Piece.of(HEAD, COARSE_DIRT, 1.6, 8.4, -.8, 4.4, 1.2, 4.6).turned(0, 20, 0));
        out.add(Piece.of(HEAD, MOSS_BLOCK, 2, 9.2, -1.2, 3, .7, 3).turned(0, 20, 0));
        out.add(Piece.of(HEAD, MOSS_BLOCK, 2.6, 10.4, -1.4, .5, 2.2, .5).turned(0, 0, -12));
        out.add(Piece.of(LEFT_ARM, BONE_BLOCK, .5, -6, .2, 1.4, 5.4, 1.4));
        out.add(Piece.of(LEFT_ARM, NETHER_WART_BLOCK, .5, -3.4, .2, 3.4, .8, 4.4));
        out.add(Piece.of(LEFT_ARM, NETHER_WART_BLOCK, .5, -8.6, .2, 3.4, .7, 4.4));
        // A broken shackle dragging behind the foot. Legs swing on the client, so it stays on the ground.
        out.add(Piece.of(ROOT, GRAY_CONCRETE, -2.4, .7, -4.4, 1, 1, 2).turned(0, 20, 0));
        out.add(Piece.of(ROOT, STONE, -2.8, .6, -6.4, 1, 1, 2).turned(0, -14, 0));
        out.add(Piece.of(ROOT, GRAY_CONCRETE, -2.4, .6, -8.4, 1, 1, 2).turned(0, 20, 0));
        return out;
    }

    private static List<Piece> witch() {
        List<Piece> out = hat(NETHER_BRICKS, RED_NETHER_BRICKS, GOLD_BLOCK);
        out.addAll(grimoire(NETHER_WART_BLOCK, GOLD_BLOCK));
        return out;
    }

    /** The coven's leader: antlers, feather mantle, dark cape, and a slowly turning ring of runes. */
    public static List<Piece> alphaWitch() {
        List<Piece> out = hat(BLACK_CONCRETE, OBSIDIAN, RED_CONCRETE);
        both(s -> {
            out.add(Piece.of(HEAD, BONE_BLOCK, s * 5, 9.6, -.4, 1.1, 5, 1.1).turned(0, 0, s * -34));
            out.add(Piece.of(HEAD, BONE_BLOCK, s * 7.4, 13.2, -.4, .9, 4.6, .9).turned(0, 0, s * -10));
            out.add(Piece.of(HEAD, BONE_BLOCK, s * 8.4, 11.8, -.4, .8, 3, .8).turned(0, 0, s * -62));
            out.add(Piece.of(HEAD, BONE_BLOCK, s * 6.6, 15, -.4, .7, 2.8, .7).turned(0, 0, s * 34));
            out.add(Piece.of(BODY, OBSIDIAN, s * 5.4, 11.8, -.2, 5.4, 1.6, 5.4).turned(0, 0, s * -12));
            out.add(Piece.of(BODY, BLACK_WOOL, s * 6.4, 10.4, -.6, 4.6, 1.4, 5.8).turned(0, 0, s * -24));
            out.add(Piece.of(BODY, OBSIDIAN, s * 7, 9, -.9, 3.6, 1.4, 5.4).turned(0, 0, s * -36));
            out.add(Piece.of(HEAD, REDSTONE_BLOCK, s * 2, 3.6, 4.5, 1.3, .7, .3).glowing().tagged(EYES));
        });
        out.addAll(cape(BLACK_WOOL, PURPLE_CONCRETE));
        for (int i = 0; i < 5; i++) {
            double angle = Math.toRadians(i * 72);
            out.add(Piece.of(HALO, REDSTONE_BLOCK, Math.sin(angle) * 11, Math.cos(angle) * 11, 0, 2.6, 2.6, .7)
                .turned(0, 0, 45 - i * 72).glowing().tagged(HALO_RING));
        }
        out.addAll(grimoire(BLACK_CONCRETE, RED_CONCRETE));
        return out;
    }

    /** A plain hood instead of a hat, so nobody mistakes an acolyte for the leader. */
    public static List<Piece> acolyte(Material sign) {
        List<Piece> out = new ArrayList<>();
        out.add(Piece.of(HEAD, BLACK_WOOL, 0, 8.7, -.4, 9.6, 1, 9.2));
        out.add(Piece.of(HEAD, BLACK_WOOL, 0, 4.2, -4.8, 9.6, 9, .9));
        out.add(Piece.of(HEAD, BLACK_WOOL, 0, 9.8, -2.4, 6, 1.6, 5).turned(-18, 0, 0));
        both(s -> {
            out.add(Piece.of(HEAD, BLACK_WOOL, s * 4.8, 4.4, -.6, .9, 8.6, 8.6));
            out.add(Piece.of(BODY, RED_NETHER_BRICKS, s * 4.4, 11.6, 0, 4.4, 1.4, 5.4).turned(0, 0, s * -14));
        });
        out.add(Piece.of(BODY, sign, 0, 8.4, 2.6, 2.4, 2.4, .6).turned(0, 0, 45).glowing());
        return out;
    }

    private static List<Piece> scarecrow() {
        List<Piece> out = new ArrayList<>();
        out.add(Piece.of(HEAD, HAY_BLOCK, 0, 8.4, 0, 16, .9, 16).turned(0, 0, 2).tagged(HAT));
        out.add(Piece.of(HEAD, YELLOW_TERRACOTTA, 0, 7.8, 0, 13, .6, 18).turned(0, 0, 2).tagged(HAT));
        out.add(Piece.of(HEAD, YELLOW_TERRACOTTA, 0, 7.9, 0, 18, .6, 13).turned(0, 0, 2).tagged(HAT));
        out.add(Piece.of(HEAD, HAY_BLOCK, 0, 10, 0, 9.4, 2.6, 9.4).tagged(HAT));
        out.add(Piece.of(HEAD, BROWN_WOOL, 0, 9.5, 0, 9.8, 1.3, 9.8).tagged(HAT));
        out.add(Piece.of(HEAD, HAY_BLOCK, .4, 12, 0, 7.4, 1.8, 7.4).turned(0, 0, -5).tagged(HAT));
        double[][] stray = {{-8, 5}, {-7, -7}, {8, -4}, {7, 7}, {1, 9}, {-2, -9}};
        for (int i = 0; i < stray.length; i++) {
            out.add(Piece.of(HEAD, i % 2 == 1 ? SANDSTONE : HAY_BLOCK, stray[i][0], 8, stray[i][1], 2.6, .5, 1)
                .turned(0, i * 57, i % 2 == 1 ? 16 : -16).tagged(HAT));
            double angle = Math.toRadians(i * 60);
            out.add(Piece.of(BODY, i % 2 == 1 ? SANDSTONE : HAY_BLOCK, Math.sin(angle) * 3.6, 11.3, Math.cos(angle) * 2.8,
                1.6, 3, 1).turned(26, i * 60, 0));
        }
        both(s -> {
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(i * 90);
                out.add(Piece.of(s > 0 ? LEFT_ARM : RIGHT_ARM, i % 2 == 1 ? SANDSTONE : HAY_BLOCK,
                    s + Math.sin(angle) * 2.2, -9.6, Math.cos(angle) * 2.2, 1.3, 3.4, 1).turned(20, i * 90, 0));
            }
        });
        out.addAll(crow());
        out.add(Piece.of(RIGHT_ARM, STRIPPED_SPRUCE_LOG, -1, -9, 2, 1, 1, 26).tagged(SCYTHE));
        out.add(Piece.of(RIGHT_ARM, IRON_BLOCK, -1, -11, 14.4, .6, 5, 2.4).tagged(SCYTHE));
        out.add(Piece.of(RIGHT_ARM, IRON_BLOCK, -1, -14.6, 13.2, .6, 4.4, 2).turned(24, 0, 0).tagged(SCYTHE));
        out.add(Piece.of(RIGHT_ARM, IRON_BLOCK, -1, -17.8, 11, .6, 4, 1.4).turned(48, 0, 0).tagged(SCYTHE));
        out.addAll(post());
        return out;
    }

    private static List<Piece> crow() {
        return List.of(
            Piece.of(BODY, BLACK_WOOL, 5.4, 14, 0, 2.4, 2.4, 4).tagged(CROW),
            Piece.of(BODY, BLACK_WOOL, 5.4, 15.8, 1.8, 2, 2, 2).tagged(CROW),
            Piece.of(BODY, ORANGE_TERRACOTTA, 5.4, 15.6, 3.4, .7, .7, 1.4).tagged(CROW),
            Piece.of(BODY, REDSTONE_BLOCK, 6.45, 16.1, 2.2, .2, .5, .5).glowing().tagged(CROW),
            Piece.of(BODY, BLACK_CONCRETE, 5.4, 13.8, -2.8, 1.6, .7, 2.6).turned(-18, 0, 0).tagged(CROW));
    }

    private static List<Piece> post() {
        return List.of(
            Piece.of(ROOT, DARK_OAK_LOG, 0, 17, -4, 2.4, 34, 2).tagged(POST),
            Piece.of(ROOT, DARK_OAK_LOG, 0, 22, -4, 30, 2, 1.8).tagged(POST),
            Piece.of(ROOT, HAY_BLOCK, 13, 20.4, -3.6, 3, 5, 2.4).turned(0, 0, 6).tagged(POST),
            Piece.of(ROOT, HAY_BLOCK, -13, 20.4, -3.6, 3, 5, 2.4).turned(0, 0, -6).tagged(POST),
            Piece.of(ROOT, BROWN_WOOL, 4.6, 21.8, -2.8, 1.2, 3, 4).tagged(POST),
            Piece.of(ROOT, BROWN_WOOL, -4.6, 21.8, -2.8, 1.2, 3, 4).tagged(POST));
    }

    /** Fewer pieces for the eight false scarecrows of a Silent Field. */
    public static List<Piece> falseScarecrow() {
        List<Piece> out = new ArrayList<>(scarecrow().stream()
            .filter(piece -> !piece.tag().equals(SCYTHE) && piece.bone() != LEFT_ARM && piece.bone() != RIGHT_ARM
                && !(piece.bone() == BODY && piece.tag().isEmpty())).toList());
        out.removeIf(piece -> piece.tag().equals(HAT) && piece.h() <= .5F);
        return out;
    }

    private static List<Piece> ghost() {
        List<Piece> out = new ArrayList<>();
        out.add(Piece.of(HEAD, WHITE_STAINED_GLASS, 0, 8.5, -.2, 9.6, .7, 9.6));
        out.add(Piece.of(HEAD, WHITE_STAINED_GLASS, 0, 3.2, -5, 9.6, 11, .5).turned(6, 0, 0));
        both(s -> {
            Bone arm = s > 0 ? LEFT_ARM : RIGHT_ARM;
            out.add(Piece.of(HEAD, WHITE_STAINED_GLASS, s * 5, 3.6, -1.2, .5, 10, 7).turned(0, 0, s * 4));
            out.add(Piece.of(arm, GRAY_CONCRETE, s * .5, -8.4, 0, 4.4, 1.6, 5.4));
            out.add(Piece.of(arm, STONE, s * .5, -10.6, 0, 1, 2.6, 1));
            out.add(Piece.of(arm, GRAY_CONCRETE, s * .5, -13, 0, 1.6, 2.4, 1));
        });
        for (int i = 0; i < 7; i++) {
            out.add(Piece.of(SHROUD, i % 2 == 1 ? WHITE_STAINED_GLASS : LIGHT_GRAY_STAINED_GLASS, (i - 3) * 1.7,
                -7 - i % 3 * 1.4, -2.6, 2, 14 + i % 3 * 3, .5).turned(7, 0, 0));
        }
        for (int i = 0; i < 4; i++) {
            out.add(Piece.of(SHROUD, i % 2 == 1 ? LIGHT_GRAY_STAINED_GLASS : WHITE_STAINED_GLASS, (i - 1.5) * 2.4,
                -7 - i % 2 * 2, 2.6, 2.6, 13 + i % 2 * 3, .5).turned(-5, 0, 0));
        }
        out.add(Piece.of(LAMP, GRAY_CONCRETE, 0, 2.6, 0, 3, .8, 3));
        out.add(Piece.of(LAMP, SEA_LANTERN, 0, 0, 0, 2.6, 4, 2.6).glowing().tagged(LAMP_FLAME));
        out.add(Piece.of(LAMP, GRAY_CONCRETE, 0, -2.4, 0, 3.6, .8, 3.6));
        return out;
    }

    private static List<Piece> werewolf() {
        List<Piece> out = new ArrayList<>();
        out.add(Piece.of(HEAD, GRAY_WOOL, 0, 2.6, 6, 4.4, 3, 4.4));
        out.add(Piece.of(HEAD, GRAY_CONCRETE, 0, 1, 5.6, 3.8, 1, 3.6).turned(8, 0, 0));
        out.add(Piece.of(HEAD, BLACK_CONCRETE, 0, 3.9, 8.2, 1.8, 1.2, .9));
        both(s -> {
            out.add(Piece.of(HEAD, BONE_BLOCK, s * 1.7, 1, 7.6, .6, 1.4, .6));
            out.add(Piece.of(HEAD, GRAY_WOOL, s * 2.8, 9.8, -.4, 2.4, 4.4, 1.3).turned(-8, 0, s * -10));
            out.add(Piece.of(HEAD, PINK_TERRACOTTA, s * 2.8, 9.4, .4, 1.3, 2.8, .4).turned(-8, 0, s * -10));
            out.add(Piece.of(HEAD, CYAN_TERRACOTTA, s * 4.6, 2.4, -.4, 1.4, 5.4, 4.6).turned(0, 0, s * 12));
            out.add(Piece.of(HEAD, REDSTONE_BLOCK, s * 2.1, 4.8, 4.5, 1.2, .8, .3).glowing().tagged(EYES));
            out.add(Piece.of(BODY, GRAY_CONCRETE, s * 5.4, 12, -.4, 5, 2.4, 5.4).turned(0, 0, s * -10));
            out.add(Piece.of(BODY, CYAN_TERRACOTTA, s * 6.4, 13.2, -1, 2.6, 2, 3.4).turned(-20, 0, s * -24));
            for (double z = -1.3; z < 2; z += 1.3) {
                out.add(Piece.of(s > 0 ? LEFT_ARM : RIGHT_ARM, BONE_BLOCK, s * 1.2, -11.4, z, .7, 3.4, .7)
                    .turned(0, 0, s * -12).tagged(CLAWS));
            }
        });
        double[][] mane = {{8.6, -3, 3.4}, {6, -5, 3.8}, {2.6, -5, 3.4}};
        for (double[] tuft : mane) {
            out.add(Piece.of(HEAD, BLACK_WOOL, 0, tuft[0], tuft[1], 3.4, tuft[2], 2).turned(-46, 0, 0));
        }
        for (int i = 0; i < 3; i++) {
            out.add(Piece.of(BODY, BLACK_WOOL, 0, 10 - i * 3, -3, 3.4 - i * .5, 3.4, 1.8).turned(-36, 0, 0));
        }
        out.add(Piece.of(TAIL_0, GRAY_WOOL, 0, -2.4, 0, 2.6, 5.4, 2.6));
        out.add(Piece.of(TAIL_1, GRAY_CONCRETE, 0, -2.6, 0, 3.2, 5.6, 3.2));
        out.add(Piece.of(TAIL_1, CYAN_TERRACOTTA, 0, -6, 0, 2, 2.6, 2));
        return out;
    }

    private static List<Piece> hat(Material dark, Material light, Material trim) {
        return new ArrayList<>(List.of(
            Piece.of(HEAD, dark, 0, 8.4, 0, 16, .9, 16).turned(3, 0, -3).tagged(HAT),
            Piece.of(HEAD, light, 0, 8.9, 0, 13, .6, 13).turned(3, 0, -3).tagged(HAT),
            Piece.of(HEAD, light, 0, 10.6, 0, 8.4, 3.2, 8.4).turned(0, 0, -3).tagged(HAT),
            Piece.of(HEAD, trim, 0, 9.9, 0, 8.8, 1.3, 8.8).turned(0, 0, -3).tagged(HAT),
            Piece.of(HEAD, dark, .5, 13.4, -.4, 6.2, 3, 6.2).turned(-6, 0, -9).tagged(HAT),
            Piece.of(HEAD, light, 1.5, 16, -1, 4.2, 3, 4.2).turned(-10, 0, -22).tagged(HAT),
            Piece.of(HEAD, dark, 3.4, 18, -1.6, 2.6, 3, 2.6).turned(-10, 0, -52).tagged(HAT),
            Piece.of(HEAD, trim, 5.2, 18.4, -1.9, 1.2, 1.2, 1.2).turned(0, 0, 45).tagged(HAT),
            Piece.of(HEAD, trim, 0, 10, 4.5, 2.8, 2.4, .4).tagged(HAT),
            Piece.of(HEAD, REDSTONE_BLOCK, 0, 10, 4.8, 1.3, 1.1, .4).glowing().tagged(HAT)));
    }

    private static List<Piece> grimoire(Material cover, Material trim) {
        List<Piece> out = new ArrayList<>();
        both(s -> {
            out.add(Piece.of(Bone.BOOK, cover, s * 2.4, 0, 0, 4.8, 6, .6).turned(0, s * -22, 0));
            out.add(Piece.of(Bone.BOOK, BONE_BLOCK, s * 2.2, 0, .6, 4.2, 5.4, .5).turned(0, s * -22, 0));
        });
        out.add(Piece.of(Bone.BOOK, trim, 0, 0, -.6, .9, 6.4, .6));
        return out;
    }

    private static void both(IntConsumer side) {
        side.accept(1);
        side.accept(-1);
    }
}
