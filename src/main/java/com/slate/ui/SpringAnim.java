package com.slate.ui;

import com.slate.core.SlateClient;

public class SpringAnim {
    public float value;
    public float velocity;
    public float target;

    public SpringAnim(float initial) {
        this.value = initial;
        this.target = initial;
        this.velocity = 0.0F;
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public void snap(float v) {
        this.value = v;
        this.target = v;
        this.velocity = 0.0F;
    }

    /**
     * Critically damped spring (zeta = 1.0, zero bounce, 100% interruptible).
     * responseSec: 0.26f for open, 0.18f for close, 0.22f for drawers.
     */
    public float update(float dt, float responseSec) {
        int mode = SlateClient.get().animationSpeedMode;
        if (mode == 2) { // Instant
            snap(target);
            return value;
        }
        float speedScale = (mode == 0) ? 0.72F : 1.0F; // Snappy vs Smooth
        float r = Math.max(0.04F, responseSec * speedScale);
        float omega = 6.2831853F / r; // 2 * PI / response

        // Sub-step for rock-solid stability even on frame spikes
        float clampedDt = Math.min(0.05F, Math.max(0.0001F, dt));
        float f = 1.0F + 2.0F * clampedDt * omega;
        float oo = omega * omega;
        float hoo = clampedDt * oo;
        float hhoo = clampedDt * hoo;
        float detInv = 1.0F / (f + hhoo);

        float detX = f * value + clampedDt * velocity + hhoo * target;
        float detV = velocity + hoo * (target - value);

        value = detX * detInv;
        velocity = detV * detInv;

        if (Math.abs(target - value) < 0.0008F && Math.abs(velocity) < 0.0008F) {
            value = target;
            velocity = 0.0F;
        }
        return value;
    }

    public static float approach(float current, float target, float speed, float dt) {
        if (SlateClient.get().animationSpeedMode == 2) return target;
        float factor = 1.0F - (float) Math.exp(-speed * Math.min(0.05F, Math.max(0.0001F, dt)));
        float next = current + (target - current) * factor;
        return (Math.abs(target - next) < 0.001F) ? target : next;
    }
}
