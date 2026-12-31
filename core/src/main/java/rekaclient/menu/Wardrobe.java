package rekaclient.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import rekaclient.Reka;
import rekaclient.cosmetics.Catalog;
import rekaclient.cosmetics.Colors;
import rekaclient.cosmetics.Image;
import rekaclient.cosmetics.Item;
import rekaclient.cosmetics.Preview;
import rekaclient.cosmetics.Selection;
import rekaclient.cosmetics.Slot;
import rekaclient.cosmetics.Texture;
import rekaclient.draw.Canvas;
import rekaclient.game.Key;
import rekaclient.mods.ClickGui;

/** The page of the cosmetics: the same ones as in the launcher of the Bedrock version. */
final class Wardrobe {
    static final String SEARCH = "cosmetics";
    private static final int THUMBNAIL = 160;

    private final Ui ui;
    String search = "";
    private Slot slot = Slot.KNIFE;
    private final Ui.Scroll scroll = new Ui.Scroll();
    private final Random random = new Random();

    Wardrobe(Ui ui) { this.ui = ui; }

    private static Selection chosen() { return Reka.cosmetics; }
    private ClickGui colors() { return Reka.mods.menu; }

    // ---------- Pictures, painted by another thread

    /** The last one asked for is painted first: it is the one that the player sees. */
    private static final class Work implements Comparable<Work> {
        private static final AtomicLong COUNT = new AtomicLong();
        private final long order = -COUNT.incrementAndGet();
        private final Runnable work;

        Work(Runnable work) { this.work = work; }
        @Override public int compareTo(Work other) { return Long.compare(order, other.order); }
    }

    private static final BlockingQueue<Work> QUEUE = new PriorityBlockingQueue<>();
    private static Thread painter;

    private static void paint(Runnable work) {
        if (painter == null) {
            painter = new Thread(() -> {
                while (true) {
                    try {
                        QUEUE.take().work.run();
                    } catch (InterruptedException e) {
                        return;
                    } catch (RuntimeException e) {
                        System.err.println("[RekaClient] Cannot paint a cosmetic: " + e);
                    }
                }
            }, "RekaClient painter");
            painter.setDaemon(true);
            painter.setPriority(Thread.MIN_PRIORITY);
            painter.start();
        }
        QUEUE.add(new Work(work));
    }

    /** One picture that is ready, or not yet. */
    private static final class Picture {
        final AtomicReference<Image> next = new AtomicReference<>();
        Texture texture;
        volatile boolean isBusy;
        double asked = -1;

        /** Null until there is one. */
        Texture get() {
            Image image = next.getAndSet(null);
            if (image != null) {
                if (texture != null && texture.image().width == image.width && texture.image().height == image.height) texture.change(image);
                else texture = new Texture(image, true);
            }
            return texture;
        }
    }

    private final Map<String, Picture> thumbnails = new HashMap<>();
    private final Picture player = new Picture(), hand = new Picture();
    private float yaw = 25, grabbed;
    private double handStart;

    private Texture thumbnail(Item item) {
        // A finish is shown on the knife that is chosen, and a knife with the finish that is chosen
        Item other = item.slot == Slot.KNIFE ? chosen().get(Slot.FINISH) : item.slot == Slot.FINISH ? chosen().get(Slot.KNIFE) : null;
        String key = item.slot + "/" + item.id + (other == null ? "" : "/" + other.id) + (Catalog.isOwnCape(item) ? "/" + Catalog.ownCapeVersion() : "");
        Picture picture = thumbnails.get(key);
        if (picture == null) {
            Picture next = new Picture();
            thumbnails.put(key, picture = next);
            Selection selection = chosen().copy();
            paint(() -> next.next.set(Preview.item(item, selection, THUMBNAIL)));
        }
        return picture.get();
    }

