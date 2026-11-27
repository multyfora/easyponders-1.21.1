package net.multyfora.easyponders.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.multyfora.easyponders.EasyPonders;
import net.multyfora.easyponders.ponder.AnchorIds;
import net.multyfora.easyponders.ponder.CaptureSession;
import net.multyfora.easyponders.ponder.Diagnostics;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.ProjectStore;
import net.multyfora.easyponders.ponder.SchematicCapture;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.multyfora.easyponders.ponder.codegen.Exporter;
import net.multyfora.easyponders.network.StudioPayload;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class EasyPondersCommands {
    private EasyPondersCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("easyponders")
                .requires(source -> source.hasPermission(0))
                .then(Commands.literal("list")
                        .executes(EasyPondersCommands::listProjects))
                .then(Commands.literal("structures")
                        .executes(EasyPondersCommands::listStructures))
                .then(Commands.literal("open")
                        .then(Commands.argument("item", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> suggestAnchors(builder))
                                .executes(EasyPondersCommands::openProject))
                        .executes(EasyPondersCommands::openStudio))
                .then(Commands.literal("reset_first_use")
                        .executes(EasyPondersCommands::resetFirstUse))
                .then(Commands.literal("validate")
                        .then(Commands.argument("item", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> suggestAnchors(builder))
                                .executes(EasyPondersCommands::validateOne))
                        .executes(EasyPondersCommands::validateAll))
                .then(Commands.literal("new")
                        .requires(EasyPondersCommands::canEdit)
                        .then(Commands.argument("item", ResourceLocationArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider
                                        .suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                                .executes(EasyPondersCommands::newProject)))
                .then(Commands.literal("import")
                        .requires(EasyPondersCommands::canEdit)
                        .then(Commands.argument("item", ResourceLocationArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider
                                        .suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                                .executes(EasyPondersCommands::importPonder)))
                .then(Commands.literal("delete")
                        .requires(EasyPondersCommands::canEdit)
                        .then(Commands.argument("item", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> suggestAnchors(builder))
                                .executes(EasyPondersCommands::deleteProject)))
                .then(Commands.literal("reload")
                        .requires(EasyPondersCommands::canEdit)
                        .executes(EasyPondersCommands::reloadProjects))
                .then(Commands.literal("build")
                        .requires(EasyPondersCommands::canEdit)
                        .then(Commands.argument("item", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> suggestAnchors(builder))
                                .executes(EasyPondersCommands::enterBuildWorld)))
                .then(Commands.literal("leave")
                        .requires(EasyPondersCommands::canEdit)
                        .executes(EasyPondersCommands::leaveBuildWorld))
                .then(Commands.literal("pos1")
                        .requires(EasyPondersCommands::canEdit)
                        .executes(context -> pickCorner(context, true)))
                .then(Commands.literal("pos2")
                        .requires(EasyPondersCommands::canEdit)
                        .executes(context -> pickCorner(context, false)))
                .then(Commands.literal("capture")
                        .requires(EasyPondersCommands::canEdit)
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, builder) -> suggestStructures(builder))
                                .executes(EasyPondersCommands::captureRegion)))
                .then(Commands.literal("export")
                        .requires(EasyPondersCommands::canEdit)
                        .then(Commands.literal("java")
                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                        .suggests((ctx, builder) -> suggestAnchors(builder))
                                        .executes(context -> exportProject(context, true,
                                                ResourceLocationArgument.getId(context, "item").toString())))
                                .executes(context -> exportProject(context, true, null)))
                        .then(Commands.literal("kubejs")
                                .then(Commands.argument("item", ResourceLocationArgument.id())
                                        .suggests((ctx, builder) -> suggestAnchors(builder))
                                        .executes(context -> exportProject(context, false,
                                                ResourceLocationArgument.getId(context, "item").toString())))
                                .executes(context -> exportProject(context, false, null)))));
    }

    private static int enterBuildWorld(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String anchor = ResourceLocationArgument.getId(context, "item").toString();
        net.minecraft.server.level.ServerPlayer player = context.getSource().getPlayerOrException();
        boolean known = ProjectStore.loadAll().stream()
                .anyMatch(loaded -> AnchorIds.normalize(loaded.project().anchorItem).equals(AnchorIds.normalize(anchor)));
        if (!known) {
            context.getSource().sendFailure(net.minecraft.network.chat.Component.literal(
                    "No project for " + anchor + "."));
            return 0;
        }
        net.multyfora.easyponders.ponder.BuildWorlds.enter(player, anchor, "");
        return 1;
    }

    private static int leaveBuildWorld(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.multyfora.easyponders.ponder.BuildWorlds.leave(context.getSource().getPlayerOrException());
        return 1;
    }

    private static boolean canEdit(CommandSourceStack source) {
        return source.hasPermission(2);
    }

    private static CompletableFuture<Suggestions> suggestAnchors(SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
                ProjectStore.loadAll().stream()
                        .map(loaded -> loaded.project().anchorItem)
                        .filter(anchor -> {
                            try {
                                AnchorIds.parseLenient(anchor);
                                return true;
                            } catch (RuntimeException e) {
                                return false;
                            }
                        })
                        .toList(), builder);
    }

    private static CompletableFuture<Suggestions> suggestStructures(SuggestionsBuilder builder) {
        List<String> names = new ArrayList<>();
        for (Path path : SchematicStore.list()) {
            String file = path.getFileName().toString();
            String name = file.endsWith(".nbt") ? file.substring(0, file.length() - 4) : file;
            if (SchematicStore.safePath(name) != null) {
                names.add(name);
            }
        }
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static int newProject(CommandContext<CommandSourceStack> context) {
        ResourceLocation id = ResourceLocationArgument.getId(context, "item");
        if (!BuiltInRegistries.ITEM.containsKey(id)) {
            reply(context, "Unknown item '" + id + "'. Pick one from autocomplete (TAB).");
            return 0;
        }
        Path existing = ProjectStore.projectsDir().resolve(ProjectStore.fileNameForAnchor(id.toString()));
        if (Files.isRegularFile(existing)) {
            reply(context, "Project for '" + id + "' already exists: " + existing.getFileName());
            return 0;
        }
        try {
            SchematicStore.ensureDirs();
            Path file = ProjectStore.save(id.toString(), ProjectModel.createDefault(id.toString()));
            reply(context, "Created project for '" + id + "' -> " + file.getFileName());
            sendToAllPlayers(context, StudioPayload.openSetup(id.toString()));
            return 1;
        } catch (IOException e) {
            reply(context, "Failed to save project: " + e.getMessage());
            return 0;
        }
    }

    private static int deleteProject(CommandContext<CommandSourceStack> context) {
        ResourceLocation id = ResourceLocationArgument.getId(context, "item");
        Path file = ProjectStore.projectsDir().resolve(ProjectStore.fileNameForAnchor(id.toString()));
        if (!Files.isRegularFile(file)) {
            reply(context, "No project for '" + id + "'.");
            return 0;
        }
        try {
            Files.delete(file);
            reply(context, "Deleted project '" + id + "' (" + file.getFileName() + ").");
            sendToAllPlayers(context, StudioPayload.reload());
            return 1;
        } catch (IOException e) {
            reply(context, "Delete failed: " + e.getMessage());
            return 0;
        }
    }

    private static int listProjects(CommandContext<CommandSourceStack> context) {
        List<ProjectStore.LoadedProject> projects = ProjectStore.loadAll();
        if (projects.isEmpty()) {
            reply(context, "No EasyPonders projects yet. Create one with /easyponders new <item-id>.");
            return 0;
        }
        reply(context, "EasyPonders projects (" + projects.size() + "):");
        for (ProjectStore.LoadedProject loaded : projects) {
            ProjectModel project = loaded.project();
            int errors = 0;
            int warnings = 0;
            for (Diagnostics.Issue issue : Diagnostics.validate(project)) {
                if (issue.level() == Diagnostics.Level.ERROR) {
                    errors++;
                } else if (issue.level() == Diagnostics.Level.WARN) {
                    warnings++;
                }
            }
            reply(context, " - " + project.anchorItem + " [" + project.scenes.size() + " scene(s)]"
                    + (errors > 0 ? " <" + errors + " error(s)>" : warnings > 0 ? " <" + warnings + " warning(s)>" : "")
                    + " <" + loaded.file().getFileName() + ">");
        }
        return projects.size();
    }

    private static int openProject(CommandContext<CommandSourceStack> context) {
        ResourceLocation id = ResourceLocationArgument.getId(context, "item");
        String normalized = AnchorIds.normalize(id.toString());
        boolean exists = ProjectStore.loadAll().stream()
                .anyMatch(loaded -> AnchorIds.normalize(loaded.project().anchorItem).equals(normalized));
        if (!exists) {
            reply(context, "No project for '" + id + "'. /easyponders new " + id + " creates one.");
            return 0;
        }
        if (!sendToSource(context, StudioPayload.openProject(normalized))) {
            reply(context, "Run this in-game to open the studio.");
            return 0;
        }
        reply(context, "Opening '" + id + "' in the studio. Projects must exist on this client too "
                + "(single player, or a synced config folder on a server).");
        return 1;
    }

    private static int importPonder(CommandContext<CommandSourceStack> context) {
        ResourceLocation id = ResourceLocationArgument.getId(context, "item");
        if (!sendToSource(context, StudioPayload.importPonder(AnchorIds.normalize(id.toString())))) {
            reply(context, "Run this in-game: Ponder scenes are imported on the client.");
            return 0;
        }
        reply(context, "Importing the Ponder scenes registered for '" + id + "'.");
        return 1;
    }

    private static int openStudio(CommandContext<CommandSourceStack> context) {
        if (!sendToSource(context, StudioPayload.openStudio())) {
            reply(context, "Run this in-game to open the studio.");
            return 0;
        }
        reply(context, "Opening the EasyPonders studio. Projects must exist on this client too "
                + "(single player, or a synced config folder on a server).");
        return 1;
    }

    private static int resetFirstUse(CommandContext<CommandSourceStack> context) {
        if (!sendToSource(context, StudioPayload.resetFirstUse())) {
            reply(context, "Run this in-game: tutorials and first-use notices are stored on the client.");
            return 0;
        }
        return 1;
    }

    private static int reloadProjects(CommandContext<CommandSourceStack> context) {
        List<ProjectStore.LoadedProject> projects = ProjectStore.loadAll();
        int scenes = projects.stream().mapToInt(loaded -> loaded.project().scenes.size()).sum();
        reply(context, "Re-read " + projects.size() + " project(s), " + scenes + " scene(s) from disk.");
        sendToAllPlayers(context, StudioPayload.reload());
        return projects.size();
    }

    private static int validateAll(CommandContext<CommandSourceStack> context) {
        return validate(context, null);
    }

    private static int validateOne(CommandContext<CommandSourceStack> context) {
        return validate(context, ResourceLocationArgument.getId(context, "item").toString());
    }

    private static int validate(CommandContext<CommandSourceStack> context, String filter) {
        String normalized = filter == null ? null : AnchorIds.normalize(filter);
        List<ProjectStore.LoadedProject> projects = ProjectStore.loadAll().stream()
                .filter(loaded -> normalized == null
                        || AnchorIds.normalize(loaded.project().anchorItem).equals(normalized))
                .toList();
        if (projects.isEmpty()) {
            reply(context, filter == null ? "No projects to validate." : "No project for '" + filter + "'.");
            return 0;
        }
        int errors = 0;
        int warnings = 0;
        for (ProjectStore.LoadedProject loaded : projects) {
            List<Diagnostics.Issue> issues = Diagnostics.validate(loaded.project());
            if (issues.isEmpty()) {
                reply(context, "OK " + loaded.project().anchorItem);
            }
            for (Diagnostics.Issue issue : issues) {
                if (issue.level() == Diagnostics.Level.ERROR) {
                    errors++;
                } else if (issue.level() == Diagnostics.Level.WARN) {
                    warnings++;
                }
                reply(context, issue.toString());
            }
        }
        reply(context, (errors == 0 ? "Validation passed" : "Validation found " + errors + " error(s)")
                + (warnings > 0 ? ", " + warnings + " warning(s)" : "") + ".");
        return errors == 0 ? 1 : 0;
    }

    private static int listStructures(CommandContext<CommandSourceStack> context) {
        List<Path> structures = SchematicStore.list();
        if (structures.isEmpty()) {
            reply(context, "No .nbt schematics in config/easyponders/structures/ (baseplate-only scenes need none).");
            return 0;
        }
        reply(context, "Structures (" + structures.size() + "):");
        for (Path path : structures) {
            String file = path.getFileName().toString();
            int[] size = SchematicStore.readSize(path);
            reply(context, " - " + file + (size == null ? "" : "  [" + size[0] + "x" + size[1] + "x" + size[2] + "]"));
        }
        return structures.size();
    }

    private static int pickCorner(CommandContext<CommandSourceStack> context, boolean first) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            reply(context, "Must be run by a player looking at a block.");
            return 0;
        }
        BlockPos pos = SchematicCapture.raycastBlock(player);
        if (pos == null) {
            reply(context, "No block in sight within " + (int) SchematicCapture.REACH
                    + "m. Look at a block and try again.");
            return 0;
        }
        if (first) {
            CaptureSession.setPos1(player.getUUID(), player.level().dimension(), pos);
        } else {
            CaptureSession.setPos2(player.getUUID(), player.level().dimension(), pos);
        }
        BlockPos other = first ? CaptureSession.pos2(player.getUUID()) : CaptureSession.pos1(player.getUUID());
        reply(context, (first ? "pos1" : "pos2") + " = " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                + (other == null ? " (now pick the other corner)" : " (corners ready: /easyponders capture <name>)"));
        return 1;
    }

    private static int captureRegion(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            reply(context, "Must be run by a player.");
            return 0;
        }
        String name = StringArgumentType.getString(context, "name");
        try {
            SchematicCapture.CaptureResult result = SchematicCapture.capture(player, player.serverLevel(), name);
            reply(context, "Captured " + result.size().getX() + "x" + result.size().getY() + "x" + result.size().getZ()
                    + " -> " + result.file().getFileName()
                    + ". Reference it with \"schematic\": \"" + name
                    + "\" (scene coords = world - [" + result.min().getX() + ", " + result.min().getY()
                    + ", " + result.min().getZ() + "]).");
            return 1;
        } catch (IOException e) {
            reply(context, "Capture failed: " + e.getMessage());
            return 0;
        }
    }

    private static int exportProject(CommandContext<CommandSourceStack> context, boolean java, String filter) {
        String normalized = filter == null ? null : AnchorIds.normalize(filter);
        List<ProjectStore.LoadedProject> projects = ProjectStore.loadAll().stream()
                .filter(loaded -> normalized == null
                        || AnchorIds.normalize(loaded.project().anchorItem).equals(normalized))
                .toList();
        if (projects.isEmpty()) {
            reply(context, filter == null ? "No projects to export." : "No project for '" + filter + "'.");
            return 0;
        }
        try {
            Exporter.ExportResult result = java ? Exporter.exportJava(projects) : Exporter.exportKubeJS(projects);
            reply(context, "Exported " + projects.size() + " project(s) -> "
                    + Exporter.exportDir().resolve(java ? "java" : "kubejs")
                    + " (" + result.files().size() + " files).");
            for (String note : result.notes()) {
                reply(context, "note: " + note);
            }
            return 1;
        } catch (IOException | RuntimeException e) {
            reply(context, "Export failed: " + e.getMessage());
            return 0;
        }
    }

    private static void sendToAllPlayers(CommandContext<CommandSourceStack> context, StudioPayload payload) {
        if (context.getSource().getServer() == null) {
            return;
        }
        for (ServerPlayer player : context.getSource().getServer().getPlayerList().getPlayers()) {
            send(player, payload);
        }
    }

    private static boolean sendToSource(CommandContext<CommandSourceStack> context, StudioPayload payload) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return false;
        }
        send(player, payload);
        return true;
    }

    private static void send(ServerPlayer player, StudioPayload payload) {
        if (!player.connection.hasChannel(StudioPayload.TYPE.id())) {
            return;
        }
        try {
            PacketDistributor.sendToPlayer(player, payload);
        } catch (RuntimeException e) {
            EasyPonders.LOGGER.warn("EasyPonders: failed to send {} to {}",
                    payload.action(), player.getGameProfile().getName(), e);
        }
    }

    private static void reply(CommandContext<CommandSourceStack> context, String message) {
        context.getSource().sendSuccess(() -> Component.literal("[EasyPonders] " + message), false);
    }
}
