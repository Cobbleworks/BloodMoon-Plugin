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

### Added

- `bloodmoon.max-enemies-per-player` (default 3) limits all special enemies together around one player.

### Removed

- Phase messages in chat and the `/bloodmoon messages` command.
- Witch spells Armor Curse, Inventory Spell, and Zombifying; Clown hotbar shuffle; Scarecrow Bloom and crop eating; Werewolf Devour.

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

