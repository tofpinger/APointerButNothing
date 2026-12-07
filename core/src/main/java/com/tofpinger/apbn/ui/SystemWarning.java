package com.tofpinger.apbn.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreetypeFontLoader;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.tofpinger.apbn.APointerButNothing;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Cảnh báo dùng chung cho chương I, III, V: khung rộng cố định, cao vừa nội dung và chữ nhấn màu.
 * Chỉ vẽ thông báo; thời gian xuất hiện, hồi phục và âm thanh vẫn do từng screen điều khiển. */
public final class SystemWarning implements Disposable {
    public enum Message { ACCESS_DENIED, RENDER_BOUNDARY, SYSTEM_EXCEPTION, SYSTEM_RESTORED, RESTORING }

    private static final String REGULAR_FONT = "system-warning-regular.ttf";
    private static final String BOLD_FONT = "system-warning-bold.ttf";
    private static final float DIALOG_WIDTH = 600f;
    private static final float PADDING_X = 28f, PADDING_Y = 20f, HEADER_HEIGHT = 50f;
    private static final float ICON_SIZE = 44f, ICON_GAP = 22f;
    private static final float BODY_SCALE = 20f / 36f, TITLE_SCALE = 22f / 36f;
    private static final float BACKGROUND_ALPHA = 0.68f, BORDER_ALPHA = 0.32f;
    private static final float LOADING_DOT_SECONDS = 0.4f;
    private static final String[] LOADING_TEXT = {
            "RESTORING PREVIOUS STATE.", "RESTORING PREVIOUS STATE..", "RESTORING PREVIOUS STATE..."
    };
    private static final int FACE = 0x000000, BORDER = 0x8b929c, INK = 0xe8e8e8;
    private static final int RED = 0xff6464, AMBER = 0xe5cb70, BLUE = 0x96bddb;

    private final BitmapFont regular, bold;
    private final Texture pixel;
    private final ShapeDrawer shapes;
    private final GlyphLayout layout = new GlyphLayout();
    private final Matrix4 projection = new Matrix4().setToOrtho2D(0f, 0f, 1280f, 720f);
    private final Matrix4 previousProjection = new Matrix4();
    private float opacity;
    private float contentHeight;
    private float pixelWidth = 1f, pixelHeight = 1f;

    public SystemWarning(AssetManager assets, SpriteBatch batch) {
        regular = assets.get(REGULAR_FONT, BitmapFont.class);
        bold = assets.get(BOLD_FONT, BitmapFont.class);
        Pixmap image = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        try {
            image.setColor(Color.WHITE);
            image.fill();
            pixel = new Texture(image);
            pixel.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        } finally {
            image.dispose();
        }
        shapes = new ShapeDrawer(batch, new TextureRegion(pixel));
    }

    // Tài nguyên riêng của bộ vẽ; font do AssetManager chung sở hữu.
    @Override
    public void dispose() {
        pixel.dispose();
    }

    public static void queueAssets(APointerButNothing game) {
        queueFont(game.assets, REGULAR_FONT, 0f);
        queueFont(game.assets, BOLD_FONT, 1.2f);
    }

    private static void queueFont(AssetManager assets, String key, float strokeWidth) {
        if (assets.contains(key)) return;
        FreetypeFontLoader.FreeTypeFontLoaderParameter params = new FreetypeFontLoader.FreeTypeFontLoaderParameter();
        params.fontFileName = "fonts/caviar_dreams_vi.ttf";
        params.fontParameters.size = 36;
        // Cùng phông của game; viền cùng màu chỉ làm dày nét ở những đoạn cần nhấn mạnh.
        params.fontParameters.borderWidth = strokeWidth;
        params.fontParameters.borderColor = Color.WHITE;
        params.fontParameters.minFilter = Texture.TextureFilter.Linear;
        params.fontParameters.magFilter = Texture.TextureFilter.Linear;
        assets.load(key, BitmapFont.class, params);
    }

