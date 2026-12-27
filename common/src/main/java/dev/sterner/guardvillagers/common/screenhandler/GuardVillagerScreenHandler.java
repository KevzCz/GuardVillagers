package dev.sterner.guardvillagers.common.screenhandler;

import dev.sterner.guardvillagers.common.magic.GuardMagic;
import com.mojang.datafixers.util.Pair;
import dev.sterner.guardvillagers.*;
import dev.sterner.guardvillagers.common.entity.*;
import dev.sterner.guardvillagers.common.network.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class GuardVillagerScreenHandler extends AbstractContainerMenu {

    private final Player player;
    public final GuardEntity guardEntity;
    public final Container guardInventory;
    private final String magicEngineId;
    public static final int PANEL_LEFT = 22;
    public static final int BANNER_SLOT_X = 5;
    public static final int BANNER_SLOT_Y = 8;
    private static final ResourceLocation EMPTY_WEAPON_SLOT = ResourceLocation.withDefaultNamespace("item/empty_slot_sword");
    private static final ResourceLocation EMPTY_BANNER_SLOT = GuardVillagers.id("item/empty_banner_slot");
    private static final EquipmentSlot[] EQUIPMENT_SLOT_ORDER = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public GuardVillagerScreenHandler(int syncId, Inventory playerInventory, GuardData buf) {
        this(syncId, playerInventory, playerInventory.player.level().getEntity(buf.guardId()) instanceof GuardEntity guard ? guard : null, buf.magicEngineId());
    }

    public GuardVillagerScreenHandler(int syncId, Inventory playerInventory, GuardEntity guardEntity, String magicEngineId) {
        this(syncId, playerInventory, guardEntity.guardInventory, guardEntity, magicEngineId);
    }

    public GuardVillagerScreenHandler(int id, Inventory playerInventory, Container inventory, GuardEntity guardEntity, String magicEngineId) {
        super(GuardVillagers.GUARD_SCREEN_HANDLER, id);
        this.guardInventory = inventory;
        this.player = playerInventory.player;
        this.guardEntity = guardEntity;
        this.magicEngineId = magicEngineId;
        inventory.startOpen(playerInventory.player);
        this.addSlot(new Slot(guardInventory, 0, PANEL_LEFT + 8, 8) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !guardEntity.isEquipmentLocked() && EQUIPMENT_SLOT_ORDER[0] == guardEntity.getEquipmentSlotForItem(stack) && GuardVillagers.hotvChecker(player, guardEntity);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setByPlayer(ItemStack stack) {
                super.setByPlayer(stack);
                guardEntity.setItemSlot(EquipmentSlot.HEAD, stack);
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_HELMET);
            }
        });
        this.addSlot(new Slot(guardInventory, 1, PANEL_LEFT + 8, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !guardEntity.isEquipmentLocked() && EQUIPMENT_SLOT_ORDER[1] == guardEntity.getEquipmentSlotForItem(stack) && GuardVillagers.hotvChecker(player, guardEntity);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setByPlayer(ItemStack stack) {
                super.setByPlayer(stack);
                guardEntity.setItemSlot(EquipmentSlot.CHEST, stack);
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE);
            }
        });
        this.addSlot(new Slot(guardInventory, 2, PANEL_LEFT + 8, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !guardEntity.isEquipmentLocked() && EQUIPMENT_SLOT_ORDER[2] == guardEntity.getEquipmentSlotForItem(stack) && GuardVillagers.hotvChecker(player, guardEntity);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setByPlayer(ItemStack stack) {
                super.setByPlayer(stack);
                guardEntity.setItemSlot(EquipmentSlot.LEGS, stack);
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS);
            }
        });
        this.addSlot(new Slot(guardInventory, 3, PANEL_LEFT + 8, 62) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !guardEntity.isEquipmentLocked() && EQUIPMENT_SLOT_ORDER[3] == guardEntity.getEquipmentSlotForItem(stack) && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public void setByPlayer(ItemStack stack) {
                super.setByPlayer(stack);
                guardEntity.setItemSlot(EquipmentSlot.FEET, stack);
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS);
            }
        });
        this.addSlot(new Slot(guardInventory, 4, PANEL_LEFT + 77, 62) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public void setByPlayer(ItemStack stack) {
                super.setByPlayer(stack);
                guardEntity.setItemSlot(EquipmentSlot.OFFHAND, stack);
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD);
            }
        });

        this.addSlot(new Slot(guardInventory, 5, PANEL_LEFT + 77, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerIn, guardEntity);
            }

            @Override
            public void setByPlayer(ItemStack stack) {
                super.setByPlayer(stack);
                guardEntity.setItemSlot(EquipmentSlot.MAINHAND, stack);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, EMPTY_WEAPON_SLOT);
            }
        });
        this.addSlot(new Slot(guardInventory, GuardEntity.SPELL_SLOT_INDEX, PANEL_LEFT + 95, 62) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (guardEntity.isEquipmentLocked() || !GuardVillagers.hotvChecker(player, guardEntity)) {
                    return false;
                }

                return GuardMagic.engine().canHoldInSpellSlot(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }
        });
        this.addSlot(new Slot(guardInventory, GuardEntity.BANNER_SLOT_INDEX, BANNER_SLOT_X, BANNER_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return GuardEntity.isBanner(stack) && !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean mayPickup(Player playerIn) {
                return !guardEntity.isEquipmentLocked() && GuardVillagers.hotvChecker(playerInventory.player, guardEntity);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, EMPTY_BANNER_SLOT);
            }
        });
        for (int l = 0; l < 3; ++l) {
            for (int j1 = 0; j1 < 9; ++j1) {
                this.addSlot(new Slot(playerInventory, j1 + (l + 1) * 9, PANEL_LEFT + 8 + j1 * 18, 84 + l * 18));
            }
        }

        for (int i1 = 0; i1 < 9; ++i1) {
            this.addSlot(new Slot(playerInventory, i1, PANEL_LEFT + 8 + i1 * 18, 142));
        }
    }

    public String magicEngineId() {
        return this.magicEngineId;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack itemstack1 = slot.getItem();
            itemstack = itemstack1.copy();
            int guardInvSize = this.guardInventory.getContainerSize();

            if (index < guardInvSize) {
                if (!this.moveItemStackTo(itemstack1, guardInvSize, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                boolean isBanner = this.getSlot(GuardEntity.BANNER_SLOT_INDEX).mayPlace(itemstack1);

                if (isBanner && !this.getSlot(GuardEntity.BANNER_SLOT_INDEX).hasItem()) {
                    if (!this.moveItemStackTo(itemstack1, GuardEntity.BANNER_SLOT_INDEX, GuardEntity.BANNER_SLOT_INDEX + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (this.getSlot(GuardEntity.SPELL_SLOT_INDEX).mayPlace(itemstack1) && !this.getSlot(GuardEntity.SPELL_SLOT_INDEX).hasItem()) {
                    if (!this.moveItemStackTo(itemstack1, GuardEntity.SPELL_SLOT_INDEX, GuardEntity.SPELL_SLOT_INDEX + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
                else if (this.getSlot(1).mayPlace(itemstack1) && !this.getSlot(1).hasItem()) {
                    if (!this.moveItemStackTo(itemstack1, 1, 2, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (this.getSlot(0).mayPlace(itemstack1)) {
                    if (!this.moveItemStackTo(itemstack1, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isBanner || ! this.moveItemStackTo(itemstack1, 2, GuardEntity.BANNER_SLOT_INDEX, false)) {
                    int playerInvStart = guardInvSize + 27;
                    int hotbarStart = playerInvStart + 9;

                    if (index >= playerInvStart && index < hotbarStart) {
                        if (!this.moveItemStackTo(itemstack1, guardInvSize, playerInvStart, false)) {
                            return ItemStack.EMPTY;
                        }
                    } else if (index >= guardInvSize && index < playerInvStart) {
                        if (!this.moveItemStackTo(itemstack1, playerInvStart, hotbarStart, false)) {
                            return ItemStack.EMPTY;
                        }
                    } else if (! this.moveItemStackTo(itemstack1, playerInvStart, playerInvStart, false)) {
                        return ItemStack.EMPTY;
                    }
                    return ItemStack.EMPTY;
                }
            }

            if (itemstack1.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return itemstack;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.guardInventory.stillValid(player) && this.guardEntity.isAlive() && this.guardEntity.distanceTo(player) < 8.0F;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.guardInventory.stopOpen(player);
        this.guardEntity.interacting = false;
    }
}
