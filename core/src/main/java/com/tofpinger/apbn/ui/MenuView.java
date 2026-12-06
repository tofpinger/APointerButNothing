package com.tofpinger.apbn.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreetypeFontLoader;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Bộ vẽ và nhận điều khiển dùng chung: chữ, con trỏ chọn và nền đen tối giản. */
public final class MenuView extends InputAdapter implements Disposable {
    private static final String TITLE_FONT = "menu-title.ttf";
    private static final String ITEM_FONT = "menu-item.ttf";
    private static final String SMALL_FONT = "menu-small.ttf";
    private static final String COUNTDOWN_FONT = "menu-countdown.ttf";
    private static final Color WHITE = new Color(0.94f, 0.95f, 0.94f, 1f);
    private static final Color MUTED = new Color(0.55f, 0.59f, 0.64f, 1f);
    private static final Color DISABLED = new Color(0.29f, 0.32f, 0.36f, 1f);
    private static final float SLIDER_LEFT = 710f, SLIDER_WIDTH = 260f;

    private final APointerButNothing game;
    private final FitViewport viewport = new FitViewport(1280, 720);
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 pointer = new Vector2();
    private final Texture pixel;
    private final ShapeDrawer shapes;
    private final BitmapFont titleFont;
    private final BitmapFont itemFont;
    private final BitmapFont smallFont;
    private final BitmapFont countdownFont;

    private String title = "";
    private String subtitle = "";
    private MenuItem[] items = new MenuItem[0];
    private Rectangle[] bounds = new Rectangle[0];
    private Runnable back;
    private Runnable pendingAction;
    private int selected;
    private int pressed = -1;
    private boolean hero;
    private float appearance;
    private boolean waitingForRelease;
    private boolean settingsLayout;
    private String status = "";
    private int draggingSlider = -1;

