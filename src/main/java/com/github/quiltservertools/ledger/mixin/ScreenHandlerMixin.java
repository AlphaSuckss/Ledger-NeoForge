package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.callbacks.ItemInsertCallback;
import com.github.quiltservertools.ledger.callbacks.ItemRemoveCallback;
import com.github.quiltservertools.ledger.utility.Guard;
import com.github.quiltservertools.ledger.utility.HandledSlot;
import com.github.quiltservertools.ledger.utility.HandlerWithContext;
import com.github.quiltservertools.ledger.utility.ItemData;
import com.github.quiltservertools.ledger.utility.LoggingContext;
import com.github.quiltservertools.ledger.utility.Sources;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerMenu.class)
public abstract class ScreenHandlerMixin implements HandlerWithContext {
    @Unique
    Map<BlockPos, Map<ItemData, Integer>> changedStacks = new HashMap<>();
    @Unique
    private ServerPlayer player = null;

    @Unique
    private BlockPos pos = null;

    @Inject(method = "addSlot", at = @At(value = "HEAD"))
    private void ledgerGiveSlotHandlerReference(Slot slot, CallbackInfoReturnable<Slot> cir) {
        try {
            ((HandledSlot) slot).setHandler((AbstractContainerMenu) (Object) this);
        } catch (Throwable t) {
            Guard.report("ScreenHandlerMixin", t);
        }
    }

    @Inject(method = "clickMenuButton", at = @At(value = "HEAD"))
    private void ledgerButtonClickGetPlayer(Player player, int id, CallbackInfoReturnable<Boolean> cir) {
        this.player = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    @Inject(method = "doClick", at = @At(value = "HEAD"))
    private void internalOnSlotClickGetPlayer(int slotIndex, int button, ContainerInput actionType, Player player, CallbackInfo ci) {
        this.player = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    @Inject(method = "clicked", at = @At(value = "HEAD"))
    private void ledgerSlotClickGetPlayer(int slotIndex, int button, ContainerInput actionType, Player player, CallbackInfo ci) {
        this.player = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    @Inject(method = "clearContainer", at = @At(value = "HEAD"))
    private void ledgerDropInventoryGetPlayer(Player player, Container inventory, CallbackInfo ci) {
        this.player = player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    @Inject(method = "removed", at = @At(value = "RETURN"))
    private void ledgerCloseScreenLogChanges(Player player, CallbackInfo ci) {
        try {
            if (!player.level().isClientSide() && !LoggingContext.isMenuBlacklisted((AbstractContainerMenu) (Object) this)) {
                for (var entry : changedStacks.entrySet()) {
                    logChanges(entry.getKey(), entry.getValue(), player);
                }
            }
        } catch (Throwable t) {
            Guard.report("ScreenHandlerMixin", t);
        }
        changedStacks.clear();
    }

    @Unique
    private void logChanges(BlockPos pos, Map<ItemData, Integer> changes, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        for (var pair : changes.keySet()) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.wrapAsHolder(pair.getItem()), 1, pair.getChanges());
            if (stack.isEmpty()) {
                continue;
            }
            int count = changes.get(pair);
            if (count == 0) {
                continue;
            }
            int countAbs = Math.abs(count);
            List<ItemStack> splitStacks = new ArrayList<>();
            while (countAbs > 0) {
                ItemStack addStack = stack.copyWithCount(Math.min(countAbs, Math.max(1, stack.getMaxStackSize())));
                splitStacks.add(addStack);
                countAbs -= addStack.getCount();
            }
            if (count > 0) {
                for (ItemStack splitStack : splitStacks) {
                    ItemInsertCallback.EVENT.invoker().insert(splitStack, pos, serverLevel, Sources.PLAYER, serverPlayer);
                }
            } else {
                for (ItemStack splitStack : splitStacks) {
                    ItemRemoveCallback.EVENT.invoker().remove(splitStack, pos, serverLevel, Sources.PLAYER, serverPlayer);
                }
            }
        }
    }

    @Nullable
    @Override
    public ServerPlayer getPlayer() {
        return player;
    }

    @Nullable
    @Override
    public BlockPos getPos() {
        return pos;
    }

    @Override
    public void setPos(@NotNull BlockPos pos) {
        this.pos = pos;
    }

    @Override
    public void onStackChanged(@NotNull ItemStack old, @NotNull ItemStack itemStack, @NotNull BlockPos pos) {
        Map<ItemData, Integer> changedStacks = this.changedStacks.computeIfAbsent(pos.immutable(), key -> new HashMap<>());
        if (old.isEmpty() && !itemStack.isEmpty()) {
            var key = new ItemData(itemStack.getItem(), itemStack.getComponentsPatch());
            if (changedStacks.containsKey(key)) {
                changedStacks.put(key, changedStacks.get(key) + itemStack.getCount());
            } else {
                changedStacks.put(key, itemStack.getCount());
            }
        } else if (!old.isEmpty() && itemStack.isEmpty()) {
            var key = new ItemData(old.getItem(), old.getComponentsPatch());
            if (changedStacks.containsKey(key)) {
                changedStacks.put(key, changedStacks.get(key) - old.getCount());
            } else {
                changedStacks.put(key, -old.getCount());
            }
        } else if (!old.isEmpty() && !itemStack.isEmpty()) {
            onStackChanged(old, ItemStack.EMPTY, pos);
            onStackChanged(ItemStack.EMPTY, itemStack, pos);
        }
    }
}
