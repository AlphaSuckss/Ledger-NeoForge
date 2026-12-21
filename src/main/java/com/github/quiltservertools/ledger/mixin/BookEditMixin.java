package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.BookEditCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class BookEditMixin {
    @Shadow
    public ServerPlayer player;

    @Unique
    private ItemStack ledgerOldBook = ItemStack.EMPTY;

    @Inject(method = "updateBookContents", at = @At("HEAD"))
    private void ledgerStoreBookBeforeEdit(List<FilteredText> pages, int index, CallbackInfo ci) {
        try {
            ledgerOldBook = player.getInventory().getItem(index).copy();
        } catch (Throwable t) {
            ledgerOldBook = ItemStack.EMPTY;
            Guard.report("BookEditMixin", t);
        }
    }

    @Inject(method = "updateBookContents", at = @At("RETURN"))
    private void ledgerLogBookEdit(List<FilteredText> pages, int index, CallbackInfo ci) {
        ledgerLogBookChange(index);
    }

    @Inject(method = "signBook", at = @At("HEAD"))
    private void ledgerStoreBookBeforeSign(FilteredText title, List<FilteredText> pages, int index, CallbackInfo ci) {
        try {
            ledgerOldBook = player.getInventory().getItem(index).copy();
        } catch (Throwable t) {
            ledgerOldBook = ItemStack.EMPTY;
            Guard.report("BookEditMixin", t);
        }
    }

    @Inject(method = "signBook", at = @At("RETURN"))
    private void ledgerLogBookSign(FilteredText title, List<FilteredText> pages, int index, CallbackInfo ci) {
        ledgerLogBookChange(index);
    }

    @Unique
    private void ledgerLogBookChange(int index) {
        ItemStack oldStack = ledgerOldBook;
        ledgerOldBook = ItemStack.EMPTY;
        try {
            if (!oldStack.is(Items.WRITABLE_BOOK)) return;

            ItemStack newStack = player.getInventory().getItem(index);
            if (ItemStack.isSameItemSameComponents(oldStack, newStack)) return;

            BookEditCallback.EVENT.invoker().edit(player, oldStack, newStack.copy());
        } catch (Throwable t) {
            Guard.report("BookEditMixin", t);
        }
    }
}
