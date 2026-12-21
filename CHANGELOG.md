# Changelog

Notable changes to Blood Moon are documented in GitHub release notes.

## [Unreleased]

### Fixed

- Players no longer lose items to encounters. The Witch no longer downgrades armour or scatters inventories, the Clown no longer takes or shuffles hotbar items, the Ghost only blocks the held slot for four seconds and no longer throws or deletes items lying on the ground, the Scarecrow never touches the helmet slot, and the Zombie no longer spoils food or wears down armour faster.
- Fires no longer spread after a Blood Moon. Storm lightning is now only visual, and fire cannot spread or burn blocks during the event and for ten minutes after it. The plugin no longer changes the world's fire game rule. If the server ever crashed during a Blood Moon, check `fire_spread_radius_around_player` once (default 128).
- Encounters no longer change real blocks: villagers, crops, leaves, anvils, levers, lamps, and sheep are safe.
- The Scarecrow's drain can be survived and broken. It affects players only, no longer weakens them, heals half of the damage that lands, and is limited to 10% of his health per use. Deal 12 damage, move 9 blocks away, or break line of sight to stop it and leave him open.
- Special enemies now also appear near players on their own during a Blood Moon, as intended. They no longer rely only on replaced natural spawns.
- The Witch's Mirror Image now creates copies of the Witch instead of random creatures.
- Vampire damage no longer overrides protection plugins.
- The Scarecrow's Reap and the Vampire's Execution Dash no longer kill outright. Armour and totems count.
- The Zombie and Werewolf now really move faster in their final phase.
- Werewolf infection no longer logs errors after a player disconnects, and all lingering effects end with the event.
- Summoned creatures are no longer saved to the world and cannot pick up player drops.

### Changed

- All seven enemies are rebuilt. They keep their skins and now wear animated 3D add-ons, such as the Vampire's cape, the Clown's curls and balloon, and the Scarecrow's straw hat, crow, and scythe. Parts tear off in later phases and fall off on death.
- Every spell has its own pose, a visible wind-up of at least half a second, and an opening afterwards. Several long spells break when the enemy takes enough damage.
- New entrances: the Vampire arrives as a bat, the Zombie climbs out of the ground, the Scarecrow hangs on his post and only moves while nobody looks, and the Ghost is an empty veil until a light reveals it.
- The Witch's Mirror Image shows real reflections. Her hat bends the right way only on the real Witch, and striking a reflection curses the attacker.
- Default health is higher to match longer, more readable fights: Vampire 90, Clown 80, Zombie 110, Witch 80, Scarecrow 120, Ghost 50, Werewolf 120. Each additional fighter adds 60%. Values you changed yourself are kept.
- Each Blood Moon has an omen and a line-up of four enemies. Spawning slows down while enemies are already near.
- Health bars are now part of the enemy instead of separate armour stands.
- Enemies ignore damage from their surroundings, such as lava, suffocation, or campfires.

### Added

- Rare events: Blood Coven, Silent Field, and Wild Hunt. Test them with `/bloodmoon event`.
- Rare forms of every enemy with other colours, one in twelve.
- Ten signature items with unique powers, guaranteed after ten kills without one. `/bloodmoon give` hands them out.
- `/bloodmoon ledger`, a book with kills, finds, survived nights, and hints (permission `bloodmoon.ledger`).
- `bloodmoon.max-enemies-per-player` (default 3) limits all special enemies together around one player. `bloodmoon.spawn-chance`, `bloodmoon.enemies-per-night`, and the `special-events` section are new as well.
- Everything an event creates is tracked, removed when it ends, and never saved. Leftovers of a crashed server are removed when their chunk loads.

### Removed

- Phase messages in chat and the `/bloodmoon messages` command.
- Witch spells Armor Curse, Inventory Spell, and Zombifying; Clown hotbar shuffle; Scarecrow Bloom and crop eating; Werewolf Devour.
- The Witch no longer sends back every arrow, so bows work against her.
- Old named drops without a function, replaced by the signature items.
- Unused settings `vampire.skin-url`, `clown.balloon-cap`, `clown.twisted-teleport-*`, `zombie.horde-call-radius`, and `zombie.plague-burst-radius`. They are removed from existing files.

## [2.0.0] - 2026-09-30

### Changed

- Replace Citizens and Sentinel with Blockfolk's plugin-owned temporary NPC API for all seven bosses, ghost echoes, and witch mirror clones.
- Preserve encounter controllers, phases, abilities, health, armor reductions, effects, rewards, event scheduling, and admin commands.
- Use Blockfolk native navigation and skin resolution; animate mannequin hands and held items without Citizens reflection.
- Route boss damage and death through Bukkit events, including player projectile damage and existing custom death sequences.
- Require Paper 26.2, Java 25, and Blockfolk 1.3.0 or newer. Upgrade Blockfolk before installing BloodMoon 2.0.

### Removed

- Remove Citizens/Sentinel dependencies, traits, and integration hooks. No saved Blockfolk administrator NPC presets are created by encounters.

## [1.0.0]

- Added the initial Blood Moon event with seven custom NPC encounters.

