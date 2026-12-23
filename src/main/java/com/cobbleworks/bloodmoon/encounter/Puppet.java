package com.cobbleworks.bloodmoon.encounter;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.look.Piece;
import com.cobbleworks.bloodmoon.look.Rig;
import com.cobbleworks.bloodmoon.look.Stance;
import com.cobbleworks.bloodmoon.npc.BlockfolkNpc;
import com.cobbleworks.bloodmoon.util.ServerAttributes;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;

/** A skinned body with its 3D add-ons: everything visible about an enemy, but none of its decisions. */
public final class Puppet {

    private final BloodMoonPlugin plugin;
    private final EventEntities entities;
    private final BlockfolkNpc npc;
    private final List<Piece> look;
    private final float scale;
    private final boolean mirror;
    private Rig rig;
    private Stance stance = Stance.IDLE;
    private Location held;
    private LivingEntity spawned;
    private boolean hidden;
    private boolean removed;
    private float spin;
    private float spinSpeed;

    public Puppet(BloodMoonPlugin plugin, String name, Skin skin, List<Piece> look, float scale, boolean mirror) {
        this.plugin = plugin;
        this.entities = plugin.getEventEntities();
        this.look = look;
        this.scale = scale;
        this.mirror = mirror;
        npc = plugin.getNPCManager().getBlockfolk().createNpc(name);
        npc.setProtected(false);
        npc.setSkin(skin.name(), skin.texture(), skin.signature());
    }

    public boolean spawn(Location at, double health) {
        npc.setMaxHealth(health);
        if (!npc.spawn(at)) {
            return false;
        }
        LivingEntity body = body();
        if (body == null) {
            return false;
        }
        spawned = entities.own(body);
        body.setCustomNameVisible(false);
        body.setCanPickupItems(false);
        setAttribute(body, Attribute.SCALE, scale);
        setAttribute(body, ServerAttributes.knockbackResistance(), 0.7D);
        if (body instanceof org.bukkit.entity.Mannequin mannequin) {
            mannequin.setDescription(null);
        }
        rig = new Rig(entities, at, look, scale, mirror);
        return true;
    }

    private static void setAttribute(LivingEntity body, Attribute attribute, double value) {
        var instance = body.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public BlockfolkNpc npc() { return npc; }
    public Rig rig() { return rig; }
    public Stance stance() { return stance; }

    public LivingEntity body() {
        return !removed && npc.getEntity() instanceof LivingEntity living && living.isValid() ? living : null;
    }

    public void take(Stance next) {
        LivingEntity body = body();
        stance = next;
        if (body != null) {
            next.apply(body);
        }
    }

    public void follow(Entity target, float speed) {
        held = null;
        npc.getNavigator().setSpeedModifier(speed).setTarget(target, true);
    }

    public void walkTo(Location target, float speed) {
        held = null;
        npc.getNavigator().setSpeedModifier(speed).setTarget(target);
    }

    public void halt() {
        if (!removed) {
            npc.getNavigator().cancelNavigation();
        }
    }

    public void face(Location point) {
        if (!removed && npc.isSpawned()) {
            npc.faceLocation(point);
        }
    }

    /** Moves the body directly, for leaps and flights along a planned path. */
    public void place(Location at) {
        LivingEntity body = body();
        if (body != null) {
            halt();
            if (held != null) {
                held = at.clone();
            }
            body.setVelocity(new Vector());
            body.setFallDistance(0.0F);
            body.teleport(at);
        }
    }

    /** Keeps the body at one spot in the air until {@link #release()} or a new walk order. */
    public void hold(Location at) {
        held = at.clone();
        halt();
    }

    public void release() { held = null; }

    /** Turns on the spot; zero stops it. */
    public void spin(float degreesPerTick) { spinSpeed = degreesPerTick; }

    public void setHidden(boolean value) {
        hidden = value;
        LivingEntity body = body();
        if (body != null) {
            body.setInvisible(value);
        }
        if (rig != null) {
            rig.setHidden(value);
        }
    }

    public boolean hidden() { return hidden; }

    /** Leaves the add-ons visible while the body itself disappears, as the Ghost does. */
    public void setBodyInvisible(boolean value) {
        LivingEntity body = body();
        if (body != null && body.isInvisible() != value) {
            body.setInvisible(value);
        }
    }

    public void tick() {
        LivingEntity body = body();
        if (body == null || rig == null) {
            return;
        }
        if (held != null) {
            body.setVelocity(new Vector());
            body.setFallDistance(0.0F);
            Location at = held.clone();
            at.setYaw(body.getLocation().getYaw());
            at.setPitch(body.getLocation().getPitch());
            body.teleport(at);
        }
        if (spinSpeed != 0.0F) {
            spin += spinSpeed;
            body.setRotation(spin, 0.0F);
            body.setBodyYaw(spin);
        }
        Location at = body.getLocation();
        rig.update(at, body.getBodyYaw(), at.getYaw(), at.getPitch(), stance);
    }

    public void remove() {
        // The first body, not the current one: it may have died or been unloaded already.
        plugin.getNPCManager().unlink(spawned);
        if (rig != null) {
            rig.remove();
            rig = null;
        }
        removed = true;
        npc.destroy();
        entities.remove(spawned);
    }
}