    public MenuView(APointerButNothing game) {
        this.game = game;
        titleFont = game.assets.get(TITLE_FONT, BitmapFont.class);
        itemFont = game.assets.get(ITEM_FONT, BitmapFont.class);
        smallFont = game.assets.get(SMALL_FONT, BitmapFont.class);
        countdownFont = game.assets.get(COUNTDOWN_FONT, BitmapFont.class);
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fill();
        pixel = new Texture(pixmap);
        pixmap.dispose();
        shapes = new ShapeDrawer(game.batch, new TextureRegion(pixel));
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    // Nội dung và bố cục. Menu chọn chương, xác nhận và pause cùng dùng một kiểu hàng.
    public void show(String title, String subtitle, boolean hero, Runnable back, MenuItem... items) {
        finishSlider();
        settingsLayout = false;
        status = "";
        this.title = title;
        this.subtitle = subtitle;
        this.hero = hero;
        this.back = back;
        this.items = items;
        selected = 0;
        for (int i = 0; i < items.length; i++) {
            if (items[i].enabled()) {
                selected = i;
                break;
            }
        }
        pressed = -1;
        pendingAction = null;
        appearance = 0f;
        waitingForRelease = false;
        bounds = new Rectangle[items.length];
        float firstY = hero ? 347f : 355f;
        if (items.length > 5) firstY = 382f;
        float spacing = items.length > 5 ? 46f : 53f;
        if (!hero && subtitle.contains("\n")) firstY = 280f;
        for (int i = 0; i < items.length; i++) {
            bounds[i] = new Rectangle(330f, firstY - i * spacing - 23f, 620f, spacing - 6f);
        }
    }

    // Một trang duy nhất: tiêu đề nhóm lớn, các điều khiển nhỏ bên dưới và hai nút cuối trang.
    public void showSettings(Runnable back, MenuItem apply, MenuItem... content) {
        MenuItem[] all = java.util.Arrays.copyOf(content, content.length + 2);
        all[content.length] = apply;
        all[content.length + 1] = new MenuItem("Quay lại", back);
        show("Cài đặt", "", false, back, all);
        settingsLayout = true;
        float cursor = 584f;
        for (int i = 0; i < content.length; i++) {
            if (content[i].heading() && i > 0) cursor -= 16f;
            bounds[i] = new Rectangle(240f, cursor - 23f, 850f, 40f);
            cursor -= content[i].heading() ? 44f : 42f;
        }
        bounds[content.length] = new Rectangle(640f, 54f, 430f, 40f);
        bounds[content.length + 1] = new Rectangle(210f, 54f, 350f, 40f);
    }

    public void setStatus(String text) { status = text; }

    public void resize(int width, int height) {
        if (width > 0 && height > 0) viewport.update(width, height, true);
    }

    public void draw(float delta, TextureRegion snapshot, boolean overlay) {
        if (Gdx.graphics.getWidth() <= 0 || Gdx.graphics.getHeight() <= 0) return;
        if (waitingForRelease && !activationHeld()) waitingForRelease = false;
        appearance = Math.min(1f, appearance + delta * 6f);
        drawBackdrop(snapshot, overlay ? 0.84f : 0f);

        viewport.apply();
        game.batch.setProjectionMatrix(viewport.getCamera().combined);
        game.batch.begin();
        if (settingsLayout) {
            drawText(itemFont, title, 640f, 668f, WHITE, 1.24f);
            drawText(smallFont, status, 640f, 617f, MUTED, 0.8f);
        } else if (hero) {
            drawText(titleFont, title, 640f, 610f, WHITE, 1f);
            drawText(smallFont, subtitle, 640f, 440f, MUTED, 1f);
        } else {
            drawText(itemFont, title, 640f, 526f, WHITE, 1.24f);
            drawText(smallFont, subtitle, 640f, 455f, MUTED, 1f);
        }
        for (int i = 0; i < items.length; i++) {
            Rectangle row = bounds[i];
            boolean active = i == selected && items[i].enabled();
            if (items[i].heading()) {
                drawLabel(itemFont, items[i].text(), 240f, row.y + 32f, WHITE);
                continue;
            }
            if (items[i].slider() != null) {
                drawSlider(items[i], row, active);
                continue;
            }
            if (items[i].adjustment() != null) {
                drawSetting(items[i], row, active);
                continue;
            }
            if (settingsLayout && i < items.length - 2) {
                drawLabel(smallFont, items[i].text(), 260f, row.y + 32f, active ? WHITE : MUTED);
                if (active) {
                    shapes.setColor(WHITE.r, WHITE.g, WHITE.b, appearance);
                    shapes.line(239f, row.y + 28f, 245f, row.y + 22f, 1.5f);
                    shapes.line(245f, row.y + 22f, 239f, row.y + 16f, 1.5f);
                }
                continue;
            }
            float centerX = row.x + row.width * 0.5f;
            float textWidth = drawText(settingsLayout ? smallFont : itemFont, items[i].text(), centerX, row.y + 32f,
                !items[i].enabled() ? DISABLED : active ? WHITE : MUTED, 1f);
            if (active) {
                float x = centerX - textWidth / 2f - 30f;
                float y = row.y + 22f;
                shapes.setColor(WHITE.r, WHITE.g, WHITE.b, appearance);
                shapes.line(x - 5f, y + 6f, x + 1f, y, 1.6f);
                shapes.line(x + 1f, y, x - 5f, y - 6f, 1.6f);
            }
        }
        if (!settingsLayout && selected < items.length) {
            drawText(smallFont, items[selected].hint(), 640f, 96f, MUTED, 0.85f);
        }
        drawText(smallFont, settingsLayout ? "W/S: Chọn     A/D: Điều chỉnh     Esc: Quay lại"
                : "W/S: Chọn     Enter: Xác nhận" + (back == null ? "" : "     Esc: Quay lại"),
            640f, 35f, MUTED, 1f);
        game.batch.end();
        game.batch.setColor(Color.WHITE);

        // Thực thi sau khi vẽ xong: đổi Screen có thể dispose chính menu này.
        Runnable action = pendingAction;
        pendingAction = null;
        if (action != null) action.run();
    }

    private void drawSetting(MenuItem item, Rectangle row, boolean active) {
        Color color = active ? WHITE : MUTED;
        drawLabel(smallFont, item.text(), 260f, row.y + 32f, color);
        smallFont.setColor(color.r, color.g, color.b, appearance);
        smallFont.draw(game.batch, item.value().get(), 700f, row.y + 32f, 310f, Align.center, false);
        smallFont.setColor(Color.WHITE);
        float y = row.y + 22f;
        shapes.setColor(color.r, color.g, color.b, appearance);
        shapes.line(706f, y + 6f, 700f, y, 1.5f);
        shapes.line(700f, y, 706f, y - 6f, 1.5f);
        shapes.line(1004f, y + 6f, 1010f, y, 1.5f);
        shapes.line(1010f, y, 1004f, y - 6f, 1.5f);
    }

    private void drawSlider(MenuItem item, Rectangle row, boolean active) {
        Color color = active ? WHITE : MUTED;
        MenuSlider slider = item.slider();
        float valueX = SLIDER_LEFT + SLIDER_WIDTH * (float)slider.level();
        float originX = SLIDER_LEFT + SLIDER_WIDTH * (float)slider.originLevel();
        float y = row.y + (slider.centered() ? 15f : 22f);
        drawLabel(smallFont, item.text(), 260f, row.y + 32f, color);
        shapes.setColor(DISABLED.r, DISABLED.g, DISABLED.b, appearance);
        shapes.filledRectangle(SLIDER_LEFT, y - 1.5f, SLIDER_WIDTH, 3f);
        shapes.setColor(color.r, color.g, color.b, appearance);
        shapes.filledRectangle(Math.min(originX, valueX), y - 1.5f, Math.abs(valueX - originX), 3f);
        if (slider.centered()) {
            shapes.line(originX, y - 6f, originX, y + 6f, 1.5f);
            smallFont.getData().setScale(0.55f);
            drawLabel(smallFont, "Sớm hơn", SLIDER_LEFT, row.y + 37f, MUTED);
            smallFont.setColor(MUTED.r, MUTED.g, MUTED.b, appearance);
            smallFont.draw(game.batch, "Muộn hơn", SLIDER_LEFT, row.y + 37f, SLIDER_WIDTH, Align.right, false);
            smallFont.setColor(Color.WHITE);
            smallFont.getData().setScale(1f);
        }
        shapes.setColor(color.r, color.g, color.b, appearance);
        shapes.filledCircle(valueX, y, active ? 6f : 5f);
        drawLabel(smallFont, slider.valueText(), 1010f, row.y + 32f, color);
    }

    private void drawLabel(BitmapFont font, String text, float x, float y, Color color) {
        font.setColor(color.r, color.g, color.b, appearance);
        font.draw(game.batch, text, x, y);
        font.setColor(Color.WHITE);
    }

    // Số trắng ở giữa cảnh đang đứng yên; mỗi số hiện rõ dần trong 0,35 giây đầu.
    public void drawCountdown(float remaining, TextureRegion snapshot) {
        if (Gdx.graphics.getWidth() <= 0 || Gdx.graphics.getHeight() <= 0) return;
        drawBackdrop(snapshot, 0.28f);
        int number = MathUtils.clamp((int)Math.ceil(remaining), 1, 3);
        float fade = MathUtils.clamp((number - remaining) / 0.35f, 0f, 1f);
        float alpha = fade * fade * (3f - 2f * fade);
        viewport.apply();
        game.batch.setProjectionMatrix(viewport.getCamera().combined);
        game.batch.begin();
        String digit = Integer.toString(number);
        layout.setText(countdownFont, digit);
        drawText(countdownFont, digit, 640f, 360f + layout.height * 0.5f,
            WHITE, 1f, alpha);
        game.batch.end();
        game.batch.setColor(Color.WHITE);
    }

    // Menu và đếm ngược giữ cùng khung 16:9 với ảnh chụp vùng chơi.
    private void drawBackdrop(TextureRegion snapshot, float opacity) {
        game.batch.setShader(null);
        game.batch.setColor(Color.WHITE);
        game.batch.enableBlending();
        game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        game.batch.setProjectionMatrix(viewport.getCamera().combined);
        game.batch.begin();
        if (snapshot != null) game.batch.draw(snapshot, 0f, 0f, 1280f, 720f);
        if (opacity > 0f) {
            shapes.setColor(0f, 0f, 0f, opacity);
            shapes.filledRectangle(0f, 0f, 1280f, 720f);
        }
        game.batch.end();
    }

    private float drawText(BitmapFont font, String text, float x, float y, Color color, float scale) {
        return drawText(font, text, x, y, color, scale, appearance);
    }

    private float drawText(BitmapFont font, String text, float x, float y, Color color, float scale, float alpha) {
        if (text.isEmpty()) return 0f;
        font.getData().setScale(scale);
        font.setColor(color.r, color.g, color.b, alpha);
        GlyphLayout drawn = font.draw(game.batch, text, x - 560f, y, 1120f, Align.center, true);
        float width = drawn.width;
        font.getData().setScale(1f);
        font.setColor(Color.WHITE);
        return width;
    }

    // Phím và chuột chỉ chọn mục; callback được giữ lại cho cuối khung hình.
    public void waitForRelease() {
        waitingForRelease = true;
    }

    private boolean activationHeld() {
        return Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isKeyPressed(Input.Keys.ENTER)
            || Gdx.input.isKeyPressed(Input.Keys.ESCAPE) || Gdx.input.isKeyPressed(Input.Keys.P)
            || Gdx.input.isButtonPressed(Input.Buttons.LEFT);
    }

    @Override
    public boolean keyDown(int keycode) {
        if (waitingForRelease) return true;
        finishSlider();
        if (keycode == Input.Keys.UP || keycode == Input.Keys.W) move(-1);
        else if (keycode == Input.Keys.DOWN || keycode == Input.Keys.S) move(1);
        else if (keycode == Input.Keys.LEFT || keycode == Input.Keys.A) adjust(-1);
        else if (keycode == Input.Keys.RIGHT || keycode == Input.Keys.D) adjust(1);
        else if (keycode == Input.Keys.ENTER || keycode == Input.Keys.SPACE) choose(selected);
        else if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.P) pendingAction = back;
        return true;
    }

