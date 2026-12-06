package com.tofpinger.apbn.ui;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;

/** Quy đổi vị trí kéo 0..1 sang giá trị có giới hạn và bước chỉnh riêng.
 * origin là điểm bắt đầu của phần thanh sáng; lưu vào đĩa khi thả chuột hoặc chỉnh bằng phím.
 */
public record MenuSlider(double minimum, double maximum, double step, double keyboardStep, double origin,
                         DoubleSupplier value, DoubleConsumer change, Runnable onCommit,
                         DoubleFunction<String> format) {
    public double level() {
        return clamp((value.getAsDouble() - minimum) / (maximum - minimum), 0, 1);
    }

    public double originLevel() { return (origin - minimum) / (maximum - minimum); }
    public boolean centered() { return origin > minimum && origin < maximum; }
    public String valueText() { return format.apply(value.getAsDouble()); }

    public void setLevel(double level) {
        setValue(minimum + clamp(level, 0, 1) * (maximum - minimum));
    }

    public void adjust(int direction) {
        setValue(value.getAsDouble() + direction * keyboardStep);
        onCommit.run();
    }

    private void setValue(double requested) {
        double snapped = minimum + Math.round((clamp(requested, minimum, maximum) - minimum) / step) * step;
        change.accept(clamp(snapped, minimum, maximum));
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
