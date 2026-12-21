package com.github.quiltservertools.ledger.mixin.compat.create;

import com.github.quiltservertools.ledger.compat.create.CreateCompat;
import com.github.quiltservertools.ledger.utility.Guard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Pseudo
@Mixin(value = Contraption.class, remap = false)
public abstract class ContraptionMixin {
    @Shadow
    protected Map<BlockPos, StructureTemplate.StructureBlockInfo> blocks;

    @Shadow
    public BlockPos anchor;

    @Shadow
    public AbstractContraptionEntity entity;

    @Inject(method = "removeBlocksFromWorld", at = @At("HEAD"), require = 0)
    private void ledger$snapshotRemoved(Level level, BlockPos offset, CallbackInfo ci, @Share("ledgerRemoved") LocalRef<Object> snapshots) {
        if (anchor == null || blocks == null) {
            return;
        }
        try {
            List<BlockPos> positions = new ArrayList<>(blocks.size());
            for (StructureTemplate.StructureBlockInfo info : blocks.values()) {
                positions.add(info.pos().offset(anchor).offset(offset));
            }
            snapshots.set(CreateCompat.snapshotAll(level, positions));
        } catch (Throwable t) {
            Guard.report("ContraptionMixin", t);
        }
    }

    @Inject(method = "removeBlocksFromWorld", at = @At("RETURN"), require = 0)
    private void ledger$logRemoved(Level level, BlockPos offset, CallbackInfo ci, @Share("ledgerRemoved") LocalRef<Object> snapshots) {
        try {
            CreateCompat.onRemoved(level, snapshots.get(), entity);
        } catch (Throwable t) {
            Guard.report("ContraptionMixin", t);
        }
    }

    @WrapOperation(
            method = "addBlocksToWorld",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
                    remap = true
            ),
            require = 0
    )
    private boolean ledger$recordPlaced(
            Level level,
            BlockPos pos,
            BlockState state,
            int flags,
            Operation<Boolean> original,
            @Share("ledgerPlaced") LocalRef<Object> placed
    ) {
        try {
            placed.set(CreateCompat.recordPlacement(placed.get(), level, pos));
        } catch (Throwable t) {
            Guard.report("ContraptionMixin", t);
        }
        return original.call(level, pos, state, flags);
    }

    @Inject(method = "addBlocksToWorld", at = @At("RETURN"), require = 0)
    private void ledger$logPlaced(Level level, StructureTransform transform, CallbackInfo ci, @Share("ledgerPlaced") LocalRef<Object> placed) {
        try {
            CreateCompat.onPlaced(level, placed.get(), entity);
        } catch (Throwable t) {
            Guard.report("ContraptionMixin", t);
        }
    }
}
