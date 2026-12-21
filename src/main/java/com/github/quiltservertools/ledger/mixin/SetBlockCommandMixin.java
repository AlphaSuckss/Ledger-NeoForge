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
import net.minecraft.server.commands.SetBlockCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SetBlockCommand.class)
public abstract class SetBlockCommandMixin {
    @Inject(method = "setBlock", at = @At("HEAD"))
    private static void ledger$snapshotOldBlock(
            CallbackInfoReturnable<Integer> cir,
            @Local(argsOnly = true) CommandSourceStack source,
            @Local(argsOnly = true) BlockPos pos,
            @Share("ledgerOldState") LocalRef<BlockState> oldState,
            @Share("ledgerOldBlockEntity") LocalRef<CompoundTag> oldBlockEntity
    ) {
        try {
            ServerLevel world = source.getLevel();
            oldState.set(world.getBlockState(pos));
            oldBlockEntity.set(CommandBlockLogging.tag(world, world.getBlockEntity(pos)));
        } catch (Throwable t) {
            oldState.set(null);
            oldBlockEntity.set(null);
            Guard.report("SetBlockCommandMixin", t);
        }
    }

    @WrapOperation(method = "setBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private static boolean ledger$logDestroyedBlock(
            ServerLevel world,
            BlockPos pos,
            boolean drop,
            Operation<Boolean> original,
            @Local(argsOnly = true) CommandSourceStack source,
            @Share("ledgerOldState") LocalRef<BlockState> oldState,
            @Share("ledgerOldBlockEntity") LocalRef<CompoundTag> oldBlockEntity
    ) {
        boolean destroyed = original.call(world, pos, drop);
        try {
            CommandBlockLogging.logDestroyed(world, pos, oldState, oldBlockEntity, source);
        } catch (Throwable t) {
            Guard.report("SetBlockCommandMixin", t);
        }
        return destroyed;
    }

    @WrapOperation(method = "setBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/arguments/blocks/BlockInput;place(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;I)Z"))
    private static boolean logSetBlockChange(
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
                Guard.report("SetBlockCommandMixin", t);
            }
        }
        return placed;
    }
}
