package com.tofpinger.apbn.intro;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Nạp và quản lý ảnh, hai file âm thanh được phép và font của game.
 *
 * Tạo trong ApplicationListener.create() (cần Gdx.files), gọi load() một lần, dispose() khi thoát.
 * Không có asset thay thế: asset thiếu hoặc font thiếu glyph thì load() ném IllegalStateException
 * nêu rõ đường dẫn / ký tự. Không phát âm thanh trong class này.
 *
 * Danh sách asset lấy từ GameConfig.ALL_REQUIRED_ASSET_PATHS: .png/.jpg/.jpeg nạp thành Texture,
 * .ogg nạp thành Sound (chỉ hai file được phép), riêng GameConfig.FONT_TTF được xử lý như font.
 */
public final class AssetCatalog implements Disposable {

    /** Cỡ font khi sinh bằng FreeType (px, cho thế giới 1920 x 1080); co giãn lúc vẽ bằng setScale(...). */
    private static final int FONT_SIZE_PX = 72;

    private final AssetManager manager = new AssetManager();
    private final List<String> texturePaths = new ArrayList<String>();
    private final List<String> soundPaths = new ArrayList<String>();

    private BitmapFont font;
    private boolean loaded;

    /**
     * Kiểm tra asset bắt buộc, nạp ảnh + âm thanh bằng AssetManager rồi tạo font.
     * Đồng bộ (finishLoading).
     *
     * @throws IllegalStateException nếu thiếu asset/font, font thiếu glyph, hoặc load() gọi lần hai
     */
    public void load() {
        if (loaded) {
            throw new IllegalStateException("AssetCatalog: load() đã được gọi.");
        }

        boolean freeType = isRuntimeFreeTypeSupported();
        String fontPath = freeType ? GameConfig.FONT_TTF : prebuiltFontPath();

        classifyRequiredPaths();
        if (GameConfig.USE_FLOWER_CLOSEUP_IMAGE
                && !texturePaths.contains(GameConfig.FLOWER_CLOSEUP_IMAGE)) {
            texturePaths.add(GameConfig.FLOWER_CLOSEUP_IMAGE);
        }

        List<String> missing = new ArrayList<String>();
        for (String path : texturePaths) {
            addIfMissing(missing, path);
        }
        for (String path : soundPaths) {
            addIfMissing(missing, path);
        }
        addIfMissing(missing, fontPath);
        if (!missing.isEmpty()) {
            StringBuilder sb = new StringBuilder("AssetCatalog: thiếu asset bắt buộc (đường dẫn internal):");
            for (String path : missing) {
                sb.append("\n  - ").append(path);
            }
            throw new IllegalStateException(sb.toString());
        }

        TextureLoader.TextureParameter textureParameter = new TextureLoader.TextureParameter();
        textureParameter.minFilter = Texture.TextureFilter.Linear;
        textureParameter.magFilter = Texture.TextureFilter.Linear;
        for (String path : texturePaths) {
            manager.load(path, Texture.class, textureParameter);
        }
        for (String path : soundPaths) {
            manager.load(path, Sound.class);
        }
        manager.finishLoading();

        BitmapFont created = freeType ? createFreeTypeFont() : loadPrebuiltFont(fontPath);
        try {
            verifyGlyphs(created, fontPath);
        } catch (RuntimeException e) {
            created.dispose();
            throw e;
        }
        font = created;
        loaded = true;
    }

    public boolean isLoaded() {
        return loaded;
    }

    /** Cánh của bông Poynting theo thứ tự vẽ từ lớp trong ra lớp ngoài. */
    public Texture getPetalTexture(int index) {
        requireLoaded();
        if (index < 0 || index >= GameConfig.PETAL_COUNT) {
            throw new IllegalArgumentException("AssetCatalog: chỉ số cánh hoa " + index
                    + " ngoài khoảng 0.." + (GameConfig.PETAL_COUNT - 1) + ".");
        }
        return manager.get(GameConfig.PETAL_IMAGE_PATHS.get(index), Texture.class);
    }

    public Texture getBloomBaseBackTexture() {
        return getTexture(GameConfig.BLOOM_BASE_BACK_IMAGE);
    }

    public Texture getBloomBaseFrontTexture() {
        return getTexture(GameConfig.BLOOM_BASE_FRONT_IMAGE);
    }

    public Texture getBloomCoreTexture() {
        return getTexture(GameConfig.BLOOM_CORE_IMAGE);
    }

    public Texture getFlowerCloseupTexture() {
        return getTexture(GameConfig.FLOWER_CLOSEUP_IMAGE);
    }

    /** Ảnh bất kỳ đã khai báo trong GameConfig.ALL_REQUIRED_ASSET_PATHS. */
    public Texture getTexture(String path) {
        requireLoaded();
        if (path == null || !texturePaths.contains(path)) {
            throw new IllegalArgumentException("AssetCatalog: ảnh \"" + path
                    + "\" không nằm trong danh sách asset bắt buộc đã nạp.");
        }
        return manager.get(path, Texture.class);
    }

    public Sound getFanSound() {
        requireLoaded();
        return manager.get(GameConfig.SOUND_FAN, Sound.class);
    }

    public Sound getGlassCrackSound() {
        requireLoaded();
        return manager.get(GameConfig.SOUND_GLASS_CRACK, Sound.class);
    }

