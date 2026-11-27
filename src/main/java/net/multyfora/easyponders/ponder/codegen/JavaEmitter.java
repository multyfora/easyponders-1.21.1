package net.multyfora.easyponders.ponder.codegen;

import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.PonderLangKeys;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.multyfora.easyponders.ponder.Step;
import net.multyfora.easyponders.ponder.StoryboardCompiler;
import java.util.LinkedHashSet;
import java.util.Set;

public final class JavaEmitter {
    public static final String DEFAULT_PACKAGE = "easyponders.export";

    private JavaEmitter() {
    }

    public static final class Bundle {
        public final String namespace;
        public final java.util.Map<String, String> lang = new java.util.LinkedHashMap<>();
        public final java.util.Map<String, String> schematics = new java.util.LinkedHashMap<>();
        private final Set<String> titleIds = new LinkedHashSet<>();

        public Bundle(String namespace) {
            this.namespace = namespace;
        }

        String claimTitleId(String base) {
            String unique = base;
            int counter = 2;
            while (!titleIds.add(unique)) {
                unique = base + "_" + counter++;
            }
            return unique;
        }

        String langKey(String sceneId, String name) {
            return namespace + ".ponder." + sceneId + "." + name;
        }
    }

    public static String classNameFor(ProjectModel project) {
        String anchor = project.anchorItem.contains(":")
                ? project.anchorItem.replace(':', '_')
                : project.anchorItem;
        return Codegen.javaIdent(capitalize(anchor) + "Scenes", "ExportedScenes");
    }

    public static String schematicPath(ProjectModel.SceneDef scene) {
        String safe = SchematicStore.safePath(scene.schematic);
        if (safe == null) {
            return "";
        }
        String normalized = safe.toLowerCase(java.util.Locale.ROOT);
        return normalized.matches("[a-z0-9/._-]+") ? normalized : "";
    }

    public static String exportedSchematic(ProjectModel.SceneDef scene) {
        String path = schematicPath(scene);
        if (!path.isEmpty()) {
            return path;
        }
        int size = scene.basePlate != null && scene.basePlate.length == 3 ? scene.basePlate[2] : 5;
        return net.multyfora.easyponders.ponder.BasePlateSchematics.nameFor(size);
    }

    public static String emit(ProjectModel project) {
        return emit(project, classNameFor(project));
    }

    public static String emit(ProjectModel project, String className) {
        return emit(project, className, DEFAULT_PACKAGE, null);
    }

    public static String emit(ProjectModel project, String className, String packageName, Bundle bundle) {
        StringBuilder out = new StringBuilder();
        Set<String> imports = new LinkedHashSet<>();
        imports.add("net.createmod.ponder.api.registration.PonderSceneRegistrationHelper");
        imports.add("net.createmod.ponder.api.scene.SceneBuilder");
        imports.add("net.createmod.ponder.api.scene.SceneBuildingUtil");
        imports.add("net.minecraft.resources.ResourceLocation");

        StringBuilder body = new StringBuilder();
        java.util.Map<ProjectModel.SceneDef, String> methods = methodNames(project);
        for (ProjectModel.SceneDef scene : project.scenes) {
            emitScene(project, scene, methods, body, imports, bundle);
        }
        emitRegister(project, className, methods, body, imports, bundle);
        if (bundle == null) {
            emitPlugin(project, className, body, imports);
        }
        if (usesBlockState(project)) {
            body.append("\n    private static net.minecraft.world.level.block.state.BlockState blockState(")
                    .append("SceneBuilder scene, String spec) {\n")
                    .append("        try {\n")
                    .append("            return net.minecraft.commands.arguments.blocks.BlockStateParser\n")
                    .append("                    .parseForBlock(scene.world().getHolderLookupProvider()\n")
                    .append("                            .lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK),")
                    .append(" spec, false)\n")
                    .append("                    .blockState();\n")
                    .append("        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {\n")
                    .append("            return net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();\n")
                    .append("        }\n")
                    .append("    }\n");
        }
        if (usesParticles(project)) {
            body.append("\n    private static net.minecraft.core.particles.ParticleOptions particle(")
                    .append("SceneBuilder scene, String spec) {\n")
                    .append("        try {\n")
                    .append("            return net.minecraft.commands.arguments.ParticleArgument.readParticle(\n")
                    .append("                    new com.mojang.brigadier.StringReader(spec),\n")
                    .append("                    scene.world().getHolderLookupProvider());\n")
                    .append("        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {\n")
                    .append("            return net.minecraft.core.particles.ParticleTypes.SMOKE;\n")
                    .append("        }\n")
                    .append("    }\n");
        }
        if (usesBlockProperties(project)) {
            body.append("\n    private static net.minecraft.world.level.block.state.BlockState modifyBlockState(")
                    .append("net.minecraft.world.level.block.state.BlockState state, String property, String value) {\n")
                    .append("        net.minecraft.world.level.block.state.properties.Property<?> p =\n")
                    .append("                state.getBlock().getStateDefinition().getProperty(property);\n")
                    .append("        if (p == null) {\n")
                    .append("            return state;\n")
                    .append("        }\n")
                    .append("        return value == null || value.isEmpty() ? state.cycle(p) : setBlockProperty(state, p, value);\n")
                    .append("    }\n")
                    .append("\n    private static <T extends Comparable<T>> net.minecraft.world.level.block.state.BlockState setBlockProperty(")
                    .append("net.minecraft.world.level.block.state.BlockState state,\n")
                    .append("            net.minecraft.world.level.block.state.properties.Property<T> property, String value) {\n")
                    .append("        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);\n")
                    .append("    }\n")
                    .append("\n    private static net.minecraft.world.level.block.state.BlockState changeBlockKeepingProperties(")
                    .append("net.minecraft.world.level.block.state.BlockState state,\n")
                    .append("            net.minecraft.world.level.block.state.BlockState target) {\n")
                    .append("        net.minecraft.world.level.block.state.BlockState out = target;\n")
                    .append("        for (net.minecraft.world.level.block.state.properties.Property<?> p : state.getProperties()) {\n")
                    .append("            if (out.hasProperty(p)) {\n")
                    .append("                out = copyBlockProperty(out, p, state);\n")
                    .append("            }\n")
                    .append("        }\n")
                    .append("        return out;\n")
                    .append("    }\n")
                    .append("\n    private static <T extends Comparable<T>> net.minecraft.world.level.block.state.BlockState copyBlockProperty(")
                    .append("net.minecraft.world.level.block.state.BlockState out,\n")
                    .append("            net.minecraft.world.level.block.state.properties.Property<T> property, ")
                    .append("net.minecraft.world.level.block.state.BlockState from) {\n")
                    .append("        return out.setValue(property, from.getValue(property));\n")
                    .append("    }\n");
        }
        if (usesRedstonePower(project)) {
            body.append("\n    private static net.minecraft.world.level.block.state.BlockState setRedstonePower(")
                    .append("net.minecraft.world.level.block.state.BlockState state, int power) {\n")
                    .append("        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER)) {\n")
                    .append("            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER, power);\n")
                    .append("        }\n")
                    .append("        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)) {\n")
                    .append("            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED, power > 0);\n")
                    .append("        }\n")
                    .append("        if (state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)) {\n")
                    .append("            state = state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, power > 0);\n")
                    .append("        }\n")
                    .append("        return state;\n")
                    .append("    }\n");
        }
        if (usesNbtEdits(project)) {
            body.append("\n    private static void applySnbt(net.minecraft.nbt.CompoundTag tag, String snbt) {\n")
                    .append("        if (snbt == null || snbt.isEmpty()) {\n")
                    .append("            return;\n")
                    .append("        }\n")
                    .append("        try {\n")
                    .append("            tag.merge(net.minecraft.nbt.TagParser.parseTag(snbt));\n")
                    .append("        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {\n")
                    .append("            // ignore an unparsable snbt blob\n")
                    .append("        }\n")
                    .append("    }\n");
        }
        if (usesStackHelper(project)) {
            body.append("\n    private static net.minecraft.world.item.ItemStack importedStack(String snbt) {\n")
                    .append("        var level = net.minecraft.client.Minecraft.getInstance().level;\n")
                    .append("        if (level == null) {\n")
                    .append("            return net.minecraft.world.item.ItemStack.EMPTY;\n")
                    .append("        }\n")
                    .append("        try {\n")
                    .append("            return net.minecraft.world.item.ItemStack.parseOptional(level.registryAccess(), ")
                    .append("net.minecraft.nbt.TagParser.parseTag(snbt));\n")
                    .append("        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {\n")
                    .append("            return net.minecraft.world.item.ItemStack.EMPTY;\n")
                    .append("        }\n")
                    .append("    }\n");
        }
        if (usesEntityHelpers(project)) {
            body.append("\n    private static net.minecraft.world.entity.EntityType<?> entityType(String id) {\n")
                    .append("        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(\n")
                    .append("                net.minecraft.resources.ResourceLocation.parse(id));\n")
                    .append("    }\n")
                    .append("\n    private static void applyEntityNbt(net.minecraft.world.entity.Entity entity, String snbt) {\n")
                    .append("        if (snbt == null || snbt.isEmpty()) {\n")
                    .append("            return;\n")
                    .append("        }\n")
                    .append("        try {\n")
                    .append("            entity.load(net.minecraft.nbt.TagParser.parseTag(snbt));\n")
                    .append("        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {\n")
                    .append("            // ignore an unparsable snbt blob\n")
                    .append("        }\n")
                    .append("    }\n")
                    .append("\n    private static void modifyEntity(net.minecraft.world.entity.Entity entity, ")
                    .append("String op, double x, double y, double z, String snbt) {\n")
                    .append("        switch (op) {\n")
                    .append("            case \"SET_MOTION\" -> entity.setDeltaMovement(x, y, z);\n")
                    .append("            case \"TELEPORT\" -> entity.setPos(x, y, z);\n")
                    .append("            case \"SET_NBT\" -> applyEntityNbt(entity, snbt);\n")
                    .append("            default -> entity.discard();\n")
                    .append("        }\n")
                    .append("    }\n")
                    .append("\n    private static boolean isEntityType(net.minecraft.world.entity.Entity entity, String id) {\n")
                    .append("        return id == null || id.isEmpty() || id.equalsIgnoreCase(\"any\")\n")
                    .append("                || id.equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE\n")
                    .append("                        .getKey(entity.getType()).toString());\n")
                    .append("    }\n");
        }

        out.append("package ").append(packageName).append(";\n\n");
        for (String imp : imports) {
            out.append("import ").append(imp).append(";\n");
        }
        out.append("\npublic final class ").append(className).append(" {\n");
        out.append("    private ").append(className).append("() {\n    }\n");
        out.append(body);
        out.append("}\n");
        return out.toString();
    }

