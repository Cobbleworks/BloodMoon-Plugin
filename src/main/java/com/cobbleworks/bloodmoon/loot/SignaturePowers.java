package com.cobbleworks.bloodmoon.loot;

import com.cobbleworks.bloodmoon.BloodMoonPlugin;
import com.cobbleworks.bloodmoon.encounter.Effect;
import com.cobbleworks.bloodmoon.encounter.EffectRunner;
import com.cobbleworks.bloodmoon.encounter.EnemyKind;
import com.cobbleworks.bloodmoon.encounter.Fx;
import com.cobbleworks.bloodmoon.encounter.Ground;
import com.cobbleworks.bloodmoon.encounter.Puppet;
import com.cobbleworks.bloodmoon.encounter.Skin;
import com.cobbleworks.bloodmoon.look.Stance;
import com.cobbleworks.bloodmoon.util.ServerAttributes;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.event.entity.TameableDeathMessageEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Wolf;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What the signature items do. They work against monsters only, never against players or blocks. */
public final class SignaturePowers implements Listener {

    private static final NamespacedKey BOMB = new NamespacedKey("bloodmoon", "bunny_bomb");
    private static final int WARD_TICKS = 5 * 60 * 20;
    private static final int DECOY_TICKS = 6 * 20;
    private static final int WOLF_TICKS = 30 * 20;
    private static final int VESSEL_TICKS = 8 * 20;
    private static final int RUNE_TICKS = 30 * 20;
    private static final double EFFIGY_RADIUS = 24.0D;

    private record Effigy(UUID owner, Location at) { }

    private final BloodMoonPlugin plugin;
    private final EffectRunner effects;
    private final Random random = new Random();
    private final Map<UUID, Long> wards = new HashMap<>();
    private final Map<UUID, Long> vessels = new HashMap<>();
    private final Map<UUID, Integer> bleeding = new HashMap<>();
    private final List<Effigy> effigies = new ArrayList<>();
    private int age;
    /** Set while this class hurts or breaks something itself, so its own events do not trigger it again. */
    private boolean acting;

    public SignaturePowers(BloodMoonPlugin plugin) {
        this.plugin = plugin;
        this.effects = new EffectRunner(plugin.getLogger());
    }