    /** Font chữ trắng, không viền, không bóng. Không tự dispose font này. */
    public BitmapFont getFont() {
        requireLoaded();
        return font;
    }

    @Override
    public void dispose() {
        if (font != null) {
            font.dispose();
            font = null;
        }
        manager.dispose();
        texturePaths.clear();
        soundPaths.clear();
        loaded = false;
    }

    // ------------------------------------------------------------------ nội bộ

    private void requireLoaded() {
        if (!loaded) {
            throw new IllegalStateException("AssetCatalog: chua gọi load() hoac load() da that bai.");
        }
    }

    private static void addIfMissing(List<String> missing, String path) {
        if (!Gdx.files.internal(path).exists()) {
            missing.add(path);
        }
    }

    private void classifyRequiredPaths() {
        texturePaths.clear();
        soundPaths.clear();
        for (String path : GameConfig.ALL_REQUIRED_ASSET_PATHS) {
            if (path.equals(GameConfig.FONT_TTF)) {
                continue; // font được xử lý riêng
            }
            String lower = path.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
                texturePaths.add(path);
            } else if (lower.endsWith(".ogg")) {
                if (!GameConfig.AUDIO_PATHS.contains(path)) {
                    throw new IllegalStateException("AssetCatalog: âm thanh \"" + path
                            + "\" không nằm trong hai file được phép (fan.ogg, glass_crack.ogg).");
                }
                soundPaths.add(path);
            } else {
                throw new IllegalStateException("AssetCatalog: không hỗ trợ loại asset của \"" + path + "\".");
            }
        }
    }

    /** FreeType chạy runtime trên Desktop, Android và iOS; backend khác (ví dụ WebGL) dùng font dựng sẵn. */
    private static boolean isRuntimeFreeTypeSupported() {
        Application.ApplicationType type = Gdx.app.getType();
        return type == Application.ApplicationType.Desktop
                || type == Application.ApplicationType.Android
                || type == Application.ApplicationType.iOS;
    }

    /** NotoSans-Regular.ttf -> NotoSans-Regular.fnt (kèm các trang .png do .fnt tham chiếu). */
    private static String prebuiltFontPath() {
        String ttf = GameConfig.FONT_TTF;
        int dot = ttf.lastIndexOf('.');
        return (dot < 0 ? ttf : ttf.substring(0, dot)) + ".fnt";
    }

    /**
     * Tập glyph = FreeTypeFontGenerator.DEFAULT_CHARS + toàn bộ ký tự DialogueRenderer,
     * chuẩn hóa NFC và bỏ trùng.
     */
    private static String buildFontCharacters() {
        String raw = FreeTypeFontGenerator.DEFAULT_CHARS + DialogueRenderer.allGlyphCharacters();
        String nfc = Normalizer.normalize(raw, Normalizer.Form.NFC);
        Set<Integer> seen = new HashSet<Integer>();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < nfc.length(); ) {
            int cp = nfc.codePointAt(i);
            i += Character.charCount(cp);
            if (seen.add(cp)) {
                sb.appendCodePoint(cp);
            }
        }
        return sb.toString();
    }

    private static BitmapFont createFreeTypeFont() {
        FreeTypeFontGenerator generator =
                new FreeTypeFontGenerator(Gdx.files.internal(GameConfig.FONT_TTF));
        try {
            FreeTypeFontParameter parameter = new FreeTypeFontParameter();
            parameter.size = FONT_SIZE_PX;
            parameter.characters = buildFontCharacters();
            parameter.color = Color.WHITE;
            parameter.borderWidth = 0f;
            parameter.shadowOffsetX = 0;
            parameter.shadowOffsetY = 0;
            parameter.minFilter = Texture.TextureFilter.Linear;
            parameter.magFilter = Texture.TextureFilter.Linear;
            parameter.genMipMaps = false;
            parameter.incremental = false;
            return generator.generateFont(parameter);
        } finally {
            generator.dispose();
        }
    }

    private static BitmapFont loadPrebuiltFont(String fntPath) {
        BitmapFont prebuilt = new BitmapFont(Gdx.files.internal(fntPath));
        prebuilt.setColor(Color.WHITE);
        Array<TextureRegion> regions = prebuilt.getRegions();
        for (int i = 0; i < regions.size; i++) {
            regions.get(i).getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        }
        return prebuilt;
    }

    /** Mọi ký tự của DialogueRenderer (sau NFC) phải có glyph thật trong font. */
    private static void verifyGlyphs(BitmapFont candidate, String fontPath) {
        String required = Normalizer.normalize(DialogueRenderer.allGlyphCharacters(), Normalizer.Form.NFC);
        BitmapFont.BitmapFontData data = candidate.getData();
        StringBuilder missing = new StringBuilder();
        for (int i = 0; i < required.length(); ) {
            int cp = required.codePointAt(i);
            i += Character.charCount(cp);
            boolean present = cp <= 0xFFFF && data.getGlyph((char) cp) != null;
            if (!present) {
                missing.append("\n  - ").append(new String(Character.toChars(cp)))
                        .append(String.format(Locale.ROOT, " (U+%04X)", cp));
            }
        }
        if (missing.length() > 0) {
            throw new IllegalStateException("AssetCatalog: font \"" + fontPath
                    + "\" thiếu glyph cho các ký tự:" + missing);
        }
    }
}
