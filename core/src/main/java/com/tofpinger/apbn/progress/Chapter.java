package com.tofpinger.apbn.progress;

/** Thứ tự cốt truyện và mã lưu ổn định; chỉ mở các chương đã có Screen. */
public enum Chapter {
    ROOM("room", "I. Căn phòng tối", "Căn phòng tối", "Chuột trái: chọn / kéo thả / tiếp lời\nEsc / P: tạm dừng    ·    R: chơi lại cảnh", true),
    DANCING_LINE("dancing-line", "II. Con đường bất tận", "Con đường bất tận",
        "Phím cách / mũi tên lên / chuột trái: bắt đầu và đổi hướng\nR: chơi lại    ·    Esc / P: tạm dừng", true),
    HORIZON("horizon", "III. Bên kia chân trời", "Bên kia chân trời", "Chuột trái: chọn / kéo thả / tiếp lời\nEsc / P: tạm dừng    ·    R: chơi lại cảnh", true),
    SPACE_TOUHOU("space-touhou", "IV. Tận cùng vũ trụ", "Tận cùng vũ trụ",
        "WASD / phím mũi tên: di chuyển\nPhím cách / chuột trái: bắn    ·    Shift: tăng tốc\nR: chơi lại    ·    Esc / P: tạm dừng", true),
    EPILOGUE("epilogue", "V. Kết thúc?", "Kết thúc?", "Chuột trái: chọn / kéo thả / tiếp lời\nEsc / P: tạm dừng    ·    R: chơi lại cảnh", true);

    public final String id;
    public final String title;
    public final String gameName;
    public final String controls;
    public final boolean available;

    Chapter(String id, String title, String gameName, String controls, boolean available) {
        this.id = id;
        this.title = title;
        this.gameName = gameName;
        this.controls = controls;
        this.available = available;
    }

    public static Chapter fromId(String id) {
        for (Chapter chapter : values()) {
            if (chapter.id.equals(id)) return chapter;
        }
        return firstAvailable();
    }

    // Bỏ qua phần chưa có Screen; khi bổ sung cảnh truyện, giữ đúng thứ tự ở trên.
    public static Chapter firstAvailable() {
        for (Chapter chapter : values()) {
            if (chapter.available) return chapter;
        }
        throw new IllegalStateException("No chapter is available.");
    }

    public Chapter nextAvailable() {
        Chapter[] chapters = values();
        for (int i = ordinal() + 1; i < chapters.length; i++) {
            if (chapters[i].available) return chapters[i];
        }
        return null;
    }
}
