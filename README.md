<p align="center">
  <img src="images/plugin-logo.png" alt="Cobbleworks - Blood Moon Plugin artwork" width="256" height="256" />
</p>
<h1 align="center">Cobbleworks - Blood Moon Plugin</h1>
<p align="center">
  <b>Turn selected nights into high-pressure server events with seven distinct NPC encounters.</b><br>
  <b>Configure event frequency, difficulty, abilities, rewards, worlds, and encounter population.</b>
</p>
<p align="center">
  <a href="https://github.com/Cobbleworks/BloodMoon-Plugin/releases"><img src="https://img.shields.io/github/v/release/Cobbleworks/BloodMoon-Plugin?include_prereleases&style=flat-square&color=4CAF50" alt="Latest Release"></a>&nbsp;&nbsp;<a href="https://github.com/Cobbleworks/BloodMoon-Plugin/blob/main/LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="License"></a>&nbsp;&nbsp;<img src="https://img.shields.io/badge/Java-25+-orange?style=flat-square" alt="Java Version">&nbsp;&nbsp;<img src="https://img.shields.io/badge/Minecraft-26.2-green?style=flat-square" alt="Minecraft Version">&nbsp;&nbsp;<img src="https://img.shields.io/badge/Platform-Paper-yellow?style=flat-square" alt="Platform">
</p>

BloodMoon Event turns selected Minecraft nights into server-wide encounters. During an active event, temporary Blockfolk NPCs spawn around players, use distinct combat mechanics, and disappear cleanly at sunrise. Administrators can configure eligible worlds and encounter values, test individual enemies, or change the active difficulty without restarting the server.

## Core Features

- Seven special enemies with their own entrance, body language, and 3D add-ons: Vampire, Clown, Zombie, Witch, Scarecrow, Ghost, and Werewolf
- Every spell has a visible wind-up, a strike, and an opening to hit back
- An omen and a line-up of four enemies make each Blood Moon different
- Three rare events: Blood Coven, Silent Field, and Wild Hunt
- Signature items with unique powers, and a ledger that collects kills, finds, and hints
- Enemies grow tougher with every player who joins the fight
- Four live difficulty profiles that alter health, rewards, experience, and ability cadence
- No changes to real blocks, no lost items, and automatic cleanup of everything an event creates

## Supported Platforms

- Minecraft 26.2
- Paper or a compatible Paper fork
- Java 25 or newer
- Blockfolk 1.4.0 or newer

## Table of Contents

