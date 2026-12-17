package io.github.nikeschuh.rogueknight.ui;

import io.github.nikeschuh.rogueknight.combat.HitDetection.Bounds;
import io.github.nikeschuh.rogueknight.screen.WorldViewport;

/** The top bar and hover badge are derived together; a finished encounter cannot leave either behind. */
public record BossHudModel(String name, int health, int maximum, WorldViewport.Point targetLabel,
                           WorldViewport.Point targetLabelBelow) {
    private static final double HOVER_MARGIN = 4;

    public static BossHudModel visible(String name, int hp, int maximum, boolean encounterActive,
                                       Bounds target, WorldViewport viewport, WorldViewport.Point aim) {
        if (!encounterActive || hp <= 0 || maximum <= 0) return null;
        WorldViewport.Point label = null;
        WorldViewport.Point labelBelow = null;
        if (aim != null && aim.x() >= target.left() - HOVER_MARGIN
            && aim.x() <= target.left() + target.width() + HOVER_MARGIN
            && aim.y() >= target.bottom() - HOVER_MARGIN
            && aim.y() <= target.bottom() + target.height() + HOVER_MARGIN) {
            double x = target.left() + target.width() / 2;
            double y = target.bottom() + target.height();
            label = viewport.project(x, y).orElse(null);
            labelBelow = viewport.project(x, target.bottom()).orElse(null);
        }
        return new BossHudModel(name, hp, maximum, label, labelBelow);
    }
}