    private void move(int direction) {
        for (int step = 0; step < items.length; step++) {
            selected = (selected + direction + items.length) % items.length;
            if (items[selected].enabled()) break;
        }
    }

    private void choose(int index) {
        if (index < 0 || index >= items.length || !items[index].enabled()) return;
        if (items[index].slider() != null) return;
        if (items[index].adjustment() != null) adjust(1);
        else pendingAction = items[index].action();
    }

    private void adjust(int direction) {
        if (items.length == 0 || !items[selected].enabled()) return;
        MenuItem item = items[selected];
        if (item.slider() != null) {
            pendingAction = () -> item.slider().adjust(direction);
        } else if (item.adjustment() != null) pendingAction = () -> item.adjustment().accept(direction);
    }

    private int hit(int screenX, int screenY) {
        viewport.unproject(pointer.set(screenX, screenY));
        for (int i = 0; i < bounds.length; i++) {
            if (bounds[i].contains(pointer)) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseMoved(int screenX, int screenY) {
        if (draggingSlider >= 0) return true;
        int index = hit(screenX, screenY);
        if (index >= 0 && items[index].enabled()) selected = index;
        return true;
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        if (waitingForRelease) return true;
        if (pointer == 0 && button == Input.Buttons.LEFT) {
            pressed = hit(screenX, screenY);
            if (pressed >= 0 && items[pressed].enabled()) {
                selected = pressed;
                if (items[pressed].slider() != null && this.pointer.x >= SLIDER_LEFT - 12f
                        && this.pointer.x <= SLIDER_LEFT + SLIDER_WIDTH + 12f) {
                    draggingSlider = pressed;
                    updateSlider(screenX, screenY);
                }
            } else pressed = -1;
        }
        return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (waitingForRelease) return true;
        if (pointer == 0 && button == Input.Buttons.LEFT && draggingSlider >= 0) {
            updateSlider(screenX, screenY);
            finishSlider();
            pressed = -1;
            return true;
        }
        if (pointer == 0 && button == Input.Buttons.LEFT && pressed == hit(screenX, screenY) && pressed >= 0) {
            if (items[pressed].adjustment() != null) adjust(this.pointer.x < 855f ? -1 : 1);
            else choose(pressed);
        }
        pressed = -1;
        return true;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
        if (pointer == 0 && draggingSlider >= 0) updateSlider(screenX, screenY);
        return true;
    }

    @Override
    public boolean touchCancelled(int screenX, int screenY, int pointer, int button) {
        if (pointer == 0) {
            finishSlider();
            pressed = -1;
        }
        return true;
    }

    private void updateSlider(int screenX, int screenY) {
        viewport.unproject(pointer.set(screenX, screenY));
        float value = MathUtils.clamp((pointer.x - SLIDER_LEFT) / SLIDER_WIDTH, 0f, 1f);
        items[draggingSlider].slider().setLevel(value);
    }

    private void finishSlider() {
        if (draggingSlider < 0) return;
        MenuItem item = items[draggingSlider];
        draggingSlider = -1;
        item.slider().onCommit().run();
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        move(amountY > 0f ? 1 : -1);
        return true;
    }

    @Override
    public void dispose() {
        finishSlider();
        pixel.dispose();
    }

    // Screen gọi phương thức này trong queueAssets() của nó, trước khi tạo menu.
    public static void queueAssets(APointerButNothing game) {
        queueFont(game, TITLE_FONT, 66, 0f);
        queueFont(game, ITEM_FONT, 29, 0f);
        queueFont(game, SMALL_FONT, 24, 0f);
        queueFont(game, COUNTDOWN_FONT, 64, 1.5f);
    }

    public static void queueFont(APointerButNothing game, String name, int size, float strokeWidth) {
        if (game.assets.isLoaded(name, BitmapFont.class)) return;
        FreetypeFontLoader.FreeTypeFontLoaderParameter params = new FreetypeFontLoader.FreeTypeFontLoaderParameter();
        params.fontFileName = "fonts/caviar_dreams_vi.ttf";
        params.fontParameters.size = size;
        params.fontParameters.borderWidth = strokeWidth;
        params.fontParameters.borderColor = Color.WHITE;
        params.fontParameters.minFilter = Texture.TextureFilter.Linear;
        params.fontParameters.magFilter = Texture.TextureFilter.Linear;
        params.fontParameters.characters = COUNTDOWN_FONT.equals(name) ? "123" : FreeTypeFontGenerator.DEFAULT_CHARS
            + "àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ"
            + "ÀÁẢÃẠĂẰẮẲẴẶÂẦẤẨẪẬÈÉẺẼẸÊỀẾỂỄỆÌÍỈĨỊÒÓỎÕỌÔỒỐỔỖỘƠỜỚỞỠỢÙÚỦŨỤƯỪỨỬỮỰỲÝỶỸỴĐ·";
        game.assets.load(name, BitmapFont.class, params);
    }
}