    /** Gọi giữa begin/end. Tọa độ HUD cố định giúp hộp rõ nét khi camera cảnh đang rung hoặc zoom. */
    public void draw(SpriteBatch batch, Viewport viewport, Message message, float alpha) {
        draw(batch, viewport, message, alpha, 0f);
    }

    /** Screen cấp đồng hồ gameplay để dấu chấm tải dừng cùng menu và nối nhịp qua các cảnh khôi phục. */
    public void draw(SpriteBatch batch, Viewport viewport, Message message, float alpha, float elapsed) {
        if (alpha <= 0f) return;
        opacity = MathUtils.clamp(alpha, 0f, 1f);
        viewport.apply();
        pixelWidth = 1280f * Gdx.graphics.getWidth()
                / (viewport.getScreenWidth() * (float) Gdx.graphics.getBackBufferWidth());
        pixelHeight = 720f * Gdx.graphics.getHeight()
                / (viewport.getScreenHeight() * (float) Gdx.graphics.getBackBufferHeight());
        previousProjection.set(batch.getProjectionMatrix());
        float batchColor = batch.getPackedColor();
        ShaderProgram shader = batch.getShader();
        boolean blending = batch.isBlendingEnabled();
        int blendSrc = batch.getBlendSrcFunc(), blendDst = batch.getBlendDstFunc();
        int blendSrcAlpha = batch.getBlendSrcFuncAlpha(), blendDstAlpha = batch.getBlendDstFuncAlpha();
        float regularX = regular.getData().scaleX, regularY = regular.getData().scaleY;
        float boldX = bold.getData().scaleX, boldY = bold.getData().scaleY;
        float regularColor = regular.getColor().toFloatBits(), boldColor = bold.getColor().toFloatBits();
        boolean regularInteger = regular.usesIntegerPositions(), boldInteger = bold.usesIntegerPositions();
        try {
            batch.enableBlending();
            // RGB pha alpha thông thường; alpha đầu ra giữ đúng khi khung được chụp cho menu tạm dừng.
            batch.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA,
                    GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setShader(null);
            batch.setProjectionMatrix(projection);
            batch.setColor(Color.WHITE);
            regular.setUseIntegerPositions(false);
            bold.setUseIntegerPositions(false);
            if (message == Message.RESTORING) drawRestoring(batch, elapsed);
            else drawDialog(batch, message);
        } finally {
            regular.getData().setScale(regularX, regularY);
            bold.getData().setScale(boldX, boldY);
            Color.abgr8888ToColor(regular.getColor(), regularColor);
            Color.abgr8888ToColor(bold.getColor(), boldColor);
            regular.setUseIntegerPositions(regularInteger);
            bold.setUseIntegerPositions(boldInteger);
            batch.setProjectionMatrix(previousProjection);
            batch.setShader(shader);
            batch.setPackedColor(batchColor);
            batch.setBlendFunctionSeparate(blendSrc, blendDst, blendSrcAlpha, blendDstAlpha);
            if (!blending) batch.disableBlending();
        }
    }

    // Giữ cùng chiều ngang/cột icon; đo nội dung để chiều cao tự vừa từng thông báo.
    private void drawDialog(SpriteBatch batch, Message message) {
        measureContent(message);
        float width = snapX(DIALOG_WIDTH);
        float bodyHeight = Math.max(ICON_SIZE, contentHeight) + PADDING_Y * 2f;
        float height = snapY(HEADER_HEIGHT + bodyHeight);
        float x = snapX((1280f - width) * 0.5f), y = snapY((720f - height) * 0.5f);
        float rowX = x + PADDING_X;
        drawFrame(batch, message, x, y, width, height);
        drawIcon(message, rowX, y + (bodyHeight - ICON_SIZE) * 0.5f, ICON_SIZE);
        layoutContent(batch, message, rowX + ICON_SIZE + ICON_GAP,
                y + (bodyHeight + contentHeight) * 0.5f);
    }

