package rekaclient.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import rekaclient.Reka;
import rekaclient.game.Game;
import rekaclient.game.Key;

/** What the common part knows about Minecraft 26.4.1. */
public final class JavaGame extends Game {
    private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private final Minecraft minecraft = Minecraft.getInstance();
    private final Set<Key> buttons = EnumSet.noneOf(Key.class); // The buttons of the mouse that are down
    private final Matrix4f view = new Matrix4f();
    private boolean isViewKnown;
    private int wantedScale;
    private PlayerSkin skin; // Of someone else

    // ---------- Before each picture

    void readFrame(DeltaTracker clock) {
        var window = minecraft.getWindow();
        width = window.getWidth();
        height = window.getHeight();
        guiScale = window.getGuiScale();
        fps = minecraft.getFps();
        LocalPlayer player = minecraft.player;
        isInWorld = player != null && minecraft.level != null;
        hasScreen = minecraft.gui.screen() != null || minecraft.gui.overlay() != null;
        isChatOpen = minecraft.gui.screen() instanceof ChatScreen;
        isHudHidden = minecraft.gui.hud.isHidden();
        isDebugShown = minecraft.getDebugOverlay().showDebugScreen();
        isPlayerListShown = minecraft.options.keyPlayerList.isDown();
        isViewKnown = false;
        if (!isInWorld) {
            entities = List.of();
            targetBoxes = List.of();
            return;
        }
        float ticks = clock.getGameTimeDeltaPartialTick(true);
        Vec3 feet = player.getPosition(ticks);
        x = feet.x;
        y = feet.y;
        z = feet.z;
        yaw = player.getViewYRot(ticks);
        pitch = player.getViewXRot(ticks);
        perspective = minecraft.options.getCameraType().ordinal();
        lowest = minecraft.level.getMinY();
        highest = minecraft.level.getMaxY() + 1;
        entities = Reka.needsEntities() ? readEntities(player, clock) : List.of();
    }

    private List<Entity> readEntities(LocalPlayer player, DeltaTracker clock) {
        List<Entity> list = new ArrayList<>();
        for (var each : minecraft.level.entitiesForRendering()) {
            if (each.distanceToSqr(player) > 96 * 96) continue;
            float ticks = clock.getGameTimeDeltaPartialTick(!minecraft.level.tickRateManager().isEntityFrozen(each));
            Entity entity = new Entity();
            entity.id = each.getId();
            entity.name = each.getName().getString();
            entity.type = BuiltInRegistries.ENTITY_TYPE.getKey(each.getType()).getPath();
            Vec3 place = each.getPosition(ticks), look = each.getViewVector(ticks);
            entity.x = place.x;
            entity.y = place.y;
            entity.z = place.z;
            entity.width = each.getBbWidth();
            entity.height = each.getBbHeight();
            entity.eyes = each.getEyeHeight();
            entity.lookX = (float) look.x;
            entity.lookY = (float) look.y;
            entity.lookZ = (float) look.z;
            entity.isAlive = each instanceof LivingEntity living && living.isAlive();
            entity.isPlayer = each instanceof Player;
            entity.isSelf = each == player;
            entity.isInvisible = each.isInvisibleTo(player);
            if (each instanceof PrimedTnt tnt) entity.fuse = tnt.getFuse();
            list.add(entity);
        }
        return list;
    }

    /** Once the camera and what the player looks at are known, for this picture. */
    void readCamera() {
        if (!isInWorld) return;
        Vec3 eye = minecraft.gameRenderer.mainCamera().position();
        eyeX = eye.x;
        eyeY = eye.y;
        eyeZ = eye.z;
        targetBoxes = List.of();
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockState block = minecraft.level.getBlockState(hit.getBlockPos());
        if (block.isAir()) return;
        BlockPos at = hit.getBlockPos();
        List<double[]> boxes = new ArrayList<>();
        for (AABB box : block.getShape(minecraft.level, at, CollisionContext.of(minecraft.getCameraEntity())).toAabbs())
            boxes.add(new double[]{at.getX() + box.minX, at.getY() + box.minY, at.getZ() + box.minZ, at.getX() + box.maxX, at.getY() + box.maxY, at.getZ() + box.maxZ});
        targetBoxes = boxes;
    }

