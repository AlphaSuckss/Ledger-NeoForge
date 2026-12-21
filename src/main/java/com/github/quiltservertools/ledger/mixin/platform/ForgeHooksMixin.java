package com.github.quiltservertools.ledger.mixin.platform;

import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.PlacementBuffer;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.BlockSnapshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = ForgeHooks.class, remap = false)
public abstract class ForgeHooksMixin {
    @WrapMethod(method = "onPlaceItemIntoWorld")
    private static InteractionResult ledger$bufferPlacement(UseOnContext context, Operation<InteractionResult> original) {
        boolean buffering = false;
        try {
            buffering = PlacementBuffer.begin(context.getLevel());
        } catch (Throwable t) {
            Guard.report("ForgeHooksMixin", t);
        }
        try {
            return original.call(context);
        } finally {
            if (buffering) {
                try {
                    PlacementBuffer.end();
                } catch (Throwable t) {
                    Guard.report("ForgeHooksMixin", t);
                }
            }
        }
    }

    @WrapOperation(
            method = "onPlaceItemIntoWorld",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/event/ForgeEventFactory;onBlockPlace(Lnet/minecraft/world/entity/Entity;Lnet/minecraftforge/common/util/BlockSnapshot;Lnet/minecraft/core/Direction;)Z")
    )
    private static boolean ledger$readPlaceResult(Entity entity, BlockSnapshot snapshot, Direction direction, Operation<Boolean> original) {
        boolean cancelled = original.call(entity, snapshot, direction);
        if (cancelled) {
            try {
                PlacementBuffer.cancel();
            } catch (Throwable t) {
                Guard.report("ForgeHooksMixin", t);
            }
        }
        return cancelled;
    }

    @WrapOperation(
            method = "onPlaceItemIntoWorld",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/event/ForgeEventFactory;onMultiBlockPlace(Lnet/minecraft/world/entity/Entity;Ljava/util/List;Lnet/minecraft/core/Direction;)Z")
    )
    private static boolean ledger$readMultiPlaceResult(Entity entity, List<BlockSnapshot> snapshots, Direction direction, Operation<Boolean> original) {
        boolean cancelled = original.call(entity, snapshots, direction);
        if (cancelled) {
            try {
                PlacementBuffer.cancel();
            } catch (Throwable t) {
                Guard.report("ForgeHooksMixin", t);
            }
        }
        return cancelled;
    }
}
