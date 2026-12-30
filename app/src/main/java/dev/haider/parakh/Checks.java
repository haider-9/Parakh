package dev.haider.parakh;

import java.util.Locale;

public final class Checks {
    private Checks() {}

    public static int cell(float x, float y, int width, int height, int columns, int rows) {
        if (width <= 0 || height <= 0 || x < 0 || y < 0 || x >= width || y >= height) return -1;
        return (int)(y * rows / height) * columns + (int)(x * columns / width);
    }

    public static String buttons(boolean up, boolean down) {
        if (up && down) return "";
        if (!up && !down) return "Neither volume key responded";
        return up ? "Volume down didn’t respond" : "Volume up didn’t respond";
    }

    public static String buildWarning(String tags, String type) {
        if (tags != null && tags.toLowerCase(Locale.ROOT).contains("test-keys"))
            return "Test signing keys detected";
        if ("eng".equals(type) || "userdebug".equals(type)) return "Development build";
        if (!"user".equals(type) || tags == null || !tags.contains("release-keys"))
            return "Unrecognized build information";
        return "";
    }

    public static String batteryWarning(int health) {
        // Android BatteryManager.BATTERY_HEALTH_* constants.
        switch (health) {
            case 2: return "";
            case 3: return "Overheating";
            case 4: return "Battery reported dead";
            case 5: return "Overvoltage";
            case 6: return "Battery fault";
            case 7: return "Battery too cold";
            default: return "Battery condition unavailable";
        }
    }

    public static int percent(int level, int scale) {
        return level < 0 || scale <= 0 || level > scale ? -1 : Math.round(level * 100f / scale);
    }
}
