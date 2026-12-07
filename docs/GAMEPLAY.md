# Alchemy 2048: Gameplay

Slide tiles on a 4-by-4 board and merge matching pairs to make more valuable items. Each tile has a tier: merging two tier 1 tiles makes a tier 2 tile, and so on. Reach tier 11, worth 2048, to win the round.

## Crafting

Place a crafting table in the center, four pistons above, below, left, and right, and copper ingots in the corners.

Use a pickaxe to break the matrix. Pistons cannot move it. Breaking it drops the remaining tiles and items stored inside.

## Power and starting items

The matrix needs Forge Energy (FE), the power used by many modded generators and machines. Connect a compatible power cable. By default, it stores 50,000 FE and accepts up to 2,500 FE per game tick.

Starting a round costs one starting item and 20 FE. Each successful move uses another starting item and some energy. The energy cost depends on the highest tile on the board:

| Highest tier | Energy per move |
| :--- | ---: |
| 1 | 20 FE |
| 2 | 40 FE |
| 3 | 80 FE |
| 10 | 10,240 FE |
| 11 | 20,480 FE |

Above tier 1, the move cost doubles for each tier, up to the machine's energy capacity. These are the default costs; the server owner can change them. If the machine runs short of energy, it stops moving tiles and shows EMPTY.

## Starting and playing a round

With JEI or EMI installed, look up an evolution tree to see its starting ingredient and ordered tiers. The Alchemy Matrix is the category's workstation. Each tier's tooltip shows the slide cost when that tier is the highest on the board. The display also shows the current reset/loss chance; winning skips that loss roll.

The viewers use the server's synced recipes, including datapack and KubeJS trees, and refresh when recipes reload. Neither viewer is required to play.

1. Put a starting item, such as cobblestone or a sapling, in your inventory.
2. Right-click the matrix.
3. Choose an available item progression on the empty board. Scroll to see more choices.
4. Use W, S, A, D or the arrow keys to move up, down, left, or right.

Choosing a progression spends one starting item and the starting energy cost, then places two tiles on the board. Keep more of the same starting material in your inventory for later moves.

Each successful move slides the tiles, merges matching pairs, and adds a new tier 1 or tier 2 tile. If you run out of starting items or energy, the board waits. A move that leaves all tiles in place costs nothing. Creative players do not spend starting items on moves.

## Taking rewards

Reaching tier 11 gives you all the board's rewards without a loss roll and clears the board.

You can also use the two buttons on the right:

- Extract gives you the highest-tier item and clears the whole board. The other tiles are discarded.
- Reset attempts to give you an item for every tile, then clears the board. By default, each tile has a 50% chance of being lost. The server owner can change this chance. Creative players receive every tile.

When all 16 spaces fill and no moves remain, the screen shows OVER. Take the rewards or use an ender pearl or chorus fruit for one rescue attempt.

## Automation with hoppers and redstone

The machine has one input slot for starting items and 16 output slots for rewards. Hoppers and pipes can fill the input and empty the output. They cannot take starting items back out or put items into the output. Catalysts must be placed by hand.

Start with a button before building a repeating circuit:

1. Point a hopper into the top of the matrix and fill it with a valid starting material.
2. Place a hopper below the matrix to collect rewards.
3. Supply power through a compatible cable.
4. Place a repeater beside the matrix, at the same height, with its output pointing into a side.
5. Close the machine's screen and press a button connected to the repeater.

The side receiving the signal determines the move:

| Side | Move on the board |
| :--- | :--- |
| North | Up |
| South | Down |
| West | Left |
| East | Right |

These directions do not change when you rotate the machine. The top and bottom do not accept move signals.

Each side must turn off before turning on again to request another move. A ring of redstone that stays lit will not keep playing. To repeat moves, use a redstone clock, a circuit that switches power off and on. Use separate wires or delays to pulse different sides in turn.

If several sides turn on together, the machine tries north, south, west, then east, and makes at most one successful move. Leave at least two game ticks between moves, about a tenth of a second at normal game speed. A pulse sent too soon is ignored.

With the screen closed, the machine starts a round when it has enough energy and a starting item inside. It spends one stored item to start and another for each successful move. Redstone can take over a round you started by hand.

An automatic win sends every reward to the output. If an automatic round runs out of moves, the machine collects the board with the usual chance of losing each tile. If there is not enough room for all rewards, it keeps the board and waits for you to empty the output. It starts another round after collection if enough starting items and energy remain.

Opening the screen pauses automatic moves, starts, and reward collection. Hoppers and pipes still work. Close the screen and send a fresh pulse to continue.

## Catalysts

The two slots below the right-hand buttons accept blaze powder, packed ice, ender pearls, and chorus fruit. Shift-click to move them between your inventory and these slots. Using both slots for the same catalyst does not strengthen its effect.

### Blaze powder

Each new tile has a 50% chance of starting at tier 2 instead of the usual 10%. This uses one powder and an extra starting energy charge for each new tile, including the two at the start of a round. If there is not enough extra energy, the machine uses the usual odds and spends no powder.

### Packed ice

Right-click an occupied tile to spend one ice and freeze it for three successful moves. It cannot move, merge, be swapped, or be crossed by other tiles. A cyan border and countdown show the freeze.

Only one tile can be frozen at a time. Blocked moves do not reduce the countdown. Right-click the frozen tile again to release it; the ice is not returned.

### Ender pearls and chorus fruit

Left-click an occupied, unfrozen tile, then another with a different tier to swap them. The first tile gets a gold outline. Click it again to cancel.

A completed swap uses one pearl or fruit. It costs no energy, adds no new tile, and does not reduce a freeze countdown.

At Game Over, you get one rescue swap attempt per round, shared between pearls and fruit. The swap may still leave you with no valid moves. Closing the screen or reloading the world does not give you another attempt. A new round does. Swaps before Game Over do not spend that attempt.

Unused catalysts and frozen tiles survive saves and reloads. Collecting rewards or starting over clears freezes and selections but keeps unused catalysts.

## Multiplayer

Only one player can open a matrix at a time. Closing the screen lets someone else use it. Access also becomes available if the player dies, disconnects, or moves more than 8 blocks away by default.

The player who starts a round owns it. By default, someone else trying to collect rewards has a 50% chance of being refused each item; that tile stays on the board. The server owner can change this chance or replace it with a warning for players who made less than one fifth of the moves. Rewards are not automatically divided between players.
