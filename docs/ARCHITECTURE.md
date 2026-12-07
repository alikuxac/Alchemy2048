# Alchemy 2048: How the matrix works

## Using the board

The matrix remembers the board, its energy, and the items stored inside it. Closing the screen or leaving the area does not clear the round. Saving and reopening the world keeps the board and stored items.

Only one player can use the screen at a time. Close it to let someone else play. The machine also releases access if the player dies, disconnects, or moves too far away. The default distance is 8 blocks.

## Moving tiles

A successful move costs energy and one starting item. When you play by hand, that item comes from your inventory. With redstone, it comes from the machine's input slot. Creative players do not spend starting items on moves.

Moves must be at least two game ticks apart, about a tenth of a second at normal game speed. This limit applies to both keyboard controls and redstone. A move that leaves every tile in place costs nothing.

## Switching between manual and automatic play

Opening the screen pauses redstone moves, automatic starts, and automatic reward collection. Hoppers and pipes keep working. Close the screen before testing a redstone circuit.

Redstone can take over a round you started by hand. After a successful keyboard move, the round returns to manual play. Another successful redstone move takes it over again.

A redstone signal must turn off and on again for each move. Keeping a wire lit does not repeat the move. Signals sent while the screen is open or before the machine is ready for another move are ignored. Loading the area with a wire already lit does not trigger a move either.

## Collecting automatic rewards

When an automatic round wins, the machine puts every tile's reward into its output storage. If the board fills with no moves left, it also collects the rewards, but each tile has a chance to be lost. That chance is 50% by default and can be changed by the server owner.

The machine checks for enough room to hold all rewards before attempting collection. If there is not enough space, the board waits. Use a hopper or pipe to empty the output. Once collection finishes, the machine can start another round if it has enough starting items and energy.

## Breaking the machine

Pistons cannot move the matrix. Breaking it drops its starting item, remaining tiles, unused catalysts, and stored input and output items.
