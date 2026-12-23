package com.cobbleworks.bloodmoon.look;

import com.cobbleworks.bloodmoon.encounter.EventEntities;
import io.papermc.paper.entity.TeleportFlag;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The 3D add-ons worn over a skin. All pieces ride one invisible anchor, so a moving enemy costs one
 * teleport per tick no matter how many pieces it wears.
 */
public final class Rig {

    /** Mannequins glide to a new position over three client ticks; the anchor has to match. */
    private static final int GLIDE_TICKS = 3;
    private static final double ANCHOR_HEIGHT = 1.0D;
    private static final int STILL_TICKS = 4;

    private static final class Part {
        final Piece piece;
        final BlockDisplay display;
        Vector3f offset = new Vector3f(Float.NaN);
        Quaternionf rotation = new Quaternionf();
        float size = -1.0F;
        boolean off;
        boolean loose;

        Part(Piece piece, BlockDisplay display) {
            this.piece = piece;
            this.display = display;
        }
    }

    private final EventEntities entities;
    private final float scale;
    private final boolean mirror;
    private final List<Part> parts = new ArrayList<>();
    private ItemDisplay anchor;
    private TextDisplay bar;
    private String barText = "";
    private boolean barShown;
    private boolean hidden;
    private int age = ThreadLocalRandom.current().nextInt(400);
    private int still = STILL_TICKS;
    private Location last;

