package com.cobbleworks.bloodmoon.look;

import java.util.EnumMap;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Works out where the parts of a player model are, following the angles the client uses. */
public final class Skeleton {

    /** Size of one skin pixel in blocks: player models are drawn at 15/16 scale. */
    public static final float PIXEL = 0.9375F / 16.0F;

    /** Position in pixels and rotation of one bone. */
    public record Joint(Vector3f position, Quaternionf rotation) {
        /** Rotation order Z, Y, X, as in the vanilla model. */
        Joint child(double x, double y, double z, double rx, double ry, double rz) {
            Vector3f moved = rotation.transform(new Vector3f((float) x, (float) y, (float) z)).add(position);
            return new Joint(moved, new Quaternionf(rotation)
                .rotateZ((float) rz).rotateY((float) ry).rotateX((float) rx));
        }
    }

    /**
     * @param bodyYaw body direction in Minecraft degrees
     * @param headYaw head direction in Minecraft degrees
     * @param pitch   head pitch in degrees
     * @param time    seconds, drives cloth and tails
     * @param speed   blocks moved per tick, lifts cape and tail
     * @param mirror  swings side props to the other side
     */
    public record State(Stance stance, float bodyYaw, float headYaw, float pitch, float time, float speed, boolean mirror) { }

    private Skeleton() { }

    public static Map<Bone, Joint> pose(State state) {
        Map<Bone, Joint> joints = new EnumMap<>(Bone.class);
        float yaw = (float) -Math.toRadians(state.bodyYaw());
        Joint root = new Joint(new Vector3f(), new Quaternionf().rotateY(yaw));
        joints.put(Bone.ROOT, root);

        Joint model = switch (state.stance().body()) {
            // The client turns the whole model onto its stomach around the feet, then shifts it back.
            case PRONE -> new Joint(root.rotation().transform(new Vector3f(0.0F, 0.3F / PIXEL, -1.0F / PIXEL)),
                new Quaternionf(root.rotation()).rotateX((float) Math.PI / 2.0F));
            // Sleeping models use the yaw with the opposite sign and lie on their back.
            case BACK -> new Joint(new Vector3f(), new Quaternionf().rotateY((float) Math.toRadians(state.bodyYaw()))
                .rotateZ((float) Math.PI / 2.0F).rotateY((float) Math.PI / 2.0F));
            default -> root;
        };
        boolean upright = state.stance().body() == Stance.Body.STAND || state.stance().body() == Stance.Body.CROUCH;
        float crouch = state.stance().body() == Stance.Body.CROUCH ? 1.0F : 0.0F;
        float turn = upright ? (float) -Math.toRadians(wrap(state.headYaw() - state.bodyYaw())) : 0.0F;
        float nod = switch (state.stance().body()) {
            case PRONE -> (float) -Math.PI / 4.0F;
            case BACK -> 0.0F;
            default -> (float) Math.toRadians(state.pitch());
        };

        Joint body = model.child(0, 12 - 2.4 * crouch, -3 * crouch, 0.5 * crouch, 0, 0);
        joints.put(Bone.BODY, body);
        joints.put(Bone.HEAD, model.child(0, 24 - 4.2 * crouch, 0, nod, turn, 0));
        Stance.Arms arms = state.stance().arms();
        joints.put(Bone.RIGHT_ARM, model.child(-5.5, 22 - 3.2 * crouch, 0,
            arms.rightX() + (arms.rightAims() ? nod : 0), -arms.rightY() + (arms.rightAims() ? turn : 0), 0));
        joints.put(Bone.LEFT_ARM, model.child(5.5, 22 - 3.2 * crouch, 0,
            arms.leftX() + (arms.leftAims() ? nod : 0), -arms.leftY() + (arms.leftAims() ? turn : 0), 0));

        double t = state.time();
        double wind = Math.min(1.0, state.speed() * 3.2);
        Joint cape = body.child(0, 11.6, -2.7, 0.2 + Math.sin(t * 1.7) * 0.05 + crouch * 0.1 + wind * 0.7, 0, 0);
        joints.put(Bone.CAPE_0, cape);
        cape = cape.child(0, -5, 0, 0.1 + Math.sin(t * 1.7 - 0.7) * 0.07 + wind * 0.12, 0, 0);
        joints.put(Bone.CAPE_1, cape);
        joints.put(Bone.CAPE_2, cape.child(0, -6, 0, 0.1 + Math.sin(t * 1.7 - 1.4) * 0.1 + wind * 0.08, 0, 0));
        Joint tail = body.child(0, 1, -2.4, 0.55 + wind * 0.6, 0, Math.sin(t * 3) * 0.22);
        joints.put(Bone.TAIL_0, tail);
        joints.put(Bone.TAIL_1, tail.child(0, -5, 0, 0.35, 0, Math.sin(t * 3 - 0.8) * 0.3));
        joints.put(Bone.SHROUD, body.child(0, 3, 0, Math.sin(t) * 0.05 + wind * 0.5, 0, 0));
        int side = state.mirror() ? -1 : 1;
        joints.put(Bone.BOOK, body.child(side * 11, 9 + Math.sin(t * 1.3) * 1.2, 3, 0, 0, 0));
        joints.put(Bone.LAMP, body.child(side * 11, 8 + Math.sin(t * 1.1) * 1.4, 2, 0, 0, 0));
        joints.put(Bone.BALLOON, body.child(side * 11, 20, 0, 0, 0, Math.sin(t * 0.9) * 0.12));
        joints.put(Bone.HALO, body.child(0, 9, -8, 0, 0, t * 0.4));
        return joints;
    }

    /** Middle of a piece in blocks from the feet, for a model of normal size. */
    static Vector3f centre(Joint joint, Piece piece) {
        return joint.rotation().transform(new Vector3f(piece.x(), piece.y(), piece.z()))
            .add(joint.position()).mul(PIXEL);
    }

    static Quaternionf rotation(Joint joint, Piece piece) {
        return new Quaternionf(joint.rotation()).rotateX(piece.rx()).rotateY(piece.ry()).rotateZ(piece.rz());
    }

    private static float wrap(float degrees) {
        float value = degrees % 360.0F;
        return value >= 180.0F ? value - 360.0F : value < -180.0F ? value + 360.0F : value;
    }
}
