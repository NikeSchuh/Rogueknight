package io.github.nikeschuh.rogueknight.ui;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;

/** Boss name and health only. The optional target badge follows the hovered actor. */
final class BossHudOverlay {
    private static final float BAR_WIDTH = 236;
    private final Stage stage;
    private final Table bar;
    private final Label bossName;
    private final ResourceStrip health;
    private final Table badge;
    private final Label badgeName;

    BossHudOverlay(Stage stage, Skin skin, TextureRegion pixel) {
        this.stage = stage;
        bar = new Table(skin);
        bar.setBackground("tooltip");
        bar.setTouchable(Touchable.disabled);
        bossName = new Label("", skin);
        bossName.setAlignment(Align.center);
        bar.add(bossName).width(BAR_WIDTH - 24).row();
        health = new ResourceStrip(skin.getDrawable("resource-frame"), pixel, "C75447");
        bar.add(health).width(BAR_WIDTH - 24).padTop(3);
        stage.addActor(bar);

        badge = new Table(skin);
        badge.setBackground("panel");
        badge.setTouchable(Touchable.disabled);
        badgeName = new Label("", skin);
        badge.add(badgeName);
        stage.addActor(badge);
        update(null);
    }

    void update(BossHudModel model) {
        bar.setVisible(model != null);
        badge.setVisible(false);
        if (model == null) return;
        bossName.setText(model.name());
        health.update(model.health(), model.maximum());
        bar.pack();
        // Keep clear of the upper-left player meters even on a narrow window.
        float margin = stage.getWidth() >= 940 ? 18 : 101;
        bar.setPosition(Math.round((stage.getWidth() - bar.getWidth()) / 2),
            Math.round(stage.getHeight() - bar.getHeight() - margin));
        if (model.targetLabel() == null) return;
        badgeName.setText(model.name());
        badge.pack();
        float x = Math.round(model.targetLabel().x() - badge.getWidth() / 2);
        float y = Math.round(model.targetLabel().y() + 8);
        if (x + badge.getWidth() > bar.getX() && x < bar.getRight()
            && y + badge.getHeight() > bar.getY() && y < bar.getTop()) {
            if (model.targetLabelBelow() == null) return;
            y = Math.round(model.targetLabelBelow().y() - badge.getHeight() - 8);
        }
        if (x < 4 || x + badge.getWidth() > stage.getWidth() - 4
            || y < 4 || y + badge.getHeight() > stage.getHeight() - 4) return;
        badge.setPosition(x, y);
        badge.setVisible(true);
    }
}
