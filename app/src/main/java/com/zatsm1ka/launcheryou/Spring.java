package com.zatsm1ka.launcheryou;

import android.view.Choreographer;

/**
 * A value on a spring. It takes over the speed of the finger and can be caught and sent elsewhere at any moment.
 * The position is computed from the exact formula, so a skipped frame on a slow phone never breaks the movement.
 */
final class Spring implements Choreographer.FrameCallback {
    interface Step { void to(float v); }

    /** Slow motion for the check on an emulator: "setprop log.tag.LauncherSlow VERBOSE". 1 on every phone. */
    static double pace = 1;

    private final Step step;
    private float target, from, speed0;
    private double w, z;
    private long start;
    private double time;
    private boolean running;
    private Runnable end;
    float value;

    /** @param response seconds of one free swing, @param damping 1 without overshoot, less with a bounce */
    Spring(float response, float damping, float value, Step step) {
        this.step = step;
        this.value = value;
        tune(response, damping);
    }

    void tune(float response, float damping) {
        w = 2 * Math.PI / response;
        z = damping;
    }

    boolean running() { return running; }

    /** How fast it moves now, to hand the movement over. */
    float speed() {
        if (!running || start == 0) return 0;
        return (float) ((at(time + .002, from, target, speed0, w, z) - at(time, from, target, speed0, w, z)) / .002);
    }

    float target() { return running ? target : value; }

    void set(float v) {
        stop();
        value = v;
        step.to(v);
    }

    void stop() {
        if (running) Choreographer.getInstance().removeFrameCallback(this);
        running = false;
        end = null;
    }

    void to(float to, float speed) { to(to, speed, null); }

    void to(float to, float speed, Runnable end) {
        stop();
        target = to;
        from = value;
        speed0 = speed;
        this.end = end;
        start = 0;
        running = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void doFrame(long now) {
        if (!running) return;
        if (start == 0) start = now;
        double t = (now - start) / 1e9 / pace;
        time = t;
        value = (float) at(t, from, target, speed0, w, z);
        boolean done = t > .05 && Math.abs(value - target) < .0008 && Math.abs(at(t + .016, from, target, speed0, w, z) - value) < .0004 || t > 3;
        if (done) {
            value = target;
            running = false;
        } else {
            Choreographer.getInstance().postFrameCallback(this);
        }
        step.to(value);
        if (done && end != null) {
            Runnable r = end;
            end = null;
            r.run();
        }
    }

    static double at(double t, double from, double to, double speed, double w, double z) {
        double x = from - to;
        if (z >= .999) return to + (x + (speed + w * x) * t) * Math.exp(-w * t);
        double wd = w * Math.sqrt(1 - z * z);
        return to + Math.exp(-z * w * t) * (x * Math.cos(wd * t) + (speed + z * w * x) / wd * Math.sin(wd * t));
    }
}
