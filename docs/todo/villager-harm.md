Villager harm: villagers get hurt instead of dying. Wanted before the beta release (dev, 2026-12-18).

Why: in the 2026-12-17 playtest the 1.19 cook drowned in water left under a bedroom floor. Nothing rescued it ([rescue] only fires when a villager gives up reaching a target), the player was not told (VisitorMobEntity.remove only logs), and the town had no way back to a cook: the replacement villager's change-job panel offered only "a different, random profession".

Idea (dev's first take):
- When a villager is harmed, it is teleported to a bed it claims and enters an "I got hurt" state. It heals there for a semi-painful amount of time, so the player is pushed to make the town safer.
- Villagers cannot die. If one does die anyway, it is revived in a bed with the hurt status (this may mean restoring the entity).
- The player gets a chat line like a player death message, ideally from the same death-message system: "Villager 1 suffocated in a wall".
- Probably coupled with: hostile mobs targeting and harming villagers, and maybe hunters fighting those mobs while they are in town.

First cut (dev, 2026-12-19): no death, back to a bed, healing state and the chat line, plus hostile mobs
targeting villagers. A server config turns the mob targeting off. Hunters fighting mobs in town is not in the
first cut.

Open: what counts as "harmed" (any damage, or a threshold), what happens when no bed is free, and how long healing takes.
