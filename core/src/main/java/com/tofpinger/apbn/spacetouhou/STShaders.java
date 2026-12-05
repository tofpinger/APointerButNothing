package com.tofpinger.apbn.spacetouhou;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;

/** Mã GLSL và cách biên dịch dùng chung; tài nguyên shader vẫn do đối tượng sử dụng dispose. */
final class STShaders {
    private STShaders() { }

    static ShaderProgram createGalaxy() { return compile("galaxy", VERTEX, GALAXY); }
    static ShaderProgram createScreenFilter() { return compile("screen filter", FILTER_VERTEX, SCREEN_FILTER); }
    static ShaderProgram createSilhouette() { return compile("ship silhouette", VERTEX, SILHOUETTE); }
    static ShaderProgram createEndingLight() { return compile("ending light", VERTEX, ENDING_LIGHT); }

    // Kiểm tra lỗi ở một nơi; mỗi lần gọi tạo shader riêng cho đúng vòng đời của screen.
    private static ShaderProgram compile(String name, String vertex, String fragment) {
        ShaderProgram shader = new ShaderProgram(vertex, fragment);
        if (!shader.isCompiled()) {
            String log = shader.getLog();
            shader.dispose();
            throw new IllegalStateException("Touhou " + name + ": " + log);
        }
        return shader;
    }

    // Đặt hình và giữ màu/alpha của SpriteBatch.
    private static final String VERTEX = """
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec4 v_color;
        varying vec2 v_texCoords;
        void main() {
            v_color = a_color;
            v_color.a *= 255.0 / 254.0;
            v_texCoords = a_texCoord0;
            gl_Position = u_projTrans * a_position;
        }
        """;

    // Đặt ảnh chụp toàn màn hình cho bộ lọc.
    private static final String FILTER_VERTEX = """
        attribute vec4 a_position;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projTrans;
        varying vec2 v_texCoords;
        void main() { v_texCoords = a_texCoord0; gl_Position = u_projTrans * a_position; }
        """;

    // Giữ alpha của tàu, thay màu ảnh bằng màu trắng từ batch.
    private static final String SILHOUETTE = """
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec4 v_color;
        varying vec2 v_texCoords;
        uniform sampler2D u_texture;
        void main() {
            float alpha = texture2D(u_texture, v_texCoords).a;
            gl_FragColor = vec4(v_color.rgb, v_color.a * alpha);
        }
        """;

    // Glitch và cú giật trái/phải của đoạn laser.
    private static final String SCREEN_FILTER = """
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec2 v_texCoords;
        uniform sampler2D u_texture;
        uniform float u_time;
        uniform float u_strength;
        uniform vec3 u_impact;
        float randomValue(float n) { return fract(sin(n * 127.1 + 19.7) * 43758.5453); }
        void main() {
            vec2 warped = v_texCoords;
            float recoil = 0.0;
            float wave = 0.0;
            if (u_impact.z > 0.001) {
                float direction = u_impact.x;
                float progress = u_impact.y;
                float power = u_impact.z;
                recoil = sin(progress * 6.283185) * exp(-progress * 3.5) * power;
                warped.x -= direction * recoil * 0.035;
                float fromEdge = direction > 0.0 ? 1.0 - v_texCoords.x : v_texCoords.x;
                wave = exp(-pow((fromEdge - progress * 1.25) / 0.028, 2.0)) * (1.0 - progress) * power;
                warped.x += direction * wave * 0.012;
            }
            float frame = floor(u_time * 14.0);
            float band = floor(v_texCoords.y * 38.0);
            float seed = randomValue(band * 17.0 + frame * 23.0);
            float tearing = step(0.68, seed) * (randomValue(band + frame * 5.0) - 0.5);
            float shift = tearing * 0.10 * u_strength;
            float split = (0.002 + abs(tearing) * 0.015) * u_strength + wave * 0.0025 + abs(recoil) * 0.002;
            vec2 uv = clamp(warped + vec2(shift, 0.0), vec2(0.001), vec2(0.999));
            vec2 redUv = vec2(clamp(uv.x + split, 0.001, 0.999), uv.y);
            vec2 blueUv = vec2(clamp(uv.x - split, 0.001, 0.999), uv.y);
            vec4 center = texture2D(u_texture, uv);
            vec3 color = vec3(texture2D(u_texture, redUv).r, center.g, texture2D(u_texture, blueUv).b);
            color += vec3(0.12, 0.10, 0.09) * wave;
            gl_FragColor = vec4(color, center.a);
        }
        """;

