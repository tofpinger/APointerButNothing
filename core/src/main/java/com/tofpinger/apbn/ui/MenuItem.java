package com.tofpinger.apbn.ui;

/** Một lựa chọn của menu: chữ hiển thị, lời nhắc nhỏ và hành động khi chọn. */
public record MenuItem(String text, String hint, Runnable action, boolean enabled) {
    public MenuItem(String text, Runnable action) {
        this(text, "", action, true);
    }

    public MenuItem(String text, String hint, Runnable action) {
        this(text, hint, action, true);
    }
}
