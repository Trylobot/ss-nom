# The Nomads — Unofficial Fork

mordzerat maintains this fork of [Trylobot’s original mod](https://github.com/Trylobot/ss-nom) for [Starsector](https://fractalsoftworks.com/category/releases/) 0.98.5a-RC10. See the [fork notice](NOTICE.md) and [licensing information](LICENSE).

The Nomads adds the Nur system, new ships and weapons, and the wandering Nomad Armada. At the heart of the Armada is the Oasis, a mobile habitat that serves as the Nomads’ home among the stars.

[Project page](http://trylobot.github.io/ss-nom) · [Forum thread](http://fractalsoftworks.com/forum/index.php?topic=162) · [Source code](https://github.com/mordzerat/ss-nom) · [Release notes](RELEASE_NOTES.md)

## Finding the Armada

The Oasis leaves Nur with eight escort fleets. In a new campaign the Nomads start hostile to other factions except the player, neutrals, independents, and scavengers.

Buy a **Hallucinomagnetic Locator** from a Nomad contact for **10,000 credits**. Keep it in your cargo and activate **Oasis Deep-Dream** in hyperspace to see the bearing to the Armada. The ability consumes one unit of recreational drugs per week.

If the Oasis is destroyed, its escorts scatter. For the next 30 days, one Oasis is available for purchase on the open market at Naeran Orbital Storage & Resupply above Eufariz in Nur.

## Nur station

In new campaigns, a Nomad comm relay orbits Eufariz to keep the station connected.

- **Naeran Biosphere** produces enough food, organics, and domestic goods for the station's population while operational.
- **Shipbreaking Center** uses heavy machinery to recover metals and transplutonics from derelicts.
- **Frontier** grants +1 stability when the station has enough supplies and heavy armaments.
- **Vice Demand** grants +10% colony income when the recreation decks have enough recreational drugs and luxury goods.

The Missions menu offers ten scenarios for trying out Nomad ships and weapons outside the campaign.

## Requirements

- [Starsector 0.98.5a-RC10](https://fractalsoftworks.com/category/releases/)
- [LazyLib 3.0](https://fractalsoftworks.com/forum/index.php?topic=5444.0)
- [GraphicsLib 1.12.4](https://fractalsoftworks.com/forum/index.php?topic=10982.0)
- [Console Commands](https://fractalsoftworks.com/forum/index.php?topic=4106.0) — Use the development build from the [Console Commands repository](https://github.com/LazyWizard/console-commands).

## Optional MagicLib features

Enable [MagicLib 1.6.4](https://fractalsoftworks.com/forum/index.php?topic=25868.0) for the following features.

- **Bounty board** — Look for *A Second Voice* at Naeran Orbital Storage & Resupply. From level 4, *The Empty Escort* can appear at Nomad and independent markets. From level 6, return to Nur with neutral or better Nomad relations for *The Returning Swarm* and a chance to recover the Queen Bee carrier *Long Summer*.
- **Gecko Guard** — With live Geckos deployed, use the Oasis subsystem key shown on the combat HUD. For six seconds the Oasis takes 20% less armor and hull damage, and its Geckos deal 50% more damage to missiles and fighters. Activation costs 5% of base flux capacity. The HUD tracks drones and the 24-second cooldown.
- **Royal Vanguard paintjobs** — Dock at Naeran to unlock the Wurm livery, reach Welcoming relations for the Komodo, and field five different active Nomad hull classes for the Scorpion.
- **Seven achievements** — Earn one for each paintjob milestone, following the Oasis signal, trading survey data, buying the Oasis, and completing all three contracts in one campaign.
- **Engine and missile trails** — Look for the Roadrunner’s twin gold wakes at speed and distinct trails on fusion torpedoes and Retribution missiles.

## Installation

1. Install the three required mods listed above.
2. Extract the full release into Starsector’s `mods` directory. Check that `mods/ss-nom/` contains `mod_info.json` and the `data`, `graphics`, `jars`, and `sounds` folders.
3. Open the Starsector launcher, select **Mods**, and enable **The Nomads** and its dependencies.
4. Start a new campaign to explore Nur.

## Building from source

Building the optional features requires MagicLib in the game’s mods directory. With JDK 17, Starsector, MagicLib, and the required mods installed, run the following command in PowerShell from the repository root.

```powershell
./build.ps1 -Test
```

The script compiles the Java sources, validates ship variants and station inventory, runs simulated colony and restocking tests, and writes `jars/TheNomads.jar`. Use `-Game` and `-Jdk` to specify custom installation paths.

## Credits

- **Trylobot** — Design, programming, and artwork
- **Cycerin** — Sound effects
- **Snrasha** — Additional programming
- **PokerChen** — Lore
- **Deathfly** — New editor
- **HELMUT** — Additional artwork
