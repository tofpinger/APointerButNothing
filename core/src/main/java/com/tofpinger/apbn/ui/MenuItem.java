package com.tofpinger.apbn.ui;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Nội dung menu: nút, tiêu đề nhóm, lựa chọn và thanh trượt. Chương đã chơi có thể có ghi chú bên dưới. */
public record MenuItem(String text, Runnable action, boolean enabled, boolean heading,
                       String hint, Supplier<String> value, IntConsumer adjustment, MenuSlider slider) {
    public MenuItem(String text, Runnable action) {
        this(text, action, true);
    }

    public MenuItem(String text, Runnable action, boolean enabled) {
        this(text, action, enabled, false, "", null, null, null);
    }

    public MenuItem(String text, String hint, Runnable action) {
        this(text, action, true, false, hint, null, null, null);
    }

    public static MenuItem heading(String text) {
        return new MenuItem(text, null, false, true, "", null, null, null);
    }

    public static MenuItem setting(String text, Supplier<String> value, IntConsumer adjustment) {
        return new MenuItem(text, null, true, false, "", value, adjustment, null);
    }

    public static MenuItem slider(String text, DoubleSupplier level, DoubleConsumer change, Runnable onCommit) {
        return slider(text, new MenuSlider(0, 1, 0.01, 0.05, 0, level, change, onCommit,
            value -> Math.round(value * 100) + "%"));
    }

    public static MenuItem slider(String text, MenuSlider slider) {
        return new MenuItem(text, null, true, false, "", null, null, slider);
    }
}
