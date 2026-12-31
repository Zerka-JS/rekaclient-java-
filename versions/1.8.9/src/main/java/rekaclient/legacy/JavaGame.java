package rekaclient.legacy;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Material;
import net.minecraft.class_0_686;
import net.minecraft.class_1789;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleType;
import net.minecraft.text.LiteralTextContent;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import org.lwjgl.util.vector.Vector4f;
import rekaclient.Reka;
import rekaclient.game.Game;
import rekaclient.game.Key;
import rekaclient.mixin.ClientPlayerInteractionManagerAccess;
import rekaclient.mixin.KeyBindingAccess;
import rekaclient.mixin.MinecraftClientAccess;
import rekaclient.mixin.PlayerListHudAccess;
import rekaclient.mixin.PlayerSkinProviderAccess;

/** What the common part knows about Minecraft 1.8.9. */
public final class JavaGame extends Game {
    private static final FloatBuffer NUMBERS = BufferUtils.createFloatBuffer(16);

    private final MinecraftClient minecraft = MinecraftClient.getInstance();
    private final Matrix4f view = new Matrix4f(); // From the world, around the feet of the camera, to the screen
    private double originX, originY, originZ;
    private boolean isViewKnown;
    private int wantedScale;
    private Identifier skin; // Of someone else
    private String skinModel;

    private static double between(double before, double now, float ticks) { return before + (now - before) * ticks; }

    // ---------- Before each picture

    void readFrame(float ticks) {
        width = minecraft.field_0_2581;
        height = minecraft.field_0_2582;
        guiScale = new class_0_686(minecraft).method_0_2463();
        fps = MinecraftClient.getCurrentFps();
        ClientPlayerEntity player = minecraft.player;
        isInWorld = player != null && minecraft.world != null;
        hasScreen = minecraft.currentScreen != null;
        isChatOpen = minecraft.currentScreen instanceof ChatScreen;
        isHudHidden = minecraft.options.hudHidden;
        isDebugShown = minecraft.options.debugEnabled;
        isPlayerListShown = minecraft.options.playerListKey.isPressed();
        if (!isInWorld) {
            isViewKnown = false;
            entities = Collections.emptyList();
            targetBoxes = Collections.emptyList();
            return;
        }
        x = between(player.prevX, player.x, ticks);
        y = between(player.prevY, player.y, ticks);
        z = between(player.prevZ, player.z, ticks);
        yaw = (float) between(player.prevYaw, player.yaw, ticks);
        pitch = (float) between(player.prevPitch, player.pitch, ticks);
        perspective = minecraft.options.perspective;
        lowest = 0;
        highest = 256;
        entities = Reka.needsEntities() ? readEntities(player, ticks) : Collections.<Entity>emptyList();
    }

    private List<Entity> readEntities(ClientPlayerEntity player, float ticks) {
        List<Entity> list = new ArrayList<>();
        for (net.minecraft.entity.Entity each : minecraft.world.method_0_244()) {
            if (each.squaredDistanceTo(player) > 96 * 96) continue;
            Entity entity = new Entity();
            entity.id = each.getId();
            entity.name = each.getName();
            entity.type = Names.of(each);
            Vec3d look = each.getRotationVec(ticks);
            entity.x = between(each.lastRenderX, each.x, ticks);
            entity.y = between(each.lastRenderY, each.y, ticks);
            entity.z = between(each.lastRenderZ, each.z, ticks);
            entity.width = each.width;
            entity.height = each.field_6019;
            entity.eyes = each.getStandingEyeHeight();
            entity.lookX = (float) look.x;
            entity.lookY = (float) look.y;
            entity.lookZ = (float) look.z;
            entity.isAlive = each instanceof LivingEntity && ((LivingEntity) each).getHealth() > 0;
            entity.isPlayer = each instanceof PlayerEntity;
            entity.isSelf = each == player;
            entity.isInvisible = each.isInvisibleTo(player);
            if (each instanceof TntEntity) entity.fuse = ((TntEntity) each).field_7197;
            list.add(entity);
        }
        return list;
    }

    private static Matrix4f read(int which) {
        NUMBERS.clear();
        GL11.glGetFloat(which, NUMBERS);
        Matrix4f matrix = new Matrix4f();
        matrix.load(NUMBERS);
        return matrix;
    }

