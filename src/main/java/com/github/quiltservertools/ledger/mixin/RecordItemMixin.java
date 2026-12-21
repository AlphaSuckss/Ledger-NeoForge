package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BlockChangeCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.Sources;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static net.minecraft.world.level.block.JukeboxBlock.HAS_RECORD;


@Mixin(RecordItem.class)
public abstract class RecordItemMixin {

    @Inject(method = "useOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/JukeboxBlockEntity;setFirstItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void ledgerPlayerInsertMusicDisc(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        try {
            Level world = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState blockState = world.getBlockState(pos);

            BlockChangeCallback.EVENT.invoker().changeBlock(
                    world,
                    pos,
                    blockState.setValue(HAS_RECORD, false),
                    blockState,
                    null,
                    world.getBlockEntity(pos),
                    Sources.INTERACT,
                    context.getPlayer());
        } catch (Throwable t) {
            Guard.report("RecordItemMixin", t);
        }
    }
}
