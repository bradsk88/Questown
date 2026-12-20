Flagpole UI. Today a flag the player discovers in the world is already fully built, but one the player places only has the base. Add a UI on the flag for managing the flagpole, so players can build the full pole from the UI without putting down scaffolding blocks to reach the top.

Layout: item slots in a T shape. Each slot stands for a BlockPos in the world.
- Bottom: the flag base (display only), so players can tell what they're looking at.
- The vertical bar (probably 2 slots) above the base accepts only wall blocks (e.g. stone wall, which the flag's look was based on).
- The horizontal bar of the T accepts banner items.

Putting an item in a slot places it in the world at that slot's position. If the real block at a slot's position is anything other than a wall/fence or a banner, the slot shows as disabled and won't take items; its tooltip explains why.

Bonus: special items that only work as part of the flagpole. For example, the chicken statue could become a "totem pole"-style block that fits into the pole: when the chicken arc finishes, the chicken disappears and "becomes part of the flag" through that totem block. Other totems would be rare finds in the world or unlocked by Questown-related feats.
