# RotP: Doctor Wu (addon for JoJo: Ripples of the Past, 1.16.5)

**Doctor Wu** - the body-less gravel Stand of Wu Tomoki (JoJolion ch. 78-82), built from what the
[JoJo Wiki](https://jojowiki.com/Doctor_Wu) documents. No Stand entity; it's an inborn power
(`NoManifestationStandType`). **Mod must be installed on both server and clients** (own network channel).

## Building the jar
This project uses the official RotP Addon Example template's build setup (RotP `1.16.5-0.2.2-snapshot-250108-c`,
Forge 36.2.34, Gradle 7.3.3, JDK 8), so it builds the same way that template does:

    ./gradlew build        # jar appears in build/libs/

Put the jar in `mods/` next to Ripples of the Past 0.2.2 (1.16.5). If you have no local setup, push the project to
GitHub: the included `.github/workflows/build.yml` builds the jar for you under the Actions tab.

## Abilities
| Slot | Ability | Unlock | Canon basis |
|---|---|---|---|
| Right | **Gravel Transformation / Reform** (toggle) | start | He breaks his body into small independently controlled stones and reassembles. |
| Left | **Gravel Cloud** | resolve 1 | Inhaled gravel causes an allergic reaction; he can mix in ground-up sleeping pills. No damage: the pieces have no power of their own. |
| Left | **Bone Possession** | resolve 2 | Gravel enters the body, fuses with bones, a "beacon" rock paralyzes the victim, then he controls its movements. |
| Left | **Controlled Strike** | resolve 2 | While possessing: ranged mobs shoot where you aim (his Mitsuba-arrows trick), creepers ignite. |

### Gravel form
- A swarm of ~240 gravel pieces simulated per piece on the client (springs, drag, wind, loose-grit sag, ground bounce);
  hovers as a humanoid when still, smears into a trail when fast, **balls up tight when you sneak**.
- **Gaps:** your hitbox shrinks to **0.1 x 0.1 blocks** (`DustForm.GRAVEL_HITBOX`). You fit through any gap bigger than
  a tenth of a block: chiseled / bit-carved blocks (Chisels & Bits and similar - collision follows the block's real shape),
  trapdoors, panes, fences, pipes and slits. Canon: he travels through a hospital's water supply and sprinkler system.
  Reforming needs room for a body; it finds a spot nearby or refuses ("No room to reform here").
- **Speed:** the wiki gives no speed value (Range Irrelevant Stand, no stats) - only that he "quickly catches up" with
  fleeing people. You drift at **2x creative flight speed** (`DustForm.FLY_SPEED = 0.10`; creative is 0.05). Change it there.
- Can't be hurt (each blocked hit costs stamina); can't punch or use items (the granular state limits action).
- **Stuck:** cobwebs and honey pin you (no flight, stamina drain) - the in-game version of canon's medical tape / cement.
  Water is *not* a weakness (he travels through water pipes).

### Bone Possession
1. Target a mob within 10 blocks: you turn to gravel, the swarm streams into its head, it is paralyzed (~1.2 s).
2. Your **view moves into the mob's head**. Mouse = it looks, WASD = it walks (hops 1-block steps; flyers fly where you look),
   left click = it attacks. F5 shows the gravel fused through it. You take no damage.
3. Sneak / Gravel Transformation to leave. Also ends on mob death, timeout (30 s + 10 s per resolve level) or 0 stamina.
Mobs only (not players, Ender Dragon, Wither).

In game: `/stand give @s rotp_drwu:dr_wu`, then raise resolve (or test in creative).

## Honest limits
- Written without being able to compile or run it; first build may need small fixes.
- The swarm *visual* only collides with the ground (your real hitbox handles walls); pieces don't collide with each other.
- Possession steers the mob by seating the hidden player in it (so vanilla input packets arrive); mob-specific moves
  (ghast/blaze fireballs, enderman teleport) aren't hooked up. Possessing players isn't implemented.
- Stamina costs, durations and ranges are my balance guesses; icons are placeholders.
