# Running programs

[c0de concept](../concept.md) › Running programs

## Trigger blocks

Processes are started by trigger blocks, which can be placed in any dimension. In the c0de dimension, they can only be placed in the area with negative x or z coordinates (the black area outside of the sheets). There are three kinds of trigger blocks:
  - A **trigger block** starts a process when it receives a redstone pulse: only the rising edge of the signal counts, so switching a lever off or a signal that stays on doesn't start a process.
  - A **timer block** starts a process at a configurable interval.
  - A **debug trigger block** starts a process with a [debug cursor](15-cursor.md#movement) when a player attacks it with a debugging tool.

A trigger block can't start a process if
  - it is not configured yet,
  - the program or function it has been configured with has been deleted since,
  - a process it started is still running,
  - no process ID is available for the program, i.e. all y coordinates between 0 and the maximum build height above the PID position of the program are occupied,
  - the input inventory does not contain an item for every parameter of the function that has no default value,
  - the function has more results than parameters with variable items and the input inventory does not contain enough empty variable items to make up the difference,
  - its output inventory has not enough empty slots for the items the process returns (one per result, one empty variable item per variable item of a parameter without result, the constant items of parameters, and the initialized items it passes through), or
  - (timer block only) it receives a redstone signal. A redstone signal pauses a timer block. A trigger or timer block placed next to a signal that is already on counts as powered from the start (a trigger block waits for the next rising edge). The dialog of a paused timer block says so.

Each trigger block has an owner (the player who configured it last, see [Owner and permissions](12-lib-minecraft.md#owner-and-permissions)), a property that contains the PID while a process is running, two properties that specify the program and the function to run, and a property that contains the exit code and the error of the last process. A timer block also has a property specifying the interval between activations. The user can set these properties in a dialog that opens when the block is right-clicked; once a trigger block has an owner, only the owner and administrators can change its configuration. The dialog has the following elements:
  - a display of the PID of the currently running process
  - a display of the exit code and, if the last process crashed, its error code, message, context and line
  - a dropdown to select the name of the program to run. It is locked while a process is running and is populated with the names of the programs in the c0de dimension.
  - a dropdown to select the function to run. It is locked while a process is running or if no program has been selected. It is populated with the functions of the selected program. Changing the program empties and repopulates this dropdown.
  - (timer block only) an input field for the interval in ticks
  - (trigger block and debug trigger block) a button for the property **Run**, which decides who may start the block: *Only me* (the owner), *Players*, *Mobs* (players and mobs) or *Everyone* (also redstone signals without activator; the default). The activator is the entity that pressed a button, switched a lever (within the last 5 ticks) or stands on a pressure plate touching the trigger block; arrows press buttons for whoever shot them. For a debug trigger block, the activator is the player who clicked it with the debugging tool. Timer blocks start themselves and have no Run property. If the activator isn't allowed, the process doesn't start and the dialog shows the reason.
  - a chest-sized input inventory. Only variable and constant items (not to be confused with VARIABLE and CONSTANT blocks) can be inserted here.
  - a chest-sized output inventory
  - a single-slot inventory that accepts a single block item. Placing a block there changes the texture of the trigger block to that of the inserted block, camouflaging it.

## Starting a process

Starting a process places a PID block on the cursor rail next to the PROGRAM statement (x=4, z=0 relative to the sheet). Its y coordinate is determined by searching for the first air block from y=0 up to the maximum build height. This y coordinate is the PID. A cursor is spawned in the line after it (x=4, y=PID, z=1) and initialized with the data it needs from the trigger block: the dimension and coordinates of the trigger block, the name of the program and the name of the function to run.

The chunks of a sheet with a running process MUST stay loaded until the process has ended.

## Protection of running programs

While at least one process of a program is running, its sheet MUST NOT be changed. In particular,
  - no block can be placed on or removed from the sheet (x=0 to x=31, from the floor up to the maximum build height), neither by players nor by any other means such as pistons, explosions, fluids, commands of other mods or block-placing entities,
  - the dialogs of LABEL, LITERAL and OPERATOR blocks on the sheet open read-only,
  - the wrench, the hammer and the pliers can't be used on the sheet.

The text marker and boots can still be used, as they do not change the program. Players who try to change a protected sheet get a message that names the running processes (program name and PIDs).

## Exchanging data with a process

Data is passed into a process as variable and constant items in the input inventory of the trigger block. Each item is assigned to the parameter of the entry function whose name matches the name property of the item. Its type MUST match the type of the parameter.

When a process ends normally (including an EXIT statement with any exit code), one initialized variable item per result of the entry function is moved from the stack of the cursor to the output inventory. After an EXIT, the results have the values they had when EXIT was executed. The constant items of parameters are returned unchanged, as by the I/O blocks: a constant stays a constant. If the function has fewer results than parameters with variable items, empty variable items are added to make up the difference, so the number of items going into and out of a process is the same.

When a process starts, it takes out of the input inventory
  - one item per parameter with an item,
  - one empty variable item per result without parameter item, and
  - all other initialized variable and constant items. They are passed through unchanged to the output inventory when the process ends, so trigger blocks can be chained: the output of one is fed into the next, which uses only some of the items, and the end of the chain collects everything.

Empty items that are not needed stay in the input inventory. Empty (e.g. uninitialized) variable items can therefore be stacked in the input inventory for several runs.

If there is exactly one block with an inventory adjacent to the trigger block and that inventory has sufficient capacity, all items in the output inventory are transferred to it automatically. An adjacent trigger block counts as a block with an inventory: the items go into its input inventory. A hopper that points into the trigger block doesn't count, so items don't go round in circles.

Hoppers, pipes and cables can access the inventories of a trigger block from all sides: they can put variable and constant items into the input inventory and take items out of the output inventory. A hopper above or beside a trigger block fills its input, a hopper below it empties its output. This way, chains of any length can be built, e.g. trigger block → hopper → trigger block → hopper → chest.

## Ending a process

A process ends when
  - the END of the entry function is reached,
  - a RETURN statement is executed in the entry function,
  - an EXIT statement is executed,
  - the cursor crashes, or
  - the cursor reaches an empty line (which means the entry function was not found; the cursor crashes with UNKNOWN_FUNCTION).

When a process ends, the exit code (0 if no EXIT statement was executed, 15 if the cursor crashed) and, if the cursor crashed, the error are stored in the trigger block. A comparator reading the trigger block (of any of the three kinds) outputs a signal strength equal to the exit code of the last process until the next process is started; while a process runs, and before the first process, it outputs 0. If the cursor crashed, all items the process took from the input inventory are moved to the output inventory unchanged and no result items are created. The cursor entity and the PID block are removed from the c0de dimension.

When a process crashes, its trigger block plays a low note. Processes that end normally are silent, as timer blocks may end processes every few ticks.

## Minecraft blocks

### Trigger block

A non-camouflaged trigger block looks like a transparent block with copper corners and a golden ball in its center. When camouflaged, it looks like the block it is camouflaged as.

A camouflaged block can't be told from the real block next to it: it is drawn as a part of the world like that block, with the same light, shading, biome tint and random variant (e.g. the rotation of grass). With a camouflage that hides what is behind it (stone, not glass or leaves), it also blocks light and hides the faces of its neighbors like that block; the block states `camouflaged` and `opaque` of trigger and display blocks say so. Only the look is taken over: a block camouflaged as glowstone doesn't glow, and a block camouflaged as glass shows the faces between it and the glass blocks next to it, which glass blocks hide from each other.

#### Crafting

```json
{
  "type": "minecraft:crafting_shaped",
  "category": "redstone",
  "pattern": [
    "ABA",
    "BCB",
    "ABA"
  ],
  "key": {
    "A": "minecraft:copper_ingot",
    "B": "minecraft:glass",
    "C": "minecraft:gold_ingot"
  },
  "result": {
    "id": "c0de:trigger_block",
    "count": 8
  }
}
```

### Timer block

A non-camouflaged timer block looks like a transparent block with copper corners and a Minecraft clock in its center. When camouflaged, it looks like the block it is camouflaged as.

#### Crafting

```json
{
  "type": "minecraft:crafting_shaped",
  "category": "redstone",
  "pattern": [
    "ABA",
    "BCB",
    "ABA"
  ],
  "key": {
    "A": "minecraft:copper_ingot",
    "B": "minecraft:glass",
    "C": "minecraft:clock"
  },
  "result": {
    "id": "c0de:timer_block",
    "count": 8
  }
}
```

### Debug trigger block

A non-camouflaged debug trigger block looks like a transparent block with copper corners and a red ball in its center. When camouflaged, it looks like the block it is camouflaged as.

#### Crafting

```json
{
  "type": "minecraft:crafting_shaped",
  "category": "redstone",
  "pattern": [
    "ABA",
    "BCB",
    "ABA"
  ],
  "key": {
    "A": "minecraft:copper_ingot",
    "B": "minecraft:glass",
    "C": "minecraft:redstone_block"
  },
  "result": {
    "id": "c0de:debug_trigger_block",
    "count": 1
  }
}
```

### PID block

A PID block is an almost black block (color #222222). Its northern and southern faces show its own y coordinate (the PID) in green (color #55FF55), its eastern and western faces show the dimension and coordinates of the trigger block that started the process. This block can't be crafted and can't be destroyed by any entity.

## Configuration file

The settings of the mod are stored in the file `config/c0de.properties` of the server (or of the client for single player worlds). The file is created with the default values and a description of every setting when it doesn't exist. Invalid values are reported in the log and replaced by their default values.

| Setting | Default | Description |
|---|---|---|
| `maxBuildHeight` | 255 | Highest usable y coordinate of the c0de dimension (15 to 2031, a multiple of 16 minus 1). It limits the number of processes per program. Changes apply after a restart; lowering the value in an existing world removes all blocks above the new height from the c0de dimension. |
| `stackSize` | 2048 | Number of slots of the stack of a cursor (2048 to 1048576). |
| `tickBudget` | 20 | Milliseconds the processes may take per server tick (1 to 1000). If the steps of all processes take longer, the remaining processes skip the tick and go first in the next one. |
| `sayRadius` | 64 | Radius in blocks for messages of SAY without a player name (1 to 1024). |
| `allowInventoryChanges` | false | See [Owner and permissions](12-lib-minecraft.md#owner-and-permissions). |
| `allowBlockChanges` | false | See [Owner and permissions](12-lib-minecraft.md#owner-and-permissions). |
| `allowSpawning` | false | See [Owner and permissions](12-lib-minecraft.md#owner-and-permissions). |
| `allowTeleporting` | false | See [Owner and permissions](12-lib-minecraft.md#owner-and-permissions). |
| `enableMoveItems` | true | MOVE_ITEMS of c0de/minecraft; `false` switches it off for everyone. |
| `moveItemsStacksPerTick` | 1 | Stacks MOVE_ITEMS moves per tick (1 to 1728). See [Moving items](12-lib-minecraft.md#moving-items). |
| `moveItemsBlocksPerTick` | 128 | Blocks items travel per tick with MOVE_ITEMS (1 to 30000000). |
| `enableCommand` | true | COMMAND of c0de/minecraft; `false` switches it off for everyone. |
