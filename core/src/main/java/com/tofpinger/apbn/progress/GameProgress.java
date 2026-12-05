package com.tofpinger.apbn.progress;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/** Lưu điểm tiếp tục, các phần đã mở và đã hoàn thành, độc lập với vòng đời của Screen. */
public final class GameProgress {
    private static final int SAVE_VERSION = 3;
    private final Preferences preferences;

    public GameProgress() {
        preferences = Gdx.app.getPreferences("apbn-progress");
        migrateSave();
    }

    public boolean hasSave() {
        return preferences.getBoolean("has-save", false);
    }

    public Chapter currentChapter() {
        Chapter chapter = Chapter.fromId(preferences.getString("chapter", Chapter.firstAvailable().id));
        return isUnlocked(chapter) ? chapter : Chapter.firstAvailable();
    }

    public boolean isCompleted(Chapter chapter) {
        return preferences.getBoolean("completed." + chapter.id, false);
    }

    // Phần đầu luôn mở; các phần sau cần hoàn thành phần trước hoặc đã được lưu là từng tới.
    public boolean isUnlocked(Chapter chapter) {
        Chapter previous = null;
        for (Chapter candidate : Chapter.values()) {
            if (!candidate.available) continue;
            if (candidate == chapter) {
                return previous == null || isCompleted(previous) || isCompleted(chapter)
                    || preferences.getBoolean("unlocked." + chapter.id, false);
            }
            previous = candidate;
        }
        return false;
    }

    // Ghi ngay khi vào màn để đóng cửa sổ đột ngột cũng không mất phần đang chơi.
    public void start(Chapter chapter) {
        requireUnlocked(chapter);
        preferences.putBoolean("has-save", true);
        preferences.putString("chapter", chapter.id);
        preferences.putBoolean("unlocked." + chapter.id, true);
        preferences.flush();
    }

    // Lưu thắng, mở phần kế và dời điểm tiếp tục trong cùng một lần ghi trước khi đổi Screen.
    public Chapter complete(Chapter chapter) {
        requireUnlocked(chapter);
        Chapter next = chapter.nextAvailable();
        preferences.putBoolean("has-save", true);
        preferences.putBoolean("unlocked." + chapter.id, true);
        preferences.putBoolean("completed." + chapter.id, true);
        if (next != null) preferences.putBoolean("unlocked." + next.id, true);
        preferences.putString("chapter", next == null ? chapter.id : next.id);
        preferences.flush();
        return next;
    }

    private void requireUnlocked(Chapter chapter) {
        if (!isUnlocked(chapter)) throw new IllegalArgumentException("Chapter is locked: " + chapter.id);
    }

    // Bản lưu cũ cho chọn tự do: giữ những phần đã tới, kể cả khi quay lại chơi phần trước.
    private void migrateSave() {
        if (preferences.getInteger("version", 0) >= SAVE_VERSION) return;
        Chapter saved = Chapter.fromId(preferences.getString("chapter", Chapter.firstAvailable().id));
        if (hasSave()) unlockThrough(saved);
        for (Chapter chapter : Chapter.values()) {
            if (preferences.getBoolean("unlocked." + chapter.id, false)) unlockThrough(chapter);
        }
        for (Chapter chapter : Chapter.values()) {
            if (!isCompleted(chapter)) continue;
            unlockThrough(chapter);
            Chapter next = chapter.nextAvailable();
            if (next != null) preferences.putBoolean("unlocked." + next.id, true);
        }
        if (hasSave() && isCompleted(saved) && saved.nextAvailable() != null) {
            preferences.putString("chapter", saved.nextAvailable().id);
        }
        preferences.putInteger("version", SAVE_VERSION);
        preferences.flush();
    }

    private void unlockThrough(Chapter reached) {
        for (Chapter chapter : Chapter.values()) {
            if (chapter.ordinal() > reached.ordinal()) break;
            if (chapter.available) preferences.putBoolean("unlocked." + chapter.id, true);
        }
    }
}
