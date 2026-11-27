package net.multyfora.easyponders.ui;

import com.rieno.guidedtutorials.client.TutorialHistory;
import com.rieno.guidedtutorials.tutorial.TutorialData;
import net.minecraft.resources.ResourceLocation;
import net.multyfora.easyponders.EasyPonders;

import java.util.ArrayList;
import java.util.List;

public final class FirstUse {
    private static final String EARLY_NOTICE_KEY = "first_use.early_development_notice";
    private static final String EARLY_NOTICE = "Easy Ponders is in a very early stage of development, "
            + "so some features might be missing or not work as expected yet.";

    private FirstUse() {
    }

    public static void showEarlyNotice() {
        if (UiPrefs.flag(EARLY_NOTICE_KEY, false)) {
            return;
        }
        Dialogs.notice(EARLY_NOTICE, () -> UiPrefs.setFlag(EARLY_NOTICE_KEY, true));
    }

    public static int reset() {
        UiPrefs.setFlag(EARLY_NOTICE_KEY, false);
        List<ResourceLocation> ids = new ArrayList<>();
        for (ResourceLocation id : TutorialData.clientTutorials().keySet()) {
            if (EasyPonders.MODID.equals(id.getNamespace())) {
                ids.add(id);
            }
        }
        for (ResourceLocation id : ids) {
            TutorialHistory.forget(id);
        }
        TutorialHistory.autoStart(true);
        return ids.size();
    }
}