    // Ánh sáng lan từ tâm hố khi tàu thoát.
    private static final String ENDING_LIGHT = """
        #ifdef GL_ES
        precision mediump float;
        #endif
        varying vec4 v_color;
        varying vec2 v_texCoords;
        uniform sampler2D u_texture;
        uniform vec2 u_resolution;
        uniform vec2 u_origin;
        uniform float u_progress;
        void main() {
            vec2 offset = gl_FragCoord.xy / u_resolution - u_origin;
            offset.x *= u_resolution.x / u_resolution.y;
            // A slightly longer lower falloff carries the light down from the portal.
            offset.y *= offset.y < 0.0 ? 0.82 : 1.0;
            float eased = u_progress * u_progress * (3.0 - 2.0 * u_progress);
            float reach = 0.06 + 2.10 * pow(eased, 1.6);
            float bloom = 1.0 - smoothstep(0.0, reach, length(offset));
            // Keep the ship visible while it shrinks into the growing light.
            bloom *= smoothstep(0.0, 0.82, u_progress);
            float completion = smoothstep(0.82, 1.0, u_progress);
            float opacity = mix(bloom, 1.0, completion);
            vec3 lightColor = mix(vec3(1.0, 0.94, 0.80), vec3(1.0), smoothstep(0.45, 1.0, u_progress));
            float textureAlpha = texture2D(u_texture, v_texCoords).a;
            gl_FragColor = vec4(lightColor, opacity * textureAlpha * v_color.a);
        }
        """;