    public Rig(EventEntities entities, Location feet, List<Piece> look, float scale, boolean mirror) {
        this.entities = entities;
        this.scale = scale;
        this.mirror = mirror;
        Location at = anchorPoint(feet);
        anchor = at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setTeleportDuration(GLIDE_TICKS);
            entities.own(display);
        });
        for (Piece original : look) {
            Piece piece = mirror ? original.mirrored() : original;
            BlockDisplay display = at.getWorld().spawn(at, BlockDisplay.class, spawned -> {
                spawned.setBlock(piece.block().createBlockData());
                spawned.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(), new Quaternionf()));
                if (piece.glow()) {
                    spawned.setBrightness(new Display.Brightness(15, 15));
                }
                entities.own(spawned);
            });
            anchor.addPassenger(display);
            parts.add(new Part(piece, display));
        }
    }

    /** Shows the segmented health bar above the head; NaN hides it. */
    public void bar(double fraction) {
        barShown = !Double.isNaN(fraction);
        if (!barShown) {
            if (bar != null) {
                bar.text(net.kyori.adventure.text.Component.empty());
                barText = "";
            }
            return;
        }
        if (bar == null || !bar.isValid()) {
            bar = anchor.getWorld().spawn(anchor.getLocation(), TextDisplay.class, display -> {
                display.setBillboard(Display.Billboard.CENTER);
                display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                display.setShadowed(true);
                display.setBrightness(new Display.Brightness(15, 15));
                entities.own(display);
            });
            anchor.addPassenger(bar);
            barText = "";
        }
        String text = segments(fraction);
        if (!text.equals(barText) && !hidden) {
            barText = text;
            bar.setText(text);
            placeBar();
        }
    }

    static String segments(double fraction) {
        int filled = fraction <= 0.0D ? 0 : Math.max(1, (int) Math.round(Math.min(1.0D, fraction) * 10));
        return "§7[§c" + "■".repeat(filled) + "§7" + "□".repeat(10 - filled) + "]";
    }

    /** Follows the enemy. Call once per tick. */
    public void update(Location feet, float bodyYaw, float headYaw, float pitch, Stance stance) {
        if (anchor == null || !anchor.isValid()) {
            return;
        }
        age++;
        double moved = last == null || last.getWorld() != feet.getWorld() ? 0.0D : last.distance(feet);
        last = feet.clone();
        still = moved > 0.02D ? 0 : still + 1;
        anchor.teleport(anchorPoint(feet), PlayerTeleportEvent.TeleportCause.PLUGIN,
            TeleportFlag.EntityState.RETAIN_PASSENGERS);
        if ((age & 1) != 0) {
            return;
        }
        Map<Bone, Skeleton.Joint> joints = Skeleton.pose(new Skeleton.State(stance, bodyYaw, headYaw, pitch,
            age / 20.0F, (float) Math.min(0.6D, moved), mirror));
        for (Part part : parts) {
            if (part.loose) {
                continue;
            }
            float size = hidden || part.off || !steady(part.piece.bone(), stance) ? 0.0F : 1.0F;
            Skeleton.Joint joint = joints.get(part.piece.bone());
            place(part, Skeleton.centre(joint, part.piece).mul(scale), Skeleton.rotation(joint, part.piece), size, 2);
        }
    }

    /**
     * Walking arms swing on the client alone and cannot be followed. Pieces on them show only while
     * the arm is held still, by its pose or because the enemy stands.
     */
    private boolean steady(Bone bone, Stance stance) {
        if (bone != Bone.RIGHT_ARM && bone != Bone.LEFT_ARM) {
            return true;
        }
        if (stance.body() == Stance.Body.PRONE) {
            return false;
        }
        return still >= STILL_TICKS || (bone == Bone.RIGHT_ARM ? stance.rightSteady() : stance.leftSteady());
    }

    private void place(Part part, Vector3f centre, Quaternionf rotation, float size, int ticks) {
        if (part.size == size && (size == 0.0F
                || (part.offset.distanceSquared(centre) < 1.0E-5F && Math.abs(part.rotation.dot(rotation)) > 0.99995F))) {
            return;
        }
        part.offset = centre;
        part.rotation = rotation;
        part.size = size;
        Piece piece = part.piece;
        Vector3f box = new Vector3f(piece.w(), piece.h(), piece.d()).mul(Skeleton.PIXEL * scale * size);
        // Block displays grow from their corner, so shift by half a box to centre them.
        Vector3f corner = rotation.transform(new Vector3f(box).mul(-0.5F)).add(centre).sub(0.0F, (float) ANCHOR_HEIGHT, 0.0F);
        part.display.setInterpolationDelay(0);
        part.display.setInterpolationDuration(ticks);
        part.display.setTransformation(new Transformation(corner, rotation, box, new Quaternionf()));
    }

    private void placeBar() {
        float height = 2.15F;
        for (Part part : parts) {
            if (!part.off && !part.loose && part.piece.bone() == Bone.HEAD) {
                height = Math.max(height, (24.0F + part.piece.y() + part.piece.h() / 2.0F) * Skeleton.PIXEL + 0.25F);
            }
        }
        bar.setTransformation(new Transformation(new Vector3f(0.0F, height * scale - (float) ANCHOR_HEIGHT, 0.0F),
            new Quaternionf(), new Vector3f(0.9F), new Quaternionf()));
    }

    /** Hides or shows everything, for example while the wearer is a pool of blood. */
    public void setHidden(boolean value) {
        if (hidden == value) {
            return;
        }
        hidden = value;
        if (hidden && bar != null) {
            bar.text(net.kyori.adventure.text.Component.empty());
            barText = "";
        }
    }

    public void show(String tag, boolean visible) {
        for (Part part : parts) {
            if (part.piece.tag().equals(tag)) {
                part.off = !visible;
            }
        }
        barText = "";
    }

    /** Swaps the block of a group of pieces, such as eyes that light up. */
    public void paint(String tag, Material block, boolean glow) {
        for (Part part : parts) {
            if (part.piece.tag().equals(tag)) {
                part.display.setBlock(block.createBlockData());
                part.display.setBrightness(glow ? new Display.Brightness(15, 15) : null);
            }
        }
    }

    /** Throws the pieces of one group, or all of them when {@code tag} is null, off the body. */
    public void shed(String tag) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (Part part : parts) {
            if (part.loose || part.size <= 0.0F || (tag != null && !part.piece.tag().equals(tag))) {
                continue;
            }
            Vector3f away = new Vector3f(part.offset.x, 0.0F, part.offset.z);
            if (away.lengthSquared() < 0.01F) {
                away.set(random.nextFloat() - 0.5F, 0.0F, random.nextFloat() - 0.5F);
            }
            away.normalize().mul(0.5F + random.nextFloat() * 0.9F);
            Vector3f landing = new Vector3f(part.offset).add(away);
            landing.y = 0.08F;
            Quaternionf tumble = new Quaternionf(part.rotation).rotateX(random.nextFloat() * 2.5F)
                .rotateZ(random.nextFloat() * 2.5F);
            place(part, landing, tumble, 0.95F, 9);
            part.loose = true;
        }
    }

    /** Lets shed pieces sink away. Follow with {@link #remove()} once they are gone. */
    public void fade() {
        for (Part part : parts) {
            if (part.loose) {
                place(part, new Vector3f(part.offset), part.rotation, 0.0F, 16);
            }
        }
    }

    public void hideBar() { bar(Double.NaN); }

    public void remove() {
        parts.forEach(part -> entities.remove(part.display));
        parts.clear();
        entities.remove(bar);
        entities.remove(anchor);
        bar = null;
        anchor = null;
    }

    private static Location anchorPoint(Location feet) {
        Location at = feet.clone().add(0.0D, ANCHOR_HEIGHT, 0.0D);
        at.setYaw(0.0F);
        at.setPitch(0.0F);
        return at;
    }
}
