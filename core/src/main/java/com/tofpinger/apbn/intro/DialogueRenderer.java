package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Quản lý danh mục và hiển thị lời thoại theo ID bằng font của AssetCatalog.
 *
 * Chữ mặc định trắng; riêng dòng ACCESS DENIED dùng đỏ sáng. Khung thoại là hình chữ nhật đen
 * bán trong suốt được vẽ trực tiếp bằng ShapeRenderer. Chuỗi được chuẩn hóa NFC trước khi đo và vẽ, tự xuống dòng trong vùng
 * an toàn của viewport và tự thu nhỏ nếu vẫn tràn. Chữ hiện dần trên bố cục của cả câu để
 * vị trí và xuống dòng không thay đổi trong lúc chạy chữ.
 *
 * Gọi draw/drawAt SAU khi đã vẽ ảnh và lớp phủ, trong lúc batch đang begin(). Class tự đặt projection
 * của batch theo viewport được truyền vào rồi khôi phục. Chữ cố định theo màn hình: nếu camera
 * orthographic có zoom, cỡ chữ và vùng an toàn được bù theo zoom.
 *
 * Font thuộc về AssetCatalog; ShapeRenderer của khung thoại do class này dispose.
 */
public final class DialogueRenderer implements Disposable {

    // ---- Dẫn chuyện ----
    public static final String NARRATOR_INTRO = "narrator.intro";

    // ---- Tìm bông hoa ----
    public static final String POYNTING_CALL = "poynting.call";
    public static final String POYNTING_SEARCH_LONG = "poynting.search_long";

    // ---- Kéo cánh hoa ----
    public static final String POYNTING_PETAL_PULL = "poynting.petal_pull";
    public static final String POYNTING_HESITATE = "poynting.hesitate";

    // ---- Cảnh báo ----
    public static final String POYNTING_DANGER = "poynting.danger";

    // ---- Sau khi được cứu ----
    public static final String POYNTING_RESCUED_1 = "poynting.rescued.1";
    public static final String POYNTING_RESCUED_2 = "poynting.rescued.2";
    public static final String POYNTING_RESCUED_3 = "poynting.rescued.3";

    // ---- Hoán đổi con trỏ ----
    public static final String POYNTING_SWAP_PROPOSE = "poynting.swap.propose";
    public static final String POYNTING_SWAP_TOUCH_ME = "poynting.swap.touch_me";
    public static final String SYSTEM_ACCESS_DENIED = "system.access_denied";

    // ---- Lời kể ----
    public static final String POYNTING_STORY_ADMIN = "poynting.story.admin";
    public static final String POYNTING_STORY_HOLE = "poynting.story.hole";
    public static final String POYNTING_STORY_SYSTEM_ALTERED = "poynting.story.system_altered";

    // ---- Cảnh cửa sổ ----
    public static final String POYNTING_WINDOW_LIFT = "poynting.window.lift";
    public static final String POYNTING_WINDOW_IDEA = "poynting.window.idea";
    public static final String POYNTING_WINDOW_THROW = "poynting.window.throw";
    public static final String POYNTING_WINDOW_CRACKED = "poynting.window.cracked";
    public static final String POYNTING_WINDOW_ALMOST = "poynting.window.almost";

    private static final Map<String, String> LINES = new LinkedHashMap<String, String>();
    private static final String GLYPH_CHARACTERS;

    static {
        register(NARRATOR_INTRO,
                "Trong một căn phòng gần như chẳng bao giờ mở cửa, có một thứ vẫn luôn chờ được tìm thấy.");

        register(POYNTING_CALL,
                "Cứu với...! Có ai ở đó không?! Làm ơn... có ai nghe thấy mình không? Cứu mình với!");
        register(POYNTING_SEARCH_LONG,
                "Ở đây...! Mình ở ngay đây! Làm ơn, đừng đi mất mà...");

        register(POYNTING_PETAL_PULL,
                "Mấy cánh hoa... chúng giữ chặt mình quá! Cậu kéo chúng ra giúp mình đi... Làm ơn! Mình muốn thoát khỏi đây!");
        register(POYNTING_HESITATE,
                "Đúng rồi... cánh hoa đó! Cậu kéo nó ra giúp mình nhé...");

        register(POYNTING_DANGER,
                "A! Đừng, đừng động đậy! Bọn chúng đang nhìn về phía này... Cậu đứng yên một lát nhé!");

        register(POYNTING_RESCUED_1,
                "Ơ... Có ai ở đó sao? Cậu... cũng là một con trỏ à?!");
        register(POYNTING_RESCUED_2,
                "Mình tên là Poynting. Mình chẳng nhớ đã ở đây bao lâu nữa.");
        register(POYNTING_RESCUED_3,
                "Cậu có thể đi tới bất cứ đâu sao? Mình chưa từng làm được như thế.");

        register(POYNTING_SWAP_PROPOSE,
                "Nếu mình trở thành cậu... Mình có thể ra ngoài không nhỉ? Cho mình thử đi...");
        register(POYNTING_SWAP_TOUCH_ME, "Chạm vào mình đi!!");
        register(SYSTEM_ACCESS_DENIED,
                "ACCESS DENIED\nYou do not have permission to replace the current mouse cursor.\nPlease contact your system administrator.");

        register(POYNTING_STORY_ADMIN,
                "Lại là ông ta... Người quản trị chính là kẻ đã nhốt mình ở đây.");
        register(POYNTING_STORY_HOLE,
                "Ngày trước, căn phòng có một cái lỗ nhỏ. Mình từng chui qua đó. Nhưng ông ta bắt được mình, bịt kín lỗ rồi nhốt mình trong đám hoa này.");
        register(POYNTING_STORY_SYSTEM_ALTERED,
                "Hệ thống này đã bị ông ta sửa lại. Nếu không thể hoán đổi... có lẽ chúng ta phải tìm đường ra khỏi chính hệ thống này!!");

        register(POYNTING_WINDOW_LIFT,
                "Mình không tự đi được... Cậu nhấc mình lên thử xem!");
        register(POYNTING_WINDOW_IDEA,
                "Khoan đã... Nhìn kìa! Khung cửa sổ ấy! Hay là... chúng ta thử phá nó?");
        register(POYNTING_WINDOW_THROW,
                "Ném mình ra đấy đi! Đừng lo cho mình... cứ ném mạnh lên!");
        register(POYNTING_WINDOW_CRACKED,
                "Kính nứt rồi!! Ném mình vào chỗ đó thêm lần nữa đi!");
        register(POYNTING_WINDOW_ALMOST,
                "Sắp được rồi...! Một lần nữa thôi! Làm ơn!");

        GLYPH_CHARACTERS = buildGlyphCharacters();
    }

