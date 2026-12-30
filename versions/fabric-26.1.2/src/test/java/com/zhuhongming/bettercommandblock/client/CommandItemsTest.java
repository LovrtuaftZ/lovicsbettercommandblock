package com.zhuhongming.bettercommandblock.client;

import com.zhuhongming.bettercommandblock.BetterCommandBlockMod.Rename;
import com.zhuhongming.bettercommandblock.preset.CommandPreset;
import com.zhuhongming.bettercommandblock.preset.CommandPresets;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.commands.ParticleCommand;
import net.minecraft.server.commands.TitleCommand;
import net.minecraft.server.commands.TimeCommand;
import net.minecraft.server.permissions.PermissionSet;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class CommandItemsTest {
    private static HolderLookup.Provider registries;
    @BeforeClass public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = net.minecraft.data.registries.VanillaRegistries.createLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(pending -> pending.apply());
    }

    private static CommandPreset sample(String mode) {
        return new CommandPreset("测试", "say hello", mode, "minecraft:clock", false, "", "command", true, true);
    }

    @Test public void blockPlacementReadsNameCommandModeAndFlags() {
        ItemStack original = new ItemStack(Items.COMMAND_BLOCK, 3);
        ItemStack result = CommandItems.apply(original, sample("chain"), false);
        assertTrue(original.is(Items.COMMAND_BLOCK));
        assertFalse(original.has(DataComponents.BLOCK_ENTITY_DATA));
        assertTrue(result.is(Items.CHAIN_COMMAND_BLOCK));
        assertEquals(3, result.getCount());
        var entityData = result.get(DataComponents.BLOCK_ENTITY_DATA);
        assertEquals(BlockEntityType.COMMAND_BLOCK, entityData.type());
        var blockState = result.get(DataComponents.BLOCK_STATE).apply(Blocks.CHAIN_COMMAND_BLOCK.defaultBlockState());
        assertTrue(blockState.getValue(CommandBlock.CONDITIONAL));
        var block = new CommandBlockEntity(BlockPos.ZERO, blockState);
        assertTrue(entityData.loadInto(block, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)));
        block.applyComponentsFromItemStack(result);
        assertEquals("say hello", block.getCommandBlock().getCommand());
        assertEquals("测试", block.getCommandBlock().getCustomName().getString());
        assertTrue(block.getBlockState().getValue(CommandBlock.CONDITIONAL));
        assertTrue(block.isAutomatic());
        assertFalse(block.getCommandBlock().isTrackOutput());
        assertEquals(CommandBlockEntity.Mode.SEQUENCE, block.getMode());
    }

    @Test public void cartUsesEntityDataAndPreservesOtherItems() {
        ItemStack original = new ItemStack(Items.COMMAND_BLOCK_MINECART);
        ItemStack edited = CommandItems.apply(original, sample("repeat"), true);
        assertTrue(edited.is(Items.COMMAND_BLOCK_MINECART));
        assertFalse(edited.has(DataComponents.BLOCK_ENTITY_DATA));
        assertEquals(EntityType.COMMAND_BLOCK_MINECART, edited.get(DataComponents.ENTITY_DATA).type());
        assertEquals("say hello", CommandItems.data(edited).getStringOr("Command", ""));
        assertTrue(CommandItems.data(edited).getBooleanOr("TrackOutput", false));
        assertFalse(CommandItems.editable(new ItemStack(Items.MINECART)));
    }

    @Test public void examplesAreCompleteVanillaCommands() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var context = Commands.createValidationContext(registries);
        ParticleCommand.register(dispatcher, context);
        TitleCommand.register(dispatcher, context);
        TimeCommand.register(dispatcher, context);
        var source = Commands.createCompilationContext(PermissionSet.ALL_PERMISSIONS);
        assertEquals(3, CommandPresets.examples().size());
        for (CommandPreset preset : CommandPresets.examples()) {
            String command = preset.getCommand();
            var parsed = dispatcher.parse(command, source);
            assertFalse(command + " at " + parsed.getReader().getCursor(), parsed.getReader().canRead());
            assertNotNull(command, parsed.getContext().getLastChild().getCommand());
        }
    }

    @Test public void renameCodecIsBounded() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Rename input = new Rename(new BlockPos(312, 42, -92), -1, "星光");
            Rename.CODEC.encode(buf, input);
            assertEquals(input, Rename.CODEC.decode(buf));
            assertThrows(io.netty.handler.codec.EncoderException.class, () ->
                    Rename.CODEC.encode(buf, new Rename(BlockPos.ZERO, 72, "a".repeat(101))));
        } finally {
            buf.release();
        }
    }
}
