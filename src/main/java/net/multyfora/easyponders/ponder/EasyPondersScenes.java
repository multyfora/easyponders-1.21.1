package net.multyfora.easyponders.ponder;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;

public final class EasyPondersScenes {
    private EasyPondersScenes() {
    }

    public static void demo(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("demo", "EasyPonders");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(20);

        scene.overlay()
                .showText(100)
                .text("EasyPonders is ready")
                .pointAt(util.vector().topOf(2, 0, 2))
                .placeNearTarget()
                .colored(PonderPalette.FAST)
                .attachKeyFrame();
        scene.idle(40);

        scene.overlay()
                .showText(100)
                .text("Press P to open the studio")
                .pointAt(util.vector().topOf(2, 0, 2))
                .placeNearTarget()
                .colored(PonderPalette.SLOW)
                .attachKeyFrame();
        scene.idle(60);

        scene.markAsFinished();
    }
}