1. [Core Features](#core-features)
2. [Supported Platforms](#supported-platforms)
3. [Installation](#installation)
4. [Third-Party Plugins](#third-party-plugins)
5. [How Blood Moons Work](#how-blood-moons-work)
6. [Special NPCs](#special-npcs)
7. [Rare Events](#rare-events)
8. [Signature Items and Ledger](#signature-items-and-ledger)
9. [Configuration](#configuration)
   - [Event Settings](#event-settings)
   - [NPC Settings](#npc-settings)
   - [Bleed Settings](#bleed-settings)
   - [Difficulty Profiles](#difficulty-profiles)
10. [Commands](#commands)
11. [Permissions](#permissions)
12. [Performance and Operations](#performance-and-operations)
13. [Building From Source](#building-from-source)
14. [License](#license)
15. [Screenshots](#screenshots)

## Installation

1. Install [Blockfolk 1.4.0 or newer](https://github.com/Cobbleworks/Blockfolk-NPC-Plugin/releases) on Paper 26.2 with Java 25.
2. Download the latest BloodMoon jar from [Releases](https://github.com/Cobbleworks/BloodMoon-Plugin/releases).
3. Stop the server and place the Blockfolk and BloodMoon plugin jars in `plugins/`.
4. Start the server once to generate `plugins/BloodMoon-Event/config.yml`.
5. Add every world that should receive natural Blood Moons to `bloodmoon.worlds`.
6. Run `/bloodmoon status` to verify the setup. Use `/bloodmoon spawn vampire` while looking at a safe test location to check NPC creation.

BloodMoon requires Blockfolk's temporary NPC API. Upgrade Blockfolk before BloodMoon. An existing `config.yml` is updated once: health values that were never changed get the new defaults, and everything you have set yourself, including worlds and skins, is kept.

## Third-Party Plugins

| Plugin | Required | Purpose |
|--------|----------|---------|
| [Blockfolk](https://github.com/Cobbleworks/Blockfolk-NPC-Plugin) 1.4.0+ | Yes | Supplies temporary mannequins, skins, native pathfinding, and looking. |

BloodMoon owns each encounter's abilities, damage effects, phases, and rewards; Blockfolk supplies their visible NPCs and navigation. Enemies, mirror images, and false scarecrows are owned by BloodMoon and never saved as administrator NPC presets. They are removed on death, event end, clear, or shutdown.

## How Blood Moons Work

- At the start of each night, every configured world receives one natural event roll.
- `bloodmoon.chance` is a **1-in-N** value. The default `24` means a one-in-24 chance, not 24 percent.
- A successful roll picks an **omen** (Crimson Fog, Black Wings, Howling Wind, Restless Graves, or Silent Night) and a line-up of four enemies. The omen always announces one of them.
- Every ten seconds an enemy of the line-up may look for a player. The more enemies are already near, the less often this happens.
- A small share of naturally spawning monsters is also replaced by enemies of the line-up (`bloodmoon.special-mob-replace-chance`).
- About one Blood Moon in three brings a single rare event.
- One enemy in twelve is a rare form with other colours. It always drops its signature item.
- At sunrise, on an admin stop, or during plugin shutdown, active NPCs and their linked effects are cleaned up.
- NPCs created with `/bloodmoon spawn` do not require an active Blood Moon, making the command suitable for testing.

## Special NPCs

| NPC | Appearance | How it fights |
|-----|------------|---------------|
| Vampire | Collar and a flowing cape | Follows you as a bat, drinks blood through a stream you can break, marks victims with Hemoplague, sends bat swarms, and melts into a pool. |
| Clown | Violet curls, hat, and balloon | Performs until you come close. Juggles, throws bunnies and a giant duck, drops anvils, leaves a bad present, and plays dead once. |
| Zombie | Bare ribs, a coffin lid on his back, and a broken shackle | Climbs out of the ground and can be hurt early. Spits acid, grabs from below, calls a horde, and stands up again unless he is finished on the ground. |
| Witch | Crooked hat and a floating book | Creates mirror images: only the real hat bends the right way. Lightning marks, hex circles, a cage, and thrown potions. |
| Scarecrow | Straw hat, crow, and scythe | Hangs on his post and comes closer only while nobody looks. Slow, heavy, readable blows, a drain that can be broken, and a face you should not stare at. |
| Ghost | An empty veil with a lantern | Takes little damage until a light reveals it. Throws furniture, sends echoes, and freezes one hotbar slot for four seconds. |
| Werewolf | Ears, tail, mane, and claws | Leaps, tears, howls, calls a pack, and drops to all fours near the end. |

Every enemy shows a segmented health bar above its head. Fights are explained through poses, warnings on the ground, and sound, never through chat. Each additional fighter adds 60% of the enemy's health.

Encounters never take, move, or change player items, and they never place or break real blocks. During a Blood Moon and for ten minutes after it, storm lightning is only visual and fire cannot spread or burn blocks in that world.

## Rare Events

| Event | What happens |
|-------|--------------|
| Blood Coven | Three acolytes hold a shield around an Alpha Witch. Each guards one of her spells, and defeating an acolyte takes that spell away from her. After three minutes she absorbs whoever is left. |
| Silent Field | Nine scarecrows stand in a ring and move only while nobody looks. One of them is alive. Hitting a wrong one releases its crows. |
| Wild Hunt | A howl marks one well-armoured player under open sky. A werewolf and its pack hunt that player for two minutes. Ten seconds under a roof end the hunt; trees do not count. |

The coven and the field appear on open, natural ground 40 to 90 blocks from a player and keep away from doors, crops, containers, and other signs of a base. They consist of display entities only, so nothing is built or destroyed.

## Signature Items and Ledger

Everyone who took part in a kill has a 10% chance of the enemy's signature item, and the tenth kill in a row without one always gives it. Only its owner can pick it up.

| Item | Source | Power |
|------|--------|-------|
| Crimson Fang | Vampire | Heals one heart for each slain monster. |
| Bunny Bomb | Clown | Thrown explosive that harms monsters only. |
| Rotten Heart | Zombie | Five minutes without poison and wither. |
| Mirror Shard | Witch | Leaves a copy of you that distracts nearby monsters for six seconds. |
| Harvest Scythe | Scarecrow | Reaps and replants ripe crops in a 3x3 area. |
| Warden Light | Ghost | Shows invisible creatures nearby and reveals the Ghost. |
| Moonfang | Werewolf | Makes monsters bleed. |
| Alpha's Grimoire | Blood Coven | Casts one of the three acolyte spells against monsters. |
| Effigy | Silent Field | Keeps monsters from spawning within 24 blocks for one night. |
| Hunter's Horn | Wild Hunt | Calls two spirit wolves for 30 seconds. |

None of these powers affects other players. `/bloodmoon ledger` opens a book with your kills, finds, survived nights, and a hint for every enemy and event.

## Configuration

The generated `config.yml` is the source of truth for event and NPC values. Use `/bloodmoon reload` after editing it.

### Event Settings

| Key | Default | Purpose |
|-----|---------|---------|
| `bloodmoon.chance` | `24` | One-in-N chance evaluated when a configured world reaches night. |
| `bloodmoon.worlds` | `[world]` | Worlds eligible for natural Blood Moons. |
| `bloodmoon.spawn-chance` | `0.5` | Chance every ten seconds that an enemy looks for a player. Lower while others are near. |
| `bloodmoon.special-mob-replace-chance` | `0.08` | Chance that a naturally spawning monster is replaced by an enemy of the line-up. |
| `bloodmoon.enemies-per-night` | `4` | How many of the seven enemies take part in one night. |
| `bloodmoon.max-enemies-per-player` | `3` | Upper limit for all special enemies together around one player. |
| `special-events.chance` | `0.33` | Chance that a Blood Moon brings a rare event. |
| `special-events.coven`, `.field`, `.hunt` | `true` | Switches single rare events on or off. |
| `special-events.coven-skin-*` | empty | Signed skin of the Alpha Witch. Empty means she wears the Witch's skin. |
| `messages.event-start` | `§4- THE BLOOD MOON RISES -` | Event start announcement. |
| `messages.event-end` | `§6The Blood Moon fades... for now.` | Event end announcement. |

### NPC Settings

Each NPC section supports `health` (for one fighter), `spawn-radius`, `max-per-player` (`0` switches the enemy off), and signed Minecraft skin texture values. Some encounters provide additional tuning:

| Section | Extra Controls |
|---------|----------------|
| `vampire` | Minimum and maximum stalking duration |
| `clown` | Manic threshold and cadence, and snap radius |
| `zombie` | Infection timing and damage, infection jump radius, and health after standing up again |

The Witch, Scarecrow, Ghost, and Werewolf sections expose their base health, spawn radius, population cap, and skin. Keep `max-per-player` conservative: raising the value increases both encounter density and tick work.

### Bleed Settings

| Key | Default | Purpose |
|-----|---------|---------|
| `bleed.chance` | `0.4` | Chance for a qualifying hit to apply bleed. |
| `bleed.damage-per-tick` | `1.0` | Damage dealt by each bleed tick. |
| `bleed.interval-ticks` | `40` | Time between bleed ticks. |
| `bleed.max-stacks` | `2` | Maximum simultaneous stacks on one target. |

### Difficulty Profiles

Difficulty starts at `medium` after a server start and can be changed for the current session.

| Profile | Non-Vampire Health | Rewards | Experience | Ability Interval |
|---------|--------------------|---------|------------|------------------|
| `easy` | 0.85x | 0.90x | 0.90x | 1.12x |
| `medium` | 1.00x | 1.00x | 1.00x | 1.00x |
| `hard` | 1.20x | 1.25x | 1.25x | 0.85x |
| `nightmare` | 1.38x | 1.55x | 1.60x | 0.72x |

A lower ability interval means abilities occur more frequently. The profile is not written to `config.yml`.

## Commands

`/bm` is an alias for `/bloodmoon`. Administrative commands require `bloodmoon.admin`.

| Command | Description |
|---------|-------------|
| `/bloodmoon start [world]` | Set the world to night and force-start an event. A player may omit the world. |
| `/bloodmoon stop [world]` | Stop one world's event, or all active events when no world is supplied. |
| `/bloodmoon status` | Show active worlds, tonight's omen and line-up, chance, difficulty, NPC counts, and the next roll window. |
| `/bloodmoon spawn <type> [player] [rare]` | Spawn an NPC at the block a player is looking at, or near the named player. `rare` spawns the rare form at the block you look at. Console must supply a player. |
| `/bloodmoon event <coven\|field\|hunt> [player]` | Start a rare event near a player, also without a Blood Moon. |
| `/bloodmoon give <item> [player]` | Give a signature item, for example `crimson_fang`. |
| `/bloodmoon ledger` | Open your Blood Moon ledger. |
| `/bloodmoon clear [world]` | End events and remove everything they created in one world or across all worlds. |
| `/bloodmoon reload` | Reload the configuration. Enemies that spawn afterwards use the new values. |
| `/bloodmoon enable <world>` | Add a loaded world to the natural-event list and save the change. |
| `/bloodmoon disable <world>` | Remove a world from the list, save the change, and stop its active event. |
| `/bloodmoon chance <1-100>` | Set a temporary one-in-N chance override for the current session. |
| `/bloodmoon difficulty <profile>` | Select `easy`, `medium`, `hard`, or `nightmare` for the current session. |
| `/bloodmoon healthbar` | Show health-bar information to the player running the command. |

Spawn types are `vampire`, `clown`, `zombie`, `witch`, `scarecrow`, `ghost`, and `werewolf`.

## Permissions

| Permission | Default | Description |
|------------|---------|-------------|
| `bloodmoon.admin` | Operators | Access to event administration and manual NPC spawning. |
| `bloodmoon.ledger` | Everyone | Access to `/bloodmoon ledger`. |
| `bloodmoon.healthbar` | Everyone | Access to `/bloodmoon healthbar`. |
| `bloodmoon.notify` | Everyone | Receive Blood Moon notifications. |


## Performance and Operations

- Keep per-player limits at or near their defaults on populated servers; every enemy wears up to a few dozen display entities.
- Enable only worlds that should actually host Blood Moons.
- Monitor server tick rate after increasing population limits or using the faster difficulty profiles.
- Use `/bloodmoon clear [world]` if a test encounter needs to be removed without waiting for sunrise.
- Skin texture and signature values are public Minecraft profile properties supported by Blockfolk. Avoid hand-editing them unless you are deliberately replacing a skin.

## Building From Source

Requirements: Java 25 or newer and Maven 3.6 or newer.

```bash
git clone https://github.com/Cobbleworks/BloodMoon-Plugin.git
cd BloodMoon-Plugin
mvn clean package
```

The compiled jar is written to `target/`.

## License

This project is licensed under the [MIT License](LICENSE).

## Screenshots

<table>
  <tr>
    <th>Clown Bunny Bomb</th>
    <th>Ghost Freeze Effect</th>
  </tr>
  <tr>
    <td><a href="images/screenshot-clown-bunny-bomb.png"><img src="images/screenshot-clown-bunny-bomb.png" alt="Clown Bunny Bomb" width="450"></a></td>
    <td><a href="images/screenshot-ghost-freeze.png"><img src="images/screenshot-ghost-freeze.png" alt="Ghost Freeze Effect" width="450"></a></td>
  </tr>
  <tr>
    <th>Scarecrow Flame Storm</th>
    <th>Vampire Hemoplague</th>
  </tr>
  <tr>
    <td><a href="images/screenshot-scarecrow-flame-storm.png"><img src="images/screenshot-scarecrow-flame-storm.png" alt="Scarecrow Flame Storm" width="450"></a></td>
    <td><a href="images/screenshot-vampire-hemoplague.png"><img src="images/screenshot-vampire-hemoplague.png" alt="Vampire Hemoplague" width="450"></a></td>
  </tr>
  <tr>
    <th>Witch Cage Magic</th>
    <th></th>
  </tr>
  <tr>
    <td><a href="images/screenshot-witch-cage.png"><img src="images/screenshot-witch-cage.png" alt="Witch Cage Magic" width="450"></a></td>
    <td></td>
  </tr>
</table>
