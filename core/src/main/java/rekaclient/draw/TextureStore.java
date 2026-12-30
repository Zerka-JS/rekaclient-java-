package rekaclient.draw;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import rekaclient.cosmetics.Texture;

/** The pictures that the graphics card has. The ones that nobody looks at any more leave it after a while: there are hundreds of them. */
public abstract class TextureStore<T> {
    private static final double KEPT = 30; // Seconds

    private static final class Sent<T> {
        final Texture texture;
        final T handle;
        double lastUse;

        Sent(Texture texture, T handle) {
            this.texture = texture;
            this.handle = handle;
        }
    }

    private final List<Sent<T>> all = new ArrayList<>();
    private double now;

    /** Makes room for the picture and sends it. */
    protected abstract T create(Texture texture);
    /** Sends it again: the size is the same. */
    protected abstract void update(T handle, Texture texture);
    protected abstract void free(T handle);

    @SuppressWarnings("unchecked")
    public T get(Texture texture) {
        Sent<T> sent = (Sent<T>) texture.handle;
        if (sent == null) {
            sent = new Sent<>(texture, create(texture));
            texture.handle = sent;
            all.add(sent);
        } else if (texture.sentVersion != texture.version()) {
            update(sent.handle, texture);
        }
        texture.sentVersion = texture.version();
        sent.lastUse = now;
        return sent.handle;
    }

    /** Before each picture. */
    public void begin(double time) {
        now = time;
        for (Iterator<Sent<T>> each = all.iterator(); each.hasNext(); ) {
            Sent<T> sent = each.next();
            if (now - sent.lastUse < KEPT) continue;
            sent.texture.handle = null;
            free(sent.handle);
            each.remove();
        }
    }

    public int count() { return all.size(); }
}
