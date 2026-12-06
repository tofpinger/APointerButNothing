package com.tofpinger.apbn.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.math.MathUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lưu offset, màn hình và chế độ xem trước chương. Âm lượng do GameAudio quản lý.
 * Chỉ lưu cấu hình màn hình sau khi backend áp dụng thành công.
 */
public final class GameSettings {
    public record Resolution(int width, int height) {
        public boolean isWidescreen() { return width > 0 && height > 0 && width * 9 == height * 16; }
        @Override public String toString() { return width + " x " + height; }
    }

    private final Preferences preferences;
    private final int desktopWidth, desktopHeight;
    private boolean fullscreen, spoiler;
    private int offsetMs;
    private Resolution resolution;

    public GameSettings(Preferences preferences) {
        this.preferences = preferences;
        Graphics.DisplayMode desktop = Gdx.graphics.getDisplayMode();
        desktopWidth = desktop.width;
        desktopHeight = desktop.height;
        fullscreen = preferences.getBoolean("fullscreen", true);
        spoiler = preferences.getBoolean("spoiler", false);
        resolution = new Resolution(preferences.getInteger("width", 1280), preferences.getInteger("height", 720));
        if (!resolution.isWidescreen()) resolution = new Resolution(1280, 720);
        // Chuyển thiết lập cũ theo từng bài sang một giá trị chung, rồi bỏ các khóa không còn dùng.
        int previous = preferences.getInteger("offset.DANCING_LINE", 0);
        if (previous == 0) previous = preferences.getInteger("offset.TOUHOU", 0);
        int savedOffset = preferences.getInteger("music-offset-ms", previous);
        setOffsetMs(savedOffset);
        boolean legacy = preferences.contains("offset.DANCING_LINE") || preferences.contains("offset.TOUHOU");
        preferences.remove("offset.DANCING_LINE");
        preferences.remove("offset.TOUHOU");
        if (legacy || !preferences.contains("music-offset-ms") || savedOffset != offsetMs) saveOffset();
    }

    public boolean isFullscreen() { return fullscreen; }
    public boolean isSpoilerEnabled() { return spoiler; }
    public Resolution getResolution() { return resolution; }

    public void setSpoilerEnabled(boolean value) {
        spoiler = value;
        preferences.putBoolean("spoiler", value).flush();
    }

    /** Dương = nhạc muộn hơn, âm = nhạc sớm hơn. Cùng một giá trị cho cả hai màn nhạc. */
    public int getOffsetMs() {
        return offsetMs;
    }

    /** Cập nhật trực tiếp khi kéo, làm tròn theo 10 ms trong khoảng -1 đến +1 giây. */
    public void setOffsetMs(int value) {
        offsetMs = Math.round(MathUtils.clamp(value, -1000, 1000) / 10f) * 10;
    }

    public void saveOffset() {
        preferences.putInteger("music-offset-ms", offsetMs).flush();
    }

    // Chỉ đưa ra các độ phân giải 16:9 mà màn hình hiện tại dùng được.
    public List<Resolution> resolutions(boolean full) {
        List<Resolution> choices = new ArrayList<>();
        if (full) {
            for (Graphics.DisplayMode mode : Gdx.graphics.getDisplayModes()) {
                Resolution option = new Resolution(mode.width, mode.height);
                if (option.isWidescreen() && mode.width >= 960 && !choices.contains(option)) choices.add(option);
            }
        } else {
            for (int width : new int[]{960, 1280, 1600, 1920, 2560, 3840}) {
                Resolution option = new Resolution(width, width * 9 / 16);
                if (width <= desktopWidth && option.height() <= desktopHeight - 60) choices.add(option);
            }
            if (choices.isEmpty()) choices.add(new Resolution(640, 360));
        }
        choices.sort(Comparator.comparingInt(Resolution::width));
        return choices;
    }

    public Resolution closestResolution(boolean full, Resolution preferred) {
        return resolutions(full).stream().min(Comparator.comparingInt(r -> Math.abs(r.width() - preferred.width())))
                .orElse(preferred);
    }

    public void applyStartupDisplay() {
        if (!Gdx.graphics.supportsDisplayModeChange()) return;
        Resolution preferred = resolution;
        if (!preferences.contains("width") && fullscreen) {
            Graphics.DisplayMode desktop = Gdx.graphics.getDisplayMode();
            preferred = new Resolution(desktop.width, desktop.height);
        }
        applyDisplay(fullscreen, closestResolution(fullscreen, preferred));
    }

    public boolean applyDisplay(boolean full, Resolution requested) {
        if (!requested.isWidescreen() || !Gdx.graphics.supportsDisplayModeChange()) return false;
        boolean applied;
        if (full) {
            Graphics.DisplayMode best = null;
            for (Graphics.DisplayMode mode : Gdx.graphics.getDisplayModes()) {
                if (mode.width == requested.width() && mode.height == requested.height()
                        && (best == null || mode.refreshRate > best.refreshRate)) best = mode;
            }
            applied = best != null && Gdx.graphics.setFullscreenMode(best);
        } else {
            if (!resolutions(false).contains(requested)) return false;
            applied = Gdx.graphics.setWindowedMode(requested.width(), requested.height());
        }
        if (!applied) return false;
        Gdx.graphics.setResizable(false);
        fullscreen = full;
        resolution = requested;
        preferences.putBoolean("fullscreen", full).putInteger("width", requested.width())
                .putInteger("height", requested.height()).flush();
        return true;
    }
}
