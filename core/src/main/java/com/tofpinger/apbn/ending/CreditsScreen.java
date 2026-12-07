package com.tofpinger.apbn.ending;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.HdpiUtils;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.tofpinger.apbn.APointerButNothing;
import com.tofpinger.apbn.audio.GameAudio.Clip;
import com.tofpinger.apbn.audio.MusicTrack;
import com.tofpinger.apbn.ui.MenuView;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Credit chữ trắng cuộn trên nền đen, sau đó là placeholder cảnh hậu credit.
 * Nhận stream từ chương V để Linked Tune tiếp tục liền mạch; menu cũng có thể mở riêng.
 */
public final class CreditsScreen extends ScreenAdapter {
    static final String TITLE_FONT = "credits-title.ttf";
    static final int TITLE_FONT_SIZE = 48;
    private static final String HEADING_FONT = "credits-heading.ttf", BODY_FONT = "credits-body.ttf";
    private static final float TITLE_HOLD_SECONDS = 3f, SCROLL_RAMP_SECONDS = 1.2f;
    private static final float SCROLL_SPEED = 46f, AFTER_SECONDS = 5f, EXIT_SECONDS = 0.8f;
    private final APointerButNothing game;
    private final FitViewport viewport = new FitViewport(1280, 720);
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector2 pointer = new Vector2();
    private final Rectangle skipButton = new Rectangle(978, 28, 252, 48);
    private final MusicTrack music;
    private final boolean inheritedMusic;
    private final BitmapFont titleFont, headingFont, bodyFont;
    private final Texture pixel;
    private final ShapeDrawer shapes;
    private final String title, afterText;
    private final String[] headings, bodies;
    private final float[] offsets, bodyHeights;
    private final float scrollSeconds;
    private final float titleStartY;
    private float elapsed, afterTime, exitTime = -1f;
    private boolean afterCredit, skipRequested, waitingForRelease = true, disposed;

    private final InputAdapter input = new InputAdapter() {
        @Override public boolean keyDown(int key) {
            if (!waitingForRelease && (key == Input.Keys.ESCAPE || key == Input.Keys.ENTER || key == Input.Keys.SPACE)) {
                skipRequested = true;
            }
            return true;
        }
        @Override public boolean touchUp(int x, int y, int pointerId, int button) {
            viewport.unproject(pointer.set(x, y));
            if (!waitingForRelease && pointerId == 0 && button == Input.Buttons.LEFT && skipButton.contains(pointer)) {
                skipRequested = true;
            }
            return true;
        }
    };

