# core/network COMPLEX.md

## Flag crafting recipes are `questown:town_crafting` data (#531)

The flag's crafting rows are recipes of type `questown:town_crafting`
(`data/questown/recipes/town_crafting/*.json`; `TownCraftingRecipe` + its serializer, registered
by `TownCraftingInit`). Each names an `ingredient` or a `blocks_of_progress` cost, a `result`, an
`order`, an optional `hint` and `advancement` (the wand's `WandGet`), and optional gates:
`unlocked_by_quest`, `waits_for_a_room_that_needs_it` and `past_onboarding_only`.

```mermaid
flowchart TD
    Screen["FlagCraftingScreen\n(TownCraftingRecipe.all(rm), sorted by order)"] -->|"row hidden unless shows(posted, rooms, pastOnboarding)"| Click[craft button]
    Click --> Msg["FlagCraftMessage(flagPos, recipeId)"]
    Msg --> Check{"byId found and\nnot hidden for this town?"}
    Check -- no --> Log[log and refuse]
    Check -- yes --> Craft["TownCraftingRecipe.craft(player, flagPos)\n(take the item or the BOPs, give the result linked to the flag)"]
```

- `shows` runs on both sides: the screen hides a row, and the server refuses a craft for a hidden
  one (a stale or forged packet). "Posted rooms" are the room recipes of the town's posted quests.
- The recipes are not vanilla-craftable (`matches` is false, `isSpecial` is true); only
  `craft` makes them. The village/growth driver calls the same `craft`, so the player path and
  the agent path cannot drift (AGENTS.md "A dev command is a thin wrapper").
- The mineshaft (stone stairs, shown once the mineshaft room quest is posted) replaced the removed
  item-on-flag stamping (`blocks/COMPLEX.md`). The wand recipe fires the `WandGet` advancement
  (journal entry 003) for a player with the flag's notifications on.

## `TownCraftingRecipe.craft` — capture the display name before `add()`

The "Created X" chat line must name the item **before**
`player.getInventory().add(crafted)` runs (`nameBeforeAddEmptiesTheStack`). On success `add`
shrinks the passed stack to count 0, and vanilla `ItemStack.getItem()` on an empty
stack returns `Items.AIR` (`if (isEmpty()) return Items.AIR;` — verified
in the 1.20.6 bytecode, not just an NBT round-trip). Reading
`getHoverName()`/`getItem()` after the delivery therefore resolves the
name through vanilla Air: the 2026-10-11 "Created Air" report
(`.scratch/day1-playtest-2026-10-11/welcome-mat-craft-chat-says-created-air.md`).
The item itself always landed correctly; only the post-consumption name
was wrong. Any new craft/give path that reports a name must capture it
first.

Diagnostic corollary: a log line showing `item=minecraft:air` for a
stack that was just built from a mod holder does **not** mean the
registry/holder is broken — check whether the log runs after an
`Inventory.add`/`drop`/`shrink` on that stack.

## UnlockJobMessage names the villager, not its UUID (2026-10-20 playtest)

The unlock broadcast passed the raw villager `UUID` to `Compat.translatable`; 1.20.6
`TranslatableContents` accepts only Component/Number/Boolean/String and threw
(`IllegalArgumentException ... Was given <uuid> for messages.jobs.unlocked_by_mod`), so the
unlock happened but the message task died (1.20.1's accepts any argument, so it would
only have printed the raw UUID). It now passes `VillagerHolder.labelFor(uuid)` (display
name, or a shortened UUID), pinned by `VillagerHolderLabelTest` (the static `VillagerHolder.label` rule); the crash itself is
TranslatableContents-bound (the live stack trace was the red).

## Possibly-empty stacks go through `Compat.writeItem` (2026-10-23 playtest r12 #10)

`SyncBlockItemMessage` carries a plate's / food display's / axe rack's slot, which is empty when
the block is placed. 1.20.6's `ItemStack.STREAM_CODEC` throws "Empty ItemStack not allowed" on an
empty stack, and an encode failure on a clientbound payload dropped the player's connection (a
kick loop on every rejoin), so the message reads and writes through `Compat.writeItem` /
`Compat.readItem`. On 1.20.1 those are `FriendlyByteBuf.writeItem` / `readItem`, which carry an
empty stack; 1.20.6's use `ItemStack.OPTIONAL_STREAM_CODEC`. Use them for any stack that can be
empty. Pinned by `SyncBlockItemMessageTest`.

## ChangeVillagerJobMessage: after-trip chat line (2026-10-30)

With `afterTrip`, the handler also tells the sender which job the villager takes when back
(`message.questown.switch_after_trip`); `gui/COMPLEX.md` "Switch after this trip says so". The
villagers-tab sync (`MultiStatusScreenSyncMessage`) now also carries the pending after-trip job per
villager (a UUID → JobID map after the morning-change set).
