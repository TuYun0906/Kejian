package cn.kejian;

public final class Stopwatch extends FloatingCountdown {
    @Override protected boolean isStopwatch() {
        return true;
    }

    static String format(long millis) {
        long seconds = millis / 1000;
        int fraction = (int) (millis % 1000);
        StringBuilder text = new StringBuilder(12);
        if (seconds >= 3600) appendPair(text, seconds / 3600).append(':');
        appendPair(text, seconds / 60 % 60).append(':');
        appendPair(text, seconds % 60).append('.');
        if (fraction < 100) text.append('0');
        if (fraction < 10) text.append('0');
        return text.append(fraction).toString();
    }

    private static StringBuilder appendPair(StringBuilder text, long value) {
        if (value < 10) text.append('0');
        return text.append(value);
    }
}