    private static java.util.Map<ProjectModel.SceneDef, String> methodNames(ProjectModel project) {
        java.util.Map<ProjectModel.SceneDef, String> methods = new java.util.LinkedHashMap<>();
        Set<String> taken = new LinkedHashSet<>();
        for (ProjectModel.SceneDef scene : project.scenes) {
            String base = Codegen.javaIdent(scene.id.isBlank() ? "scene" : scene.id, "scene");
            String unique = base;
            int counter = 2;
            while (!taken.add(unique)) {
                unique = base + "_" + counter++;
            }
            methods.put(scene, unique);
        }
        return methods;
    }

    private static void emitScene(ProjectModel project, ProjectModel.SceneDef scene,
            java.util.Map<ProjectModel.SceneDef, String> methods, StringBuilder out, Set<String> imports,
            Bundle bundle) {
        String method = methods.get(scene);
        int start = out.length();
        scene = net.multyfora.easyponders.ponder.SceneNormalizer.normalize(scene, project.macros);
        out.append("\n    public static void ").append(method)
                .append("(SceneBuilder builder, SceneBuildingUtil util) {\n");
        imports.add("com.simibubi.create.foundation.ponder.CreateSceneBuilder");
        out.append("        CreateSceneBuilder scene = new CreateSceneBuilder(builder);\n");
        Set<String> hoisted = Codegen.usedSelections(scene);
        if (!hoisted.isEmpty()) {
            imports.add("net.createmod.ponder.api.scene.Selection");
        }
        for (var def : scene.selections) {
            switch (def.kind) {
                case "position", "fromTo", "cuboid" -> imports.add("net.minecraft.core.BlockPos");
                default -> {
                }
            }
            if (def.kind.equals("cuboid")) {
                imports.add("net.minecraft.core.Vec3i");
            }
        }
        java.util.Map<String, String> locals = Codegen.selectionLocals(scene);
        for (String name : hoisted) {
            out.append("        Selection ").append(locals.getOrDefault(name, Codegen.javaIdent(name, "sel")))
                    .append(" = ").append(Codegen.selectJava(scene, selectionStep(name)))
                    .append(";\n");
        }
        int[] base = scene.basePlate != null && scene.basePlate.length == 3
                ? scene.basePlate : new int[]{0, 0, 5};
        out.append("        scene.configureBasePlate(").append(base[0]).append(", ")
                .append(base[1]).append(", ").append(base[2]).append(");\n");
        String titleId = bundle == null
                ? PonderLangKeys.locationId(scene)
                : bundle.claimTitleId(PonderLangKeys.locationId(scene));
        String title = scene.titleFallback.isBlank() ? scene.id : scene.titleFallback;
        out.append("        scene.title(")
                .append(Codegen.javaString(titleId)).append(", ")
                .append(Codegen.javaString(title))
                .append(");\n");
        if (scene.scale() != 1f) {
            out.append("        scene.scaleSceneView(").append(Codegen.javaFloat(scene.scale())).append(");\n");
        }
        if (scene.offsetY() != 0f) {
            out.append("        scene.setSceneOffsetY(").append(Codegen.javaFloat(scene.offsetY())).append(");\n");
        }
        if (scene.removeShadow) {
            out.append("        scene.removeShadow();\n");
        }
        if (StoryboardCompiler.needsBasePlate(scene)) {
            out.append("        scene.showBasePlate();\n");
        }
        if (Codegen.needsAutoReveal(scene)) {
            out.append("        scene.world().showSection(").append(Codegen.revealSelection(scene))
                    .append(", Direction.UP);\n");
            imports.add("net.minecraft.core.Direction");
        }
        boolean finished = false;
        for (Step step : scene.steps) {
            if (!step.enabled) {
                continue;
            }
            boolean hideNoOp = InstructionRegistry.WORLD_HIDE_SECTION.equals(step.type)
                    && StoryboardCompiler.hideHasNothingToHide(scene, step);
            if (!hideNoOp) {
                finished |= emitStep(project, scene, step, out, imports);
            }
            int block = Codegen.waitTicks(step);
            if (block > 0) {
                out.append("        scene.idle(").append(block).append(");\n");
            }
        }
        if (!finished && scene.autoFinish) {
            out.append("        scene.markAsFinished();\n");
        }
        out.append("    }\n");
        if (bundle != null) {
            bundle.lang.put(bundle.langKey(titleId, "header"), title);
            int index = 1;
            java.util.regex.Matcher texts = TEXT_CALL.matcher(out.substring(start));
            while (texts.find()) {
                bundle.lang.put(bundle.langKey(titleId, "text_" + index++), Codegen.unescapeJava(texts.group(1)));
            }
        }
    }

    private static final java.util.regex.Pattern TEXT_CALL = java.util.regex.Pattern.compile(
            "(?m)^\\s+\\.text\\(\"((?:[^\"\\\\]|\\\\.)*)\"\\)$");
    private static Step selectionStep(String name) {
        Step step = new Step(InstructionRegistry.WORLD_SHOW_SECTION);
        step.params.addProperty("selection", name);
        return step;
    }

    private static void emitRegister(ProjectModel project, String className,
            java.util.Map<ProjectModel.SceneDef, String> methods, StringBuilder out, Set<String> imports,
            Bundle bundle) {
        out.append("\n    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {\n");
        java.util.List<String> anchors = new java.util.ArrayList<>();
        for (String anchor : project.resolvedAnchors()) {
            anchors.add("ResourceLocation.parse(" + Codegen.resourceLiteral(anchor) + ")");
        }
        if (anchors.isEmpty()) {
            anchors.add("ResourceLocation.parse(" + Codegen.resourceLiteral(project.anchorItem) + ")");
        }
        for (ProjectModel.SceneDef scene : project.scenes) {
            String method = methods.get(scene);
            String schematic = bundle == null ? schematicPath(scene) : exportedSchematic(scene);
            String schematicArg = schematic.isEmpty()
                    ? Codegen.javaString("generated_baseplate")
                    : Codegen.javaString(schematic);
            out.append("        helper.forComponents(").append(String.join(", ", anchors))
                    .append(").addStoryBoard(").append(schematicArg).append(", ")
                    .append(className).append("::").append(method);
            String metadata = sceneMetadata(scene);
            if (metadata.isEmpty()) {
                out.append(");\n");
            } else {
                out.append(", entry -> entry").append(metadata).append(");\n");
                imports.add("net.createmod.ponder.api.registration.StoryBoardEntry");
            }
        }
        out.append("    }\n");
        emitTags(project, out, imports, bundle);
        emitSharedTexts(project, out, imports, bundle);
        emitIndexExclusions(project, out, imports);
    }

    private static void emitTags(ProjectModel project, StringBuilder out, Set<String> imports, Bundle bundle) {
        imports.add("net.createmod.ponder.api.registration.PonderTagRegistrationHelper");
        out.append("\n    public static void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {\n");
        if (project.tags != null) {
            for (ProjectModel.ProjectTag tag : project.tags) {
                if (tag == null || tag.id == null || tag.id.isBlank()) {
                    continue;
                }
                out.append("        helper.registerTag(ResourceLocation.parse(")
                        .append(Codegen.resourceLiteral(tag.id)).append("))");
                if (bundle != null) {
                    String id = Codegen.resourceLiteral(tag.id);
                    net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.parse(
                            id.substring(1, id.length() - 1));
                    String key = rl.getNamespace() + ".ponder.tag." + rl.getPath();
                    bundle.lang.put(key, tag.title == null || tag.title.isBlank() ? rl.getPath() : tag.title);
                    bundle.lang.put(key + ".description", tag.description == null ? "" : tag.description);
                }
                if (tag.title != null && !tag.title.isBlank()) {
                    out.append("\n                .title(").append(Codegen.javaString(tag.title)).append(")");
                }
                if (tag.description != null && !tag.description.isBlank()) {
                    out.append("\n                .description(").append(Codegen.javaString(tag.description)).append(")");
                }
                if (tag.icon != null && !tag.icon.isBlank()) {
                    out.append("\n                .icon(ResourceLocation.parse(")
                            .append(Codegen.resourceLiteral(tag.icon)).append("))");
                } else if (tag.idAsIcon) {
                    out.append("\n                .idAsIcon()");
                } else if (tag.iconItem != null && !tag.iconItem.isBlank()) {
                    out.append("\n                .item(BuiltInRegistries.ITEM.get(ResourceLocation.parse(")
                            .append(Codegen.resourceLiteral(tag.iconItem)).append(")))");
                    imports.add("net.minecraft.core.registries.BuiltInRegistries");
                }
                if (tag.addToIndex) {
                    out.append("\n                .addToIndex()");
                }
                out.append("\n                .register();\n");
                if (tag.members != null) {
                    for (String member : tag.members) {
                        if (member == null || member.isBlank()) {
                            continue;
                        }
                        out.append("        helper.addToTag(ResourceLocation.parse(")
                                .append(Codegen.resourceLiteral(tag.id)).append(")).add(ResourceLocation.parse(")
                                .append(Codegen.resourceLiteral(member)).append("));\n");
                    }
                }
            }
        }
        out.append("    }\n");
    }