    @Override public float[] project(double toX, double toY, double toZ) {
        var renderer = minecraft.gameRenderer;
        if (!isViewKnown) { // As in GameRenderer.renderLevel(), with the steps of the player
            isViewKnown = true;
            var camera = renderer.gameRenderState().levelRenderState.cameraRenderState;
            PoseStack steps = new PoseStack();
            renderer.bobHurt(camera, steps);
            if (minecraft.options.bobView().get() && !Reka.mods.calmBobbing.isOn()) renderer.bobView(camera, steps);
            view.set(camera.projectionMatrix).mul(steps.last().pose()).mul(camera.viewRotationMatrix);
        }
        Vector4f place = view.transform(new Vector4f((float) (toX - eyeX), (float) (toY - eyeY), (float) (toZ - eyeZ), 1));
        if (place.w <= 0.01f) return null;
        return new float[]{(place.x / place.w + 1) / 2 * width, (1 - place.y / place.w) / 2 * height};
    }

    // ---------- At each tick

    void readTick() {
        LocalPlayer player = minecraft.player;
        health = player.getHealth();
        mostHealth = player.getMaxHealth();
        food = player.getFoodData().getFoodLevel();
        saturation = player.getFoodData().getSaturationLevel();
        armor = player.getArmorValue();
        level = player.experienceLevel;
        levelProgress = player.experienceProgress;
        levelCost = player.getXpNeededForNextLevel();
        hurtTime = player.hurtTime;
        isSprinting = player.isSprinting();
        isSneaking = player.isCrouching();
        isGliding = player.isFallFlying();
        isSwimming = player.isSwimming();
        isOnGround = player.onGround();
        isRiding = player.isPassenger();
        isFlying = player.getAbilities().flying;
        isDead = player.isDeadOrDying();
        isCreative = player.isCreative();
        isAiming = player.isUsingItem() && (player.getUseItem().is(Items.BOW) || player.getUseItem().is(Items.CROSSBOW) || player.getUseItem().is(Items.TRIDENT));
        speedX = (player.getX() - player.xo) * 20;
        speedY = (player.getY() - player.yo) * 20;
        speedZ = (player.getZ() - player.zo) * 20;
        dimension = minecraft.level.dimension().identifier().getPath();
        biome = minecraft.level.getBiome(player.blockPosition()).unwrapKey().map(key -> Component.translatable(key.identifier().toLanguageKey("biome")).getString()).orElse("");
        playerName = player.getGameProfile().name();
        worldTime = minecraft.level.getOverworldClockTime();
        entityCount = minecraft.level.getEntityCount();
        var address = minecraft.getCurrentServer();
        server = address == null ? "" : address.ip;
        world = minecraft.getSingleplayerServer() == null ? "" : minecraft.getSingleplayerServer().getWorldData().getLevelName();
        readEffects(player);
        readPeople(player);
        readItems(player);
        readTarget(player);
    }

    private void readEffects(LocalPlayer player) {
        List<Effect> list = new ArrayList<>();
        for (MobEffectInstance each : player.getActiveEffects()) {
            Effect effect = new Effect();
            effect.id = each.getEffect().unwrapKey().map(key -> key.identifier().getPath()).orElse("");
            effect.name = each.getEffect().value().getDisplayName().getString();
            effect.level = each.getAmplifier() + 1;
            effect.ticks = each.isInfiniteDuration() ? -1 : each.getDuration();
            effect.picture = Hud.getMobEffectSprite(each.getEffect());
            list.add(effect);
        }
        effects = list;
    }

