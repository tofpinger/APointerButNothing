package com.tofpinger.apbn.dancingline;

import com.badlogic.gdx.math.MathUtils;

public class DLCamera {
    public static void updateCamera(DancingLineScreen screen, float delta) {
        float alphaZoom = 1f - (float) Math.exp(-screen.camZoomSpeed * delta);
        screen.currentCamZoom = MathUtils.lerp(screen.currentCamZoom, screen.targetCamZoom, alphaZoom);
        screen.camera.zoom = screen.currentCamZoom;

        float alphaRot = 1f - (float) Math.exp(-screen.camRotateSpeed * delta);
        screen.currentCamAngle = MathUtils.lerp(screen.currentCamAngle, screen.targetCamAngle, alphaRot);
        screen.camera.up.set(0f, 1f, 0f);
        screen.camera.rotate(screen.currentCamAngle);

        if (screen.state == DancingLineScreen.GameState.PLAYING) {
            screen.camTarget.set(screen.headPos);
        } else if (screen.state == DancingLineScreen.GameState.VICTORY) {
            screen.camTarget.set(screen.finishPoint);
        } else {
            screen.camera.update();
            return;
        }

        float lerpAlpha = 1f - (float) Math.exp(-screen.camFollowSpeed * delta);
        screen.camera.position.x = MathUtils.lerp(screen.camera.position.x, screen.camTarget.x, lerpAlpha);
        screen.camera.position.y = MathUtils.lerp(screen.camera.position.y, screen.camTarget.y, lerpAlpha);
        screen.camera.update();
    }
}
