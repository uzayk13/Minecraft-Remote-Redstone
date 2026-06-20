package com.remoteredstone;

import java.util.Set;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Registers the Remote Redstone block, its item, and its block-entity type. */
public final class ModBlocks {

	public static final RemoteRedstoneBlock REMOTE_REDSTONE = register(
		"remote_redstone_block",
		RemoteRedstoneBlock::new,
		BlockBehaviour.Properties.of()
			.strength(1.5F)
			.requiresCorrectToolForDrops()
			.sound(SoundType.METAL)
			// Glows a little while powered, so you can read its state at a glance.
			.lightLevel(state -> state.getValue(RemoteRedstoneBlock.POWERED) ? 7 : 0),
		true
	);

	public static final BlockEntityType<RemoteRedstoneBlockEntity> REMOTE_REDSTONE_BLOCK_ENTITY =
		Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			id("remote_redstone_block"),
			new BlockEntityType<>(RemoteRedstoneBlockEntity::new, Set.of(REMOTE_REDSTONE))
		);

	private ModBlocks() {}

	private static RemoteRedstoneBlock register(
			String name,
			Function<BlockBehaviour.Properties, RemoteRedstoneBlock> factory,
			BlockBehaviour.Properties properties,
			boolean withItem) {

		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id(name));
		RemoteRedstoneBlock block = factory.apply(properties.setId(blockKey));

		if (withItem) {
			ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id(name));
			BlockItem item = new BlockItem(block,
				new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
			Registry.register(BuiltInRegistries.ITEM, itemKey, item);
		}

		return Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(RemoteRedstone.MOD_ID, path);
	}

	/** Forces this class (and its static registrations) to load, and wires up the creative tab. */
	public static void initialize() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.REDSTONE_BLOCKS)
			.register(output -> output.accept(REMOTE_REDSTONE));
	}
}
