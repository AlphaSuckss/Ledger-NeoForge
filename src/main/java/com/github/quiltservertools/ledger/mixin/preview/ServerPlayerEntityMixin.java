package com.github.quiltservertools.ledger.mixin.preview;

import com.github.quiltservertools.ledger.Ledger;
import com.github.quiltservertools.ledger.actionutils.Preview;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.HandlerWithContext;
import com.llamalad7.mixinextras.sugar.Local;
import kotlin.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;

import static com.github.quiltservertools.ledger.utility.ItemChangeLogicKt.addItem;
import static com.github.quiltservertools.ledger.utility.ItemChangeLogicKt.removeMatchingItem;

@Mixin(targets = "net.minecraft.server.level.ServerPlayer$1")
public abstract class ServerPlayerEntityMixin {
    @Final
    @Shadow
    ServerPlayer this$0;

    @ModifyArg(
            method = "sendInitialData",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/game/ClientboundContainerSetContentPacket;<init>(IILnet/minecraft/core/NonNullList;Lnet/minecraft/world/item/ItemStack;)V"
            ), index = 2
    )
    private NonNullList<ItemStack> modifyStacks(NonNullList<ItemStack> stacks, @Local(argsOnly = true) AbstractContainerMenu handler) {
        try {
            if (!(handler instanceof HandlerWithContext context)) return stacks;
            BlockPos pos = context.getPos();
            if (pos == null) return stacks;
            Preview preview = Ledger.previewCache.get(this$0.getUUID());
            if (preview == null) return stacks;
            List<Pair<ItemStack, Boolean>> modifiedItems = preview.getModifiedItems().get(pos);
            if (modifiedItems == null) return stacks;
            SimpleContainer inventory = new SimpleContainer(stacks.toArray(new ItemStack[]{}));
            for (Pair<ItemStack, Boolean> modifiedItem : modifiedItems) {
                if (modifiedItem.component2()) {
                    addItem(modifiedItem.component1(), inventory);
                } else {
                    removeMatchingItem(modifiedItem.component1(), inventory);
                }
            }
            NonNullList<ItemStack> result = NonNullList.withSize(inventory.getContainerSize(), ItemStack.EMPTY);
            for (int i = 0; i < result.size(); i++) {
                result.set(i, inventory.getItem(i));
            }
            return result;
        } catch (Throwable t) {
            Guard.report("ServerPlayerEntityMixin", t);
            return stacks;
        }
    }
}