    private void readPeople(LocalPlayer player) {
        List<PlayerInfo> infos = new ArrayList<>(player.connection.getListedOnlinePlayers());
        infos.sort(Comparator.comparingInt((PlayerInfo info) -> -info.getTabListOrder()).thenComparing(info -> info.getTeam() == null ? "" : info.getTeam().getName())
            .thenComparing(info -> info.getProfile().name(), String::compareToIgnoreCase));
        List<Person> list = new ArrayList<>();
        for (PlayerInfo info : infos) {
            Person person = new Person();
            person.name = info.getProfile().name();
            person.shown = Names.hide(Texts.coded(minecraft.gui.hud.getTabList().getNameForDisplay(info)));
            person.ping = info.getLatency();
            person.face = info.getSkin();
            list.add(person);
        }
        people = list;
        PlayerInfo self = player.connection.getPlayerInfo(player.getUUID());
        ping = self == null ? 0 : self.getLatency();
    }

    private static Stack stack(ItemStack item) {
        Stack stack = new Stack();
        if (item.isEmpty()) return stack;
        stack.id = id(item);
        stack.name = item.getHoverName().getString();
        stack.count = item.getCount();
        if (item.isDamageableItem()) {
            stack.most = item.getMaxDamage();
            stack.left = stack.most - item.getDamageValue();
        }
        var meal = item.get(DataComponents.FOOD);
        if (meal != null) {
            stack.food = meal.nutrition();
            stack.saturation = meal.saturation();
        }
        stack.picture = item;
        return stack;
    }

    static String id(ItemStack item) { return BuiltInRegistries.ITEM.getKey(item.getItem()).getPath(); }