    private static void register(String id, String text) {
        if (LINES.containsKey(id)) {
            throw new IllegalStateException("DialogueRenderer: trùng ID lời thoại \"" + id + "\".");
        }
        LINES.put(id, Normalizer.normalize(text, Normalizer.Form.NFC));
    }

    private static String buildGlyphCharacters() {
        Set<Integer> codePoints = new TreeSet<Integer>();
        for (String text : LINES.values()) {
            for (int i = 0; i < text.length(); ) {
                int cp = text.codePointAt(i);
                i += Character.charCount(cp);
                if (!Character.isISOControl(cp)) { // bỏ '\n' và ký tự điều khiển khác
                    codePoints.add(cp);
                }
            }
        }
        for (String speaker : new String[] {"Dẫn chuyện", "Poynting", "SYSTEM"}) {
            for (int i = 0; i < speaker.length(); ) {
                int cp = speaker.codePointAt(i);
                i += Character.charCount(cp);
                codePoints.add(cp);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int cp : codePoints) {
            sb.appendCodePoint(cp);
        }
        return sb.toString();
    }

    /**
     * Lấy lời thoại (đã NFC) theo ID. Dòng mới được biểu diễn bằng '\n'.
     *
     * @throws IllegalArgumentException nếu ID null hoặc không tồn tại
     */
    public static String get(String id) {
        String text = id == null ? null : LINES.get(id);
        if (text == null) {
            throw new IllegalArgumentException("DialogueRenderer: không có lời thoại với ID \"" + id + "\".");
        }
        return text;
    }

    /** Số câu Poynting sẽ hiện tuần tự; lời dẫn và cảnh báo luôn giữ nguyên một trang. */
    public static int getSentencePageCount(String id) {
        String text = get(id);
        String speaker = speakerFor(id, text);
        String pageText = isWarning(id, text) ? text : stripSpeakerPrefix(text, speaker);
        return shouldPaginate(id, text, speaker) ? splitSentences(pageText).length : 1;
    }

    public static boolean contains(String id) {
        return id != null && LINES.containsKey(id);
    }

    /** Tất cả ID theo thứ tự khai báo (chỉ đọc). */
    public static Set<String> ids() {
        return Collections.unmodifiableSet(LINES.keySet());
    }

    /**
     * Mọi ký tự duy nhất thực sự xuất hiện trong danh mục, sắp theo mã Unicode, gồm cả dấu cách;
     * không gồm ký tự điều khiển như '\n'. Dùng làm tập glyph khi tạo BitmapFont.
     */
    public static String allGlyphCharacters() {
        return GLYPH_CHARACTERS;
    }

    private static final Color ACCESS_DENIED_RED = new Color(1f, 51f / 255f, 51f / 255f, 1f);
    private static final Color FRAME_GOLD = new Color(1f, 0.69f, 0.04f, 1f);
    private static final Color FRAME_RULE_GOLD = new Color(1f, 0.78f, 0.28f, 0.52f);
    private static final float SPEAKER_TEXT_SCALE = 0.72f;
    private static final float SPEAKER_LETTER_SPACING = 2f;
    private static final float FRAME_HEADER_MIN_HEIGHT = 56f;
    private static final float FRAME_LINE_BODY_GAP = 32f;
    private static final float WARNING_TEXT_SCALE = 0.82f;
    private static final float WARNING_OVERLAY_ALPHA = 0.12f;
    private static final float TEXT_SHADOW_OFFSET = 1.6f;

    /** Khối chữ bám mép trên của vùng an toàn. */
    public static final int ANCHOR_TOP = 0;
    /** Khối chữ căn giữa theo chiều dọc. */
    public static final int ANCHOR_CENTER = 1;
    /** Khối chữ bám mép dưới của vùng an toàn. */
    public static final int ANCHOR_BOTTOM = 2;

    /** Lề trái/phải của vùng an toàn, theo tỉ lệ chiều rộng viewport. */
    public static final float SAFE_MARGIN_X_RATIO = 0.10f;
    /** Lề trên/dưới của vùng an toàn, theo tỉ lệ chiều cao viewport. */
    public static final float SAFE_MARGIN_Y_RATIO = 0.08f;
    /** Hệ số co giãn mặc định (font sinh ở 72 px, 0.6 ~ 43 px trên thế giới cao 1080). */
    public static final float DEFAULT_TEXT_SCALE = 0.6f;
    /** Cỡ chữ nhỏ nhất khi tự thu nhỏ để vừa vùng an toàn. */
    public static final float MIN_TEXT_SCALE = 0.25f;
    /** Mỗi bước thu nhỏ khi chữ còn tràn. */
    public static final float SHRINK_FACTOR = 0.9f;
    /** Chiều rộng tối đa của khối chữ đặt theo điểm (drawAt), theo tỉ lệ chiều rộng viewport. */
    public static final float POINT_WIDTH_RATIO = 0.6f;
    /** Số ký tự hiển thị mỗi giây. */
    public static final float TYPEWRITER_CHARACTERS_PER_SECOND = 25f;
    public static final float TYPEWRITER_READ_SECONDS = 1f;
    private static final float MAX_TYPEWRITER_DELTA_SECONDS = 0.1f;
    private static final float DIALOGUE_BOX_ALPHA = 0.52f;
    private static final float DIALOGUE_BOX_PADDING_Y = 14f;

    private final AssetCatalog assets;
    private final BitmapFont externalFont;
    private final GlyphLayout layout = new GlyphLayout();
    private final GlyphLayout speakerLayout = new GlyphLayout();
    private final GlyphLayout speakerGlyphLayout = new GlyphLayout();
    private final Matrix4 previousProjection = new Matrix4();
    private final Matrix4 dialogueBoxProjection = new Matrix4();
    private final ShapeRenderer dialogueBoxRenderer = new ShapeRenderer();
    private final Color typewriterColor = new Color(Color.WHITE);
    private String typewriterLineId;
    private float typewriterTime;
    private boolean typewriterComplete;
    private float typewriterReadTime;
    private long lastTypewriterFrame = -1L;
    private String pagedLineId;
    private String pagedSourceText;
    private String[] sentencePages = new String[0];
    private int sentencePageIndex;

    // Vùng nhìn thấy và vùng an toàn của viewport hiện tại (đơn vị thế giới), tính lại mỗi lần vẽ.
    private float zoom;
    private float viewWidth;
    private float viewHeight;
    private float viewBottom;
    private float safeLeft;
    private float safeRight;
    private float safeBottom;
    private float safeTop;
    private float viewCenterX;
    private float viewCenterY;
    private float previousScaleX;
    private float previousScaleY;

    public DialogueRenderer(AssetCatalog assets) {
        if (assets == null) {
            throw new IllegalArgumentException("DialogueRenderer: AssetCatalog không được null.");
        }
        this.assets = assets;
        this.externalFont = null;
    }

    /** Dùng cùng kiểu thoại cho màn độc lập tự sở hữu font, không nạp AssetCatalog của Intro. */
    public DialogueRenderer(BitmapFont font) {
        if (font == null) {
            throw new IllegalArgumentException("DialogueRenderer: font không được null.");
        }
        this.assets = null;
        this.externalFont = font;
    }

    /** Thoại ngoài danh mục Intro, giữ nguyên khung, font, vùng an toàn và hiệu ứng chạy chữ. */
    public void drawText(SpriteBatch batch, Viewport viewport, String key, String text,
                         int anchor, Color color, boolean showBox) {
        drawText(batch, viewport, key, text, anchor, color, DEFAULT_TEXT_SCALE, showBox);
    }

    /** Như trên với cỡ chữ riêng cho từng màn hình. */
    public void drawText(SpriteBatch batch, Viewport viewport, String key, String text,
                         int anchor, Color color, float scale, boolean showBox) {
        if (key == null || text == null || color == null) {
            throw new IllegalArgumentException("DialogueRenderer: lời thoại không hợp lệ.");
        }
        if (anchor != ANCHOR_TOP && anchor != ANCHOR_CENTER && anchor != ANCHOR_BOTTOM) {
            throw new IllegalArgumentException("DialogueRenderer: anchor không hợp lệ: " + anchor);
        }
        begin(batch, viewport);
        BitmapFont font = prepareFont();
        boolean warning = isWarning(key, text);
        String speaker = showBox && !warning ? speakerFor(key, text) : null;
        String displayText = speaker == null ? text : stripSpeakerPrefix(text, speaker);
        displayText = prepareVisiblePage(key, displayText, speaker);
        float safeWidth = safeRight - safeLeft;
        float safeHeight = safeTop - safeBottom;
        fitLayout(font, Normalizer.normalize(displayText, Normalizer.Form.NFC),
                warning ? ACCESS_DENIED_RED : color,
                warning ? WARNING_TEXT_SCALE : scale, safeWidth, safeWidth, safeHeight);
        float headerHeight = speaker == null ? 0f : prepareSpeakerLayout(font, speaker);
        int drawAnchor = warning ? ANCHOR_CENTER : anchor;
        float topY;
        switch (drawAnchor) {
            case ANCHOR_TOP: topY = safeTop - headerHeight; break;
            case ANCHOR_BOTTOM: topY = safeBottom + layout.height; break;
            default: topY = viewCenterY + (layout.height - headerHeight) * 0.5f; break;
        }
        if (showBox && !warning) drawDialogueBox(batch, font, topY, speaker, headerHeight,
                drawAnchor == ANCHOR_BOTTOM);
        if (warning) drawWarningOverlay(batch);
        drawTypewriter(batch, font, key, safeLeft, topY);
        end(batch, font);
    }

    /** Bắt đầu lại hiệu ứng chữ khi một cảnh được phát lại. */
    public void resetReveal() {
        typewriterLineId = null;
        typewriterTime = 0f;
        typewriterComplete = false;
        typewriterReadTime = 0f;
        lastTypewriterFrame = -1L;
        pagedLineId = null;
        pagedSourceText = null;
        sentencePages = new String[0];
        sentencePageIndex = 0;
    }

    /** Vẽ lời thoại theo ID, căn giữa ngang trong vùng an toàn, dọc theo anchor, cỡ mặc định. */
    public void draw(SpriteBatch batch, Viewport viewport, String id, int anchor) {
        draw(batch, viewport, id, anchor, DEFAULT_TEXT_SCALE);
    }

    /** Như trên với hệ số co giãn chữ tùy chọn. */
    public void draw(SpriteBatch batch, Viewport viewport, String id, int anchor, float scale) {
        if (anchor != ANCHOR_TOP && anchor != ANCHOR_CENTER && anchor != ANCHOR_BOTTOM) {
            throw new IllegalArgumentException("DialogueRenderer: anchor không hợp lệ: " + anchor);
        }
        begin(batch, viewport);
        BitmapFont font = prepareFont();
        float safeWidth = safeRight - safeLeft;
        float safeHeight = safeTop - safeBottom;
        String text = normalizedText(id);
        boolean warning = isWarning(id, text);
        String speaker = warning ? null : speakerFor(id, text);
        String visibleText = speaker == null ? text : stripSpeakerPrefix(text, speaker);
        visibleText = prepareVisiblePage(id, visibleText, speaker);
        fitLayout(font, visibleText,
                lineColor(id), warning ? WARNING_TEXT_SCALE : scale,
                safeWidth, safeWidth, safeHeight);
        float headerHeight = speaker == null ? 0f : prepareSpeakerLayout(font, speaker);

        float topY;
        int drawAnchor = warning ? ANCHOR_CENTER : anchor;
        switch (drawAnchor) {
            case ANCHOR_TOP:
                topY = safeTop - headerHeight;
                break;
            case ANCHOR_BOTTOM:
                topY = safeBottom + layout.height;
                break;
            default:
                topY = viewCenterY + (layout.height - headerHeight) * 0.5f;
                break;
        }
        if (!warning) {
            drawDialogueBox(batch, font, topY, speaker, headerHeight,
                    drawAnchor == ANCHOR_BOTTOM);
        }
        if (warning) drawWarningOverlay(batch);
        drawTypewriter(batch, font, id, safeLeft, topY);
        end(batch, font);
    }

    /**
     * Vẽ lời thoại căn giữa quanh một điểm (toạ độ thế giới của viewport). Khối chữ bị kẹp
     * để luôn nằm trong vùng an toàn.
     */
    public void drawAt(SpriteBatch batch, Viewport viewport, String id,
                       float centerX, float centerY, float scale) {
        begin(batch, viewport);
        BitmapFont font = prepareFont();
        float safeWidth = safeRight - safeLeft;
        float safeHeight = safeTop - safeBottom;
        float wrapWidth = Math.min(safeWidth, viewWidth * POINT_WIDTH_RATIO);
        String text = normalizedText(id);
        boolean warning = isWarning(id, text);
        String speaker = warning ? null : speakerFor(id, text);
        String visibleText = speaker == null ? text : stripSpeakerPrefix(text, speaker);
        visibleText = prepareVisiblePage(id, visibleText, speaker);
        fitLayout(font, visibleText,
                lineColor(id), warning ? WARNING_TEXT_SCALE : scale,
                wrapWidth, safeWidth, safeHeight);
        float headerHeight = speaker == null ? 0f : prepareSpeakerLayout(font, speaker);

        float x = (warning ? viewCenterX : centerX) - wrapWidth * 0.5f;
        x = Math.min(x, safeRight - wrapWidth);
        x = Math.max(x, safeLeft);

        float targetCenterY = warning ? viewCenterY : centerY;
        float topY = targetCenterY + (layout.height - headerHeight) * 0.5f;
        topY = Math.min(topY, safeTop - headerHeight);
        topY = Math.max(topY, safeBottom + layout.height);

        if (!warning) {
            drawDialogueBox(batch, font, topY, speaker, headerHeight, false);
        }
        if (warning) drawWarningOverlay(batch);
        drawTypewriter(batch, font, id, x, topY);
        end(batch, font);
    }

    /** Vẽ chữ bám mép dưới trong một vùng ngang có thể chỉnh, với lề an toàn riêng cho cảnh. */
    public void drawAtBottomInRegion(SpriteBatch batch, Viewport viewport, String id, float centerX,
                                    float scale, float widthRatio,
                                    float safeMarginXRatio, float safeMarginYRatio) {
        if (widthRatio <= 0f || widthRatio > 1f
                || safeMarginXRatio < 0f || safeMarginXRatio >= 0.5f
                || safeMarginYRatio < 0f || safeMarginYRatio >= 0.5f) {
            throw new IllegalArgumentException("DialogueRenderer: kích thước vùng thoại không hợp lệ.");
        }
        begin(batch, viewport);

        float marginX = viewWidth * safeMarginXRatio;
        float marginY = viewHeight * safeMarginYRatio;
        Camera camera = viewport.getCamera();
        safeLeft = camera.position.x - viewWidth * 0.5f + marginX;
        safeRight = camera.position.x + viewWidth * 0.5f - marginX;
        safeBottom = viewBottom + marginY;
        safeTop = viewCenterY + viewHeight * 0.5f - marginY;

        BitmapFont font = prepareFont();
        float safeWidth = safeRight - safeLeft;
        float safeHeight = safeTop - safeBottom;
        float wrapWidth = Math.min(safeWidth, viewWidth * widthRatio);
        String text = normalizedText(id);
        boolean warning = isWarning(id, text);
        String speaker = warning ? null : speakerFor(id, text);
        String visibleText = prepareVisiblePage(id, stripSpeakerPrefix(text, speaker), speaker);
        fitLayout(font, visibleText, warning ? ACCESS_DENIED_RED : lineColor(id),
                warning ? WARNING_TEXT_SCALE : scale,
                wrapWidth, safeWidth, safeHeight);
        float headerHeight = prepareSpeakerLayout(font, speaker);

        float x = (warning ? viewCenterX : centerX) - wrapWidth * 0.5f;
        x = Math.min(x, safeRight - wrapWidth);
        x = Math.max(x, safeLeft);
        float topY = warning ? viewCenterY + layout.height * 0.5f : safeBottom + layout.height;
        if (!warning) drawDialogueBox(batch, font, topY, speaker, headerHeight, true);
        if (warning) drawWarningOverlay(batch);
        drawTypewriter(batch, font, id, x, topY);
        end(batch, font);
    }

    /** True khi cú bấm vừa hiện hết câu; caller tiêu thụ cú bấm này và chưa chuyển câu. */
    public boolean revealAll(String id) {
        if (id == null) return false;
        // Cảnh báo không phản hồi thao tác bấm; các câu tự chuyển sau thời gian đọc.
        if (isWarning(id, LINES.get(id))) return true;
        long frame = Gdx.graphics.getFrameId();
        if (id.equals(typewriterLineId) && frame <= lastTypewriterFrame + 1L && typewriterComplete) {
            if (advanceSentencePage(id, frame)) return true;
            return false;
        }
        typewriterLineId = id;
        typewriterComplete = true;
        typewriterTime = 0f;
        typewriterReadTime = 0f;
        lastTypewriterFrame = frame;
        return true;
    }

    /** Không tự đóng câu thường khi chữ chưa hiện hết hoặc người chơi chưa có thời gian đọc. */
    public boolean canAutoAdvance(String id) {
        if (id == null || !id.equals(typewriterLineId) || !typewriterComplete
                || typewriterReadTime < TYPEWRITER_READ_SECONDS) {
            return false;
        }
        return !advanceSentencePage(id, Gdx.graphics.getFrameId());
    }

    // ------------------------------------------------------------------ nội bộ

    /** Đo cả câu như cũ, nhưng chỉ vẽ số glyph đã tới lượt, kể cả font có nhiều trang texture. */
    private void drawTypewriter(SpriteBatch batch, BitmapFont font, String id, float x, float y) {
        long frame = Gdx.graphics.getFrameId();
        if (!id.equals(typewriterLineId) || frame > lastTypewriterFrame + 1L) {
            typewriterLineId = id;
            typewriterTime = 0f;
            // Cảnh báo hiện toàn bộ ngay ở khung hình đầu tiên.
            typewriterComplete = isWarning(id, LINES.get(id));
            typewriterReadTime = 0f;
        } else if (frame != lastTypewriterFrame) {
            float delta = Math.max(0f,
                    Math.min(Gdx.graphics.getDeltaTime(), MAX_TYPEWRITER_DELTA_SECONDS));
            if (typewriterComplete) {
                typewriterReadTime += delta;
            } else {
                typewriterTime += delta;
            }
        }
        lastTypewriterFrame = frame;

        int visibleGlyphs = typewriterComplete ? layout.glyphCount : Math.min(layout.glyphCount,
                (int) (typewriterTime * TYPEWRITER_CHARACTERS_PER_SECOND));
        if (visibleGlyphs == layout.glyphCount) typewriterComplete = true;
        if (visibleGlyphs > 0) {
            BitmapFontCache cache = font.getCache();
            if (!isWarning(id, LINES.get(id))) {
                float shadow = TEXT_SHADOW_OFFSET * zoom;
                cache.setText(layout, x - shadow, y);
                cache.setColors(0f, 0f, 0f, 0.9f);
                cache.draw(batch, 0, visibleGlyphs);
                cache.setText(layout, x + shadow, y);
                cache.setColors(0f, 0f, 0f, 0.9f);
                cache.draw(batch, 0, visibleGlyphs);
                cache.setText(layout, x, y - shadow);
                cache.setColors(0f, 0f, 0f, 0.9f);
                cache.draw(batch, 0, visibleGlyphs);
                cache.setText(layout, x, y + shadow);
                cache.setColors(0f, 0f, 0f, 0.9f);
                cache.draw(batch, 0, visibleGlyphs);
            }
            cache.setText(layout, x, y);
            cache.setColors(typewriterColor);
            cache.draw(batch, 0, visibleGlyphs);
        }
        if (typewriterComplete && hasNextSentencePage(id)
                && typewriterReadTime >= TYPEWRITER_READ_SECONDS) {
            advanceSentencePage(id, frame);
        }
    }

    private void begin(SpriteBatch batch, Viewport viewport) {
        if (batch == null || viewport == null) {
            throw new IllegalArgumentException("DialogueRenderer: batch và viewport không được null.");
        }
        if (!batch.isDrawing()) {
            throw new IllegalStateException("DialogueRenderer: batch.begin() phải được gọi trước khi vẽ chữ.");
        }
        Camera camera = viewport.getCamera();
        zoom = camera instanceof OrthographicCamera ? ((OrthographicCamera) camera).zoom : 1f;
        viewWidth = viewport.getWorldWidth() * zoom;
        viewHeight = viewport.getWorldHeight() * zoom;
        viewBottom = camera.position.y - viewHeight * 0.5f;
        float marginX = viewWidth * SAFE_MARGIN_X_RATIO;
        float marginY = viewHeight * SAFE_MARGIN_Y_RATIO;
        viewCenterX = camera.position.x;
        viewCenterY = camera.position.y;
        safeLeft = camera.position.x - viewWidth * 0.5f + marginX;
        safeRight = camera.position.x + viewWidth * 0.5f - marginX;
        safeBottom = viewCenterY - viewHeight * 0.5f + marginY;
        safeTop = viewCenterY + viewHeight * 0.5f - marginY;

        previousProjection.set(batch.getProjectionMatrix());
        batch.setProjectionMatrix(camera.combined);
        dialogueBoxProjection.set(camera.combined);
    }

    private BitmapFont prepareFont() {
        BitmapFont font = externalFont != null ? externalFont : assets.getFont();
        previousScaleX = font.getData().scaleX;
        previousScaleY = font.getData().scaleY;
        return font;
    }

    private String prepareVisiblePage(String id, String text, String speaker) {
        long frame = Gdx.graphics.getFrameId();
        boolean staleLine = id.equals(typewriterLineId) && frame > lastTypewriterFrame + 1L;
        if (!id.equals(pagedLineId) || !text.equals(pagedSourceText)) {
            sentencePages = shouldPaginate(id, text, speaker) ? splitSentences(text) : new String[] {text};
            pagedLineId = id;
            pagedSourceText = text;
            sentencePageIndex = 0;
        } else if (staleLine) {
            sentencePageIndex = 0;
        }
        if (sentencePages.length == 0) return text;
        sentencePageIndex = Math.min(sentencePageIndex, sentencePages.length - 1);
        return sentencePages[sentencePageIndex];
    }

    private boolean hasNextSentencePage(String id) {
        return id != null && id.equals(pagedLineId) && sentencePageIndex + 1 < sentencePages.length;
    }

    private boolean advanceSentencePage(String id, long frame) {
        if (!hasNextSentencePage(id)) return false;
        sentencePageIndex++;
        typewriterLineId = id;
        typewriterTime = 0f;
        typewriterComplete = isWarning(id, LINES.get(id));
        typewriterReadTime = 0f;
        lastTypewriterFrame = frame;
        return true;
    }

    private static String[] splitSentences(String text) {
        List<String> pages = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\n') {
                addSentencePage(pages, current);
                i++;
                continue;
            }
            if (c != '.' && c != '!' && c != '?' && c != '\u2026') {
                current.append(c);
                i++;
                continue;
            }

            int end = i + 1;
            boolean hardStop = c == '!' || c == '?';
            int dotCount = c == '.' ? 1 : 0;
            while (end < text.length()) {
                char next = text.charAt(end);
                if (next != '.' && next != '!' && next != '?' && next != '\u2026') break;
                hardStop |= next == '!' || next == '?';
                if (next == '.') dotCount++;
                end++;
            }
            boolean leadingEllipsis = current.toString().trim().isEmpty();
            current.append(text, i, end);
            int nextText = end;
            while (nextText < text.length() && Character.isWhitespace(text.charAt(nextText))) nextText++;
            boolean ellipsisStop = dotCount >= 2 || c == '\u2026';
            boolean uppercaseFollows = nextText < text.length()
                    && Character.isUpperCase(text.codePointAt(nextText));
            boolean sentenceEnd = hardStop || dotCount == 1
                    || ellipsisStop && uppercaseFollows && !leadingEllipsis;
            if (sentenceEnd) addSentencePage(pages, current);
            i = end;
            while (sentenceEnd && i < text.length() && Character.isWhitespace(text.charAt(i))) i++;
        }
        addSentencePage(pages, current);
        if (pages.isEmpty()) pages.add(text);
        return pages.toArray(new String[0]);
    }

    private static void addSentencePage(List<String> pages, StringBuilder current) {
        String page = current.toString().trim();
        if (!page.isEmpty()) pages.add(page);
        current.setLength(0);
    }

    private static Color lineColor(String id) {
        return isWarning(id, id == null ? null : LINES.get(id))
                ? ACCESS_DENIED_RED : Color.WHITE;
    }

    private void end(SpriteBatch batch, BitmapFont font) {
        font.getData().setScale(previousScaleX, previousScaleY);
        batch.setProjectionMatrix(previousProjection);
    }

    private float prepareSpeakerLayout(BitmapFont font, String speaker) {
        if (speaker == null || speaker.isEmpty()) {
            speakerLayout.setText(font, "", FRAME_GOLD, 0f, Align.left, false);
            return 28f * zoom;
        }
        float scaleX = font.getData().scaleX;
        float scaleY = font.getData().scaleY;
        font.getData().setScale(scaleX * SPEAKER_TEXT_SCALE, scaleY * SPEAKER_TEXT_SCALE);
        speakerLayout.setText(font, speaker, FRAME_GOLD, 0f, Align.left, false);
        float trackedWidth = 0f;
        for (int i = 0; i < speaker.length(); i++) {
            speakerGlyphLayout.setText(font, String.valueOf(speaker.charAt(i)),
                    FRAME_GOLD, 0f, Align.left, false);
            trackedWidth += speakerGlyphLayout.width;
            if (i + 1 < speaker.length()) trackedWidth += SPEAKER_LETTER_SPACING * zoom;
        }
        speakerLayout.width = trackedWidth;
        font.getData().setScale(scaleX, scaleY);
        return Math.max(FRAME_HEADER_MIN_HEIGHT * zoom,
                speakerLayout.height * 2f + 40f * zoom);
    }

    private static String speakerFor(String key, String text) {
        if (isWarning(key, text)) return "SYSTEM";
        String lowerKey = key == null ? "" : key.toLowerCase(java.util.Locale.ROOT);
        String normalized = text == null ? "" : text.stripLeading();
        if (NARRATOR_INTRO.equals(key) || lowerKey.endsWith("boundary.3")) {
            return "";
        }
        if (lowerKey.startsWith("poynting.") || lowerKey.startsWith("interlude.")
                || lowerKey.startsWith("epilogue.white-void")
                || lowerKey.equals("epilogue.first-petal")
                || normalized.startsWith("Poynting:")) {
            return "Poynting";
        }
        return "";
    }

    private static boolean isWarning(String key, String text) {
        String lowerKey = key == null ? "" : key.toLowerCase(java.util.Locale.ROOT);
        String normalized = text == null ? "" : text.stripLeading().toUpperCase(java.util.Locale.ROOT);
        return SYSTEM_ACCESS_DENIED.equals(key)
                || lowerKey.equals("interlude.crack.system")
                || lowerKey.equals("epilogue.boundary.1")
                || lowerKey.contains("access_denied")
                || lowerKey.endsWith(".warning")
                || normalized.startsWith("SYSTEM")
                || normalized.startsWith("ACCESS DENIED");
    }

    private static boolean shouldPaginate(String id, String text, String speaker) {
        return "Poynting".equals(speaker) && !POYNTING_DANGER.equals(id)
                || isWarning(id, text);
    }

    private static String stripSpeakerPrefix(String text, String speaker) {
        if (text == null || speaker == null) return text;
        String trimmed = text.stripLeading();
        String prefix = "Poynting:";
        if ("Poynting".equals(speaker) && trimmed.startsWith(prefix)) {
            return trimmed.substring(prefix.length()).stripLeading();
        }
        if ("SYSTEM".equals(speaker) && trimmed.startsWith("SYSTEM:")) {
            return trimmed.substring("SYSTEM:".length()).stripLeading();
        }
        return text;
    }

    /** Khung đen mờ giữ độ tương phản, kèm tên người nói và đường chỉ vàng. */
    private void drawDialogueBox(SpriteBatch batch, BitmapFont font, float topY, String speaker,
                                 float headerHeight, boolean stickToBottom) {
        float paddingY = DIALOGUE_BOX_PADDING_Y * zoom;
        float boxWidth = viewWidth;
        float boxX = viewCenterX - boxWidth * 0.5f;
        float boxY = stickToBottom ? viewBottom : topY - layout.height - paddingY;
        float boxHeight = stickToBottom
                ? topY + headerHeight + paddingY - boxY
                : layout.height + paddingY * 2f + headerHeight;

        float lineY = topY + FRAME_LINE_BODY_GAP * zoom;
        float diamondRadius = 4f * zoom;
        float sideInset = 15f * zoom;
        float centerX = boxX + boxWidth * 0.5f;
        float labelGap = speaker == null || speaker.isEmpty()
                ? 0f : speakerLayout.width * 0.5f + 16f * zoom;
        float labelBaseline = lineY + speakerLayout.height + 8f * zoom;
        float goldLineHeight = Math.max(1.5f, 2f * zoom);

        int blendSrc = batch.getBlendSrcFunc();
        int blendDst = batch.getBlendDstFunc();
        int blendSrcAlpha = batch.getBlendSrcFuncAlpha();
        int blendDstAlpha = batch.getBlendDstFuncAlpha();
        boolean blendingWasEnabled = Gdx.gl.glIsEnabled(GL20.GL_BLEND);
        boolean shapeDrawing = false;

        batch.end();
        try {
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            dialogueBoxRenderer.setProjectionMatrix(dialogueBoxProjection);
            dialogueBoxRenderer.begin(ShapeRenderer.ShapeType.Filled);
            shapeDrawing = true;
            dialogueBoxRenderer.setColor(0f, 0f, 0f, DIALOGUE_BOX_ALPHA);
            dialogueBoxRenderer.rect(boxX, boxY, boxWidth, boxHeight);
            if (speaker != null && !speaker.isEmpty()) {
                dialogueBoxRenderer.setColor(FRAME_RULE_GOLD);
                if (labelGap > 0f) {
                    dialogueBoxRenderer.rect(boxX + sideInset, lineY - goldLineHeight * 0.5f,
                            Math.max(0f, centerX - labelGap - boxX - sideInset), goldLineHeight);
                    dialogueBoxRenderer.rect(centerX + labelGap, lineY - goldLineHeight * 0.5f,
                            Math.max(0f, boxX + boxWidth - sideInset - centerX - labelGap), goldLineHeight);
                } else {
                    dialogueBoxRenderer.rect(boxX + sideInset, lineY - goldLineHeight * 0.5f,
                            Math.max(0f, boxWidth - sideInset * 2f), goldLineHeight);
                }
                drawDiamond(boxX + sideInset, lineY, diamondRadius);
                drawDiamond(boxX + boxWidth - sideInset, lineY, diamondRadius);
            }
            dialogueBoxRenderer.end();
            shapeDrawing = false;
        } finally {
            if (shapeDrawing) {
                dialogueBoxRenderer.end();
            }
            if (blendingWasEnabled) {
                Gdx.gl.glEnable(GL20.GL_BLEND);
                Gdx.gl.glBlendFuncSeparate(blendSrc, blendDst, blendSrcAlpha, blendDstAlpha);
            } else {
                Gdx.gl.glDisable(GL20.GL_BLEND);
            }
            batch.begin();
        }

        if (speaker != null && !speaker.isEmpty()) {
            float shadow = TEXT_SHADOW_OFFSET * zoom;
            float speakerX = centerX - speakerLayout.width * 0.5f;
            drawTrackedSpeaker(batch, font, speaker, speakerX + shadow, labelBaseline - shadow,
                    0f, 0f, 0f, 0.95f);
            drawTrackedSpeaker(batch, font, speaker, speakerX, labelBaseline, 1f, 1f, 1f, 1f);
        }
    }

    private void drawTrackedSpeaker(SpriteBatch batch, BitmapFont font, String speaker,
                                    float x, float y, float red, float green, float blue, float alpha) {
        float previousScaleX = font.getData().scaleX;
        float previousScaleY = font.getData().scaleY;
        font.getData().setScale(previousScaleX * SPEAKER_TEXT_SCALE,
                previousScaleY * SPEAKER_TEXT_SCALE);
        try {
            BitmapFontCache cache = font.getCache();
            for (int i = 0; i < speaker.length(); i++) {
                String glyph = String.valueOf(speaker.charAt(i));
                speakerGlyphLayout.setText(font, glyph, FRAME_GOLD, 0f, Align.left, false);
                cache.setText(speakerGlyphLayout, x, y);
                cache.setColors(red, green, blue, alpha);
                cache.draw(batch);
                x += speakerGlyphLayout.width;
                if (i + 1 < speaker.length()) x += SPEAKER_LETTER_SPACING * zoom;
            }
        } finally {
            font.getData().setScale(previousScaleX, previousScaleY);
        }
    }

    /** Lớp phủ đỏ rất nhẹ giữ nguyên trong từng khung hình đang hiện cảnh báo. */
    private void drawWarningOverlay(SpriteBatch batch) {
        int blendSrc = batch.getBlendSrcFunc();
        int blendDst = batch.getBlendDstFunc();
        int blendSrcAlpha = batch.getBlendSrcFuncAlpha();
        int blendDstAlpha = batch.getBlendDstFuncAlpha();
        boolean blendingWasEnabled = Gdx.gl.glIsEnabled(GL20.GL_BLEND);
        boolean shapeDrawing = false;

        batch.end();
        try {
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            dialogueBoxRenderer.setProjectionMatrix(dialogueBoxProjection);
            dialogueBoxRenderer.begin(ShapeRenderer.ShapeType.Filled);
            shapeDrawing = true;
            dialogueBoxRenderer.setColor(ACCESS_DENIED_RED.r, ACCESS_DENIED_RED.g,
                    ACCESS_DENIED_RED.b, WARNING_OVERLAY_ALPHA);
            dialogueBoxRenderer.rect(viewCenterX - viewWidth * 0.5f, viewBottom,
                    viewWidth, viewHeight);
            dialogueBoxRenderer.end();
            shapeDrawing = false;
        } finally {
            if (shapeDrawing) {
                dialogueBoxRenderer.end();
            }
            if (blendingWasEnabled) {
                Gdx.gl.glEnable(GL20.GL_BLEND);
                Gdx.gl.glBlendFuncSeparate(blendSrc, blendDst, blendSrcAlpha, blendDstAlpha);
            } else {
                Gdx.gl.glDisable(GL20.GL_BLEND);
            }
            batch.begin();
        }
    }

    private void drawDiamond(float centerX, float centerY, float radius) {
        dialogueBoxRenderer.triangle(centerX, centerY + radius,
                centerX - radius, centerY, centerX, centerY);
        dialogueBoxRenderer.triangle(centerX, centerY + radius,
                centerX, centerY, centerX + radius, centerY);
        dialogueBoxRenderer.triangle(centerX, centerY - radius,
                centerX - radius, centerY, centerX, centerY);
        dialogueBoxRenderer.triangle(centerX, centerY - radius,
                centerX, centerY, centerX + radius, centerY);
    }

    @Override
    public void dispose() {
        dialogueBoxRenderer.dispose();
    }

    private String normalizedText(String id) {
        String text = DialogueRenderer.get(id);
        if (!Normalizer.isNormalized(text, Normalizer.Form.NFC)) {
            text = Normalizer.normalize(text, Normalizer.Form.NFC);
        }
        return text;
    }

    /**
     * Đo và xuống dòng ở cỡ chữ yêu cầu; nếu khối chữ vẫn tràn vùng an toàn thì thu nhỏ dần
     * đến MIN_TEXT_SCALE. Kết thúc với font đang ở đúng hệ số đã dùng để đo, để vẽ khớp.
     */
    private void fitLayout(BitmapFont font, String text, Color color, float requestedScale,
                           float wrapWidth, float safeWidth, float safeHeight) {
        typewriterColor.set(color);
        float scale = requestedScale * zoom;
        float minScale = MIN_TEXT_SCALE * zoom;
        while (true) {
            font.getData().setScale(scale);
            layout.setText(font, text, color, wrapWidth, Align.center, true);
            boolean fits = layout.width <= safeWidth && layout.height <= safeHeight;
            if (fits || scale <= minScale) {
                return;
            }
            scale = Math.max(scale * SHRINK_FACTOR, minScale);
        }
    }
}
