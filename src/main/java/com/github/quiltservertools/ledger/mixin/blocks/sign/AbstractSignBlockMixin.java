package com.github.quiltservertools.ledger.mixin.blocks.sign;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SignApplicator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SignBlock.class)
public class AbstractSignBlockMixin {
    @WrapOperation(
            method = "useItemOn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/SignApplicator;tryApplyToSign(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/entity/SignBlockEntity;Lnet/minecraft/world/level/block/entity/SignTextSlot;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Z"
            )
    )
    private boolean logSignItemInteraction(
            SignApplicator instance,
            Level world,
            SignBlockEntity signBlockEntity,
            SignTextSlot slot,
            ItemStack itemStack,
            Player player,
            Operation<Boolean> original
    ) {
        BlockState state = null;
        BlockPos pos = null;
        @Nullable BlockEntity oldSignEntity = null;
        try {
            state = signBlockEntity.getBlockState();
            pos = signBlockEntity.getBlockPos();
            RegistryAccess registryManager = world.registryAccess();

            oldSignEntity = BlockEntity.loadStatic(pos, state, signBlockEntity.saveWithFullMetadata(registryManager), registryManager);
        } catch (Throwable t) {
            Guard.report("AbstractSignBlockMixin", t);
        }

        boolean result = original.call(instance, world, signBlockEntity, slot, itemStack, player);
        if (result && oldSignEntity != null) {
            try {
                BlockChangeCallback.EVENT.invoker()
                        .changeBlock(
                                world,
                                pos,
                                state,
                                state,
                                oldSignEntity,
                                signBlockEntity,
                                player
                        );
            } catch (Throwable t) {
                Guard.report("AbstractSignBlockMixin", t);
            }
        }

        return result;
    }
}
