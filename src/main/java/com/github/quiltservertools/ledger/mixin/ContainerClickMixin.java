package com.github.quiltservertools.ledger.mixin;

import com.github.quiltservertools.ledger.compat.storage.VirtualContainers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ContainerClickMixin {
    @WrapOperation(
            method = "handleContainerClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clicked(IILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V")
    )
    private void ledger$trackClick(AbstractContainerMenu menu, int slot, int button, ContainerInput type, Player player, Operation<Void> original) {
        VirtualContainers.beforeClick(menu, player);
        try {
            original.call(menu, slot, button, type, player);
        } finally {
            VirtualContainers.afterClick(menu, player);
        }
    }

    @WrapOperation(
            method = "handleContainerButtonClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;clickMenuButton(Lnet/minecraft/world/entity/player/Player;I)Z")
    )
    private boolean ledger$trackButton(AbstractContainerMenu menu, Player player, int id, Operation<Boolean> original) {
        VirtualContainers.beforeClick(menu, player);
        try {
            return original.call(menu, player, id);
        } finally {
            VirtualContainers.afterClick(menu, player);
        }
    }
}