    public void tick() {
        effects.tick();
        if (++age % 10 == 0) {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (holds(player, Signature.WARDEN_LIGHT)) {
                    shine(player);
                }
            }
        }
    }

    public void stop() {
        effects.endAll();
        effigies.clear();
    }

    /** Whether an effigy keeps monsters from appearing at a place. */
    public boolean isGuarded(Location at) {
        return effigies.stream().anyMatch(effigy -> effigy.at.getWorld() == at.getWorld()
            && effigy.at.distanceSquared(at) <= EFFIGY_RADIUS * EFFIGY_RADIUS);
    }

    private static boolean holds(Player player, Signature signature) {
        return Signature.of(player.getInventory().getItemInMainHand()) == signature
            || Signature.of(player.getInventory().getItemInOffHand()) == signature;
    }

    // ─── Using an item ───────────────────────────────────────────────────────

    // Right clicks into the air arrive cancelled, so the item result is checked instead.
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Signature signature = Signature.of(event.getItem());
        if (signature == null || event.getHand() == null || !event.getAction().isRightClick()
                || event.useItemInHand() == Event.Result.DENY || plugin.getItemLock().isLocked(event.getPlayer())) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (signature == Signature.HARVEST_SCYTHE) {
            if (event.getAction() == Action.RIGHT_CLICK_BLOCK && clicked != null && isRipe(clicked)) {
                event.setCancelled(true);
                harvest(player, clicked, event.getHand());
            }
            return;
        }
        if (signature.cooldownTicks() == 0 || (clicked != null && clicked.getType().isInteractable() && !player.isSneaking())) {
            return;
        }
        event.setUseItemInHand(Event.Result.DENY);
        ItemStack stack = event.getItem();
        if (player.hasCooldown(stack)) {
            return;
        }
        boolean used = switch (signature) {
            case BUNNY_BOMB -> bomb(player, stack);
            case ROTTEN_HEART -> ward(player);
            case MIRROR_SHARD -> decoy(player);
            case GRIMOIRE -> cast(player, stack);
            case EFFIGY -> effigy(player, clicked);
            case HUNTERS_HORN -> wolves(player);
            default -> false;
        };
        if (!used) {
            Fx.sound(player.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.4F, 1.6F);
            return;
        }
        player.setCooldown(stack, signature.cooldownTicks());
        boolean spent = signature == Signature.BUNNY_BOMB || signature == Signature.ROTTEN_HEART || signature == Signature.EFFIGY;
        if (spent && player.getGameMode() != GameMode.CREATIVE) {
            stack.setAmount(stack.getAmount() - 1);
        }
    }

    /** The shard that carries most of these items is a crafting ingredient, so keep them off the table. */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack stack : event.getInventory().getMatrix()) {
            Signature signature = Signature.of(stack);
            if (signature != null && stack.getType() == Material.ECHO_SHARD) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    // ─── Crimson Fang and Moonfang ───────────────────────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || killer.isDead() || !isMonster(event.getEntity())
                || Signature.of(killer.getInventory().getItemInMainHand()) != Signature.CRIMSON_FANG) {
            return;
        }
        killer.heal(2.0D);
        Fx.stream(event.getEntity().getLocation().add(0, 1, 0), killer.getLocation().add(0, 1, 0), Fx.BLOOD, age);
        Fx.sound(killer.getLocation(), Sound.ENTITY_WITCH_DRINK, 0.6F, 0.7F);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (acting || !(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity victim)
                || !isMonster(victim) || Signature.of(player.getInventory().getItemInMainHand()) != Signature.MOONFANG) {
            return;
        }
        UUID id = victim.getUniqueId();
        if (bleeding.put(id, 5) != null) {
            return;
        }
        int[] tick = {0};
        effects.add(new Effect() {
            @Override public boolean tick() {
                if (!victim.isValid() || victim.isDead() || !player.isOnline()) {
                    return false;
                }
                if (++tick[0] % 20 != 0) {
                    return true;
                }
                Fx.dust(victim.getLocation().add(0, 1, 0), Fx.BLOOD, 1.0F, 6, 0.25D);
                strike(player, victim, 1.0D);
                return bleeding.merge(id, -1, Integer::sum) > 0;
            }
            @Override public void end() { bleeding.remove(id); }
        });
    }

    /** Damage of an item on behalf of its user. It ignores the short immunity after a normal hit. */
    private void strike(Player player, LivingEntity victim, double damage) {
        acting = true;
        try {
            victim.setNoDamageTicks(0);
            victim.damage(damage, player);
        } finally {
            acting = false;
        }
    }

    private boolean isMonster(Entity entity) {
        return entity instanceof Enemy || plugin.getNPCManager().encounterOf(entity) != null;
    }

    private Collection<LivingEntity> monsters(Location at, double radius) {
        Predicate<LivingEntity> wanted = living -> living.isValid() && !living.isDead() && isMonster(living);
        return at.getWorld().getNearbyLivingEntities(at, radius, wanted);
    }

    // ─── Bunny Bomb ──────────────────────────────────────────────────────────

    private boolean bomb(Player player, ItemStack stack) {
        Snowball ball = player.launchProjectile(Snowball.class);
        ball.setItem(stack.asOne());
        ball.setPersistent(false);
        ball.getPersistentDataContainer().set(BOMB, PersistentDataType.BYTE, (byte) 1);
        Fx.sound(player.getLocation(), Sound.ENTITY_RABBIT_JUMP, 1.0F, 1.2F);
        return true;
    }

    @EventHandler
    public void onBombLands(ProjectileHitEvent event) {
        if (!event.getEntity().getPersistentDataContainer().has(BOMB) || !(event.getEntity().getShooter() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        Location spot = event.getEntity().getLocation();
        event.getEntity().remove();
        Fx.burst(spot, Particle.EXPLOSION, 2, 0.4D, 0.0D);
        Fx.burst(spot, Particle.POOF, 14, 0.5D, 0.08D);
        Fx.sound(spot, Sound.ENTITY_GENERIC_EXPLODE, 0.8F, 1.5F);
        Fx.sound(spot, Sound.ENTITY_RABBIT_ATTACK, 1.0F, 1.2F);
        for (LivingEntity victim : monsters(spot, 3.2D)) {
            strike(player, victim, 10.0D);
        }
    }

    // ─── Rotten Heart ────────────────────────────────────────────────────────

    private boolean ward(Player player) {
        wards.put(player.getUniqueId(), System.currentTimeMillis() + WARD_TICKS * 50L);
        player.removePotionEffect(PotionEffectType.POISON);
        player.removePotionEffect(PotionEffectType.WITHER);
        Fx.sound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0F, 0.8F);
        Fx.dust(player.getLocation().add(0, 1, 0), Fx.ACID, 1.3F, 20, 0.4D);
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPoison(EntityPotionEffectEvent event) {
        if (event.getNewEffect() == null || !(event.getEntity() instanceof Player player)) {
            return;
        }
        PotionEffectType type = event.getModifiedType();
        if ((type.equals(PotionEffectType.POISON) || type.equals(PotionEffectType.WITHER)) && isActive(wards, player)) {
            event.setCancelled(true);
        }
    }

    private static boolean isActive(Map<UUID, Long> until, Player player) {
        return until.getOrDefault(player.getUniqueId(), 0L) > System.currentTimeMillis();
    }

    // ─── Mirror Shard ────────────────────────────────────────────────────────

    private boolean decoy(Player player) {
        if (!plugin.getNPCManager().isBlockfolkReady()) {
            return false;
        }
        Location at = player.getLocation();
        Puppet copy = new Puppet(plugin, player.getName(), skinOf(player), List.of(), 1.0F, false);
        if (!copy.spawn(at, 60.0D)) {
            copy.remove();
            return false;
        }
        LivingEntity body = copy.body();
        copy.take(Stance.IDLE);
        body.getEquipment().setArmorContents(player.getInventory().getArmorContents());
        Fx.sound(at, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.0F, 1.2F);
        for (LivingEntity monster : monsters(at, 20.0D)) {
            if (monster instanceof Mob mob && player.equals(mob.getTarget())) {
                mob.setTarget(body);
            }
        }
        int[] tick = {0};
        effects.add(new Effect() {
            @Override public boolean tick() {
                copy.tick();
                return copy.body() != null && ++tick[0] < DECOY_TICKS;
            }
            @Override public void end() {
                LivingEntity left = copy.body();
                if (left != null) {
                    Fx.crumbs(left.getLocation().add(0, 1, 0), Material.TINTED_GLASS, 40, 0.4D);
                    Fx.sound(left.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.0F, 1.2F);
                }
                copy.remove();
            }
        });
        return true;
    }

    private Skin skinOf(Player player) {
        for (ProfileProperty property : player.getPlayerProfile().getProperties()) {
            if (property.getName().equals("textures") && property.getSignature() != null) {
                return new Skin("bloodmoon_copy_" + player.getUniqueId(), property.getValue(), property.getSignature());
            }
        }
        return plugin.getConfigManager().getSkin(EnemyKind.WITCH);
    }

    // ─── Harvest Scythe ──────────────────────────────────────────────────────

    private static boolean isRipe(Block block) {
        return switch (block.getType()) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS, NETHER_WART ->
                block.getBlockData() instanceof Ageable crop && crop.getAge() == crop.getMaximumAge();
            default -> false;
        };
    }

    private void harvest(Player player, Block middle, EquipmentSlot hand) {
        ItemStack scythe = player.getInventory().getItem(hand);
        int cut = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block block = middle.getRelative(dx, 0, dz);
                if (isRipe(block) && mayBreak(player, block)) {
                    cut(player, block, scythe);
                    cut++;
                }
            }
        }
        if (cut > 0) {
            player.swingHand(hand);
            player.damageItemStack(hand, 1);
            Fx.burst(middle.getLocation().add(0.5, 0.8, 0.5), Particle.SWEEP_ATTACK, 1, 0.0D, 0.0D);
            Fx.sound(middle.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 0.8F);
        }
    }

    /** Asks protection plugins the way a normal break would. */
    private boolean mayBreak(Player player, Block block) {
        return new BlockBreakEvent(block, player).callEvent();
    }

    private static void cut(Player player, Block block, ItemStack scythe) {
        Material seed = switch (block.getType()) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            default -> Material.NETHER_WART;
        };
        boolean sown = false;
        for (ItemStack drop : block.getDrops(scythe, player)) {
            if (!sown && drop.getType() == seed) {
                sown = true;
                drop.setAmount(drop.getAmount() - 1);
            }
            if (!drop.isEmpty()) {
                block.getWorld().dropItemNaturally(block.getLocation(), drop);
            }
        }
        Ageable crop = (Ageable) block.getBlockData();
        crop.setAge(0);
        block.setBlockData(crop);
    }

    // ─── Warden Light ────────────────────────────────────────────────────────

    /** Outlines invisible creatures for the holder. Players are left out, so nobody can be spied on. */
    private void shine(Player player) {
        player.spawnParticle(Particle.SOUL_FIRE_FLAME, player.getLocation().add(0, 1.1, 0), 1, 0.35, 0.25, 0.35, 0.005);
        for (LivingEntity hidden : player.getWorld().getNearbyLivingEntities(player.getLocation(), 12.0D,
                living -> !(living instanceof Player) && (living.isInvisible() || living.hasPotionEffect(PotionEffectType.INVISIBILITY)))) {
            Location at = hidden.getLocation();
            for (double height = 0.0D; height <= hidden.getHeight(); height += 0.4D) {
                player.spawnParticle(Particle.SOUL_FIRE_FLAME, at.clone().add(0, height, 0), 2, hidden.getWidth() / 2, 0.05,
                    hidden.getWidth() / 2, 0.0);
            }
        }
    }

    // ─── Alpha's Grimoire ────────────────────────────────────────────────────

    private boolean cast(Player player, ItemStack stack) {
        GrimoireSpell spell = GrimoireSpell.byKey(stack.getItemMeta().getPersistentDataContainer()
            .get(Signature.SPELL, PersistentDataType.STRING));
        return switch (spell) {
            case SHARED_VESSEL -> vessel(player);
            case RUNE_TRAPS -> rune(player);
            case DEADLY_SPELL -> deadly(player);
        };
    }

    private boolean vessel(Player player) {
        vessels.put(player.getUniqueId(), System.currentTimeMillis() + VESSEL_TICKS * 50L);
        Fx.sound(player.getLocation(), Sound.ENTITY_EVOKER_PREPARE_WOLOLO, 1.0F, 0.8F);
        int[] tick = {0};
        effects.add(() -> {
            if (player.isOnline() && tick[0] % 4 == 0) {
                Fx.ring(player.getLocation(), 1.2D, Fx.VIOLET, 1.0F, 1.0D);
            }
            return player.isOnline() && ++tick[0] < VESSEL_TICKS;
        });
        return true;
    }

    /** While the vessel holds, the closest monster takes half of what its owner would. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVesselHurt(EntityDamageEvent event) {
        if (acting || !(event.getEntity() instanceof Player player) || !isActive(vessels, player)) {
            return;
        }
        LivingEntity bearer = monsters(player.getLocation(), 12.0D).stream()
            .min(java.util.Comparator.comparingDouble(monster -> monster.getLocation().distanceSquared(player.getLocation()))).orElse(null);
        if (bearer == null) {
            return;
        }
        double half = event.getDamage() * 0.5D;
        event.setDamage(half);
        Fx.line(player.getLocation().add(0, 1, 0), bearer.getLocation().add(0, 1, 0), Fx.VIOLET, 1.2F, 0.4D);
        // One tick later, because the monster may be in the middle of its own attack.
        effects.add(() -> {
            if (bearer.isValid() && player.isOnline()) {
                strike(player, bearer, half);
            }
            return false;
        });
    }

    private boolean rune(Player player) {
        Block floor = player.getTargetBlockExact(20);
        Location spot = floor == null ? null : Ground.stand(floor.getLocation().add(0.5, 1, 0.5), 2);
        if (spot == null) {
            return false;
        }
        Fx.sound(spot, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0F, 0.7F);
        int[] tick = {0};
        effects.add(() -> {
            if (tick[0] % 8 == 0) {
                Fx.ring(spot, 1.6D, Fx.VIOLET, 1.1F, 1.0D);
                Fx.ring(spot, 0.8D, Fx.BLOOD, 0.9F, 1.0D);
            }
            if (++tick[0] > 15 && !monsters(spot, 1.8D).isEmpty() && player.isOnline()) {
                Fx.burst(spot.clone().add(0, 0.8, 0), Particle.WITCH, 60, 0.8D, 0.2D);
                Fx.sound(spot, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.2F, 0.6F);
                for (LivingEntity victim : monsters(spot, 3.0D)) {
                    strike(player, victim, 12.0D);
                    victim.setVelocity(new Vector(0, 0.5D, 0));
                }
                return false;
            }
            return player.isOnline() && tick[0] < RUNE_TICKS;
        });
        return true;
    }

    private boolean deadly(Player player) {
        var hit = player.getWorld().rayTraceEntities(player.getEyeLocation(), player.getEyeLocation().getDirection(), 24.0D, 0.6D,
            entity -> entity instanceof LivingEntity && isMonster(entity));
        if (hit == null || !(hit.getHitEntity() instanceof LivingEntity victim)
                || !Ground.sees(player.getEyeLocation(), victim.getEyeLocation())) {
            return false;
        }
        Fx.sound(player.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.0F, 0.6F);
        int[] tick = {0};
        effects.add(() -> {
            if (!player.isOnline() || player.isDead() || !victim.isValid() || victim.getWorld() != player.getWorld()
                    || !Ground.sees(player.getEyeLocation(), victim.getEyeLocation())) {
                return false;
            }
            Fx.stream(player.getEyeLocation().subtract(0, 0.5, 0), victim.getEyeLocation(), Fx.VIOLET, tick[0]);
            if (++tick[0] < 40) {
                return true;
            }
            Fx.burst(victim.getEyeLocation(), Particle.WITCH, 50, 0.4D, 0.3D);
            Fx.sound(victim.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6F, 1.6F);
            strike(player, victim, 24.0D);
            return false;
        });
        return true;
    }

    // ─── Effigy ──────────────────────────────────────────────────────────────

    private static boolean isNight(World world) {
        return world.getEnvironment() == World.Environment.NORMAL && world.getTime() >= 12500L && world.getTime() < 23500L;
    }

    private boolean effigy(Player player, Block clicked) {
        Location spot = clicked == null ? null : Ground.stand(clicked.getLocation().add(0.5, 1, 0.5), 1);
        if (spot == null || !isNight(spot.getWorld())
                || effigies.stream().anyMatch(effigy -> effigy.owner.equals(player.getUniqueId()))) {
            return false;
        }
        Effigy placed = new Effigy(player.getUniqueId(), spot);
        effigies.add(placed);
        List<BlockDisplay> parts = new ArrayList<>(build(spot));
        Fx.sound(spot, Sound.BLOCK_WOOD_PLACE, 1.0F, 0.6F);
        effects.add(new Effect() {
            @Override public boolean tick() {
                if (age % 40 == 0 && Ground.loaded(spot)) {
                    if (!parts.getFirst().isValid()) {
                        // Its chunk was unloaded in the meantime. It still stands guard, so show it again.
                        parts.forEach(plugin.getEventEntities()::remove);
                        parts.clear();
                        parts.addAll(build(spot));
                    }
                    Fx.burst(spot.clone().add(0, 1.4, 0), Particle.SOUL_FIRE_FLAME, 3, 0.2D, 0.01D);
                }
                return isNight(spot.getWorld());
            }
            @Override public void end() {
                effigies.remove(placed);
                parts.forEach(plugin.getEventEntities()::remove);
                if (Ground.loaded(spot)) {
                    Fx.crumbs(spot.clone().add(0, 0.8, 0), Material.HAY_BLOCK, 40, 0.3D);
                }
            }
        });
        return true;
    }

    private List<BlockDisplay> build(Location spot) {
        return List.of(
            part(spot, Material.OAK_LOG, new Vector3f(0.16F, 1.3F, 0.16F), 0.0F),
            part(spot, Material.OAK_LOG, new Vector3f(1.1F, 0.14F, 0.14F), 0.85F),
            part(spot, Material.HAY_BLOCK, new Vector3f(0.42F, 0.5F, 0.3F), 0.5F),
            part(spot, Material.JACK_O_LANTERN, new Vector3f(0.46F, 0.46F, 0.46F), 1.2F));
    }

    private BlockDisplay part(Location spot, Material material, Vector3f size, float height) {
        Location at = spot.clone();
        at.setYaw(0.0F);
        at.setPitch(0.0F);
        return at.getWorld().spawn(at, BlockDisplay.class, display -> {
            display.setBlock(material.createBlockData());
            display.setTransformation(new Transformation(new Vector3f(-size.x / 2, height, -size.z / 2), new Quaternionf(), size,
                new Quaternionf()));
            plugin.getEventEntities().own(display);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL && !effigies.isEmpty()
                && event.getEntity() instanceof Enemy && isGuarded(event.getLocation())) {
            event.setCancelled(true);
        }
    }

    // ─── Hunter's Horn ───────────────────────────────────────────────────────

    private boolean wolves(Player player) {
        List<Wolf> pack = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            Location spot = Ground.stand(player.getLocation().add(Math.cos(angle) * 2, 0, Math.sin(angle) * 2), 3);
            if (spot == null) {
                spot = player.getLocation();
            }
            pack.add(spot.getWorld().spawn(spot, Wolf.class, wolf -> {
                plugin.getEventEntities().own(wolf);
                wolf.setAdult();
                wolf.setTamed(true);
                wolf.setOwner(player);
                wolf.setBreed(false);
                wolf.setGlowing(true);
                var health = wolf.getAttribute(ServerAttributes.maxHealth());
                if (health != null) {
                    health.setBaseValue(30.0D);
                }
                wolf.setHealth(30.0D);
                var attack = wolf.getAttribute(ServerAttributes.attackDamage());
                if (attack != null) {
                    attack.setBaseValue(5.0D);
                }
            }));
            Fx.burst(spot.clone().add(0, 0.5, 0), Particle.SOUL, 14, 0.3D, 0.03D);
        }
        Fx.sound(player.getLocation(), Sound.ENTITY_WOLF_AMBIENT, 1.4F, 0.6F);
        int[] tick = {0};
        effects.add(new Effect() {
            @Override public boolean tick() {
                if (++tick[0] % 20 == 0 && player.isOnline()) {
                    monsters(player.getLocation(), 14.0D).stream().filter(monster -> !monster.isInvisible())
                        .min(java.util.Comparator.comparingDouble(monster -> monster.getLocation().distanceSquared(player.getLocation())))
                        .ifPresent(monster -> pack.stream().filter(Wolf::isValid).forEach(wolf -> {
                            wolf.setSitting(false);
                            wolf.setTarget(monster);
                        }));
                }
                return player.isOnline() && tick[0] < WOLF_TICKS;
            }
            @Override public void end() {
                for (Wolf wolf : pack) {
                    if (wolf.isValid()) {
                        Fx.burst(wolf.getLocation().add(0, 0.5, 0), Particle.SOUL, 14, 0.3D, 0.03D);
                    }
                    plugin.getEventEntities().remove(wolf);
                }
            }
        });
        return true;
    }

    /** Spirit wolves fade without the usual chat line about a lost pet. */
    @EventHandler
    public void onPetMessage(TameableDeathMessageEvent event) {
        if (plugin.getEventEntities().owns(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        vessels.remove(event.getPlayer().getUniqueId());
        wards.remove(event.getPlayer().getUniqueId());
    }
}
