package com.remoteredstone;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A toggleable redstone power source controlled from a web dashboard.
 *
 * <p>When {@code POWERED} is true it emits a strength-15 signal on every side, exactly like a
 * vanilla redstone block. The {@code POWERED} value is driven by the global state in
 * {@link RemoteState} (via the block-entity ticker). Right-clicking flips the server state,
 * which then propagates back to every Remote Redstone block on the next poll (~1s).
 */
public class RemoteRedstoneBlock extends Block implements EntityBlock {

	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	// Every Block subclass must provide a codec; simpleCodec wires it to the (Properties) ctor.
	public static final MapCodec<RemoteRedstoneBlock> CODEC = simpleCodec(RemoteRedstoneBlock::new);

	public RemoteRedstoneBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(POWERED, Boolean.FALSE));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(POWERED);
	}

	// --- redstone output ------------------------------------------------------

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return state.getValue(POWERED) ? 15 : 0;
	}

	@Override
	protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return state.getValue(POWERED) ? 15 : 0;
	}

	// --- interaction ----------------------------------------------------------

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hitResult) {
		if (!level.isClientSide()) {
			// Flip the single source of truth on the control server; the change comes back to
			// every Remote Redstone block (and the dashboard) on the next poll.
			RemoteState.requestToggle();
		}
		return InteractionResult.SUCCESS;
	}

	// --- block entity (server-side ticker that follows the remote state) ------

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new RemoteRedstoneBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
			BlockEntityType<T> type) {
		if (level.isClientSide()) {
			return null;
		}
		return (lvl, pos, st, be) -> RemoteRedstoneBlockEntity.serverTick(lvl, pos, st);
	}
}
