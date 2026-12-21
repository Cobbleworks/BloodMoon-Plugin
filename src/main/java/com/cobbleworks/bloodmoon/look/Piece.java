package com.cobbleworks.bloodmoon.look;

import org.bukkit.Material;

/**
 * One box of an add-on, measured in skin pixels around its bone (16 pixels make a block of model).
 *
 * @param tag groups pieces that change together, such as the part of a cape that tears off
 */
public record Piece(Bone bone, Material block, float x, float y, float z, float w, float h, float d,
                    float rx, float ry, float rz, boolean glow, String tag) {

    static Piece of(Bone bone, Material block, double x, double y, double z, double w, double h, double d) {
        return new Piece(bone, block, (float) x, (float) y, (float) z, (float) w, (float) h, (float) d,
            0.0F, 0.0F, 0.0F, false, "");
    }

    Piece turned(double degreesX, double degreesY, double degreesZ) {
        return new Piece(bone, block, x, y, z, w, h, d, (float) Math.toRadians(degreesX),
            (float) Math.toRadians(degreesY), (float) Math.toRadians(degreesZ), glow, tag);
    }

    Piece glowing() { return new Piece(bone, block, x, y, z, w, h, d, rx, ry, rz, true, tag); }
    Piece tagged(String value) { return new Piece(bone, block, x, y, z, w, h, d, rx, ry, rz, glow, value); }
    Piece made(Material value) { return new Piece(bone, value, x, y, z, w, h, d, rx, ry, rz, glow, tag); }

    /** The same piece on the other side of the body, for the Witch's false reflections. */
    Piece mirrored() {
        Bone other = switch (bone) {
            case RIGHT_ARM -> Bone.LEFT_ARM;
            case LEFT_ARM -> Bone.RIGHT_ARM;
            default -> bone;
        };
        return new Piece(other, block, -x, y, z, w, h, d, rx, -ry, -rz, glow, tag);
    }
}
