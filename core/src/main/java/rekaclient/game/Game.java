package rekaclient.game;

import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the mods need to know about the game, and what they can ask it. There is one of these for each version of Minecraft. */
public abstract class Game {
    /** What the player has just hit. */
    public static final class Hit {
        public final int entity;
        public final double distance; // From the eyes to the point that was hit
        public final boolean isAlive;
        public boolean isTeammate, hasArmor;

        public Hit(int entity, double distance, boolean isAlive) {
            this.entity = entity;
            this.distance = distance;
            this.isAlive = isAlive;
        }
    }

    /** Something alive that the player has hit, even once the game has forgotten it. */
    public abstract static class Living {
        public final int id;
        public final boolean isPlayer;
        public final float width;

        protected Living(int id, boolean isPlayer, float width) {
            this.id = id;
            this.isPlayer = isPlayer;
            this.width = width;
        }

        public abstract boolean isDead();
        /** The game has removed it: it is dead, or far away. */
        public abstract boolean isGone();
        /** Its shape, as if it was not hurt. Null when it has none. */
        public abstract Body body();
    }

    public static final class Effect {
        public String id = "", name = "";
        public int level = 1;      // 1 for "Speed", 2 for "Speed II"
        public int ticks;          // Negative when it never ends
        public Object picture;     // For Canvas.item()
    }

    public static final class Stack {
        public String id = "", name = ""; // "diamond_sword", "Diamond Sword"
        public int count;
        public int left, most;     // Durability. Both are 0 for the items that do not wear out
        public float food, saturation; // What it gives when it is eaten
        public Object picture;     // For Canvas.item()

        public boolean isEmpty() { return count <= 0; }
        public boolean isWorn() { return most > 0; }
    }

    public static final class Person {
        public String name = "", shown = ""; // The account, and the name with the colors of the server
        public int ping;
        public Object face;        // For Canvas.item()
    }

    /** Something alive or not, near the player. The places are between two ticks. */
    public static final class Entity {
        public int id;
        public String name = "", type = ""; // "zombie"
        public double x, y, z;     // Of the feet
        public float width, height, eyes; // The eyes are above the feet
        public float lookX, lookY, lookZ;
        public boolean isAlive, isPlayer, isSelf, isInvisible;
        public int fuse = -1;      // In ticks, for the TNT that is about to explode
    }

    public enum Control { FORWARD, BACK, LEFT, RIGHT, JUMP, SNEAK, SPRINT, ATTACK, USE, DROP, PLAYER_LIST }

    /** The parts of the screen of the game that can be moved. */
    public enum Part { SCOREBOARD, CHAT, BOSS_BAR, HOTBAR, TITLE }

    // ---------- Known before each picture

    public int width, height;      // Of the window, in real pixels
    public int fps;
    public float guiScale = 2;     // Real pixels in one pixel of the interface of the game
    public boolean isInWorld, hasScreen, isChatOpen, isHudHidden, isDebugShown, isPlayerListShown;
    public double x, y, z;         // Of the feet of the player
    public double eyeX, eyeY, eyeZ; // Of the camera
    public float yaw, pitch;
    public int perspective;        // 0: from the eyes, 1: from behind, 2: from the front
    public double lowest, highest = 256; // Of the world
    public List<double[]> targetBoxes = Collections.emptyList(); // The shape of the block that the player looks at: from x, y, z to x, y, z
    public List<Entity> entities = Collections.emptyList(); // Only when a mod needs them: see Reka.needsEntities()

    // ---------- Known at each tick

    public float health = 20, mostHealth = 20, saturation;
    public int food = 20, armor;
    public int level, levelCost;   // The cost is the experience between this level and the next one
    public float levelProgress;    // From 0 to 1
    public int hurtTime;
    public boolean isSprinting, isSneaking, isGliding, isSwimming, isOnGround = true, isRiding, isFlying, isDead, isCreative, isAiming;
    public double speedX, speedY, speedZ; // In blocks per second
    public String dimension = "overworld", biome = "", playerName = "Player", server = "", world = ""; // The server is empty when the player is alone
    public long worldTime;         // In ticks, since the first day
    public int ping, entityCount;
    public List<Effect> effects = Collections.emptyList();
    public List<Person> people = Collections.emptyList();
    public Stack hand = new Stack(), otherHand = new Stack();
    public final Stack[] worn = {new Stack(), new Stack(), new Stack(), new Stack()}; // From the head to the feet
    public final Map<String, Integer> items = new HashMap<>(); // How many of each, in the whole inventory
    public final Map<String, Object> pictures = new HashMap<>(); // Of the items of the inventory
    public int slot;               // In the hotbar, from 0

    /** What the player looks at. The names are empty when there is nothing. */
    public String targetId = "", targetName = "";
    public Object targetPicture;
    public boolean isTargetAlive;  // Something alive, and not a block
    public int targetEntity = -1;
    public int targetX, targetY, targetZ;
    public float breaking;         // How much of the block is broken, from 0 to 1

    // ---------- What can be asked

    /** Where the settings are kept. */
    public abstract Path folder();
    public abstract String version();

    /** In the chat, for everyone. A text that starts with / is a command. */
    public abstract void say(String text);
    /** In the chat, for the player only. */
    public abstract void tell(String text);
    public abstract void setPerspective(int perspective);
    /** Is this key really down? */
    public abstract boolean isDown(Control control);
    /** Does as if the key was down or up. */
    public abstract void hold(Control control, boolean isDown);
    public abstract Key keyOf(Control control);
    public abstract boolean isDown(Key key);
    /** As it is written on the keyboard of the player. */
    public abstract String label(Key key);
    public abstract String clipboard();
    public abstract void setClipboard(String text);
    /** Shows our menu, which calls Reka.menu. */
    public abstract void openMenu();
    public abstract void closeMenu();
    public abstract void playClick();
    public abstract void playWarning();
    /** Where a place of the world is on the screen, in pixels. Null when it is behind the camera. */
    public abstract float[] project(double x, double y, double z);
    /** Null when it is not alive. */
    public abstract Living living(int entity);
    /** The red flash and the movement of something that is hit, without waiting for the server. */
    public abstract void showHurt(int entity);
    /** The stars of a critical hit. */
    public abstract void showCritical(int entity, int times);
    /** Loads the shapes of the world again, after a change that they show. */
    public abstract void reloadWorld();
    /** The largest size of the interface, for the MC GUI Scale mod. Zero gives the choice back to the game. */
    public abstract void setGuiScale(int scale);
    /** Wears the skin of someone who is here, on this screen only. An empty name gives the own one back. False when they are not here. */
    public abstract boolean wearSkinOf(String name, boolean isSaved);
    public abstract boolean isFrench();
}