    public CreditsScreen(APointerButNothing game, MusicTrack inherited) {
        this.game = game;
        queueAssets();
        inheritedMusic = inherited != null;
        music = inheritedMusic ? inherited : new MusicTrack(game.audio, Clip.LINKED_TUNE,
                game.assets.get(Clip.LINKED_TUNE.path, Music.class));
        titleFont = game.assets.get(TITLE_FONT, BitmapFont.class);
        headingFont = game.assets.get(HEADING_FONT, BitmapFont.class);
        bodyFont = game.assets.get(BODY_FONT, BitmapFont.class);
        JsonValue data = new JsonReader().parse(Gdx.files.internal("credits.json"));
        title = data.getString("title");
        afterText = data.getString("afterCredit");
        JsonValue sections = data.get("sections");
        headings = new String[sections.size];
        bodies = new String[sections.size];
        offsets = new float[sections.size];
        bodyHeights = new float[sections.size];
        layout.setText(titleFont, title, Color.WHITE, 940f, Align.center, true);
        titleStartY = (720f + layout.height) * 0.5f;
        float cursor = titleStartY + 60f;
        for (int i = 0; i < sections.size; i++) {
            headings[i] = sections.get(i).getString("title");
            bodies[i] = sections.get(i).getString("body");
            offsets[i] = cursor;
            layout.setText(bodyFont, bodies[i], Color.WHITE, 940f, Align.center, true);
            bodyHeights[i] = layout.height;
            cursor += 56f + layout.height + 112f;
        }
        scrollSeconds = TITLE_HOLD_SECONDS + SCROLL_RAMP_SECONDS * 0.5f
            + (cursor + 720f - titleStartY) / SCROLL_SPEED;
        Pixmap map = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        map.setColor(Color.WHITE); map.fill();
        pixel = new Texture(map); map.dispose();
        shapes = new ShapeDrawer(game.batch, new TextureRegion(pixel));
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override public void show() {
        Gdx.input.setInputProcessor(input);
        if (!inheritedMusic) music.play(false, 1.2f);
        // Phần đầu Linked Tune nhỏ hơn phần thân bài: hạ dần khi đi vào credit dài.
        music.fadeToLevel(0.66f, 2f);
    }

    @Override public void render(float delta) {
        float dt = MathUtils.clamp(delta, 0f, 0.1f);
        if (waitingForRelease && !activationHeld()) waitingForRelease = false;
        if (skipRequested) {
            skipRequested = false;
            if (afterCredit) beginExit(); else beginAfterCredit();
        }
        if (afterCredit) {
            afterTime += dt;
            if (afterTime >= AFTER_SECONDS) beginExit();
        } else {
            elapsed += dt;
            if (elapsed >= scrollSeconds) beginAfterCredit();
        }
        if (exitTime >= 0f) exitTime += dt;
        music.update(dt);
        draw();
        if (exitTime >= EXIT_SECONDS) game.openMainMenu();
    }

    private void draw() {
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        viewport.apply();
        Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        HdpiUtils.glScissor(viewport.getScreenX(), viewport.getScreenY(), viewport.getScreenWidth(), viewport.getScreenHeight());
        game.batch.setShader(null);
        game.batch.setColor(Color.WHITE);
        game.batch.setProjectionMatrix(viewport.getCamera().combined);
        game.batch.begin();
        if (afterCredit) {
            float alpha = MathUtils.clamp(afterTime / 1.2f, 0, 1);
            drawText(bodyFont, afterText, 390, alpha);
        } else {
            float origin = titleStartY + scrollDistance();
            drawText(titleFont, title, origin, edgeAlpha(origin));
            if (elapsed > TITLE_HOLD_SECONDS) {
                for (int i = 0; i < headings.length; i++) {
                    float y = origin - offsets[i];
                    drawText(headingFont, headings[i], y, edgeAlpha(y));
                    drawText(bodyFont, bodies[i], y - 56f, edgeAlpha(y - 56f, bodyHeights[i]));
                }
            }
        }
        viewport.unproject(pointer.set(Gdx.input.getX(), Gdx.input.getY()));
        float opacity = skipButton.contains(pointer) ? 0.9f : 0.48f;
        shapes.setColor(Color.BLACK);
        shapes.filledRectangle(skipButton.x, skipButton.y, skipButton.width, skipButton.height);
        shapes.setColor(1, 1, 1, opacity);
        shapes.line(skipButton.x, skipButton.y, skipButton.x + skipButton.width, skipButton.y, 1f);
        layout.setText(bodyFont, afterCredit ? "Màn hình chính" : "Bỏ qua");
        bodyFont.setColor(1, 1, 1, opacity);
        bodyFont.draw(game.batch, layout, skipButton.x + (skipButton.width - layout.width) / 2f, skipButton.y + 34f);
        bodyFont.setColor(Color.WHITE);
        if (exitTime >= 0f) {
            shapes.setColor(0, 0, 0, MathUtils.clamp(exitTime / EXIT_SECONDS, 0, 1));
            shapes.filledRectangle(0, 0, 1280, 720);
        }
        game.batch.end();
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        game.batch.setColor(Color.WHITE);
    }

    private void drawText(BitmapFont font, String text, float y, float alpha) {
        if (alpha <= 0f) return;
        font.setColor(font == titleFont ? 1f : 0.94f,
            font == titleFont ? 1f : 0.95f, font == titleFont ? 1f : 0.94f, alpha);
        layout.setText(font, text, font.getColor(), 940f, Align.center, true);
        font.draw(game.batch, layout, 170f, y);
        font.setColor(Color.WHITE);
    }

    /** Tiêu đề đứng giữa trước; cả khối credit tăng tốc nhẹ từ chính vị trí đó, không cắt sang bố cục khác. */
    private float scrollDistance() {
        float time = Math.max(0f, elapsed - TITLE_HOLD_SECONDS);
        if (time < SCROLL_RAMP_SECONDS) return SCROLL_SPEED * time * time / (2f * SCROLL_RAMP_SECONDS);
        return SCROLL_SPEED * (time - SCROLL_RAMP_SECONDS * 0.5f);
    }

    private static float edgeAlpha(float y) {
        return edgeAlpha(y, 0f);
    }

    // Một mục dài vẫn còn đọc được khi đầu mục đã cuộn lên khỏi khung hình.
    private static float edgeAlpha(float y, float height) {
        return Math.min(MathUtils.clamp(y / 100f, 0, 1), MathUtils.clamp((760f - y + height) / 100f, 0, 1));
    }

    private void beginAfterCredit() {
        if (afterCredit) return;
        afterCredit = true;
        game.progress.markCreditsSeen();
        afterTime = 0f;
        // Linked Tune tiếp tục xuyên suốt cảnh hậu credit; beginExit() mới hạ nhạc để về menu.
    }

    private void beginExit() {
        if (exitTime >= 0f) return;
        exitTime = 0f;
        music.fadeOut(EXIT_SECONDS);
    }

    private boolean activationHeld() {
        return Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isKeyPressed(Input.Keys.ENTER)
                || Gdx.input.isKeyPressed(Input.Keys.ESCAPE) || Gdx.input.isButtonPressed(Input.Buttons.LEFT);
    }

    @Override public void resize(int width, int height) {
        if (width > 0 && height > 0) viewport.update(width, height, true);
    }

    @Override public void hide() {
        music.stop();
        if (Gdx.input.getInputProcessor() == input) Gdx.input.setInputProcessor(null);
    }

    @Override public void dispose() {
        if (disposed) return;
        disposed = true;
        hide();
        pixel.dispose();
    }

    private void queueAssets() {
        MenuView.queueFont(game, TITLE_FONT, TITLE_FONT_SIZE, 0f);
        MenuView.queueFont(game, HEADING_FONT, 36, 0f);
        MenuView.queueFont(game, BODY_FONT, 25, 0f);
        if (!game.assets.isLoaded(Clip.LINKED_TUNE.path)) game.assets.load(Clip.LINKED_TUNE.path, Music.class);
        game.assets.finishLoading();
    }
}
