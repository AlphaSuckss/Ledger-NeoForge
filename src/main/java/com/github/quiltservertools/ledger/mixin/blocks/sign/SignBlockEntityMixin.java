package com.github.quiltservertools.ledger.mixin.blocks.sign;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.UUID;
import java.util.function.UnaryOperator;

@Mixin(SignBlockEntity.class)
public abstract class SignBlockEntityMixin {
    @WrapOperation(
            method = "updateSignText",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/SignBlockEntity;updateText(Ljava/util/function/UnaryOperator;Lnet/minecraft/world/level/block/entity/SignTextSlot;)Z"
            )
    )
    private boolean logSignTextChange(
            SignBlockEntity instance,
            UnaryOperator<SignText> textChanger,
            SignTextSlot slot,
            Operation<Boolean> original
    ) {
        Level world = instance.getLevel();
        BlockPos pos = instance.getBlockPos();
        BlockState state = instance.getBlockState();

        @Nullable BlockEntity oldSignEntity = null;
        if (world != null) {
            try {
                RegistryAccess registryManager = world.registryAccess();
                oldSignEntity = BlockEntity.loadStatic(pos, state, instance.saveWithFullMetadata(registryManager), registryManager);
            } catch (Throwable t) {
                Guard.report("SignBlockEntityMixin", t);
            }
        }

        boolean result = original.call(instance, textChanger, slot);
        if (result && oldSignEntity != null) {
            try {
                UUID editorID = instance.getPlayerWhoMayEdit();
                Player player = editorID == null ? null : world.getPlayerByUUID(editorID);

                BlockChangeCallback.EVENT.invoker()
                        .changeBlock(
                                world,
                                pos,
                                state,
                                state,
                                oldSignEntity,
                                instance,
                                Sources.PLAYER,
                                player
                        );
            } catch (Throwable t) {
                Guard.report("SignBlockEntityMixin", t);
            }
        }

        return result;
    }
}
