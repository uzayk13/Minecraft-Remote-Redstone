package com.remoteredstone;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ticking anchor for a placed Remote Redstone block.
 *
 * <p>Holds no persistent data of its own — its only job is to give each loaded block a
 * server-side tick during which it reconciles its {@code POWERED} blockstate with the global
 * desired state from {@link RemoteState}. Using a block entity (rather than tracking positions
 * ourselves) means this survives world reloads and only runs for blocks in loaded chunks.
 */
public class RemoteRedstoneBlockEntity extends BlockEntity {

	public RemoteRedstoneBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.REMOTE_REDSTONE_BLOCK_ENTITY, pos, state);
	}

	/** Called every server tick for each loaded block (see {@link RemoteRedstoneBlock#getTicker}). */
	public static void serverTick(Level level, BlockPos pos, BlockState state) {
		boolean desired = RemoteState.isOn();
		if (state.getValue(RemoteRedstoneBlock.POWERED) != desired) {
			// UPDATE_ALL = notify clients (texture) + neighbours (so redstone re-evaluates).
			level.setBlock(pos, state.setValue(RemoteRedstoneBlock.POWERED, desired), Block.UPDATE_ALL);
		}
	}
}
