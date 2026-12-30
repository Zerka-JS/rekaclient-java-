package rekaclient.cosmetics;

/** base + amplitude × sin(speed × time + phase) + rate × (time, which starts again at the end of each period). In degrees and in seconds. */
public final class Wave {
    public final float base, amplitude, speed, phase, rate, period, offset;

    public Wave(float base, float amplitude, float speed, float phase, float rate, float period, float offset) {
        this.base = base;
        this.amplitude = amplitude;
        this.speed = speed;
        this.phase = phase;
        this.rate = rate;
        this.period = period;
        this.offset = offset;
    }

    /** In double: the time can be large, and the movement must stay smooth. */
    public float at(double time) {
        double value = base + amplitude * Math.sin(Math.toRadians(speed * time + phase));
        if (rate != 0) value += rate * (period > 0 ? (time + offset) % period : time % turnLength());
        return (float) value;
    }

    /** Without a period, the rate is a turn that never stops: the angle can start again after some whole turns. */
    private double turnLength() { return 360000 / Math.abs(rate); }
}