    private void readItems(LocalPlayer player) {
        hand = stack(player.getMainHandItem());
        otherHand = stack(player.getOffhandItem());
        for (int i = 0; i < 4; i++) worn[i] = stack(player.getItemBySlot(WORN[i]));
        slot = player.getInventory().getSelectedSlot();
        items.clear();
        pictures.clear();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item.isEmpty()) continue;
            items.merge(id(item), item.getCount(), Integer::sum);
            pictures.putIfAbsent(id(item), item);
        }
    }

    private void readTarget(LocalPlayer player) {
        targetId = targetName = "";
        targetPicture = null;
        isTargetAlive = false;
        targetEntity = -1;
        breaking = 0;
        HitResult hit = minecraft.hitResult;
        if (hit instanceof EntityHitResult entity) {
            targetId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getEntity().getType()).getPath();
            targetName = entity.getEntity().getDisplayName().getString();
            targetPicture = entity.getEntity().getPickResult();
            isTargetAlive = entity.getEntity() instanceof LivingEntity;
            targetEntity = entity.getEntity().getId();
        } else if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos at = block.getBlockPos();
            BlockState state = minecraft.level.getBlockState(at);
            if (state.isAir()) return;
            targetId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            targetName = state.getBlock().getName().getString();
            targetPicture = new ItemStack(state.getBlock());
            targetX = at.getX();
            targetY = at.getY();
            targetZ = at.getZ();
            if (minecraft.gameMode.isDestroying()) breaking = Math.max(0, Math.min(1, minecraft.gameMode.destroyProgress));
        }
    }

    // ---------- What can be asked

    @Override public Path folder() { return FabricLoader.getInstance().getConfigDir().resolve("rekaclient"); }
    @Override public String version() { return SharedConstants.getCurrentVersion().name(); }

    @Override public void say(String text) {
        if (minecraft.player == null || text.isBlank()) return;
        if (text.startsWith("/")) minecraft.player.connection.sendCommand(text.substring(1).trim());
        else minecraft.player.connection.sendChat(text);
    }

    @Override public void tell(String text) { minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal(text)); }
    @Override public void setPerspective(int perspective) { minecraft.options.setCameraType(CameraType.values()[perspective]); }

    private KeyMapping mapping(Control control) {
        var options = minecraft.options;
        return switch (control) {
            case FORWARD -> options.keyUp;
            case BACK -> options.keyDown;
            case LEFT -> options.keyLeft;
            case RIGHT -> options.keyRight;
            case JUMP -> options.keyJump;
            case SNEAK -> options.keyShift;
            case SPRINT -> options.keySprint;
            case ATTACK -> options.keyAttack;
            case USE -> options.keyUse;
            case DROP -> options.keyDrop;
            case PLAYER_LIST -> options.keyPlayerList;
        };
    }

    @Override public boolean isDown(Control control) { return isDown(keyOf(control)); }
    @Override public void hold(Control control, boolean isDown) { mapping(control).isDown = isDown; } // Not setDown(): the game may turn it into a switch
    @Override public Key keyOf(Control control) { return Keys.of(mapping(control).key); }

    @Override public boolean isDown(Key key) {
        if (key.isMouse()) return buttons.contains(key);
        int code = Keys.code(key);
        return code >= 0 && minecraft.isWindowActive() && InputConstants.isKeyDown(code);
    }

    /** Before the menus and the mods see it. */
    void button(Key key, boolean isDown) {
        if (isDown) buttons.add(key);
        else buttons.remove(key);
    }

    @Override public String label(Key key) {
        int code = Keys.code(key);
        if (key.isMouse() || code < 0 || key.name().length() != 1 && key.label().length() > 1) return key.label();
        String name = InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString();
        return name.isBlank() ? key.label() : name.toUpperCase(java.util.Locale.ROOT);
    }

    @Override public String clipboard() { return minecraft.keyboardHandler.getClipboard(); }
    @Override public void setClipboard(String text) { minecraft.keyboardHandler.setClipboard(text); }
    @Override public void openMenu() { minecraft.gui.setScreen(new MenuScreen(minecraft.gui.screen())); }
    @Override public void closeMenu() { if (minecraft.gui.screen() instanceof MenuScreen screen) screen.onClose(); }
    @Override public void playClick() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK)); }
    @Override public void playWarning() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 0.7f, 1)); }

    @Override public Living living(int entity) { return Bodies.living(entity); }
    @Override public void showHurt(int id) {
        if (minecraft.level != null && minecraft.level.getEntity(id) instanceof LivingEntity living) living.animateHurt(0);
    }

    @Override public void showCritical(int id, int times) {
        var entity = minecraft.level == null ? null : minecraft.level.getEntity(id);
        for (int i = 0; entity != null && i < times; i++) minecraft.particleEngine.createTrackingEmitter(entity, ParticleTypes.CRIT);
    }

    @Override public void reloadWorld() { if (minecraft.level != null) minecraft.levelExtractor.allChanged(); }

    @Override public void setGuiScale(int scale) {
        if (wantedScale == scale) return;
        wantedScale = scale;
        minecraft.resizeGui();
    }

    /** The largest scale that still shows a menu. */
    public int guiScale(int usual) {
        if (wantedScale == 0) return usual;
        var window = minecraft.getWindow();
        return Math.max(1, Math.min(wantedScale, Math.min(window.getWidth() / 240, window.getHeight() / 160)));
    }

    // ---------- The skin of someone else

    @Override public boolean wearSkinOf(String name, boolean isSaved) {
        if (name.isEmpty()) {
            skin = null;
            return true;
        }
        PlayerInfo info = minecraft.player == null ? null : minecraft.player.connection.getPlayerInfoIgnoreCase(name);
        if (info == null) return false;
        skin = info.getSkin();
        if (isSaved) keep(info);
        return true;
    }

    private void keep(PlayerInfo info) {
        if (!(info.getSkin().body() instanceof ClientAsset.DownloadedTexture picture)) return;
        String hash = picture.texturePath().getPath().replaceFirst(".*/", "");
        Path from = minecraft.getSkinManager().skinTextures.root.resolve(hash.length() > 2 ? hash.substring(0, 2) : "xx").resolve(hash), folder = folder().resolve("skins");
        try {
            Files.createDirectories(folder);
            Files.copy(from, folder.resolve(info.getProfile().name() + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Reka.notify("This skin cannot be saved");
        }
    }

    /** Null when the player keeps their own one. */
    public PlayerSkin skin() { return skin; }

    @Override public boolean isFrench() { return minecraft.getLanguageManager().getSelected().startsWith("fr"); }

}
