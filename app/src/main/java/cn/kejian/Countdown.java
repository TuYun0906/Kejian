package cn.kejian;

final class Countdown {
    static final int MAX_SECONDS = 24 * 60 * 60;

    private long durationMs;
    private long pausedMs;
    private long deadlineMs;

    void start(int seconds, long now) {
        if (seconds < 1 || seconds > MAX_SECONDS) {
            throw new IllegalArgumentException("Duration outside 1–86400 seconds");
        }
        durationMs = seconds * 1000L;
        reset(now);
    }

    long remaining(long now) {
        return deadlineMs == 0 ? pausedMs : Math.max(0, deadlineMs - now);
    }

    boolean running(long now) {
        return deadlineMs > now;
    }

    void togglePause(long now) {
        long left = remaining(now);
        if (left == 0) return;
        if (running(now)) {
            pausedMs = left;
            deadlineMs = 0;
        } else {
            deadlineMs = now + pausedMs;
        }
    }

    void reset(long now) {
        if (durationMs > 0) deadlineMs = now + durationMs;
        pausedMs = 0;
    }

    void stop() {
        pausedMs = 0;
        deadlineMs = 0;
    }
}