    private static String sceneMetadata(ProjectModel.SceneDef scene) {
        StringBuilder metadata = new StringBuilder();
        if (scene.tags != null) {
            for (String tag : scene.tags) {
                if (tag != null && !tag.isBlank()) {
                    metadata.append("\n                .highlightTag(ResourceLocation.parse(")
                            .append(Codegen.resourceLiteral(tag)).append("))");
                }
            }
        }
        if (scene.highlightAllTags) {
            metadata.append("\n                .highlightAllTags()");
        }
        if (scene.order != null) {
            for (ProjectModel.SceneDef.OrderEntry order : scene.order) {
                if (order == null || order.sceneId == null || order.sceneId.isBlank()) {
                    continue;
                }
                String call = "AFTER".equalsIgnoreCase(order.type) ? "orderAfter" : "orderBefore";
                metadata.append("\n                .").append(call).append("(")
                        .append(Codegen.javaString(order.namespace == null ? "create" : order.namespace))
                        .append(", ").append(Codegen.javaString(order.sceneId)).append(")");
            }
        }
        return metadata.toString();
    }

    private static void emitSharedTexts(ProjectModel project, StringBuilder out, Set<String> imports,
            Bundle bundle) {
        imports.add("net.createmod.ponder.api.registration.SharedTextRegistrationHelper");
        out.append("\n    public static void registerSharedText(SharedTextRegistrationHelper helper) {\n");
        if (project.sharedTexts != null) {
            for (ProjectModel.SharedText text : project.sharedTexts) {
                if (text != null && text.key != null && !text.key.isBlank()) {
                    out.append("        helper.registerSharedText(")
                            .append(Codegen.javaString(text.key)).append(", ")
                            .append(Codegen.javaString(text.en == null ? "" : text.en)).append(");\n");
                    if (bundle != null) {
                        bundle.lang.put(bundle.namespace + ".ponder.shared." + text.key, text.en == null ? "" : text.en);
                    }
                }
            }
        }
        out.append("    }\n");
    }

    private static void emitIndexExclusions(ProjectModel project, StringBuilder out, Set<String> imports) {
        imports.add("net.createmod.ponder.api.registration.IndexExclusionHelper");
        imports.add("net.minecraft.core.registries.BuiltInRegistries");
        out.append("\n    public static void indexExclusions(IndexExclusionHelper helper) {\n");
        if (project.indexExclusions != null) {
            for (String id : project.indexExclusions) {
                if (id != null && !id.isBlank()) {
                    out.append("        helper.exclude(BuiltInRegistries.ITEM.get(ResourceLocation.parse(")
                            .append(Codegen.resourceLiteral(id)).append(")));\n");
                }
            }
        }
        out.append("    }\n");
    }

    public static String emitBundlePlugin(String packageName, String className, Bundle bundle,
            java.util.List<String> sceneClasses) {
        StringBuilder out = new StringBuilder();
        out.append("package ").append(packageName).append(";\n\n");
        for (String imp : java.util.List.of(
                "net.createmod.ponder.api.registration.IndexExclusionHelper",
                "net.createmod.ponder.api.registration.PonderPlugin",
                "net.createmod.ponder.api.registration.PonderSceneRegistrationHelper",
                "net.createmod.ponder.api.registration.PonderTagRegistrationHelper",
                "net.createmod.ponder.api.registration.SharedTextRegistrationHelper",
                "net.createmod.ponder.foundation.PonderIndex",
                "net.minecraft.resources.ResourceLocation",
                "net.neoforged.api.distmarker.Dist",
                "net.neoforged.bus.api.SubscribeEvent",
                "net.neoforged.fml.common.EventBusSubscriber",
                "net.neoforged.fml.event.lifecycle.FMLClientSetupEvent")) {
            out.append("import ").append(imp).append(";\n");
        }
        out.append("\n@EventBusSubscriber(value = Dist.CLIENT)\n")
                .append("public final class ").append(className).append(" implements PonderPlugin {\n")
                .append("    public static final String NAMESPACE = ").append(Codegen.javaString(bundle.namespace))
                .append(";\n\n")
                .append("    @SubscribeEvent\n")
                .append("    public static void onClientSetup(FMLClientSetupEvent event) {\n")
                .append("        PonderIndex.addPlugin(new ").append(className).append("());\n")
                .append("    }\n\n")
                .append("    @Override\n")
                .append("    public String getModId() {\n")
                .append("        return NAMESPACE;\n")
                .append("    }\n");
        String[][] hooks = {
                {"registerScenes", "PonderSceneRegistrationHelper<ResourceLocation>", "register"},
                {"registerTags", "PonderTagRegistrationHelper<ResourceLocation>", "registerTags"},
                {"registerSharedText", "SharedTextRegistrationHelper", "registerSharedText"},
                {"indexExclusions", "IndexExclusionHelper", "indexExclusions"},
        };
        for (String[] hook : hooks) {
            out.append("\n    @Override\n")
                    .append("    public void ").append(hook[0]).append("(").append(hook[1]).append(" helper) {\n");
            for (String scenes : sceneClasses) {
                out.append("        ").append(scenes).append(".").append(hook[2]).append("(helper);\n");
            }
            out.append("    }\n");
        }
        out.append("}\n");
        return out.toString();
    }

    private static void emitPlugin(ProjectModel project, String className, StringBuilder out, Set<String> imports) {
        imports.add("net.createmod.ponder.api.registration.PonderPlugin");
        imports.add("net.createmod.ponder.api.registration.PonderSceneRegistrationHelper");
        imports.add("net.createmod.ponder.api.registration.PonderTagRegistrationHelper");
        imports.add("net.createmod.ponder.api.registration.SharedTextRegistrationHelper");
        imports.add("net.createmod.ponder.api.registration.IndexExclusionHelper");
        out.append("\n    public static final class Plugin implements PonderPlugin {\n")
                .append("        @Override\n")
                .append("        public String getModId() {\n")
                .append("            return \"yourmodid\";\n")
                .append("        }\n\n")
                .append("        @Override\n")
                .append("        public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {\n")
                .append("            ").append(className).append(".register(helper);\n")
                .append("        }\n\n")
                .append("        @Override\n")
                .append("        public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {\n")
                .append("            ").append(className).append(".registerTags(helper);\n")
                .append("        }\n\n")
                .append("        @Override\n")
                .append("        public void registerSharedText(SharedTextRegistrationHelper helper) {\n")
                .append("            ").append(className).append(".registerSharedText(helper);\n")
                .append("        }\n\n")
                .append("        @Override\n")
                .append("        public void indexExclusions(IndexExclusionHelper helper) {\n")
                .append("            ").append(className).append(".indexExclusions(helper);\n")
                .append("        }\n")
                .append("    }\n");
    }

    public static String stepJava(ProjectModel.SceneDef scene, Step step) {
        StringBuilder out = new StringBuilder();
        Set<String> imports = new LinkedHashSet<>();
        emitStep(null, scene, step, out, imports);
        return out.toString().stripTrailing();
    }

    public static java.util.List<String> stepImports(ProjectModel.SceneDef scene, Step step) {
        StringBuilder out = new StringBuilder();
        Set<String> imports = new LinkedHashSet<>();
        emitStep(null, scene, step, out, imports);
        return java.util.List.copyOf(imports);
    }

