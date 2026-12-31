package rekaclient.mods;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import rekaclient.Reka;
import rekaclient.cosmetics.Painter;
import rekaclient.game.Body;
import rekaclient.game.Game;
import rekaclient.module.Module;
import rekaclient.module.Option;

/** The blade that leaves light behind it, those who fall that break into light, and the interface that comes to life. */
public final class Animations extends Module {
    private static final double REMEMBERS = 6, VANISHES = 1.5; // Seconds after a hit: until they die, and until the server takes them away

    private final Option.Toggle hasTrail, isOfKnife, breaks, breaksAll, hasMenu, hasKeys;
    private final Option.Color trail, light;

    /** Someone that the player has just hit. */
    private static final class Target {
        final Game.Living living;
        double hit;

        Target(Game.Living living) { this.living = living; }
    }

    private final List<Target> targets = new ArrayList<>();
    private final List<Game.Living> hidden = new ArrayList<>();
    private final List<Shards> fallen = new ArrayList<>();
    private String place = "";

    Animations() {
        super("Reka Animations", "The blade leaves a trail, eliminations burst into light, and the menu and the keys come to life.", "star");
        title("Fights");
        hasTrail = toggle("Blade Trail", "The knives of the cosmetics leave light behind them when they strike.", true);
        isOfKnife = toggle("Color of the Skin", "The trail has the color of the skin of the knife.", true);
        isOfKnife.when(() -> hasTrail.isOn);
        trail = color("Trail Color", "", 0x7c4dff, 1);
        trail.when(() -> hasTrail.isOn && !isOfKnife.isOn);
        breaks = toggle("Eliminations", "The players that you eliminate break into cubes of light.", true);
        breaksAll = toggle("Monsters and Animals", "The same for them.", true);
        light = color("Light Color", "", 0x9452ff, 1);
        when(here() - 2, () -> breaks.isOn);
        title("Interface");
        hasMenu = toggle("Menu Opening", "The pieces of the logo come together when the menu opens.", true);
        hasKeys = toggle("Keys and Messages", "The keys of Keystrokes sink with a wave of color, and the messages bounce.", true);
    }

    @Override public String words() { return "trail kill death effect smooth knife slash traînée élimination mort effet fluide couteau"; }

    @Override public boolean isUsual() { return true; }

    private static boolean isStill() { return Reka.mods.menu.isStill.isOn; }
    public boolean hasMenu() { return isOn() && hasMenu.isOn && !isStill(); }
    public boolean hasKeys() { return isOn() && hasKeys.isOn && !isStill(); }

    public boolean hasTrail() { return isOn() && hasTrail.isOn; }
    /** 0 when it is the one of the knife. */
    public int trailColor() {
        if (Reka.mods.mood.solid() > 0.4f && Reka.mods.mood.glow() > 0) return Reka.mods.mood.glowColor();
        return isOfKnife.isOn ? 0 : trail.get() | 0xff000000;
    }

    // ---------- Eliminations

    @Override protected void stop() {
        targets.clear();
        hidden.clear();
        fallen.clear();
    }

    @Override public void attack(Game.Hit hit) {
        if (!breaks.isOn || !hit.isAlive) return;
        for (Target target : targets) {
            if (target.living.id != hit.entity || target.living.isGone()) continue;
            target.hit = Reka.time();
            return;
        }
        Game.Living living = Reka.game.living(hit.entity);
        if (living == null || living.width > 4 || !living.isPlayer && !breaksAll.isOn || hides(hit.entity)) return; // The dragon has its own end
        Target target = new Target(living);
        target.hit = Reka.time();
        targets.add(target);
    }

    @Override public void tick() {
        Game game = Reka.game;
        String now = game.server + '/' + game.world + '/' + game.dimension;
        if (!now.equals(place)) { // Everything stayed in the other world
            stop();
            place = now;
        }
        if (!hidden.isEmpty()) hidden.removeIf(each -> each.isGone() || !each.isDead());
        if (targets.isEmpty()) return;
        double time = Reka.time();
        for (int i = targets.size() - 1; i >= 0; i--) {
            Target target = targets.get(i);
            double since = time - target.hit;
            boolean isGone = target.living.isGone(), isDead = target.living.isDead();
            if (isDead && since < REMEMBERS || isGone && since < VANISHES && !game.isDead) fall(target.living, time);
            if (isDead || isGone || since > REMEMBERS) targets.remove(i);
        }
    }

    private void fall(Game.Living living, double time) {
        if (!breaks.isOn) return;
        Body body = living.body();
        if (body == null) return;
        Shards shards = new Shards(body, time);
        if (shards.isEmpty()) return;
        if (fallen.size() >= 6) fallen.remove(0);
        fallen.add(shards);
        if (!living.isGone()) hidden.add(living);
    }

    /** The light took its place. */
    public boolean hides(int entity) {
        for (int i = 0; i < hidden.size(); i++) if (hidden.get(i).id == entity) return true;
        return false;
    }

    /** The painter is placed at the feet of each body. */
    public void drawFallen(Function<Body, Painter> painters) {
        if (fallen.isEmpty()) return;
        double now = Reka.time();
        fallen.removeIf(each -> now - each.start > Shards.TIME);
        for (Shards each : fallen) each.draw(painters.apply(each.body), (float) (now - each.start), light.get() | 0xff000000, Reka.game.eyeX, Reka.game.eyeZ);
    }
}
