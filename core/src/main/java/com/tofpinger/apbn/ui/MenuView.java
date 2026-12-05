package com.tofpinger.apbn.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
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
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Bộ vẽ và nhận điều khiển dùng chung: chữ, con trỏ chọn và nền đen tối giản. */
public final class MenuView extends InputAdapter implements Disposable {
    private static final String TITLE_FONT = "menu-title.ttf";
    private static final String ITEM_FONT = "menu-item.ttf";
    private static final String SMALL_FONT = "menu-small.ttf";
    private static final Color WHITE = new Color(0.94f, 0.95f, 0.94f, 1f);
    private static final Color MUTED = new Color(0.55f, 0.59f, 0.64f, 1f);
    private static final Color DISABLED = new Color(0.29f, 0.32f, 0.36f, 1f);

    private final APointerButNothing game;
    private final FitViewport viewport = new FitViewport(1280, 720);
    private final OrthographicCamera screenCamera = new OrthographicCamera();
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 pointer = new Vector2();
    private final Texture pixel;
    private final ShapeDrawer shapes;
    private final BitmapFont titleFont;
    private final BitmapFont itemFont;
    private final BitmapFont smallFont;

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

    public MenuView(APointerButNothing game) {
        this.game = game;
        titleFont = game.assets.get(TITLE_FONT, BitmapFont.class);
        itemFont = game.assets.get(ITEM_FONT, BitmapFont.class);
        smallFont = game.assets.get(SMALL_FONT, BitmapFont.class);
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
        if (hero) {
            drawText(titleFont, title, 640f, 610f, WHITE, 1f);
            drawText(smallFont, subtitle, 640f, 440f, MUTED, 1f);
        } else {
            drawText(itemFont, title, 640f, 526f, WHITE, 1.24f);
            drawText(smallFont, subtitle, 640f, 455f, MUTED, 1f);
        }
        for (int i = 0; i < items.length; i++) {
            Rectangle row = bounds[i];
            boolean active = i == selected && items[i].enabled();
            float textWidth = drawText(itemFont, items[i].text(), 640f, row.y + 32f,
                !items[i].enabled() ? DISABLED : active ? WHITE : MUTED, 1f);
            if (active) {
                float x = 640f - textWidth / 2f - 30f;
                float y = row.y + 22f;
                shapes.setColor(WHITE.r, WHITE.g, WHITE.b, appearance);
                shapes.line(x - 5f, y + 6f, x + 1f, y, 1.6f);
                shapes.line(x + 1f, y, x - 5f, y - 6f, 1.6f);
            }
        }
        if (items.length > 0) {
            drawText(smallFont, items[selected].hint(), 640f, 88f, MUTED, 1f);
        }
        drawText(smallFont, "W/S: Chọn     Enter: Xác nhận" + (back == null ? "" : "     Esc: Quay lại"),
            640f, 35f, MUTED, 1f);
        game.batch.end();
        game.batch.setColor(Color.WHITE);

        // Thực thi sau khi vẽ xong: đổi Screen có thể dispose chính menu này.
        Runnable action = pendingAction;
        pendingAction = null;
        if (action != null) action.run();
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
        drawText(titleFont, Integer.toString(number), 640f, 360f + titleFont.getCapHeight() * 0.8f,
            WHITE, 1.6f, alpha);
        game.batch.end();
        game.batch.setColor(Color.WHITE);
    }

    // Vẽ cùng một nền cho menu và đếm ngược, phủ hết mép cửa sổ ở mọi độ phân giải.
    private void drawBackdrop(TextureRegion snapshot, float opacity) {
        game.batch.setShader(null);
        game.batch.setColor(Color.WHITE);
        game.batch.enableBlending();
        game.batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        Gdx.gl.glClearColor(0f, 0f, 0f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        screenCamera.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        game.batch.setProjectionMatrix(screenCamera.combined);
        game.batch.begin();
        if (snapshot != null) {
            Vector2 size = Scaling.fit.apply(snapshot.getRegionWidth(), snapshot.getRegionHeight(),
                Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
            game.batch.draw(snapshot, (Gdx.graphics.getWidth() - size.x) / 2f,
                (Gdx.graphics.getHeight() - size.y) / 2f, size.x, size.y);
        }
        if (opacity > 0f) {
            shapes.setColor(0f, 0f, 0f, opacity);
            shapes.filledRectangle(0f, 0f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        }
        game.batch.end();
    }

    private float drawText(BitmapFont font, String text, float x, float y, Color color, float scale) {
        return drawText(font, text, x, y, color, scale, appearance);
    }

    private float drawText(BitmapFont font, String text, float x, float y, Color color, float scale, float alpha) {
        font.getData().setScale(scale);
        font.setColor(color.r, color.g, color.b, alpha);
        layout.setText(font, text, font.getColor(), 1120f, Align.center, true);
        font.draw(game.batch, layout, x - 560f, y);
        float width = layout.width;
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
        if (keycode == Input.Keys.UP || keycode == Input.Keys.W) move(-1);
        else if (keycode == Input.Keys.DOWN || keycode == Input.Keys.S) move(1);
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
        if (index >= 0 && index < items.length && items[index].enabled()) pendingAction = items[index].action();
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
        int index = hit(screenX, screenY);
        if (index >= 0) selected = index;
        return true;
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        if (waitingForRelease) return true;
        if (pointer == 0 && button == Input.Buttons.LEFT) {
            pressed = hit(screenX, screenY);
            if (pressed >= 0) selected = pressed;
        }
        return true;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (waitingForRelease) return true;
        if (pointer == 0 && button == Input.Buttons.LEFT && pressed == hit(screenX, screenY)) choose(pressed);
        pressed = -1;
        return true;
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        move(amountY > 0f ? 1 : -1);
        return true;
    }

    @Override
    public void dispose() {
        pixel.dispose();
    }

    // Screen gọi phương thức này trong queueAssets() của nó, trước khi tạo menu.
    public static void queueAssets(APointerButNothing game) {
        queueFont(game, TITLE_FONT, 66);
        queueFont(game, ITEM_FONT, 29);
        queueFont(game, SMALL_FONT, 24);
    }

    private static void queueFont(APointerButNothing game, String name, int size) {
        if (game.assets.isLoaded(name, BitmapFont.class)) return;
        FreetypeFontLoader.FreeTypeFontLoaderParameter params = new FreetypeFontLoader.FreeTypeFontLoaderParameter();
        params.fontFileName = "fonts/caviar_dreams_vi.ttf";
        params.fontParameters.size = size;
        params.fontParameters.minFilter = Texture.TextureFilter.Linear;
        params.fontParameters.magFilter = Texture.TextureFilter.Linear;
        params.fontParameters.characters = FreeTypeFontGenerator.DEFAULT_CHARS
            + "àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ"
            + "ÀÁẢÃẠĂẰẮẲẴẶÂẦẤẨẪẬÈÉẺẼẸÊỀẾỂỄỆÌÍỈĨỊÒÓỎÕỌÔỒỐỔỖỘƠỜỚỞỠỢÙÚỦŨỤƯỪỨỬỮỰỲÝỶỸỴĐ·";
        game.assets.load(name, BitmapFont.class, params);
    }
}