    /** At most this many times per second, and never two at once. */
    private void ask(Picture picture, java.util.function.Supplier<Image> work) {
        if (picture.isBusy || ui.time - picture.asked < 1 / 30.0) return;
        picture.asked = ui.time;
        picture.isBusy = true;
        paint(() -> {
            try {
                picture.next.set(work.get());
            } finally {
                picture.isBusy = false;
            }
        });
    }

    // ---------- The page

    void draw(float x, float y, float width, float height) {
        float u = ui.u, side = 290 * u, room = width - side - 24 * u;
        slots(x, y, room);
        grid(x, y + 112 * u, room, height - 112 * u);
        preview(x + room + 24 * u, y, side, height - 26 * u);
    }

    private void slots(float x, float y, float width) {
        Canvas canvas = ui.canvas;
        float u = ui.u, gap = 8 * u, high = 42 * u, left = x, spare = 0;
        Slot[] slots = Slot.values();
        for (int i = 0; i < slots.length; i++) {
            if (i % 5 == 0) { // Five in a row, wider when their name is longer
                left = x;
                spare = width - 4 * gap;
                for (int j = i; j < Math.min(slots.length, i + 5); j++) spare -= Canvas.textWidth(Catalog.name(slots[j], colors().isFrench()), 17 * u, true);
            }
            String name = Catalog.name(slots[i], colors().isFrench());
            float wide = Math.max(60 * u, Canvas.textWidth(name, 17 * u, true) + spare / 5), top = y + i / 5 * (high + gap), light = ui.light(slots[i], slot == slots[i] && search.isEmpty()), over = ui.light(slots[i].id, ui.hovers(left, top, wide, high));
            canvas.round(left, top, wide, high, high / 2, Colors.mix(Colors.mix(colors().chip.get(), colors().control.get(), over), colors().primary.get(), light));
            canvas.text(name, left + wide / 2, top + high / 2, Canvas.fit(name, wide - 30 * u, 17 * u, true), true, Colors.mix(colors().cardText.get(), colors().text.get(), Math.max(light, over)), Canvas.CENTER);
            if (chosen().get(slots[i]) != null) canvas.circle(left + wide - 13 * u, top + 12 * u, 4 * u, light > 0.5f ? colors().knob.get() : colors().primary.get());
            if (ui.clicks(left, top, wide, high)) {
                slot = slots[i];
                search = "";
                scroll.reset();
            }
            left += wide + gap;
        }
    }