    private static boolean emitStep(ProjectModel project, ProjectModel.SceneDef scene, Step step,
            StringBuilder out, Set<String> imports) {
        String indent = "        ";
        if (step.type == null) {
            out.append(indent).append("// TODO: unknown step type null\n");
            return false;
        }
        switch (step.type) {
            case InstructionRegistry.SCENE_SHOW_BASE_PLATE -> out.append(indent).append("scene.showBasePlate();\n");
            case InstructionRegistry.SCENE_CONFIGURE_BASE_PLATE -> out.append(indent)
                    .append("scene.configureBasePlate(").append(step.intParam("x", 0)).append(", ")
                    .append(step.intParam("z", 0)).append(", ").append(step.intParam("size", 5)).append(");\n");
            case InstructionRegistry.SCENE_IDLE -> {
                int ticks = step.ticks > 0 ? step.ticks : step.intParam("ticks", 20);
                out.append(indent).append("scene.idle(").append(Math.max(1, ticks)).append(");\n");
            }
            case InstructionRegistry.SCENE_IDLE_SECONDS ->
                out.append(indent).append("scene.idleSeconds(").append(Math.max(1, step.intParam("seconds", 1))).append(");\n");
            case InstructionRegistry.SCENE_KEYFRAME -> out.append(indent).append("scene.addKeyframe();\n");
            case InstructionRegistry.SCENE_LAZY_KEYFRAME -> out.append(indent).append("scene.addLazyKeyframe();\n");
            case InstructionRegistry.SCENE_ROTATE_CAMERA_Y -> {
                float degrees;
                try {
                    degrees = Float.parseFloat(step.stringParam("degrees", "90"));
                } catch (NumberFormatException e) {
                    degrees = 90f;
                }
                out.append(indent).append("scene.rotateCameraY(").append(Codegen.javaFloat(degrees)).append(");\n");
            }
            case InstructionRegistry.SCENE_MARK_FINISHED -> {
                out.append(indent).append("scene.markAsFinished();\n");
                return true;
            }
            case InstructionRegistry.SCENE_ROTATE_CAMERA -> {
                out.append(indent).append("scene.addInstruction(new RotateSceneInstruction(")
                        .append(Codegen.javaFloat((float) step.doubleParam("x", 0.0))).append(", ")
                        .append(Codegen.javaFloat((float) step.doubleParam("y", 0.0))).append(", ")
                        .append(step.boolParam("relative", true)).append("));\n");
                imports.add("net.createmod.ponder.foundation.instruction.RotateSceneInstruction");
            }
            case InstructionRegistry.SCENE_NEXT_UP -> {
                out.append(indent).append("scene.setNextUpEnabled(")
                        .append(step.boolParam("enabled", true)).append(");\n");
            }
            case InstructionRegistry.WORLD_SHOW_SECTION,
                 InstructionRegistry.WORLD_HIDE_SECTION -> {
                String call = step.type.equals(InstructionRegistry.WORLD_SHOW_SECTION) ? "showSection" : "hideSection";
                out.append(indent).append("scene.world().").append(call).append("(")
                        .append(selRef(scene, step)).append(", Direction.").append(Codegen.direction(step)).append(");\n");
                imports.add("net.minecraft.core.Direction");
            }
            case InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION -> {
                String local = Codegen.linkLocal(scene, step);
                String element = Codegen.elementType(
                        net.multyfora.easyponders.ponder.ElementLinks.producedKind(step));
                if (local == null) {
                    out.append(indent).append("scene.world().showIndependentSection(")
                            .append(selRef(scene, step)).append(", Direction.")
                            .append(Codegen.direction(step)).append(");\n");
                } else {
                    out.append(indent).append("ElementLink<").append(element).append("> ").append(local)
                            .append(" = scene.world().showIndependentSection(")
                            .append(selRef(scene, step)).append(", Direction.")
                            .append(Codegen.direction(step)).append(");\n");
                    imports.add("net.createmod.ponder.api.element.ElementLink");
                    if (!element.contains(".")) {
                        imports.add("net.createmod.ponder.api.element." + element);
                    }
                }
                imports.add("net.minecraft.core.Direction");
            }
            case InstructionRegistry.WORLD_HIDE_INDEPENDENT_SECTION -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// hideIndependentSection: the target link is missing.\n");
                } else {
                    out.append(indent).append("scene.world().hideIndependentSection(").append(local)
                            .append(", Direction.").append(Codegen.direction(step)).append(");\n");
                    imports.add("net.minecraft.core.Direction");
                }
            }
            case InstructionRegistry.WORLD_MOVE_SECTION -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// moveSection: the target link is missing.\n");
                } else {
                    double[] offset = step.doubleArrayParam("offset", new double[]{0, 1, 0});
                    int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                    out.append(indent).append("scene.world().moveSection(").append(local).append(", ")
                            .append(Codegen.vec3Java(offset)).append(", ").append(ticks).append(");\n");
                    imports.add("net.minecraft.world.phys.Vec3");
                }
            }
            case InstructionRegistry.WORLD_ROTATE_SECTION -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// rotateSection: the target link is missing.\n");
                } else {
                    int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                    out.append(indent).append("scene.world().rotateSection(").append(local).append(", ")
                            .append(Codegen.num(step.doubleParam("rx", 0.0))).append(", ")
                            .append(Codegen.num(step.doubleParam("ry", 90.0))).append(", ")
                            .append(Codegen.num(step.doubleParam("rz", 0.0))).append(", ")
                            .append(ticks).append(");\n");
                }
            }
            case InstructionRegistry.WORLD_CONFIGURE_CENTER_OF_ROTATION -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// configureCenterOfRotation: the target link is missing.\n");
                } else {
                    double[] anchor = step.doubleArrayParam("anchor", new double[]{2.5, 1.5, 2.5});
                    out.append(indent).append("scene.world().configureCenterOfRotation(").append(local)
                            .append(", ").append(Codegen.vec3Java(anchor)).append(");\n");
                    imports.add("net.minecraft.world.phys.Vec3");
                }
            }
            case InstructionRegistry.WORLD_CONFIGURE_STABILIZATION -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// configureStabilization: the target link is missing.\n");
                } else {
                    double[] anchor = step.doubleArrayParam("anchor", new double[]{2.5, 1.5, 2.5});
                    out.append(indent).append("scene.world().configureStabilization(").append(local)
                            .append(", ").append(Codegen.vec3Java(anchor)).append(");\n");
                    imports.add("net.minecraft.world.phys.Vec3");
                }
            }
            case InstructionRegistry.WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY -> {
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<WorldSectionElement> ").append(local)
                        .append(" = scene.world().showIndependentSectionImmediately(")
                        .append(selRef(scene, step)).append(");\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.WorldSectionElement");
            }
            case InstructionRegistry.WORLD_MAKE_SECTION_INDEPENDENT -> {
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<WorldSectionElement> ").append(local)
                        .append(" = scene.world().makeSectionIndependent(")
                        .append(selRef(scene, step)).append(");\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.WorldSectionElement");
            }
            case InstructionRegistry.WORLD_SHOW_SECTION_AND_MERGE -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// showSectionAndMerge: the target link is missing.\n");
                } else {
                    out.append(indent).append("scene.world().showSectionAndMerge(")
                            .append(selRef(scene, step)).append(", Direction.")
                            .append(Codegen.direction(step)).append(", ").append(local).append(");\n");
                    imports.add("net.minecraft.core.Direction");
                }
            }
            case InstructionRegistry.WORLD_GLUE_BLOCK_ONTO -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// glueBlockOnto: the target link is missing.\n");
                } else {
                    int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                    out.append(indent).append("scene.world().glueBlockOnto(new BlockPos(")
                            .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2])
                            .append("), Direction.").append(Codegen.direction(step)).append(", ")
                            .append(local).append(");\n");
                    imports.add("net.minecraft.core.BlockPos");
                    imports.add("net.minecraft.core.Direction");
                }
            }
            case InstructionRegistry.WORLD_RESTORE_BLOCKS -> {
                out.append(indent).append("scene.world().restoreBlocks(")
                        .append(selRef(scene, step)).append(");\n");
            }
            case InstructionRegistry.WORLD_CREATE_ITEM_ENTITY -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                double[] motion = step.doubleArrayParam("motion", new double[]{0, 0, 0});
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<EntityElement> ").append(local)
                        .append(" = scene.world().createItemEntity(")
                        .append(Codegen.vec3Java(pos)).append(", ").append(Codegen.vec3Java(motion)).append(", ")
                        .append(Codegen.itemStackJava(step.stringParam("item", ""))).append(");\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.EntityElement");
                imports.add("net.minecraft.world.item.ItemStack");
                imports.add("net.minecraft.core.registries.BuiltInRegistries");
                imports.add("net.minecraft.resources.ResourceLocation");
                imports.add("net.minecraft.world.phys.Vec3");
            }
            case InstructionRegistry.WORLD_CREATE_ENTITY -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                float yaw = (float) step.doubleParam("yaw", 0.0);
                String nbt = step.stringParam("nbt", "");
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<EntityElement> ").append(local)
                        .append(" = scene.world().createEntity(level -> {\n");
                out.append(indent).append("        Entity entity = entityType(")
                        .append(Codegen.resourceLiteral(step.stringParam("entityType", "minecraft:sheep")))
                        .append(").create(level);\n");
                out.append(indent).append("        entity.setPos(").append(Codegen.num(pos[0])).append(", ")
                        .append(Codegen.num(pos[1])).append(", ").append(Codegen.num(pos[2])).append(");\n");
                out.append(indent).append("        entity.setYRot(").append(Codegen.javaFloat(yaw)).append(");\n");
                if (!nbt.isBlank()) {
                    out.append(indent).append("        applyEntityNbt(entity, ")
                            .append(Codegen.javaString(nbt)).append(");\n");
                }
                out.append(indent).append("        return entity;\n");
                out.append(indent).append("    });\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.EntityElement");
                imports.add("net.minecraft.world.entity.Entity");
                imports.add("net.minecraft.world.entity.EntityType");
            }
            case InstructionRegistry.WORLD_MODIFY_ENTITY -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// modifyEntity: the target link is missing.\n");
                } else {
                    out.append(indent).append("scene.world().modifyEntity(").append(local)
                            .append(", e -> ").append(entityOpCall(step)).append(");\n");
                    imports.add("net.minecraft.world.entity.Entity");
                }
            }
            case InstructionRegistry.WORLD_MODIFY_ENTITIES -> {
                out.append(indent).append("scene.world().modifyEntities(Entity.class, e -> {\n");
                out.append(indent).append("        if (isEntityType(e, ")
                        .append(Codegen.javaString(entityTypeFilter(step))).append(")) {\n");
                out.append(indent).append("            ").append(entityOpCall(step)).append(";\n");
                out.append(indent).append("        }\n");
                out.append(indent).append("    });\n");
                imports.add("net.minecraft.world.entity.Entity");
            }
            case InstructionRegistry.WORLD_MODIFY_ENTITIES_INSIDE -> {
                out.append(indent).append("scene.world().modifyEntitiesInside(Entity.class, ")
                        .append(selRef(scene, step)).append(", e -> {\n");
                out.append(indent).append("        if (isEntityType(e, ")
                        .append(Codegen.javaString(entityTypeFilter(step))).append(")) {\n");
                out.append(indent).append("            ").append(entityOpCall(step)).append(";\n");
                out.append(indent).append("        }\n");
                out.append(indent).append("    });\n");
                imports.add("net.minecraft.world.entity.Entity");
            }
            case InstructionRegistry.SPECIAL_CREATE_BIRB -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<ParrotElement> ").append(local)
                        .append(" = scene.special().createBirb(").append(Codegen.vec3Java(pos)).append(", ")
                        .append(parrotPoseJava(step)).append(");\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.ParrotElement");
                imports.add("net.minecraft.world.phys.Vec3");
            }
            case InstructionRegistry.SPECIAL_CHANGE_BIRB_POSE -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// changeBirbPose: the target link is missing.\n");
                } else {
                    out.append(indent).append("scene.special().changeBirbPose(").append(local)
                            .append(", ").append(parrotPoseJava(step)).append(");\n");
                }
            }
            case InstructionRegistry.SPECIAL_MOVE_PARROT -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local != null) {
                    double[] offset = step.doubleArrayParam("offset", new double[]{0, 1, 0});
                    int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                    out.append(indent).append("scene.special().moveParrot(").append(local).append(", ")
                            .append(Codegen.vec3Java(offset)).append(", ").append(ticks).append(");\n");
                    imports.add("net.minecraft.world.phys.Vec3");
                }
            }
            case InstructionRegistry.SPECIAL_ROTATE_PARROT -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local != null) {
                    int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                    out.append(indent).append("scene.special().rotateParrot(").append(local).append(", ")
                            .append(Codegen.num(step.doubleParam("rx", 0.0))).append(", ")
                            .append(Codegen.num(step.doubleParam("ry", 90.0))).append(", ")
                            .append(Codegen.num(step.doubleParam("rz", 0.0))).append(", ")
                            .append(ticks).append(");\n");
                }
            }
            case InstructionRegistry.SPECIAL_MOVE_POI -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                out.append(indent).append("scene.special().movePointOfInterest(")
                        .append(Codegen.vec3Java(pos)).append(");\n");
                imports.add("net.minecraft.world.phys.Vec3");
            }
            case InstructionRegistry.SPECIAL_CREATE_CART -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                String local = Codegen.linkLocal(scene, step);
                String cartClass = cartJavaClass(step.stringParam("cartType", "CHEST"));
                out.append(indent).append("ElementLink<MinecartElement> ").append(local)
                        .append(" = scene.special().createCart(").append(Codegen.vec3Java(pos)).append(", ")
                        .append(Codegen.javaFloat((float) step.doubleParam("angle", 0.0))).append(", ")
                        .append(cartClass).append("::new);\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.MinecartElement");
                imports.add("net.minecraft.world.entity.vehicle." + cartClass);
                imports.add("net.minecraft.world.phys.Vec3");
            }
            case InstructionRegistry.SPECIAL_ROTATE_CART -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local != null) {
                    int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                    out.append(indent).append("scene.special().rotateCart(").append(local).append(", ")
                            .append(Codegen.javaFloat((float) step.doubleParam("yRotation", 90.0))).append(", ")
                            .append(ticks).append(");\n");
                }
            }
            case InstructionRegistry.SPECIAL_MOVE_CART -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local != null) {
                    double[] offset = step.doubleArrayParam("offset", new double[]{0, 1, 0});
                    int ticks = net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step);
                    out.append(indent).append("scene.special().moveCart(").append(local).append(", ")
                            .append(Codegen.vec3Java(offset)).append(", ").append(ticks).append(");\n");
                    imports.add("net.minecraft.world.phys.Vec3");
                }
            }
            case InstructionRegistry.SPECIAL_HIDE_ELEMENT -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local == null) {
                    out.append(indent).append("// hideElement: the target link is missing.\n");
                } else {
                    out.append(indent).append("scene.special().hideElement(").append(local)
                            .append(", Direction.").append(Codegen.direction(step)).append(");\n");
                    imports.add("net.minecraft.core.Direction");
                }
            }
            case InstructionRegistry.WORLD_SET_BLOCK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().setBlock(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(blockState(step)).append(", ").append(step.boolParam("particles", true)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.WORLD_REPLACE_BLOCKS -> {
                out.append(indent)
                        .append("scene.world().replaceBlocks(").append(selRef(scene, step)).append(", ")
                        .append(blockState(step)).append(", ").append(step.boolParam("particles", true)).append(");\n");
            }
            case InstructionRegistry.WORLD_SET_BLOCKS -> {
                out.append(indent)
                        .append("scene.world().setBlocks(").append(selRef(scene, step)).append(", ")
                        .append(blockState(step)).append(", ").append(step.boolParam("particles", true)).append(");\n");
            }
            case InstructionRegistry.WORLD_MODIFY_BLOCK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().modifyBlock(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(modifyLambda(step)).append(", ")
                        .append(step.boolParam("particles", false)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.WORLD_CYCLE_BLOCK_PROPERTY -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().modifyBlock(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append("s -> modifyBlockState(s, ")
                        .append(Codegen.javaString(step.stringParam("property", ""))).append(", \"\"), false);\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.WORLD_MODIFY_BLOCKS -> {
                out.append(indent).append("scene.world().modifyBlocks(")
                        .append(selRef(scene, step)).append(", ")
                        .append(modifyLambda(step)).append(", ")
                        .append(step.boolParam("particles", false)).append(");\n");
            }
            case InstructionRegistry.WORLD_DESTROY_BLOCK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().destroyBlock(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.WORLD_BREAK_PROGRESS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().incrementBlockBreakingProgress(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.WORLD_TOGGLE_REDSTONE -> out.append(indent)
                    .append("scene.world().toggleRedstonePower(").append(selRef(scene, step)).append(");\n");
            case InstructionRegistry.WORLD_SET_REDSTONE_POWER -> {
                int power = Math.max(0, Math.min(15, step.intParam("power", 15)));
                out.append(indent).append("scene.world().modifyBlocks(")
                        .append(selRef(scene, step)).append(", s -> setRedstonePower(s, ")
                        .append(power).append("), false);\n");
            }
            case InstructionRegistry.WORLD_MODIFY_BE_NBT -> {
                out.append(indent).append("scene.world().modifyBlockEntityNBT(")
                        .append(selRef(scene, step))
                        .append(", net.minecraft.world.level.block.entity.BlockEntity.class, tag -> {\n");
                for (String statement : nbtEditStatements(step)) {
                    out.append(indent).append("        ").append(statement).append("\n");
                }
                String snbt = step.stringParam("snbt", "");
                if (!snbt.isBlank()) {
                    out.append(indent).append("        applySnbt(tag, ")
                            .append(Codegen.javaString(snbt)).append(");\n");
                }
                out.append(indent).append("    }, ").append(step.boolParam("redraw", false)).append(");\n");
            }
            case InstructionRegistry.WORLD_SET_KINETIC_SPEED -> {
                out.append(indent).append("scene.world().setKineticSpeed(")
                        .append(selRef(scene, step)).append(", ")
                        .append(Codegen.javaFloat((float) step.doubleParam("rpm", 8.0)))
                        .append(");\n");
            }
            case InstructionRegistry.WORLD_MULTIPLY_KINETIC_SPEED -> {
                out.append(indent).append("scene.world().multiplyKineticSpeed(")
                        .append(selRef(scene, step)).append(", ")
                        .append(Codegen.javaFloat((float) step.doubleParam("factor", 2.0)))
                        .append(");\n");
            }
            case InstructionRegistry.OVERLAY_TEXT -> {
                int ticks = step.ticks > 0 ? step.ticks : 80;
                out.append(indent).append("scene.overlay().showText(").append(ticks).append(")\n");
                if (step.boolParam("shared", false)) {
                    out.append(indent).append("        .sharedText(")
                            .append(Codegen.javaString(step.stringParam("text", ""))).append(")\n");
                } else {
                    out.append(indent).append("        .text(")
                            .append(Codegen.javaString(step.stringParam("text", ""))).append(")\n");
                }
                if (step.boolParam("anchored", true)) {
                    out.append(indent).append("        .pointAt(")
                            .append(vecExpr(step, "pos", new double[]{2.5, 1.5, 2.5}, imports)).append(")\n");
                    if (step.boolParam("placeNearTarget", true)) {
                        out.append(indent).append("        .placeNearTarget()\n");
                    }
                } else {
                    out.append(indent).append("        .independent(")
                            .append(step.intParam("independentY", 0)).append(")\n");
                }
                out.append(indent).append("        .colored(PonderPalette.").append(Codegen.palette(step)).append(")\n");
                if (step.keyframe || step.boolParam("keyframe", false)) {
                    out.append(indent).append("        .attachKeyFrame()\n");
                }
                out.append(indent).append("        ;\n");
                imports.add("net.minecraft.world.phys.Vec3");
                imports.add("net.createmod.ponder.api.PonderPalette");
            }
            case InstructionRegistry.OVERLAY_OUTLINE -> {
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String text = step.stringParam("text", "");
                if (text.isBlank()) {
                    out.append(indent).append("scene.overlay().showOutline(PonderPalette.")
                            .append(Codegen.palette(step)).append(", ")
                            .append(Codegen.javaString(step.stringParam("selection", "sel"))).append(", ")
                            .append(selRef(scene, step)).append(", ").append(ticks).append(");\n");
                } else {
                    out.append(indent).append("scene.overlay().showOutlineWithText(")
                            .append(selRef(scene, step)).append(", ").append(ticks).append(")\n");
                    out.append(indent).append("        .text(").append(Codegen.javaString(text)).append(")\n");
                    out.append(indent).append("        .colored(PonderPalette.").append(Codegen.palette(step)).append(")\n");
                    if (step.boolParam("placeNearTarget", false)) {
                        out.append(indent).append("        .placeNearTarget()\n");
                    }
                    if (step.keyframe || step.boolParam("keyframe", true)) {
                        out.append(indent).append("        .attachKeyFrame()\n");
                    }
                    out.append(indent).append("        ;\n");
                }
                imports.add("net.createmod.ponder.api.PonderPalette");
            }
            case InstructionRegistry.OVERLAY_LINE -> {
                double[] from = step.doubleArrayParam("from", new double[]{0.5, 1.5, 0.5});
                double[] to = step.doubleArrayParam("to", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String call = step.boolParam("big", false) ? "showBigLine" : "showLine";
                out.append(indent).append("scene.overlay().").append(call)
                        .append("(PonderPalette.").append(Codegen.palette(step))
                        .append(", ").append(vecExpr(step, "from", new double[]{0.5, 1.5, 0.5}, imports))
                        .append(", ").append(vecExpr(step, "to", new double[]{2.5, 1.5, 2.5}, imports))
                        .append(", ").append(ticks).append(");\n");
                imports.add("net.createmod.ponder.api.PonderPalette");
            }
            case InstructionRegistry.OVERLAY_CHASE_BOX -> {
                double[] from = step.doubleArrayParam("from", new double[]{0.0, 0.0, 0.0});
                double[] to = step.doubleArrayParam("to", new double[]{1.0, 1.0, 1.0});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                out.append(indent).append("scene.overlay().chaseBoundingBoxOutline(PonderPalette.")
                        .append(Codegen.palette(step)).append(", ")
                        .append(Codegen.javaString(step.stringParam("slot", "box"))).append(", new AABB(")
                        .append(Codegen.num(from[0])).append(", ").append(Codegen.num(from[1])).append(", ")
                        .append(Codegen.num(from[2])).append(", ").append(Codegen.num(to[0])).append(", ")
                        .append(Codegen.num(to[1])).append(", ").append(Codegen.num(to[2])).append("), ")
                        .append(ticks).append(");\n");
                imports.add("net.minecraft.world.phys.AABB");
                imports.add("net.createmod.ponder.api.PonderPalette");
            }
            case InstructionRegistry.OVERLAY_SCROLL_INPUT -> {
                int ticks = step.ticks > 0 ? step.ticks : 60;
                if (step.boolParam("centered", false)) {
                    out.append(indent).append("scene.overlay().showCenteredScrollInput(")
                            .append("BlockPos.containing(")
                            .append(vecExpr(step, "pos", new double[]{2.5, 1.5, 2.5}, imports))
                            .append("), Direction.").append(Codegen.direction(step))
                            .append(", ").append(ticks).append(");\n");
                    imports.add("net.minecraft.core.BlockPos");
                } else {
                    out.append(indent).append("scene.overlay().showScrollInput(")
                            .append(vecExpr(step, "pos", new double[]{2.5, 1.5, 2.5}, imports))
                            .append(", Direction.").append(Codegen.direction(step)).append(", ")
                            .append(ticks).append(");\n");
                }
                imports.add("net.minecraft.core.Direction");
            }
            case InstructionRegistry.OVERLAY_REPEATER_INPUT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                out.append(indent).append("scene.overlay().showRepeaterScrollInput(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(ticks).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.OVERLAY_FILTER_SLOT -> {
                int ticks = step.ticks > 0 ? step.ticks : 60;
                String side = step.stringParam("side", "NONE").trim().toUpperCase(java.util.Locale.ROOT);
                if (!InstructionRegistry.DIRECTIONS.contains(side)) {
                    out.append(indent).append("scene.overlay().showFilterSlotInput(")
                            .append(vecExpr(step, "pos", new double[]{2.5, 1.5, 2.5}, imports))
                            .append(", ").append(ticks).append(");\n");
                } else {
                    out.append(indent).append("scene.overlay().showFilterSlotInput(")
                            .append(vecExpr(step, "pos", new double[]{2.5, 1.5, 2.5}, imports))
                            .append(", Direction.")
                            .append(side).append(", ").append(ticks).append(");\n");
                    imports.add("net.minecraft.core.Direction");
                }
                imports.add("net.minecraft.world.phys.Vec3");
            }
            case InstructionRegistry.OVERLAY_CONTROLS -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{2.5, 1.5, 2.5});
                int ticks = step.ticks > 0 ? step.ticks : 60;
                out.append(indent).append("scene.overlay().showControls(").append(Codegen.vec3Java(pos))
                        .append(", Pointing.").append(pointing(step)).append(", ").append(ticks).append(")\n");
                switch (step.stringParam("click", "RIGHT").trim().toUpperCase(java.util.Locale.ROOT)) {
                    case "LEFT" -> out.append(indent).append("        .leftClick()\n");
                    case "SCROLL" -> out.append(indent).append("        .scroll()\n");
                    case "NONE" -> {
                    }
                    default -> out.append(indent).append("        .rightClick()\n");
                }
                String item = step.stringParam("item", "").trim();
                if (!item.isEmpty()) {
                    out.append(indent).append("        .withItem(").append(Codegen.itemStackJava(item))
                            .append(")\n");
                    imports.add("net.minecraft.world.item.ItemStack");
                    imports.add("net.minecraft.core.registries.BuiltInRegistries");
                    imports.add("net.minecraft.resources.ResourceLocation");
                }
                switch (step.stringParam("modifier", "NONE").trim().toUpperCase(java.util.Locale.ROOT)) {
                    case "SNEAK" -> out.append(indent).append("        .whileSneaking()\n");
                    case "CTRL" -> out.append(indent).append("        .whileCTRL()\n");
                    default -> {
                    }
                }
                String icon = step.stringParam("icon", "").trim();
                if (icon.matches("I_[A-Z0-9_]+")) {
                    out.append(indent).append("        .showing(AllIcons.").append(icon).append(")\n");
                    imports.add("com.simibubi.create.foundation.gui.AllIcons");
                } else if (!icon.isEmpty()) {
                    out.append(indent).append("        // icon '").append(Codegen.comment(icon))
                            .append("' is not an AllIcons constant; dropped\n");
                }
                out.append(indent).append("        ;\n");
                imports.add("net.minecraft.world.phys.Vec3");
                imports.add("net.createmod.catnip.math.Pointing");
            }
            case InstructionRegistry.EFFECT_PARTICLES -> {
                double[] motion = step.doubleArrayParam("motion", new double[]{0.0, 0.1, 0.0});
                float amount = (float) step.doubleParam("count", 1.0);
                int cycles = Math.max(1, step.intParam("cycles", 1));
                out.append(indent).append("scene.effects().emitParticles(")
                        .append(vecExpr(step, "pos", new double[]{2.5, 1.5, 2.5}, imports)).append(",\n");
                out.append(indent).append("        scene.effects().")
                        .append(step.stringParam("emitter", "SIMPLE").equalsIgnoreCase("WITHIN_BLOCK_SPACE")
                                ? "particleEmitterWithinBlockSpace" : "simpleParticleEmitter")
                        .append("(")
                        .append(particleOptions(step)).append(", ")
                        .append(Codegen.vec3Java(motion)).append("),\n");
                out.append(indent).append("        ").append(Codegen.javaFloat(amount)).append(", ")
                        .append(cycles).append(");\n");
                imports.add("net.minecraft.world.phys.Vec3");
            }
            case InstructionRegistry.EFFECT_INDICATE_REDSTONE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.effects().indicateRedstone(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.EFFECT_INDICATE_SUCCESS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.effects().indicateSuccess(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.EFFECT_REDSTONE_PARTICLES -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.effects().createRedstoneParticles(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(StoryboardCompiler.intColor(step, "color", 0xFF0000)).append(", ")
                        .append(step.intParam("amount", 10)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_ROTATE_BEARING -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().rotateBearing(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(Codegen.javaFloat((float) step.doubleParam("angle", 90.0))).append(", ")
                        .append(net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_MOVE_PULLEY -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().movePulley(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(Codegen.javaFloat((float) step.doubleParam("distance", 1.0))).append(", ")
                        .append(net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_ANIMATE_BOGEY -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().animateBogey(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(Codegen.javaFloat((float) step.doubleParam("distance", 1.0))).append(", ")
                        .append(net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_MOVE_DEPLOYER -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().moveDeployer(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(Codegen.javaFloat((float) step.doubleParam("distance", 1.0))).append(", ")
                        .append(net.multyfora.easyponders.ponder.TimelineClock.animationTicks(step)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<BeltItemElement> ").append(local)
                        .append(" = scene.world().createItemOnBelt(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append("Direction.").append(Codegen.direction(step)).append(", ")
                        .append(itemStack(step)).append(");\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("com.simibubi.create.foundation.ponder.element.BeltItemElement");
                imports.add("net.minecraft.core.BlockPos");
                imports.add("net.minecraft.core.Direction");
                imports.add("net.minecraft.world.item.ItemStack");
                imports.add("net.minecraft.core.registries.BuiltInRegistries");
                imports.add("net.minecraft.resources.ResourceLocation");
            }
            case InstructionRegistry.CREATE_CREATE_ITEM_ON_BELT_LIKE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().createItemOnBeltLike(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append("Direction.").append(Codegen.direction(step)).append(", ")
                        .append(itemStack(step)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
                imports.add("net.minecraft.core.Direction");
                imports.add("net.minecraft.world.item.ItemStack");
                imports.add("net.minecraft.core.registries.BuiltInRegistries");
                imports.add("net.minecraft.resources.ResourceLocation");
            }
            case InstructionRegistry.CREATE_REMOVE_ITEMS_FROM_BELT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().removeItemsFromBelt(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_STALL_BELT_ITEM -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local != null) {
                    out.append(indent).append("scene.world().stallBeltItem(").append(local).append(", ")
                            .append(step.boolParam("stalled", true)).append(");\n");
                }
            }
            case InstructionRegistry.CREATE_CHANGE_BELT_ITEM -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local != null) {
                    out.append(indent).append("scene.world().changeBeltItemTo(").append(local).append(", ")
                            .append(itemStack(step)).append(");\n");
                    imports.add("net.minecraft.world.item.ItemStack");
                    imports.add("net.minecraft.core.registries.BuiltInRegistries");
                    imports.add("net.minecraft.resources.ResourceLocation");
                }
            }
            case InstructionRegistry.CREATE_PROPAGATE_PIPE_CHANGE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().propagatePipeChange(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_SET_FILTER_DATA -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().setFilterData(util.select().position(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append("net.minecraft.world.level.block.entity.BlockEntity.class, ")
                        .append(itemStack(step)).append(");\n");
                imports.add("net.minecraft.world.item.ItemStack");
                imports.add("net.minecraft.core.registries.BuiltInRegistries");
                imports.add("net.minecraft.resources.ResourceLocation");
            }
            case InstructionRegistry.CREATE_INSTRUCT_ARM -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().instructArm(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append("com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase.")
                        .append(armPhase(step)).append(", ").append(itemStack(step)).append(", ")
                        .append(step.intParam("targetPoint", 0)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
                imports.add("net.minecraft.world.item.ItemStack");
                imports.add("net.minecraft.core.registries.BuiltInRegistries");
                imports.add("net.minecraft.resources.ResourceLocation");
            }
            case InstructionRegistry.CREATE_FLAP_FUNNEL -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().flapFunnel(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(step.boolParam("outward", true)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_SET_CRAFTING_RESULT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().setCraftingResult(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(itemStack(step)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
                imports.add("net.minecraft.world.item.ItemStack");
                imports.add("net.minecraft.core.registries.BuiltInRegistries");
                imports.add("net.minecraft.resources.ResourceLocation");
            }
            case InstructionRegistry.CREATE_CONNECT_CRAFTER_INVS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                int[] pos2 = step.intArrayParam("pos2", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().connectCrafterInvs(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2])
                        .append("), new BlockPos(").append(pos2[0]).append(", ").append(pos2[1]).append(", ")
                        .append(pos2[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_TOGGLE_CONTROLS -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().toggleControls(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_ANIMATE_TRAIN_STATION -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().animateTrainStation(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(step.boolParam("trainPresent", true)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_CHANGE_SIGNAL_STATE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().changeSignalState(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append("com.simibubi.create.content.trains.signal.SignalBlockEntity.SignalState.")
                        .append(signalState(step)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_CONDUCTOR_BLAZE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().conductorBlaze(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(step.boolParam("conductor", true)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_SET_DISPLAY_BOARD_TEXT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                String component = step.boolParam("translatable", false)
                        ? "Component.translatable(" + Codegen.javaString(step.stringParam("text", "")) + ")"
                        : "Component.literal(" + Codegen.javaString(step.stringParam("text", "")) + ")";
                out.append(indent).append("scene.world().setDisplayBoardText(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(step.intParam("line", 0)).append(", ").append(component).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
                imports.add("net.minecraft.network.chat.Component");
            }
            case InstructionRegistry.CREATE_DYE_DISPLAY_BOARD -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().dyeDisplayBoard(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append(step.intParam("line", 0)).append(", net.minecraft.world.item.DyeColor.")
                        .append(step.stringParam("color", "WHITE").toUpperCase(java.util.Locale.ROOT))
                        .append(");\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_FLASH_DISPLAY_LINK -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.world().flashDisplayLink(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_BIRB_ON_TURNTABLE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<ParrotElement> ").append(local)
                        .append(" = scene.special().birbOnTurntable(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.ParrotElement");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_BIRB_ON_SPINNY_SHAFT -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                String local = Codegen.linkLocal(scene, step);
                out.append(indent).append("ElementLink<ParrotElement> ").append(local)
                        .append(" = scene.special().birbOnSpinnyShaft(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.createmod.ponder.api.element.ElementLink");
                imports.add("net.createmod.ponder.api.element.ParrotElement");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_CONDUCTOR_BIRB -> {
                String local = Codegen.consumedLinkLocal(scene, step);
                if (local != null) {
                    out.append(indent).append("scene.special().conductorBirb(").append(local).append(", ")
                            .append(step.boolParam("conductor", true)).append(");\n");
                }
            }
            case InstructionRegistry.CREATE_SUPER_GLUE -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.effects().superGlue(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("), ")
                        .append("Direction.").append(Codegen.direction(step)).append(", ")
                        .append(step.boolParam("fullBlock", true)).append(");\n");
                imports.add("net.minecraft.core.BlockPos");
                imports.add("net.minecraft.core.Direction");
            }
            case InstructionRegistry.CREATE_ROTATION_SPEED_INDICATOR -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.effects().rotationSpeedIndicator(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.CREATE_ROTATION_DIRECTION_INDICATOR -> {
                int[] pos = step.intArrayParam("pos", new int[]{0, 1, 0});
                out.append(indent).append("scene.effects().rotationDirectionIndicator(new BlockPos(")
                        .append(pos[0]).append(", ").append(pos[1]).append(", ").append(pos[2]).append("));\n");
                imports.add("net.minecraft.core.BlockPos");
            }
            case InstructionRegistry.FLOW_BARRIER -> out.append(indent)
                    .append("// barrier '").append(Codegen.comment(step.stringParam("name", "barrier")))
                    .append("' (flattened away)\n");
            case InstructionRegistry.FLOW_REPEAT -> out.append(indent)
                    .append("// flow.repeat (expanded)\n");
            case InstructionRegistry.FLOW_CALL -> out.append(indent)
                    .append("// flow.call to macro '")
                    .append(Codegen.comment(step.stringParam("macro", ""))).append("' (expanded)\n");
            case InstructionRegistry.CUSTOM_INSTRUCTION -> {
                String fqn = step.stringParam("class", "").trim();
                if (fqn.isEmpty()) {
                    out.append(indent).append("// custom.instruction has no class\n");
                } else {
                    out.append(indent).append("scene.addInstruction(new ").append(fqn).append("(");
                    java.util.List<net.multyfora.easyponders.ponder.CustomInstruction.Arg> args =
                            net.multyfora.easyponders.ponder.CustomInstruction.parse(step);
                    for (int i = 0; i < args.size(); i++) {
                        if (i > 0) {
                            out.append(", ");
                        }
                        out.append(customArgJava(scene, args.get(i), imports));
                    }
                    out.append("));\n");
                }
            }
            case InstructionRegistry.CUSTOM_CALLBACK -> {
                String id = step.stringParam("id", "").trim();
                net.multyfora.easyponders.ponder.StepCallbacks.Callback callback =
                        net.multyfora.easyponders.ponder.StepCallbacks.get(id);
                if (callback == null || callback.javaRef().isBlank()) {
                    out.append(indent).append("// custom.callback '").append(Codegen.comment(id))
                            .append("' is not registered; nothing to emit\n");
                } else {
                    String args = step.stringParam("args", "");
                    out.append(indent).append("scene.addInstruction(s -> ").append(callback.javaRef())
                            .append("(s");
                    if (!args.isBlank()) {
                        out.append(", ").append(Codegen.javaString(args));
                    }
                    out.append("));\n");
                }
            }
            case InstructionRegistry.CUSTOM_RAW_JAVA -> {
                String code = step.stringParam("code", "");
                if (!code.isBlank()) {
                    out.append(indent).append("// custom.rawJava (export-only; never run in game)\n");
                    for (String line : code.split("\n", -1)) {
                        out.append(indent).append(line).append("\n");
                    }
                }
            }
            case InstructionRegistry.DEBUG_SCHEMATIC ->
                out.append(indent).append("scene.debug().debugSchematic();\n");
            case InstructionRegistry.CUSTOM_IMPORTED -> out.append(indent)
                    .append("// imported from ").append(Codegen.comment(step.stringParam("source", "")))
                    .append(": ").append(Codegen.comment(step.stringParam("label", "")))
                    .append(" - replays the original mod's code in game and has no exported form\n");
            default -> out.append(indent).append("// TODO: unknown step type ")
                    .append(Codegen.comment(String.valueOf(step.type))).append("\n");
        }
        return false;
    }

    private static String selRef(ProjectModel.SceneDef scene, Step step) {
        String local = Codegen.selectionLocal(scene, step);
        return local != null ? local : Codegen.selectJava(scene, step);
    }

    private static boolean usesBlockState(ProjectModel project) {
        return anyStepIn(project, InstructionRegistry.WORLD_SET_BLOCK,
                InstructionRegistry.WORLD_SET_BLOCKS,
                InstructionRegistry.WORLD_REPLACE_BLOCKS,
                InstructionRegistry.WORLD_MODIFY_BLOCK,
                InstructionRegistry.WORLD_MODIFY_BLOCKS);
    }

    private static boolean usesParticles(ProjectModel project) {
        if (project.scenes == null) {
            return false;
        }
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene == null || scene.steps == null) {
                continue;
            }
            for (Step step : scene.steps) {
                if (step != null && step.enabled
                        && InstructionRegistry.EFFECT_PARTICLES.equals(step.type)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String vecExpr(Step step, String name, double[] fallback, Set<String> imports) {
        if (net.multyfora.easyponders.ponder.VecParams.isObject(step, name)) {
            imports.add("net.minecraft.core.BlockPos");
            imports.add("net.minecraft.core.Direction");
        } else {
            imports.add("net.minecraft.world.phys.Vec3");
        }
        return net.multyfora.easyponders.ponder.VecParams.java(step, name, fallback);
    }

    private static String itemStack(Step step) {
        return Codegen.itemStackJava(step.stringParam("item", ""));
    }

    private static String armPhase(Step step) {
        String raw = step.stringParam("phase", "SEARCH_INPUTS").trim()
                .toUpperCase(java.util.Locale.ROOT);
        return InstructionRegistry.ARM_PHASES.contains(raw) ? raw : "SEARCH_INPUTS";
    }

    private static String signalState(Step step) {
        String raw = step.stringParam("state", "GREEN").trim().toUpperCase(java.util.Locale.ROOT);
        return InstructionRegistry.SIGNAL_STATES.contains(raw) ? raw : "GREEN";
    }

    private static String customArgJava(ProjectModel.SceneDef scene,
            net.multyfora.easyponders.ponder.CustomInstruction.Arg arg, Set<String> imports) {
        com.google.gson.JsonElement value = arg.value();
        return switch (arg.type()) {
            case "int" -> String.valueOf(value.getAsInt());
            case "long" -> value.getAsLong() + "L";
            case "float" -> Codegen.javaFloat(value.getAsFloat());
            case "double" -> Codegen.num(value.getAsDouble());
            case "bool" -> String.valueOf(value.getAsBoolean());
            case "direction" -> {
                imports.add("net.minecraft.core.Direction");
                yield "Direction." + value.getAsString().trim().toUpperCase(java.util.Locale.ROOT);
            }
            case "pos", "pos3" -> {
                int[] pos = customInts(value);
                imports.add("net.minecraft.core.BlockPos");
                yield "new BlockPos(" + pos[0] + ", " + pos[1] + ", " + pos[2] + ")";
            }
            case "vec3" -> {
                double[] vec = customDoubles(value);
                imports.add("net.minecraft.world.phys.Vec3");
                yield "new Vec3(" + Codegen.num(vec[0]) + ", " + Codegen.num(vec[1]) + ", "
                        + Codegen.num(vec[2]) + ")";
            }
            case "selection" -> Codegen.selectJava(scene, selectionStep(value.getAsString()));
            default -> Codegen.javaString(value.getAsString());
        };
    }

    private static int[] customInts(com.google.gson.JsonElement value) {
        if (value.isJsonArray() && value.getAsJsonArray().size() == 3) {
            var array = value.getAsJsonArray();
            return new int[]{array.get(0).getAsInt(), array.get(1).getAsInt(), array.get(2).getAsInt()};
        }
        return new int[]{0, 1, 0};
    }

    private static double[] customDoubles(com.google.gson.JsonElement value) {
        if (value.isJsonArray() && value.getAsJsonArray().size() == 3) {
            var array = value.getAsJsonArray();
            return new double[]{array.get(0).getAsDouble(), array.get(1).getAsDouble(),
                    array.get(2).getAsDouble()};
        }
        return new double[]{0, 1, 0};
    }

    private static String modifyLambda(Step step) {
        String op = step.stringParam("op", "CYCLE_PROPERTY");
        if ("KEEP_PROPERTIES_CHANGE_BLOCK".equals(op)) {
            return "s -> changeBlockKeepingProperties(s, " + blockState(step) + ")";
        }
        String property = Codegen.javaString(step.stringParam("property", ""));
        if ("SET_PROPERTY".equals(op)) {
            return "s -> modifyBlockState(s, " + property + ", "
                    + Codegen.javaString(step.stringParam("value", "")) + ")";
        }
        return "s -> modifyBlockState(s, " + property + ", \"\")";
    }

    private static java.util.List<String> nbtEditStatements(Step step) {
        java.util.List<String> statements = new java.util.ArrayList<>();
        for (net.multyfora.easyponders.ponder.NbtEdits.Edit edit
                : net.multyfora.easyponders.ponder.NbtEdits.rows(step)) {
            String owner = "tag";
            String[] parts = edit.path().split("\\.");
            for (int i = 0; i < parts.length - 1; i++) {
                owner += ".getCompound(" + Codegen.javaString(parts[i]) + ")";
            }
            String key = Codegen.javaString(parts[parts.length - 1]);
            String value = edit.value();
            statements.add(switch (edit.type()) {
                case "byte" -> owner + ".putByte(" + key + ", (byte) " + numOrZero(value) + ");";
                case "short" -> owner + ".putShort(" + key + ", (short) " + numOrZero(value) + ");";
                case "int" -> owner + ".putInt(" + key + ", " + numOrZero(value) + ");";
                case "long" -> owner + ".putLong(" + key + ", " + numOrZero(value) + "L);";
                case "float" -> owner + ".putFloat(" + key + ", " + numOrZero(value) + "f);";
                case "double" -> owner + ".putDouble(" + key + ", " + numOrZero(value) + ");";
                case "boolean", "bool" -> owner + ".putBoolean(" + key + ", " + Boolean.parseBoolean(value) + ");";
                default -> owner + ".putString(" + key + ", " + Codegen.javaString(value) + ");";
            });
        }
        return statements;
    }

    private static String numOrZero(String raw) {
        try {
            return Codegen.num(Double.parseDouble(raw.trim()));
        } catch (RuntimeException e) {
            return "0";
        }
    }

    private static boolean usesStackHelper(ProjectModel project) {
        if (project == null) {
            return false;
        }
        for (ProjectModel.SceneDef scene : project.scenes) {
            for (Step step : scene.steps) {
                if (net.multyfora.easyponders.ponder.ItemStacks.isSnbt(step.stringParam("item", ""))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean usesEntityHelpers(ProjectModel project) {
        return anyStepIn(project, InstructionRegistry.WORLD_CREATE_ENTITY,
                InstructionRegistry.WORLD_MODIFY_ENTITY,
                InstructionRegistry.WORLD_MODIFY_ENTITIES,
                InstructionRegistry.WORLD_MODIFY_ENTITIES_INSIDE);
    }

    private static String entityOpCall(Step step) {
        String op = step.stringParam("op", "DISCARD").trim().toUpperCase(java.util.Locale.ROOT);
        return switch (op) {
            case "SET_MOTION" -> {
                double[] motion = step.doubleArrayParam("motion", new double[]{0, 0, 0});
                yield "modifyEntity(e, \"SET_MOTION\", " + Codegen.num(motion[0]) + ", "
                        + Codegen.num(motion[1]) + ", " + Codegen.num(motion[2]) + ", \"\")";
            }
            case "TELEPORT" -> {
                double[] pos = step.doubleArrayParam("pos", new double[]{0, 0, 0});
                yield "modifyEntity(e, \"TELEPORT\", " + Codegen.num(pos[0]) + ", "
                        + Codegen.num(pos[1]) + ", " + Codegen.num(pos[2]) + ", \"\")";
            }
            case "SET_NBT" -> "modifyEntity(e, \"SET_NBT\", 0, 0, 0, "
                    + Codegen.javaString(step.stringParam("nbt", "")) + ")";
            default -> "modifyEntity(e, \"DISCARD\", 0, 0, 0, \"\")";
        };
    }

    private static String entityTypeFilter(Step step) {
        String raw = step.stringParam("entityType", "ANY").trim();
        if (raw.isEmpty() || raw.equalsIgnoreCase("any")) {
            return "";
        }
        return raw.contains(":") ? raw : "minecraft:" + raw;
    }

    private static String parrotPoseJava(Step step) {
        return switch (step.stringParam("pose", "FACE_POINT_OF_INTEREST")
                .trim().toUpperCase(java.util.Locale.ROOT)) {
            case "FACE_CURSOR" -> "net.createmod.ponder.api.element.ParrotPose.FaceCursorPose::new";
            case "FLAPPY" -> "net.createmod.ponder.api.element.ParrotPose.FlappyPose::new";
            case "DANCE" -> "net.createmod.ponder.api.element.ParrotPose.DancePose::new";
            case "SPIN_ON_COMPONENT" -> {
                int[] p = step.intArrayParam("componentPos", new int[]{0, 1, 0});
                yield "() -> new com.simibubi.create.foundation.ponder.CreateSceneBuilder.SpecialInstructions"
                        + ".ParrotSpinOnComponentPose(new net.minecraft.core.BlockPos("
                        + p[0] + ", " + p[1] + ", " + p[2] + "))";
            }
            default -> "net.createmod.ponder.api.element.ParrotPose.FacePointOfInterestPose::new";
        };
    }

    private static String cartJavaClass(String type) {
        return switch (type == null ? "" : type.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "MINECART" -> "Minecart";
            case "FURNACE" -> "MinecartFurnace";
            case "HOPPER" -> "MinecartHopper";
            case "TNT" -> "MinecartTNT";
            case "COMMAND_BLOCK" -> "MinecartCommandBlock";
            case "SPAWNER" -> "MinecartSpawner";
            default -> "MinecartChest";
        };
    }

    private static boolean usesBlockProperties(ProjectModel project) {
        return anyStepIn(project, InstructionRegistry.WORLD_MODIFY_BLOCK,
                InstructionRegistry.WORLD_CYCLE_BLOCK_PROPERTY,
                InstructionRegistry.WORLD_MODIFY_BLOCKS);
    }

    private static boolean usesRedstonePower(ProjectModel project) {
        return anyStepIn(project, InstructionRegistry.WORLD_SET_REDSTONE_POWER);
    }

    private static boolean usesNbtEdits(ProjectModel project) {
        return anyStepIn(project, InstructionRegistry.WORLD_MODIFY_BE_NBT);
    }

    private static boolean anyStepIn(ProjectModel project, String... types) {
        if (project.scenes == null) {
            return false;
        }
        for (ProjectModel.SceneDef scene : project.scenes) {
            if (scene == null || scene.steps == null) {
                continue;
            }
            for (Step step : scene.steps) {
                if (step == null || !step.enabled || step.type == null) {
                    continue;
                }
                for (String type : types) {
                    if (type.equals(step.type)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static String blockState(Step step) {
        return "blockState(scene, " + Codegen.javaString(
                net.multyfora.easyponders.ponder.BlockStates.normalize(Codegen.blockId(step))) + ")";
    }

    private static String particleOptions(Step step) {
        return "particle(scene, " + Codegen.javaString(
                net.multyfora.easyponders.ponder.Particles.normalize(Codegen.particleId(step))) + ")";
    }

    private static String pointing(Step step) {
        try {
            return net.createmod.catnip.math.Pointing
                    .valueOf(step.stringParam("pointing", "DOWN").trim().toUpperCase(java.util.Locale.ROOT)).name();
        } catch (IllegalArgumentException e) {
            return "DOWN";
        }
    }

    private static String capitalize(String value) {
        StringBuilder out = new StringBuilder(value.length());
        boolean startOfSegment = true;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '_' || c == '-' || c == '.') {
                startOfSegment = true;
                continue;
            }
            out.append(startOfSegment ? Character.toUpperCase(c) : c);
            startOfSegment = false;
        }
        return out.toString();
    }
}
