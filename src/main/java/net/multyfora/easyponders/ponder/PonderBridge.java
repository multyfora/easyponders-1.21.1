package net.multyfora.easyponders.ponder;

import net.createmod.ponder.command.SimplePonderActions;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;
import net.multyfora.easyponders.EasyPonders;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class PonderBridge {
    private PonderBridge() {
    }

    public static boolean reloadScenes() {
        try {
            PonderIndex.reload();
            return true;
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: Ponder hot-reload failed", e);
            return false;
        }
    }

    public static boolean preview(String anchorItem) {
        try {
            LangInjector.injectProjects(ProjectStore.loadAll());
            ResourceLocation anchor = AnchorIds.parseLenient(anchorItem);
            if (!PonderIndex.getSceneAccess().doScenesExistForId(anchor)) {
                EasyPonders.LOGGER.warn("EasyPonders: no Ponder scenes registered for '{}'", anchor);
                return false;
            }
            SimplePonderActions.openPonder(anchor.toString());
            return true;
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: Ponder preview failed for '{}'", anchorItem, e);
            return false;
        }
    }
}
