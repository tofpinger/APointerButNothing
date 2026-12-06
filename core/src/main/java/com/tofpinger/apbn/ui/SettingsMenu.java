package com.tofpinger.apbn.ui;

import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Bus;
import com.tofpinger.apbn.settings.GameSettings.Resolution;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Một trang cài đặt gồm Âm thanh, Màn hình và Nội dung. Mở khóa/xóa tiến trình chỉ có ở menu chính. */
public final class SettingsMenu {
    private final APointerButNothing game;
    private final MenuView menu;
    private boolean draftFullscreen;
    private Resolution draftResolution;

    public SettingsMenu(APointerButNothing game, MenuView menu) {
        this.game = game;
        this.menu = menu;
    }

    public void show(Runnable back, boolean fromMainMenu) {
        draftFullscreen = game.settings.isFullscreen();
        draftResolution = game.settings.getResolution();
        List<MenuItem> items = new ArrayList<>();
        items.add(MenuItem.heading("Âm thanh"));
        items.add(MenuItem.slider("Nhạc nền", () -> game.audio.getLevel(Bus.MUSIC),
                value -> game.audio.setLevel(Bus.MUSIC, (float)value), game.audio::saveSettings));
        items.add(MenuItem.slider("Hiệu ứng âm thanh", () -> game.audio.getLevel(Bus.EFFECTS), value -> {
            game.audio.setLevel(Bus.EFFECTS, (float)value);
            game.audio.setLevel(Bus.AMBIENCE, (float)value);
        }, game.audio::saveSettings));
        items.add(MenuItem.slider("Độ lệch nhạc", new MenuSlider(-1000, 1000, 10, 10, 0,
            () -> game.settings.getOffsetMs(), value -> game.settings.setOffsetMs((int)Math.round(value)),
            game.settings::saveOffset, value -> String.format(Locale.forLanguageTag("vi-VN"),
                "%s%.2f s", value > 0 ? "+" : "", value / 1000.0))));
        items.add(MenuItem.heading("Màn hình"));
        items.add(MenuItem.setting("Chế độ hiển thị", () -> draftFullscreen ? "Toàn màn hình" : "Cửa sổ", direction -> {
            draftFullscreen = !draftFullscreen;
            draftResolution = game.settings.closestResolution(draftFullscreen, draftResolution);
            menu.setStatus("");
        }));
        items.add(MenuItem.setting("Độ phân giải", () -> draftResolution.toString(), this::changeResolution));

        boolean canViewCredits = game.progress.canViewCredits();
        if (fromMainMenu || canViewCredits) items.add(MenuItem.heading("Nội dung"));
        if (fromMainMenu) {
            items.add(MenuItem.setting("Mở khóa mọi chương", () -> game.settings.isSpoilerEnabled() ? "Bật" : "Tắt",
                    direction -> game.settings.setSpoilerEnabled(!game.settings.isSpoilerEnabled())));
        }
        if (canViewCredits) items.add(new MenuItem("Credit", () -> game.openCredits(null)));
        if (fromMainMenu) items.add(new MenuItem("Xóa tiến trình", () -> confirmResetProgress(back)));
        menu.showSettings(back, new MenuItem("Áp dụng màn hình", this::applyDisplay), items.toArray(MenuItem[]::new));
    }

    private void confirmResetProgress(Runnable back) {
        Runnable cancel = () -> show(back, true);
        menu.show("Xóa toàn bộ tiến trình?",
            "Bạn có muốn chơi lại từ đầu?\nCác chương đã mở và tiến trình đã lưu sẽ bị xóa.",
            false, cancel,
            new MenuItem("Quay lại", cancel),
            new MenuItem("Xóa tiến trình", () -> {
                game.progress.reset();
                game.openMainMenu();
            }));
    }

    private void applyDisplay() {
        boolean applied = game.settings.applyDisplay(draftFullscreen, draftResolution);
        menu.setStatus(applied ? "Đã lưu thiết lập màn hình." : "Không thể dùng chế độ hiển thị này.");
    }

    private void changeResolution(int direction) {
        List<Resolution> choices = game.settings.resolutions(draftFullscreen);
        if (choices.isEmpty()) return;
        int current = choices.indexOf(draftResolution);
        draftResolution = choices.get(Math.floorMod(current + direction, choices.size()));
        menu.setStatus("");
    }

}