    // Một khung chữ duy nhất; chừa sẵn độ rộng ba dấu chấm để hộp không co giãn theo từng nhịp.
    private void drawRestoring(SpriteBatch batch, float elapsed) {
        bold.getData().setScale(TITLE_SCALE);
        layout.setText(bold, LOADING_TEXT[2]);
        float width = snapX(layout.width + 32f), height = snapY(layout.height + 24f);
        float x = snapX((1280f - width) * 0.5f), y = snapY(678f - height);
        drawPanel(x, y, width, height);
        int frame = MathUtils.floor(Math.max(0f, elapsed) / LOADING_DOT_SECONDS) % LOADING_TEXT.length;
        text(batch, bold, LOADING_TEXT[frame], x + 16f, y + height - 12f, INK, TITLE_SCALE);
    }

    /** Batch null chỉ đo các dòng tại gốc (0, 0), không vẽ hoặc tạo tài nguyên mới. */
    private void measureContent(Message message) {
        contentHeight = 0f;
        layoutContent(null, message, 0f, 0f);
    }

    private void layoutContent(SpriteBatch batch, Message message, float textX, float top) {
        switch (message) {
            case ACCESS_DENIED -> {
                float lineX = textX;
                lineX += text(batch, regular, "You ", lineX, top, INK, BODY_SCALE);
                lineX += text(batch, bold, "DO NOT", lineX, top, RED, BODY_SCALE);
                text(batch, regular, " have permission to", lineX, top, INK, BODY_SCALE);
                text(batch, regular, "replace the current mouse cursor.", textX, top - 30f, INK, BODY_SCALE);
                text(batch, bold, "Please contact your system administrator.", textX, top - 76f, AMBER, BODY_SCALE);
            }
            case RENDER_BOUNDARY -> {
                detail(batch, "Object: ", "Pointer", textX, top);
                detail(batch, "Position: ", "Out-of-Bounds", textX, top - 30f);
                text(batch, bold, "Access denied.", textX, top - 76f, AMBER, BODY_SCALE);
            }
            case SYSTEM_EXCEPTION -> {
                detail(batch, "Pointer position: ", "INVALID", textX, top);
                detail(batch, "World boundary: ", "EXCEEDED", textX, top - 30f);
                text(batch, bold, "Attempting recovery...", textX, top - 76f, AMBER, BODY_SCALE);
            }
            case SYSTEM_RESTORED -> {
                text(batch, regular, "All changes have been reverted.", textX, top, INK, BODY_SCALE);
                text(batch, bold, "No progress saved.", textX, top - 36f, AMBER, BODY_SCALE);
            }
            case RESTORING -> throw new IllegalArgumentException("Loading notice has its own text layout.");
        }
    }

    private float titleWidth(Message message) {
        bold.getData().setScale(TITLE_SCALE);
        layout.setText(bold, title(message));
        return layout.width;
    }

    // Chỉ pha màu với cảnh phía sau bằng alpha; không lấy mẫu cảnh, không blur hoặc làm nhòe chữ.
    private void drawFrame(SpriteBatch batch, Message message, float x, float y, float w, float h) {
        drawPanel(x, y, w, h);
        paint(BORDER, BORDER_ALPHA);
        shapes.filledRectangle(x + pixelWidth, snapY(y + h - HEADER_HEIGHT),
                w - 2f * pixelWidth, pixelHeight);
        String title = title(message);
        float titleWidth = titleWidth(message);
        text(batch, bold, title, x + (w - titleWidth) * 0.5f, y + h - 17f, INK, TITLE_SCALE);
    }

