package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.utility.CommandBlockLogging;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.commands.FillCommand;
import net.minecraft.server.commands.SetBlockCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FillCommand.class)
public abstract class FillCommandMixin {
    @WrapOperation(
            method = "fillBlocks",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/commands/SetBlockCommand$Filter;filter(Lnet/minecraft/world/level/levelgen/structure/BoundingBox;Lnet/minecraft/core/BlockPos;Lnet/minecraft/commands/arguments/blocks/BlockInput;Lnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/commands/arguments/blocks/BlockInput;"
            )
    )
    private static BlockInput ledger$snapshotOldBlock(
            SetBlockCommand.Filter filter,
            BoundingBox area,
            BlockPos pos,
            BlockInput block,
            ServerLevel world,
            Operation<BlockInput> original,
            @Local(argsOnly = true) CommandSourceStack source,
            @Share("ledgerOldState") LocalRef<BlockState> oldState,
            @Share("ledgerOldBlockEntity") LocalRef<CompoundTag> oldBlockEntity
    ) {
        try {
            oldState.set(world.getBlockState(pos));
            oldBlockEntity.set(CommandBlockLogging.tag(world, world.getBlockEntity(pos)));
        } catch (Throwable t) {
            oldState.set(null);
            oldBlockEntity.set(null);
            Guard.report("FillCommandMixin", t);
        }
        BlockInput result = original.call(filter, area, pos, block, world);
        try {
            CommandBlockLogging.logDestroyed(world, pos, oldState, oldBlockEntity, source);
        } catch (Throwable t) {
            Guard.report("FillCommandMixin", t);
        }
        return result;
    }

    @WrapOperation(
            method = "fillBlocks",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/commands/arguments/blocks/BlockInput;place(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;I)Z"
            )
    )
    private static boolean logFillChanges(
            BlockInput instance,
            ServerLevel world,
            BlockPos pos,
            int flags,
            Operation<Boolean> original,
            @Local(argsOnly = true) CommandSourceStack source,
            @Share("ledgerOldState") LocalRef<BlockState> oldState,
            @Share("ledgerOldBlockEntity") LocalRef<CompoundTag> oldBlockEntity
    ) {
        boolean placed = original.call(instance, world, pos, flags);
        if (placed) {
            try {
                CommandBlockLogging.log(world, pos, oldState.get(), oldBlockEntity.get(), instance.getState(), source);
            } catch (Throwable t) {
                Guard.report("FillCommandMixin", t);
            }
        }
        return placed;
    }
}
