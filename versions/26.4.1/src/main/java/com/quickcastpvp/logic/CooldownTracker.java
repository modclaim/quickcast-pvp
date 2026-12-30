package com.quickcastpvp.logic;

public class CooldownTracker {
    public static final int DEFAULT_MISS_COOLDOWN_MS = 50;

    private long nextAllowedTimeNs = 0L;
    private boolean active = false;

    public synchronized boolean canAct() {
        return canAct(System.nanoTime());
    }

    public synchronized boolean canAct(long nowNs) {
        return !active || nowNs - nextAllowedTimeNs >= 0;
    }

    public synchronized void triggerSuccess(int cooldownMs) {
        triggerSuccess(System.nanoTime(), cooldownMs);
    }

    public synchronized void triggerSuccess(long nowNs, int cooldownMs) {
        long durationNs = Math.max(0, cooldownMs) * 1_000_000L;
        this.nextAllowedTimeNs = nowNs + durationNs;
        this.active = durationNs > 0;
    }

    public synchronized void triggerMiss() {
        triggerMiss(System.nanoTime(), DEFAULT_MISS_COOLDOWN_MS);
    }

    public synchronized void triggerMiss(long nowNs, int missCooldownMs) {
        long durationNs = Math.max(0, missCooldownMs) * 1_000_000L;
        this.nextAllowedTimeNs = nowNs + durationNs;
        this.active = durationNs > 0;
    }

    public synchronized void reset() {
        this.nextAllowedTimeNs = 0L;
        this.active = false;
    }

    public synchronized long getRemainingTimeMs(long nowNs) {
        if (canAct(nowNs)) {
            return 0L;
        }
        return (nextAllowedTimeNs - nowNs + 999_999L) / 1_000_000L;
    }

    public synchronized long getRemainingTimeMs() {
        return getRemainingTimeMs(System.nanoTime());
    }
}