    // Các dải xoắn, bụi sáng và chuyển màu/tan biến của hố.
    private static final String GALAXY = """
        #ifdef GL_ES
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        #endif
        varying vec4 v_color;
        varying vec2 v_texCoords;
        uniform sampler2D u_texture;
        uniform float u_time;
        uniform float u_opening;
        uniform float u_dormantOpacity;
        uniform float u_detail;
        uniform float u_coreRadius;
        uniform float u_aftermath;
        uniform float u_readinessBrightness;
        uniform float u_dissolve;
        uniform vec2 u_fieldSpan;

        float hash(vec2 p) {
            return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
        }
        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
                       mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), f.x), f.y);
        }
        float plasma(vec2 p) {
            return noise(p) * 0.57 + noise(p * 2.07 + 8.3) * 0.28
                 + noise(p * 4.13 - 3.7) * 0.15;
        }
        vec2 rotate(vec2 p, float angle) {
            float c = cos(angle), s = sin(angle);
            return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
        }
        vec3 galaxyColor(float tone) {
            // One champagne-gold palette follows the clouds instead of coloring each arm.
            vec3 gold = vec3(0.82, 0.56, 0.25);
            vec3 champagne = vec3(1.00, 0.82, 0.48);
            vec3 pearl = vec3(1.00, 0.96, 0.82);
            vec3 cloudColor = mix(gold, champagne, smoothstep(0.25, 0.75, tone));
            return mix(cloudColor, pearl, smoothstep(0.72, 1.0, tone) * 0.35);
        }
        vec3 spiralLayer(vec2 position, float scale, float offset, float layer) {
            vec2 p = rotate(position / scale, offset);
            float r = length(p);
            if (r > 2.05) return vec3(0.0);
            float angle = atan(p.y, p.x);
            float time = u_time;
            float drift = 1.0 / (1.0 + layer * 0.22);
            vec2 flow = rotate(p, time * 0.095 * drift + r * 1.65 + layer * 0.37);
            float cloud = plasma(flow * 3.6 + vec2(time * 0.012, -time * 0.009)
                + layer * vec2(3.1, 8.3));
            float fineCloud = noise(flow * 14.0 + layer * 5.3);
            float dustCloud = plasma(flow * 8.0 + vec2(11.7, 23.4) + layer * 7.3);
            float swirl = (angle + r * 1.65 + (cloud - 0.5) * 0.23)
                * 16.0 / 6.2831853 + time * 0.24 * drift;
            float nearestArm = floor(swirl + 0.5);
            vec3 plumes = vec3(0.0);

            // Only neighboring arms can contribute at a pixel. Their soft skirts are
            // wider than the spacing, so the sixteen plumes blend without dark lanes.
            for (int i = -2; i <= 2; i++) {
                float index = nearestArm + float(i);
                float arm = mod(index, 16.0);
                float seed = hash(vec2(arm, 7.1 + layer * 17.0));
                float bend = sin(r * 3.1 + arm * 1.7 + layer * 2.3 + time * 0.16 * drift) * 0.12;
                float distance = swirl - index + bend;
                float width = (0.27 + seed * 0.06 + (cloud - 0.5) * 0.04)
                    * (1.0 + layer * 0.13);
                float body = exp(-0.5 * distance * distance / (width * width));
                float skirtWidth = width * 2.2;
                float skirt = exp(-0.5 * distance * distance / (skirtWidth * skirtWidth));
                float band = mix(skirt * 0.70, body * 0.95 + skirt * 0.16,
                    u_detail * (1.0 - layer * 0.12));

                // Each plume has its own taper and reach. There is no shared circular rim.
                float reach = 1.13 + seed * 0.57;
                float taper = exp(-r * r / (reach * reach))
                    * (1.0 - smoothstep(reach * 0.70, reach + 0.30, r));
                float dustLanes = 0.56 + 0.44 * smoothstep(0.25, 0.68, dustCloud);
                float texture = (0.40 + smoothstep(0.18, 0.78, cloud) * 0.44
                    + fineCloud * 0.16) * dustLanes;
                float wisps = 0.96 + 0.04 * sin(distance * 12.0 + r * 22.0 + cloud * 3.0);
                float weight = band * taper * texture * mix(1.0, wisps, u_detail);

                // Neighboring clouds share a continuous hue; arm variation stays subtle.
                float colorSeed = hash(vec2(arm + 83.0, 41.0 + layer * 11.0));
                float colorTone = clamp((cloud - 0.25) * 1.7 + (colorSeed - 0.5) * 0.12, 0.0, 1.0);
                vec3 spectral = galaxyColor(colorTone);
                vec3 cold = mix(vec3(0.20, 0.38, 0.61), vec3(0.43, 0.67, 0.84), seed);
                plumes += mix(cold, spectral, u_opening) * weight;
            }
            return plumes;
        }
        void main() {
            vec2 uv = (v_texCoords - 0.5) * u_fieldSpan;
            uv.y = -uv.y;
            vec2 p = rotate(uv, -0.16);
            p.y /= 0.84;
            float r = length(p);
            if (r > u_fieldSpan.x * 0.5) discard;

            // Enlarged, softer copies drift behind the main field and become much fainter.
            vec3 plumes = spiralLayer(p, 1.0, 0.0, 0.0);
            plumes += spiralLayer(p, 1.28, 0.29, 1.0) * 0.27;
            plumes += spiralLayer(p, 1.56, -0.38, 2.0) * 0.10;
            // The victory spiral uses the same origin. Its size and opacity ease in
            // after boss defeat, while the foreground layers keep their own scale.
            if (u_aftermath > 0.0001) {
                float rearScale = mix(1.56, 2.60, u_aftermath);
                plumes += spiralLayer(p, rearScale, 0.61, 3.0) * u_aftermath * 0.17;
            }

            // Compress overlapping light so broad colored areas keep their color.
            vec3 light = vec3(1.0) - exp(-plumes * 1.32);
            float luminance = dot(light, vec3(0.2126, 0.7152, 0.0722));
            light = max(vec3(0.0), mix(vec3(luminance), light, 1.0));
            // Small irregular grains follow the luminous clouds, never an orbit or ring.
            vec2 dustFlow = rotate(p, u_time * 0.025);
            float dust = pow(noise(dustFlow * 58.0 + vec2(19.0, 43.0)), 15.0);
            float cloudMask = min(1.0, dot(plumes, vec3(0.3333)));
            light += mix(vec3(0.58, 0.69, 0.82), vec3(1.0, 0.84, 0.56), u_opening) * dust * cloudMask * 0.22 * u_detail;
            // Scattered stellar pinpoints and fine grains give the luminous dust a
            // Milky Way texture. Their positions are irregular, not arranged in circles.
            vec2 starGrid = dustFlow * 60.0;
            vec2 cell = floor(starGrid);
            vec2 starOffset = vec2(hash(cell + 13.0), hash(cell + 29.0)) - 0.5;
            vec2 starLocal = fract(starGrid) - 0.5 - starOffset * 0.6;
            float stellarDust = exp(-dot(starLocal, starLocal) * 110.0)
                * smoothstep(0.994, 1.0, hash(cell));
            light += mix(vec3(0.72, 0.80, 0.96), vec3(1.0, 0.95, 0.80), u_opening) * stellarDust * cloudMask * 0.78 * u_detail;

            // A Gaussian glow joins the arms without a flat circular white face.
            float coreWidth = mix(0.23, u_coreRadius, u_opening);
            float core = exp(-r * r / (coreWidth * coreWidth));
            float coreBloom = exp(-r * r * 6.0);
            vec3 coreColor = mix(vec3(0.77, 0.90, 1.0),
                vec3(1.0, 0.96, 0.85), u_opening);
            light += coreColor * (core * 1.32 + coreBloom * 0.20);

            float opacity = mix(u_dormantOpacity, 0.91, u_opening);
            // One music-driven multiplier lights the complete field uniformly, including
            // the arms and dust. The core has no independent flash or rapid flicker.
            light *= opacity * u_readinessBrightness;
            if (u_dissolve > 0.0001) {
                // Cloud fragments vanish at different times; the core lasts a little longer.
                float fragments = 0.10 + plasma(p * 7.5 + vec2(u_time * 0.025, 17.3)) * 0.60
                    + exp(-r * r * 0.7) * 0.18;
                float remaining = 1.0 - smoothstep(fragments - 0.06, fragments + 0.06, u_dissolve);
                float dustEdge = exp(-pow((fragments - u_dissolve) * 22.0, 2.0))
                    * u_dissolve * (1.0 - u_dissolve);
                light *= (remaining + dustEdge * 0.8) * (1.0 - u_dissolve * 0.55);
            }
            float alpha = texture2D(u_texture, v_texCoords).a * v_color.a;
            gl_FragColor = vec4(light * v_color.rgb, alpha);
        }
        """;

}
