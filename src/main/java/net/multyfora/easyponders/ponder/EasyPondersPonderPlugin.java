package net.multyfora.easyponders.ponder;

import net.createmod.ponder.api.registration.IndexExclusionHelper;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.importer.PonderSources;

public class EasyPondersPonderPlugin implements PonderPlugin {
    private static final String DEMO_ANCHOR = "minecraft:paper";

    @Override
    public String getModId() {
        return EasyPonders.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        int scenes = ProjectRegistrar.registerAll(helper);
        if (scenes == 0) {
            helper.addStoryBoard(
                    ResourceLocation.parse(DEMO_ANCHOR),
                    "easyponders/demo",
                    EasyPondersScenes::demo);
            EasyPonders.LOGGER.info("EasyPonders: no projects found, registered the demo scene on {}",
                    DEMO_ANCHOR);
        }
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        PonderSources.hideReplaced();
        ProjectRegistrar.registerTags(helper);
    }

    @Override
    public void registerSharedText(SharedTextRegistrationHelper helper) {
        ProjectRegistrar.registerSharedTexts(helper);
    }

    @Override
    public void indexExclusions(IndexExclusionHelper helper) {
        ProjectRegistrar.applyIndexExclusions(helper);
    }
}
