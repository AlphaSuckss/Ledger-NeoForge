package com.github.quiltservertools.ledger.mixin.compat.carryon;

import com.github.quiltservertools.ledger.compat.carryon.CarryOnCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BiFunction;

@Pseudo
@Mixin(targets = "tschipp.carryon.common.carry.PlacementHandler", remap = false)
public abstract class PlacementHandlerMixin {
    @WrapOperation(
            method = "tryPlaceBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z",
                    remap = true
            ),
            require = 0
    )
    private static boolean ledger$capturePlacedPos(
            Level level,
            BlockPos pos,
            BlockState state,
            Operation<Boolean> original,
            @Share("ledgerPlacedPos") LocalRef<BlockPos> placedPos
    ) {
        boolean placed = original.call(level, pos, state);
        if (placed) {
            placedPos.set(pos.immutable());
        }
        return placed;
    }

    @Inject(method = "tryPlaceBlock", at = @At("RETURN"), require = 0)
    private static void ledger$logBlockPlace(
            ServerPlayer player,
            BlockPos pos,
            Direction facing,
            BiFunction<BlockPos, BlockState, Boolean> callback,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerPlacedPos") LocalRef<BlockPos> placedPos
    ) {
        try {
            if (cir.getReturnValueZ()) {
                CarryOnCompat.onBlockPlaced(player, player.level(), placedPos.get());
            }
        } catch (Throwable t) {
            Guard.report("PlacementHandlerMixin", t);
        }
    }

    @WrapOperation(
            method = "tryPlaceEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;setPos(Lnet/minecraft/world/phys/Vec3;)V",
                    remap = true
            ),
            require = 0
    )
    private static void ledger$capturePlacedEntity(
            Entity entity,
            Vec3 position,
            Operation<Void> original,
            @Share("ledgerPlacedEntity") LocalRef<Entity> placedEntity
    ) {
        original.call(entity, position);
        placedEntity.set(entity);
    }

    @Inject(method = "tryPlaceEntity", at = @At("RETURN"), require = 0)
    private static void ledger$logEntityPlace(
            ServerPlayer player,
            BlockPos pos,
            Direction facing,
            BiFunction<Vec3, Entity, Boolean> callback,
            CallbackInfoReturnable<Boolean> cir,
            @Share("ledgerPlacedEntity") LocalRef<Entity> placedEntity
    ) {
        try {
            if (cir.getReturnValueZ()) {
                CarryOnCompat.onEntityPlaced(player, placedEntity.get());
            }
        } catch (Throwable t) {
            Guard.report("PlacementHandlerMixin", t);
        }
    }
}