    /** While the game draws the world: the graphics card knows where the camera is, with the steps of the player. Returns how the depth is written. */
    Matrix4f readCamera(float ticks) {
        net.minecraft.entity.Entity camera = minecraft.getCameraEntity();
        originX = between(camera.lastRenderX, camera.x, ticks);
        originY = between(camera.lastRenderY, camera.y, ticks);
        originZ = between(camera.lastRenderZ, camera.z, ticks);
        Matrix4f model = read(GL11.GL_MODELVIEW_MATRIX), projection = read(GL11.GL_PROJECTION_MATRIX);
        Matrix4f.mul(projection, model, view);
        isViewKnown = true;
        if (model.invert() != null) {
            eyeX = originX + model.m30;
            eyeY = originY + model.m31;
            eyeZ = originZ + model.m32;
        }
        readTargetBoxes();
        return projection;
    }

    double originX() { return originX; }
    double originY() { return originY; }
    double originZ() { return originZ; }

    private void readTargetBoxes() {
        targetBoxes = Collections.emptyList();
        HitResult hit = minecraft.crosshairTarget;
        if (hit == null || hit.type != HitResult.Type.field_1332) return;
        BlockPos at = hit.getBlockPos();
        Block block = minecraft.world.getBlockState(at).getBlock();
        if (block.getMaterial() == Material.AIR) return;
        block.method_9529(minecraft.world, at);
        Box box = block.method_0_686(minecraft.world, at);
        if (box != null) targetBoxes = Collections.singletonList(new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ});
    }

    @Override public float[] project(double toX, double toY, double toZ) {
        if (!isViewKnown) return null;
        Vector4f place = Matrix4f.transform(view, new Vector4f((float) (toX - originX), (float) (toY - originY), (float) (toZ - originZ), 1), null);
        if (place.w <= 0.01f) return null;
        return new float[]{(place.x / place.w + 1) / 2 * width, (1 - place.y / place.w) / 2 * height};
    }

    // ---------- At each tick

    void readTick() {
        ClientPlayerEntity player = minecraft.player;
        health = player.getHealth();
        mostHealth = player.getMaxHealth();
        food = player.getHungerManager().getFoodLevel();
        saturation = player.getHungerManager().getSaturationLevel();
        armor = player.getArmor();
        level = player.experienceLevel;
        levelProgress = player.experienceProgress;
        levelCost = player.getNextLevelExperience();
        hurtTime = player.hurtTime;
        isSprinting = player.isSprinting();
        isSneaking = player.isSneaking();
        isOnGround = player.onGround;
        isRiding = player.hasVehicle();
        isFlying = player.abilities.flying;
        isDead = player.getHealth() <= 0;
        isCreative = player.abilities.creativeMode;
        isAiming = player.method_0_7991() && player.method_0_7989().getItem() == Items.field_8102;
        speedX = (player.x - player.prevX) * 20;
        speedY = (player.y - player.prevY) * 20;
        speedZ = (player.z - player.prevZ) * 20;
        int world = minecraft.world.dimension.method_0_1488();
        dimension = world == -1 ? "the_nether" : world == 1 ? "the_end" : "overworld";
        biome = minecraft.world.getBiome(new BlockPos(player)).field_0_379;
        playerName = player.getGameProfile().getName();
        worldTime = minecraft.world.getTimeOfDay();
        entityCount = minecraft.world.method_0_244().size();
        server = minecraft.isInSingleplayer() || minecraft.getCurrentServerEntry() == null ? "" : minecraft.getCurrentServerEntry().address;
        this.world = minecraft.getServer() == null ? "" : minecraft.getServer().getServerName();
        readEffects(player);
        readPeople(player);
        readItems(player);
        readTarget();
    }

    private void readEffects(ClientPlayerEntity player) {
        List<Effect> list = new ArrayList<>();
        for (StatusEffectInstance each : player.getStatusEffects()) {
            StatusEffect kind = StatusEffect.field_0_7274[each.getEffectType()];
            if (kind == null) continue;
            Effect effect = new Effect();
            for (Object name : StatusEffect.method_0_6842()) if (StatusEffect.method_0_6840(name.toString()) == kind) effect.id = ((Identifier) name).getPath();
            effect.name = I18n.translate(each.getTranslationKey());
            effect.level = each.getAmplifier() + 1;
            effect.ticks = each.isPermanent() ? -1 : each.getDuration();
            effect.picture = kind;
            list.add(effect);
        }
        effects = list;
    }

    private void readPeople(ClientPlayerEntity player) {
        List<PlayerListEntry> infos = PlayerListHudAccess.reka$order().sortedCopy(player.networkHandler.getPlayerList());
        List<Person> list = new ArrayList<>();
        for (PlayerListEntry info : infos) {
            Person person = new Person();
            person.name = info.getProfile().getName();
            person.shown = Names.hide(minecraft.inGameHud.getPlayerListHud().method_1918(info));
            person.ping = info.getLatency();
            person.face = info.getSkinTexture();
            list.add(person);
        }
        people = list;
        PlayerListEntry self = player.networkHandler.getPlayerListEntry(player.getUuid());
        ping = self == null ? 0 : self.getLatency();
    }

    private static Stack stack(ItemStack item) {
        Stack stack = new Stack();
        if (item == null || item.getItem() == null) return stack;
        stack.id = Names.of(item);
        stack.name = item.getName();
        stack.count = item.count;
        if (item.isDamageable()) {
            stack.most = item.getMaxDamage();
            stack.left = stack.most - item.getDamage();
        }
        if (item.getItem() instanceof class_1789) {
            class_1789 meal = (class_1789) item.getItem();
            stack.food = meal.method_7832(item);
            stack.saturation = meal.method_7832(item) * meal.method_7827(item) * 2; // What it really gives
        }
        stack.picture = item;
        return stack;
    }

    private void readItems(ClientPlayerEntity player) {
        hand = stack(player.inventory.getMainHandStack());
        for (int i = 0; i < 4; i++) worn[i] = stack(player.inventory.field_7548[3 - i]);
        slot = player.inventory.selectedSlot;
        items.clear();
        pictures.clear();
        for (int i = 0; i < player.inventory.size(); i++) {
            ItemStack item = player.inventory.getStack(i);
            if (item == null || item.getItem() == null) continue;
            items.merge(Names.of(item), item.count, Integer::sum);
            pictures.putIfAbsent(Names.of(item), item);
        }
    }

    private void readTarget() {
        targetId = targetName = "";
        targetPicture = null;
        isTargetAlive = false;
        targetEntity = -1;
        breaking = 0;
        HitResult hit = minecraft.crosshairTarget;
        if (hit == null) return;
        if (hit.type == HitResult.Type.field_1331 && hit.entity != null) {
            targetId = Names.of(hit.entity);
            targetName = hit.entity.getDisplayName().method_0_5147();
            isTargetAlive = hit.entity instanceof LivingEntity;
            targetEntity = hit.entity.getId();
        } else if (hit.type == HitResult.Type.field_1332) {
            BlockPos at = hit.getBlockPos();
            BlockState state = minecraft.world.getBlockState(at);
            Block block = state.getBlock();
            if (block.getMaterial() == Material.AIR) return;
            Object name = Block.field_0_592.method_10221(block);
            targetId = name == null ? "" : ((Identifier) name).getPath();
            Item item = block.method_9574(minecraft.world, at);
            ItemStack picture = item == null ? null : new ItemStack(item, 1, item.method_0_8274() ? block.method_0_726(minecraft.world, at) : 0);
            targetPicture = picture;
            targetName = picture == null ? block.method_9518() : picture.getName();
            targetX = at.getX();
            targetY = at.getY();
            targetZ = at.getZ();
            if (minecraft.interactionManager.isBreakingBlock()) breaking = Math.max(0, Math.min(1, ((ClientPlayerInteractionManagerAccess) minecraft.interactionManager).reka$progress()));
        }
    }

    // ---------- What can be asked

    @Override public Path folder() { return FabricLoader.getInstance().getConfigDir().resolve("rekaclient"); }
    @Override public String version() { return "1.8.9"; }

    @Override public void say(String text) { if (minecraft.player != null && !text.trim().isEmpty()) minecraft.player.sendChatMessage(text.trim()); }
    @Override public void tell(String text) { minecraft.inGameHud.getChatHud().addMessage(new LiteralTextContent(text)); }
    @Override public void setPerspective(int perspective) {
        minecraft.options.perspective = perspective;
        // As when the player asks for it: some monsters change what their eyes see
        if (perspective == 0) minecraft.gameRenderer.onCameraEntitySet(minecraft.getCameraEntity());
        else minecraft.gameRenderer.onCameraEntitySet(null);
        minecraft.worldRenderer.scheduleTerrainUpdate();
    }

    private KeyBinding mapping(Control control) {
        GameOptions options = minecraft.options;
        switch (control) {
            case FORWARD: return options.forwardKey;
            case BACK: return options.backKey;
            case LEFT: return options.leftKey;
            case RIGHT: return options.rightKey;
            case JUMP: return options.jumpKey;
            case SNEAK: return options.sneakKey;
            case SPRINT: return options.sprintKey;
            case ATTACK: return options.attackKey;
            case USE: return options.useKey;
            case DROP: return options.dropKey;
            default: return options.playerListKey;
        }
    }

    @Override public boolean isDown(Control control) { return isDown(keyOf(control)); }
    @Override public void hold(Control control, boolean isDown) { ((KeyBindingAccess) mapping(control)).reka$press(isDown); }
    @Override public Key keyOf(Control control) { return Keys.ofSetting(mapping(control).method_1421()); }

    @Override public boolean isDown(Key key) {
        if (!Display.isActive()) return false;
        if (key.isMouse()) return Mouse.isButtonDown(key.ordinal() - Key.MOUSE_LEFT.ordinal());
        int code = Keys.code(key);
        return code >= 0 && Keyboard.isKeyDown(code);
    }

    @Override public String label(Key key) { return key.label(); } // The names of this version are the ones of an American keyboard too

    @Override public String clipboard() { return Screen.method_0_2804(); }
    @Override public void setClipboard(String text) { Screen.method_0_2797(text); }

    @Override public void openMenu() { minecraft.setScreen(new MenuScreen(minecraft.currentScreen)); }
    @Override public void closeMenu() { if (minecraft.currentScreen instanceof MenuScreen) ((MenuScreen) minecraft.currentScreen).leave(); }

    @Override public void playClick() { minecraft.getSoundManager().play(PositionedSoundInstance.method_4758(new Identifier("gui.button.press"), 1)); }
    @Override public void playWarning() { minecraft.getSoundManager().play(PositionedSoundInstance.method_4758(new Identifier("note.pling"), 0.7f)); }

    @Override public Living living(int entity) { return Bodies.living(entity); }
    @Override public void showHurt(int id) {
        net.minecraft.entity.Entity entity = minecraft.world == null ? null : minecraft.world.getEntityById(id);
        if (entity instanceof LivingEntity) entity.animateDamage();
    }
    @Override public void showCritical(int id, int times) {
        net.minecraft.entity.Entity entity = minecraft.world == null ? null : minecraft.world.getEntityById(id);
        for (int i = 0; entity != null && i < times; i++) minecraft.particleManager.method_3061(entity, ParticleType.field_0_5859);
    }
    @Override public void reloadWorld() { if (minecraft.world != null) minecraft.worldRenderer.reload(); }

    @Override public void setGuiScale(int scale) {
        if (wantedScale == scale) return;
        wantedScale = scale;
        if (minecraft.currentScreen == null) return;
        class_0_686 size = new class_0_686(minecraft);
        minecraft.currentScreen.init(minecraft, size.method_0_2459(), size.method_0_2460());
    }
    /** The largest scale that still shows a menu. */
    public int guiScale(int usual) {
        return wantedScale == 0 ? usual : Math.max(1, Math.min(wantedScale, Math.min(minecraft.field_0_2581 / 240, minecraft.field_0_2582 / 160)));
    }

    // ---------- The skin of someone else

    @Override public boolean wearSkinOf(String name, boolean isSaved) {
        if (name.isEmpty()) {
            skin = null;
            return true;
        }
        PlayerListEntry found = null;
        if (minecraft.player != null) for (PlayerListEntry info : minecraft.player.networkHandler.getPlayerList()) if (info.getProfile().getName().equalsIgnoreCase(name)) found = info;
        if (found == null) return false;
        skin = found.getSkinTexture();
        skinModel = found.getModel();
        if (isSaved) keep(found.getProfile().getName());
        return true;
    }

    private void keep(String name) {
        if (!skin.getPath().startsWith("skins/")) return; // One of the game: there is nothing to keep
        String hash = skin.getPath().substring("skins/".length());
        Path from = ((PlayerSkinProviderAccess) minecraft.getSkinProvider()).reka$folder().toPath().resolve(hash.length() > 2 ? hash.substring(0, 2) : "xx").resolve(hash), folder = folder().resolve("skins");
        try {
            Files.createDirectories(folder);
            Files.copy(from, folder.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Reka.notify("This skin cannot be saved");
        }
    }

    /** Null when the player keeps their own one. */
    public Identifier skin() { return skin; }
    public String skinModel() { return skinModel; }

    @Override public boolean isFrench() { return minecraft.getLanguageManager().getLanguage().method_4671().toLowerCase(Locale.ROOT).startsWith("fr"); }

    static float ticks() { return ((MinecraftClientAccess) MinecraftClient.getInstance()).reka$clock().tickDelta; }
}