    private List<Item> found() {
        String text = search.trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) return Catalog.items(slot);
        List<Item> found = new ArrayList<>();
        for (Slot each : Slot.values()) for (Item item : Catalog.items(each))
            if (item.english.toLowerCase(Locale.ROOT).contains(text) || item.french.toLowerCase(Locale.ROOT).contains(text)) found.add(item);
        return found;
    }

    private void grid(float x, float y, float width, float height) {
        float u = ui.u, gap = 12 * u, wide = (width - 3 * gap - 14 * u) / 4, high = wide + 34 * u;
        List<Item> found = found();
        boolean hasNone = search.trim().isEmpty();
        float at = ui.beginScroll(scroll, x, y, width, height);
        if (hasNone) card(null, x, at, wide, high);
        for (int i = 0; i < found.size(); i++) {
            int place = hasNone ? i + 1 : i;
            card(found.get(i), x + place % 4 * (wide + gap), at + place / 4 * (high + gap), wide, high);
        }
        if (found.isEmpty()) ui.canvas.text(ui.write("Nothing found"), x + width / 2, y + 80 * u, 20 * u, false, colors().subtext.get(), Canvas.CENTER);
        ui.endScroll(scroll, (found.size() + (hasNone ? 1 : 0) + 3) / 4 * (high + gap) + 14 * u, x + width - 6 * u, y);
    }

    private void card(Item item, float x, float y, float width, float height) {
        Canvas canvas = ui.canvas;
        if (!canvas.isVisible(x, y, width, height)) return;
        float u = ui.u;
        Slot place = item == null ? slot : item.slot;
        boolean isChosen = chosen().get(place) == item;
        float light = ui.light(item == null ? place + " none" : item, ui.hovers(x, y, width, height)), on = ui.light(item == null ? place + " none on" : item.slot + item.id, isChosen);
        if (light > 0.01f) canvas.glow(x, y + 4 * u, width, height, 14 * u, 16 * u, Colors.fade(0xff000000, 0.45f * light));
        canvas.round(x, y, width, height, 14 * u, Colors.mix(colors().cardTop.get(), colors().cardIcon.get(), 0.6f * light));
        canvas.round(x, y, width, height, 14 * u, Colors.fade(colors().primary.get(), 0.16f * on));
        canvas.border(x, y, width, height, 14 * u, Math.max(1, (1.5f + 1.2f * on) * u), Colors.fade(Colors.mix(colors().cardIcon.get(), colors().primary.get(), on), 0.55f + 0.45f * Math.max(light, on)));
        float size = width - 20 * u;
        if (item != null) {
            Texture texture = thumbnail(item);
            if (texture != null) canvas.image(texture, x + 10 * u, y + 8 * u, size, size);
            else canvas.circle(x + width / 2, y + 8 * u + size / 2, 5 * u * (1 + 0.4f * (float) Math.sin(ui.time * 6)), colors().inactive.get());
        } else {
            canvas.icon("stop", x + width * 0.36f, y + height * 0.24f, width * 0.28f, colors().inactive.get());
        }
        String name = item == null ? ui.write(place == Slot.FINISH ? "Like the sword" : "None") : item.name(colors().isFrench());
        canvas.text(name, x + width / 2, y + height - 22 * u, Canvas.fit(name, width - 18 * u, 16 * u, true), true, Colors.mix(colors().cardText.get(), colors().text.get(), Math.max(light, on)), Canvas.CENTER);
        if (!ui.clicks(x, y, width, height)) return;
        if (item != null && !isChosen && Catalog.isOwnCape(item) && !Catalog.hasOwnCape()) {
            Reka.notify("Choose the picture of your cape in the launcher");
            return;
        }
        chosen().set(place, isChosen ? null : item);
        if (item != null && place == Slot.FINISH && chosen().get(Slot.KNIFE) == null) chosen().set(Slot.KNIFE, Catalog.items(Slot.KNIFE).get(0));
        if (place.isInHand()) handStart = ui.time;
        Reka.save();
    }

    private void preview(float x, float y, float width, float height) {
        Canvas canvas = ui.canvas;
        float u = ui.u;
        search = ui.field(SEARCH, search, ui.write("Search..."), x, y, width, 42 * u, 17 * u, "search");
        y += 54 * u;
        height -= 54 * u;

        boolean hasKnife = chosen().get(Slot.KNIFE) != null;
        float buttons = hasKnife ? 290 * u : 106 * u, top = y, handHeight = 0;
        if (hasKnife) { // As the player sees it
            handHeight = Math.round(width * 0.62f);
            canvas.round(x, y, width, handHeight, 18 * u, colors().cardTop.get());
            Selection selection = chosen().copy();
            double at = ui.time - handStart;
            int pixelsX = 360, pixelsY = 224;
            ask(hand, () -> Preview.firstPerson(selection, pixelsX, pixelsY, at));
            Texture texture = hand.get();
            if (texture != null) canvas.image(texture, x, y, width, handHeight);
            canvas.border(x, y, width, handHeight, 18 * u, 2 * u, colors().control.get());
            handHeight += 12 * u;
        }
        top += handHeight;
        float room = height - buttons - handHeight;
        canvas.round(x, top, width, room, 18 * u, colors().cardTop.get());
        if (ui.clicks(Ui.LEFT, x, top, width, room)) {
            ui.drag(player);
            grabbed = ui.mouseX;
        }
        if (ui.isDragging(player)) {
            yaw -= (ui.mouseX - grabbed) * 0.6f / u;
            grabbed = ui.mouseX;
        } else {
            yaw += 22 * ui.step;
        }
        Selection selection = chosen().copy();
        float seen = yaw;
        double now = ui.time;
        int pixelsX = 300, pixelsY = Math.max(100, Math.round(300 * room / width));
        ask(player, () -> Preview.player(selection, pixelsX, pixelsY, seen, now));
        Texture texture = player.get();
        if (texture != null) { // Until the next picture, the last one can have another height
            float high = width * texture.image().height / texture.image().width;
            canvas.clip(x, top, width, room);
            canvas.image(texture, x, top + (room - high) / 2, width, high);
            canvas.unclip();
        }

        float at = y + height - buttons + 12 * u, half = (width - 10 * u) / 2, line = 42 * u, step = 46 * u;
        if (ui.button("surprise", ui.write("Surprise me"), x, at, half, line, colors().primary.get(), colors().text.get())) {
            chosen().chooseRandomly(random);
            handStart = ui.time;
            Reka.save();
        }
        if (ui.button("take off", ui.write("Take all off"), x + half + 10 * u, at, half, line)) {
            chosen().clear();
            Reka.save();
        }
        at += step;
        if (hasKnife) {
            if (ui.button("hold", ui.write(chosen().holdsLikeCs ? "Held like in CS2" : "Held like a sword"), x, at, width, line)) {
                chosen().holdsLikeCs = !chosen().holdsLikeCs;
                handStart = ui.time;
                Reka.save();
            }
            at += step;
            if (ui.button("fov less", "-", x, at, line, line)) changeFov(-5);
            if (ui.button("fov more", "+", x + width - line, at, line, line)) changeFov(5);
            String fov = Words.of("Hand FOV: {}", chosen().handFov);
            canvas.text(fov, x + width / 2, at + line / 2, Canvas.fit(fov, width - 2 * line - 20 * u, 17 * u, true), true, colors().text.get(), Canvas.CENTER);
            at += step;
            if (ui.button("size less", "-", x, at, line, line)) changeSize(-5);
            if (ui.button("size more", "+", x + width - line, at, line, line)) changeSize(5);
            String size = Words.of("Size of the knife: {} %", chosen().knifeSize);
            canvas.text(size, x + width / 2, at + line / 2, Canvas.fit(size, width - 2 * line - 20 * u, 17 * u, true), true, colors().text.get(), Canvas.CENTER);
            at += step;
        }
        String[] names = {"Look at the knife by sneaking", "On everyone"};
        for (int i = hasKnife ? 0 : 1; i < 2; i++) {
            boolean isOn = i == 0 ? chosen().inspects : chosen().onEveryone;
            String name = i == 0 && chosen().inspectKey != 0 ? Words.of("Look at the knife with {}", Reka.game.label(Key.windows(chosen().inspectKey, Reka.game))) : ui.write(names[i]);
            ui.text(name, x + 4 * u, at + 21 * u, Canvas.fit(name, width - 74 * u, 16 * u, false), false, colors().text.get());
            if (ui.toggle(names[i], isOn, x + width - 56 * u, at + 7 * u, 56 * u, 28 * u)) {
                if (i == 0) chosen().inspects = !isOn;
                else chosen().onEveryone = !isOn;
                Reka.save();
            }
            at += step;
        }
    }

    private void changeFov(int by) {
        chosen().handFov = Math.max(Selection.SMALLEST_HAND_FOV, Math.min(Selection.LARGEST_HAND_FOV, chosen().handFov + by));
        Reka.save();
    }

    private void changeSize(int by) {
        chosen().knifeSize = Math.max(Selection.SMALLEST_KNIFE_SIZE, Math.min(Selection.LARGEST_KNIFE_SIZE, chosen().knifeSize + by));
        Reka.save();
    }
}
