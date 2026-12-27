package dev.sterner.guardvillagers.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sterner.guardvillagers.GuardVillagers;
import dev.sterner.guardvillagers.GuardVillagersConfig;
import dev.sterner.guardvillagers.GuardVillagersConfig.BannerPosition;
import dev.sterner.guardvillagers.client.model.GuardBannerMountModel;
import dev.sterner.guardvillagers.common.entity.GuardEntity;
import dev.sterner.guardvillagers.common.magic.GuardMagic;
import dev.sterner.guardvillagers.common.network.GuardBuffPriorityPacket;
import dev.sterner.guardvillagers.common.network.GuardDismissPacket;
import dev.sterner.guardvillagers.common.network.GuardFollowPacket;
import dev.sterner.guardvillagers.common.network.GuardFormationPacket;
import dev.sterner.guardvillagers.common.network.GuardPatrolPacket;
import dev.sterner.guardvillagers.common.screenhandler.GuardVillagerScreenHandler;
import dev.sterner.guardvillagers.common.special.GuardEffectiveConfig;
import dev.sterner.guardvillagers.compat.irons.IronsMagicEngine;
import dev.sterner.guardvillagers.compat.spellengine.SpellEngineMagicEngine;
import dev.architectury.networking.NetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class GuardVillagerScreen extends AbstractContainerScreen<GuardVillagerScreenHandler> {
    private static final ResourceLocation GUARD_GUI_TEXTURES = GuardVillagers.id("textures/gui/inventory.png");
    private static final WidgetSprites GUARD_FOLLOWING_ICONS = new WidgetSprites(GuardVillagers.id("following/following"), GuardVillagers.id("following/following_highlighted"));
    private static final WidgetSprites GUARD_NOT_FOLLOWING_ICONS = new WidgetSprites(GuardVillagers.id("following/not_following"), GuardVillagers.id("following/not_following_highlighted"));
    private static final WidgetSprites GUARD_PATROLLING_ICONS = new WidgetSprites(GuardVillagers.id("patrolling/patrolling1"), GuardVillagers.id("patrolling/patrolling2"));
    private static final WidgetSprites GUARD_NOT_PATROLLING_ICONS = new WidgetSprites(GuardVillagers.id("patrolling/notpatrolling1"), GuardVillagers.id("patrolling/notpatrolling2"));
    private static final ResourceLocation ARMOR_EMPTY_TEXTURE = ResourceLocation.withDefaultNamespace("hud/armor_empty");
    private static final ResourceLocation ARMOR_HALF_TEXTURE = ResourceLocation.withDefaultNamespace("hud/armor_half");
    private static final ResourceLocation ARMOR_FULL_TEXTURE = ResourceLocation.withDefaultNamespace("hud/armor_full");

    private static final String FOLLOW_TOOLTIP_KEY = "guardvillagers.gui.button.follow";
    private static final String PATROL_TOOLTIP_KEY = "guardvillagers.gui.button.patrol";
    private static final String PRIORITY_TOOLTIP_KEY = "guardvillagers.gui.button.buff_priority.value";
    private static final String PRIORITY_KEY_PREFIX = "guardvillagers.gui.buff_priority.";
    private static final String FORMATION_TOOLTIP_KEY = "guardvillagers.gui.button.follow_formation.value";
    private static final String FORMATION_KEY_PREFIX = "guardvillagers.gui.follow_formation.";
    private static final String SHORT_SUFFIX = ".short";
    private static final String DISMISS_LABEL_KEY = "guardvillagers.gui.button.dismiss.label";
    private static final String DISMISS_CONFIRM_LABEL_KEY = "guardvillagers.gui.button.dismiss.confirm_label";
    private static final String DISMISS_TOOLTIP_KEY = "guardvillagers.gui.button.dismiss";
    private static final String DISMISS_CONFIRM_TOOLTIP_KEY = "guardvillagers.gui.button.dismiss.confirm";
    private static final String HEALTH_TOOLTIP_KEY = "guardvillagers.gui.health";
    private static final String ARMOR_TOOLTIP_KEY = "guardvillagers.gui.armor";

    private static final int PANEL_LEFT = GuardVillagerScreenHandler.PANEL_LEFT;
    private static final int PANEL_WIDTH = 176;
    private static final int BANNER_TAB_U = 176;
    private static final int BANNER_TAB_WIDTH = 25;
    private static final int BANNER_TAB_HEIGHT = 26;
    private static final int BANNER_TAB_Y = 3;
    private static final int SLOT_ICON_SIZE = 16;
    private static final Map<String, ResourceLocation> SPELL_SLOT_ICONS = Map.of(
            SpellEngineMagicEngine.ID, ResourceLocation.fromNamespaceAndPath(GuardMagic.SPELL_ENGINE_MOD, "textures/gui/slot/spell_scroll.png"),
            IronsMagicEngine.ID, ResourceLocation.fromNamespaceAndPath(GuardMagic.CURIOS_MOD, "textures/slot/spellbook_slot.png"));

    private static final int TITLE_X = PANEL_LEFT + 80;
    private static final int TITLE_RIGHT_PADDING = 6;
    private static final int TITLE_COLOR = 0x404040;

    private static final int STAT_X = PANEL_LEFT + 80;
    private static final int HEALTH_Y = 20;
    private static final int ARMOR_Y = 30;
    private static final int STAT_ICON_COUNT = 10;
    private static final int STAT_ICON_SPACING = 8;
    private static final int STAT_ICON_SIZE = 9;
    private static final int ARMOR_POINTS_PER_ICON = 2;
    private static final int MAX_DISPLAYED_ARMOR = STAT_ICON_COUNT * ARMOR_POINTS_PER_ICON;

    private static final int MODEL_LEFT = PANEL_LEFT + 26;
    private static final int MODEL_TOP = 8;
    private static final int MODEL_RIGHT = PANEL_LEFT + 76;
    private static final int MODEL_BOTTOM = 82;
    private static final int MODEL_SIZE = 30;
    private static final float MODEL_Y_OFFSET = 0.0625F;
    private static final int HEAD_BANNER_MODEL_SIZE = 20;
    private static final float HEAD_BANNER_MODEL_Y_OFFSET = 0.525F;

    private static final int BUTTON_ROW_1_Y = 43;
    private static final int BUTTON_ROW_2_Y = 63;
    private static final int FOLLOW_BUTTON_X = PANEL_LEFT + 100;
    private static final int PATROL_BUTTON_X = PANEL_LEFT + 120;
    private static final int PRIORITY_BUTTON_X = PANEL_LEFT + 140;
    private static final int FORMATION_BUTTON_X = PANEL_LEFT + 120;
    private static final int DISMISS_BUTTON_X = PANEL_LEFT + 140;
    private static final int TOGGLE_BUTTON_WIDTH = 20;
    private static final int TOGGLE_BUTTON_HEIGHT = 18;
    private static final int SMALL_BUTTON_HEIGHT = 14;

    private final Player player;
    private final GuardEntity guardEntity;
    private boolean patrolPressed;
    private boolean dismissArmed;
    private Optional<ResourceLocation> spellSlotIcon = Optional.empty();

    public GuardVillagerScreen(GuardVillagerScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, handler.guardEntity.getDisplayName());
        this.titleLabelX = TITLE_X;
        this.imageWidth = PANEL_LEFT + PANEL_WIDTH;
        this.player = inventory.player;
        this.guardEntity = handler.guardEntity;
    }

    @Override
    public void removed() {
        guardEntity.isBeingViewedInGui = false;
        super.removed();
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - PANEL_WIDTH) / 2 - PANEL_LEFT;
        this.spellSlotIcon = Optional.ofNullable(SPELL_SLOT_ICONS.get(this.menu.magicEngineId()))
                .filter(icon -> this.minecraft.getResourceManager().getResource(icon).isPresent());
        guardEntity.isBeingViewedInGui = true;
        boolean isHired = guardEntity.isHired();
        boolean isHiredOwner = isHired && guardEntity.isOwnedBy(player);
        boolean heroControls = guardEntity.canPlayerUseHeroControls(player);
        boolean heroAccess = guardEntity.playerHasHeroInteractionAccess(player);

        if (guardEntity.isFollowable() && heroControls && (isHiredOwner || (!isHired && (!GuardEffectiveConfig.followHero(guardEntity) || heroAccess)))) {
            this.addRenderableWidget(new GuardGuiButton(this.leftPos + FOLLOW_BUTTON_X, this.topPos + BUTTON_ROW_1_Y, TOGGLE_BUTTON_WIDTH, TOGGLE_BUTTON_HEIGHT,
                    GUARD_FOLLOWING_ICONS, GUARD_NOT_FOLLOWING_ICONS, true, Component.translatable(FOLLOW_TOOLTIP_KEY),
                    button -> NetworkManager.sendToServer(new GuardFollowPacket(guardEntity.getId()))));
        }
        if (heroControls && (isHiredOwner || (!isHired && (!GuardEffectiveConfig.setGuardPatrolHotv(guardEntity) || heroAccess)))) {
            this.addRenderableWidget(new GuardGuiButton(this.leftPos + PATROL_BUTTON_X, this.topPos + BUTTON_ROW_1_Y, TOGGLE_BUTTON_WIDTH, TOGGLE_BUTTON_HEIGHT,
                    GUARD_PATROLLING_ICONS, GUARD_NOT_PATROLLING_ICONS, false, Component.translatable(PATROL_TOOLTIP_KEY),
                    button -> {
                        patrolPressed = !patrolPressed;
                        NetworkManager.sendToServer(new GuardPatrolPacket(guardEntity.getId(), patrolPressed));
                    }));
        }
        if (isHiredOwner) {
            this.addRenderableWidget(Button.builder(priorityLabel(), button -> {
                        NetworkManager.sendToServer(new GuardBuffPriorityPacket(guardEntity.getId()));
                        GuardVillagersConfig.SupportBuffPriority[] values = GuardVillagersConfig.SupportBuffPriority.values();
                        guardEntity.setBuffPriority(values[(guardEntity.getBuffPriority().ordinal() + 1) % values.length]);
                        button.setMessage(priorityLabel());
                        button.setTooltip(priorityTooltip());
                    })
                    .bounds(this.leftPos + PRIORITY_BUTTON_X, this.topPos + BUTTON_ROW_1_Y, TOGGLE_BUTTON_WIDTH, TOGGLE_BUTTON_HEIGHT)
                    .tooltip(priorityTooltip())
                    .build());
            this.addRenderableWidget(Button.builder(formationLabel(), button -> {
                        NetworkManager.sendToServer(new GuardFormationPacket(guardEntity.getId()));
                        GuardVillagersConfig.FollowFormation[] values = GuardVillagersConfig.FollowFormation.values();
                        guardEntity.setFollowFormation(values[(guardEntity.getFollowFormation().ordinal() + 1) % values.length]);
                        button.setMessage(formationLabel());
                        button.setTooltip(formationTooltip());
                    })
                    .bounds(this.leftPos + FORMATION_BUTTON_X, this.topPos + BUTTON_ROW_2_Y, TOGGLE_BUTTON_WIDTH, SMALL_BUTTON_HEIGHT)
                    .tooltip(formationTooltip())
                    .build());
            this.addRenderableWidget(Button.builder(Component.translatable(DISMISS_LABEL_KEY).withStyle(ChatFormatting.RED), button -> {
                        if (!dismissArmed) {
                            dismissArmed = true;
                            button.setMessage(Component.translatable(DISMISS_CONFIRM_LABEL_KEY).withStyle(ChatFormatting.RED));
                            button.setTooltip(Tooltip.create(Component.translatable(DISMISS_CONFIRM_TOOLTIP_KEY)));
                            return;
                        }
                        NetworkManager.sendToServer(new GuardDismissPacket(guardEntity.getId()));
                    })
                    .bounds(this.leftPos + DISMISS_BUTTON_X, this.topPos + BUTTON_ROW_2_Y, TOGGLE_BUTTON_WIDTH, SMALL_BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(Component.translatable(DISMISS_TOOLTIP_KEY)))
                    .build());
        }
    }

    @Override
    public void render(GuiGraphics ctx, int mouseX, int mouseY, float partialTicks) {
        super.render(ctx, mouseX, mouseY, partialTicks);
        this.renderTooltip(ctx, mouseX, mouseY);
        this.drawStatTooltips(ctx, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics ctx, float delta, int mouseX, int mouseY) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        ctx.blit(GUARD_GUI_TEXTURES, this.leftPos + PANEL_LEFT, this.topPos, 0, 0, PANEL_WIDTH, this.imageHeight);
        ctx.blit(GUARD_GUI_TEXTURES, this.leftPos, this.topPos + BANNER_TAB_Y, BANNER_TAB_U, 0, BANNER_TAB_WIDTH, BANNER_TAB_HEIGHT);
        this.drawSpellSlotIcon(ctx);
        float savedPrevBodyYaw = this.guardEntity.yBodyRotO;
        this.guardEntity.yBodyRotO = this.guardEntity.yBodyRot;
        boolean headBanner = GuardBannerMountModel.isWorn(this.guardEntity, BannerPosition.HEAD);
        this.guardEntity.isRenderingGuiPreview = true;
        InventoryScreen.renderEntityInInventoryFollowsMouse(ctx, this.leftPos + MODEL_LEFT, this.topPos + MODEL_TOP, this.leftPos + MODEL_RIGHT, this.topPos + MODEL_BOTTOM,
                headBanner ? HEAD_BANNER_MODEL_SIZE : MODEL_SIZE, headBanner ? HEAD_BANNER_MODEL_Y_OFFSET : MODEL_Y_OFFSET, mouseX, mouseY, this.guardEntity);
        this.guardEntity.isRenderingGuiPreview = false;
        this.guardEntity.yBodyRotO = savedPrevBodyYaw;
    }

    private void drawSpellSlotIcon(GuiGraphics ctx) {
        Slot slot = this.menu.getSlot(GuardEntity.SPELL_SLOT_INDEX);
        if (slot.hasItem()) {
            return;
        }
        this.spellSlotIcon.ifPresent(icon -> ctx.blit(icon, this.leftPos + slot.x, this.topPos + slot.y, 0, 0,
                SLOT_ICON_SIZE, SLOT_ICON_SIZE, SLOT_ICON_SIZE, SLOT_ICON_SIZE));
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        double tabY = mouseY - top - BANNER_TAB_Y;
        boolean besideTab = mouseX < left + PANEL_LEFT && (tabY < 0 || tabY >= BANNER_TAB_HEIGHT);
        return besideTab || super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    @Override
    protected void renderLabels(GuiGraphics ctx, int mouseX, int mouseY) {
        ctx.drawString(this.font, this.fittedTitle(), this.titleLabelX, this.titleLabelY, TITLE_COLOR, false);
        this.drawHealth(ctx);
        this.drawArmor(ctx);
    }

    private void drawHealth(GuiGraphics ctx) {
        HeartType filled = guardEntity.hasEffect(MobEffects.POISON) ? HeartType.POISONED
                : guardEntity.hasEffect(MobEffects.WITHER) ? HeartType.WITHERED
                : guardEntity.isFullyFrozen() ? HeartType.FROZEN
                : HeartType.NORMAL;
        float perHeart = guardEntity.getMaxHealth() / STAT_ICON_COUNT;
        float health = guardEntity.getHealth();
        for (int i = 0; i < STAT_ICON_COUNT; i++) {
            int iconX = STAT_X + i * STAT_ICON_SPACING;
            this.drawHeart(ctx, HeartType.CONTAINER, iconX, false);
            float remaining = health - i * perHeart;
            if (remaining >= perHeart) {
                this.drawHeart(ctx, filled, iconX, false);
            } else if (remaining > 0) {
                this.drawHeart(ctx, filled, iconX, true);
            }
        }
    }

    private void drawHeart(GuiGraphics ctx, HeartType type, int x, boolean half) {
        RenderSystem.enableBlend();
        ctx.blitSprite(type.getTexture(half), x, HEALTH_Y, STAT_ICON_SIZE, STAT_ICON_SIZE);
        RenderSystem.disableBlend();
    }

    private void drawArmor(GuiGraphics ctx) {
        int armor = Math.min(guardEntity.getArmorValue(), MAX_DISPLAYED_ARMOR);
        for (int i = 0; i < STAT_ICON_COUNT; i++) {
            int iconX = STAT_X + i * STAT_ICON_SPACING;
            int points = armor - i * ARMOR_POINTS_PER_ICON;
            ResourceLocation texture = points >= ARMOR_POINTS_PER_ICON ? ARMOR_FULL_TEXTURE : points > 0 ? ARMOR_HALF_TEXTURE : ARMOR_EMPTY_TEXTURE;
            ctx.blitSprite(texture, iconX, ARMOR_Y, STAT_ICON_SIZE, STAT_ICON_SIZE);
        }
    }

    private void drawStatTooltips(GuiGraphics ctx, int mouseX, int mouseY) {
        int localX = mouseX - this.leftPos;
        int localY = mouseY - this.topPos;
        int rowRight = STAT_X + (STAT_ICON_COUNT - 1) * STAT_ICON_SPACING + STAT_ICON_SIZE;
        if (localX >= STAT_X && localX < rowRight) {
            if (localY >= HEALTH_Y && localY < HEALTH_Y + STAT_ICON_SIZE) {
                ctx.renderTooltip(this.font, Component.translatable(HEALTH_TOOLTIP_KEY,
                        Mth.ceil(guardEntity.getHealth()), Mth.ceil(guardEntity.getMaxHealth())), mouseX, mouseY);
                return;
            }
            if (localY >= ARMOR_Y && localY < ARMOR_Y + STAT_ICON_SIZE) {
                ctx.renderTooltip(this.font, Component.translatable(ARMOR_TOOLTIP_KEY,
                        guardEntity.getArmorValue(), Mth.floor(guardEntity.getAttributeValue(Attributes.ARMOR_TOUGHNESS))), mouseX, mouseY);
                return;
            }
        }
        int titleRight = this.imageWidth - TITLE_RIGHT_PADDING;
        if (this.isTitleTrimmed() && localX >= this.titleLabelX && localX < titleRight
                && localY >= this.titleLabelY && localY < this.titleLabelY + this.font.lineHeight) {
            ctx.renderTooltip(this.font, List.of(this.title.getVisualOrderText()), mouseX, mouseY);
        }
    }

    private int titleMaxWidth() {
        return this.imageWidth - TITLE_RIGHT_PADDING - this.titleLabelX;
    }

    private boolean isTitleTrimmed() {
        return this.font.width(this.title) > this.titleMaxWidth();
    }

    private FormattedCharSequence fittedTitle() {
        if (!this.isTitleTrimmed()) {
            return this.title.getVisualOrderText();
        }
        int available = this.titleMaxWidth() - this.font.width(CommonComponents.ELLIPSIS);
        FormattedText trimmed = this.font.substrByWidth(this.title, available);
        return Language.getInstance().getVisualOrder(FormattedText.composite(trimmed, CommonComponents.ELLIPSIS));
    }

    private Component priorityLabel() {
        return Component.translatable(PRIORITY_KEY_PREFIX + guardEntity.getBuffPriority().name().toLowerCase() + SHORT_SUFFIX);
    }

    private Tooltip priorityTooltip() {
        return Tooltip.create(Component.translatable(PRIORITY_TOOLTIP_KEY, Component.translatable(PRIORITY_KEY_PREFIX + guardEntity.getBuffPriority().name().toLowerCase())));
    }

    private Component formationLabel() {
        return Component.translatable(FORMATION_KEY_PREFIX + guardEntity.getFollowFormation().name().toLowerCase() + SHORT_SUFFIX);
    }

    private Tooltip formationTooltip() {
        return Tooltip.create(Component.translatable(FORMATION_TOOLTIP_KEY, Component.translatable(FORMATION_KEY_PREFIX + guardEntity.getFollowFormation().name().toLowerCase())));
    }

    class GuardGuiButton extends ImageButton {
        private final WidgetSprites activeTexture;
        private final WidgetSprites inactiveTexture;
        private final boolean isFollowButton;

        GuardGuiButton(int x, int y, int width, int height, WidgetSprites activeTexture, WidgetSprites inactiveTexture, boolean isFollowButton, Component tooltip, Button.OnPress onPress) {
            super(x, y, width, height, activeTexture, onPress);
            this.activeTexture = activeTexture;
            this.inactiveTexture = inactiveTexture;
            this.isFollowButton = isFollowButton;
            this.setTooltip(Tooltip.create(tooltip));
        }

        private boolean isActiveState() {
            return this.isFollowButton ? guardEntity.isFollowing() : guardEntity.isPatrolling();
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            WidgetSprites icon = this.isActiveState() ? this.activeTexture : this.inactiveTexture;
            graphics.blitSprite(icon.get(this.isFocused(), this.isHoveredOrFocused()), this.getX(), this.getY(), this.width, this.height);
        }
    }

    enum HeartType {
        CONTAINER(ResourceLocation.withDefaultNamespace("hud/heart/container"), ResourceLocation.withDefaultNamespace("hud/heart/container")),
        NORMAL(ResourceLocation.withDefaultNamespace("hud/heart/full"), ResourceLocation.withDefaultNamespace("hud/heart/half")),
        POISONED(ResourceLocation.withDefaultNamespace("hud/heart/poisoned_full"), ResourceLocation.withDefaultNamespace("hud/heart/poisoned_half")),
        WITHERED(ResourceLocation.withDefaultNamespace("hud/heart/withered_full"), ResourceLocation.withDefaultNamespace("hud/heart/withered_half")),
        FROZEN(ResourceLocation.withDefaultNamespace("hud/heart/frozen_full"), ResourceLocation.withDefaultNamespace("hud/heart/frozen_half"));

        private final ResourceLocation fullTexture;
        private final ResourceLocation halfTexture;

        HeartType(ResourceLocation fullTexture, ResourceLocation halfTexture) {
            this.fullTexture = fullTexture;
            this.halfTexture = halfTexture;
        }

        ResourceLocation getTexture(boolean half) {
            return half ? this.halfTexture : this.fullTexture;
        }
    }
}
