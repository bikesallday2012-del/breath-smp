# BREATH SMP 2.0 (Fabric 1.21.11, server-side)

**This source has not been compiled.** The first GitHub build is the real test.

## Build it
1. Unzip, then upload the CONTENTS of the `breath_smp` folder to a new GitHub repo,
   so `build.gradle` is at the top level.
2. The web uploader often skips the hidden `.github` folder. If so: Add file > Create new file,
   name it `.github/workflows/build.yml`, paste in the contents of that file, commit.
3. Open the Actions tab and wait for the run.
4. Green: download `breath_smp-jar`, unzip it, use `breath_smp-2.0.0.jar` (not the `-sources` one).
   Red: copy the lines containing `error:` or `What went wrong`.

## Install
Put the mod jar and Fabric API (for 1.21.11) in the server's `mods` folder. The server needs
Fabric Loader 0.17.3 or newer and Java 21. Players install nothing.

## Play
- Activate: sneak and right-click with any item in your offhand, main hand empty or holding
  something with no right-click use (a sword is fine). Or run `/ability use`.
  A ready ability takes priority over the offhand item, so sneak-blocking with an offhand
  shield will trigger it.
- `/ability` shows yours, `/ability list` shows all 20.
- Operators: `/ability set <player> <ABILITY>`
- Data: `config/breath_smp/players.json`

## Ability Reroll (crafting table)

    Diamond Block | Gold Block      | Diamond Block
    Gold Block    | Netherite Ingot | Gold Block
    Diamond Block | Gold Block      | Diamond Block

Right-click it to reroll. Blocked for 15 seconds after player-versus-player combat.

## Designed by Claude (your spec was cut off after Frost's cooldown)
Frost's cooldown (55s), abilities 12-20, the reroll recipe and the 15s combat tag.

| Ability | Passive | Active | Cooldown |
|---|---|---|---|
| Inferno | Fire Resistance | Fire burst around you | 55s |
| Guardian | Health Boost I | Absorption IV, Resistance II | 70s |
| Phantom | Night Vision | Invisibility, Speed III | 60s |
| Shadow | Speed I | Teleport behind target, blind it | 45s |
| Gravity | Jump Boost I | Pull and slow enemies | 55s |
| Shockwave | Resistance I | Blast enemies away | 50s |
| Venom | Speed I | 4 poisoning hits | 55s |
| Phoenix | Regeneration I below 40% health | Heal and Regeneration III | 75s |
| Tracker | Haste I | Reveal enemies, Speed II | 50s |

## Not verified
- Compilation and in-game behavior. Method names were checked against Fabric's Yarn 1.21.11
  mappings, but not every parameter type.
- Version numbers in `build.gradle`, especially Yarn `build.6`.
- ViaVersion, Lunar Client and OneClient were not tested.
- Ability balance. Expect to adjust numbers after playing.