    private void drawPanel(float x, float y, float w, float h) {
        paint(FACE, BACKGROUND_ALPHA);
        shapes.filledRectangle(x, y, w, h);
        paint(BORDER, BORDER_ALPHA);
        shapes.filledRectangle(x, y, w, pixelHeight);
        shapes.filledRectangle(x, y + h - pixelHeight, w, pixelHeight);
        shapes.filledRectangle(x, y + pixelHeight, pixelWidth, h - 2f * pixelHeight);
        shapes.filledRectangle(x + w - pixelWidth, y + pixelHeight, pixelWidth, h - 2f * pixelHeight);
    }

    private static String title(Message message) {
        return switch (message) {
            case ACCESS_DENIED -> "SYSTEM: ACCESS DENIED";
            case RENDER_BOUNDARY -> "SYSTEM: RENDER BOUNDARY REACHED";
            case SYSTEM_EXCEPTION -> "SYSTEM: SYSTEM EXCEPTION";
            case SYSTEM_RESTORED -> "SYSTEM: SYSTEM RESTORED";
            case RESTORING -> throw new IllegalArgumentException("Loading notice has no heading.");
        };
    }

    // Bộ icon tự vẽ cùng nét, không nền: dấu X đỏ, tam giác vàng và chữ i xanh dịu.
    private void drawIcon(Message message, float x, float y, float size) {
        float cx = x + size * 0.5f, cy = y + size * 0.5f;
        float stroke = size * 0.06f;
        if (message == Message.RENDER_BOUNDARY) {
            paint(AMBER);
            shapes.line(cx, y + size * 0.94f, x + size * 0.04f, y + size * 0.1f, stroke);
            shapes.line(x + size * 0.04f, y + size * 0.1f, x + size * 0.96f, y + size * 0.1f, stroke);
            shapes.line(x + size * 0.96f, y + size * 0.1f, cx, y + size * 0.94f, stroke);
            shapes.line(cx, y + size * 0.36f, cx, y + size * 0.63f, stroke);
            shapes.filledCircle(cx, y + size * 0.23f, stroke * 0.6f);
        } else {
            boolean info = message == Message.SYSTEM_RESTORED || message == Message.RESTORING;
            paint(info ? BLUE : RED);
            shapes.circle(cx, cy, size * 0.44f, stroke);
            if (info) {
                shapes.filledCircle(cx, y + size * 0.72f, stroke * 0.65f);
                shapes.line(cx, y + size * 0.56f, cx, y + size * 0.27f, stroke);
            } else {
                float arm = size * 0.15f;
                shapes.line(cx - arm, cy - arm, cx + arm, cy + arm, stroke);
                shapes.line(cx - arm, cy + arm, cx + arm, cy - arm, stroke);
            }
        }
    }

    // Các đoạn chữ riêng giữ đúng độ đậm và màu, không dùng markup ảnh hưởng font thoại chung.
    private void detail(SpriteBatch batch, String label, String value, float x, float y) {
        float width = text(batch, regular, label, x, y, INK, BODY_SCALE);
        text(batch, bold, value, x + width, y, RED, BODY_SCALE);
    }

    private float text(SpriteBatch batch, BitmapFont font, String value, float x, float y, int rgb, float scale) {
        font.getData().setScale(scale);
        font.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, opacity);
        layout.setText(font, value);
        if (batch == null) {
            contentHeight = Math.max(contentHeight, -y + layout.height);
        } else {
            font.draw(batch, layout, snapX(x), snapY(y));
        }
        return layout.width;
    }

    // Canh theo pixel thật để viền mảnh vẫn sắc ở cả 720p, 1080p và màn hình DPI cao.
    private float snapX(float value) {
        return Math.round(value / pixelWidth) * pixelWidth;
    }

    private float snapY(float value) {
        return Math.round(value / pixelHeight) * pixelHeight;
    }

    private void paint(int rgb) {
        paint(rgb, 1f);
    }

    private void paint(int rgb, float alpha) {
        shapes.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f,
                (rgb & 255) / 255f, opacity * alpha);
    }
}
