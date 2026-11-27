package net.multyfora.easyponders.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.lowdragmc.lowdraglib2.gui.texture.Icons;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import dev.vfyjxf.taffy.style.AlignItems;
import net.multyfora.easyponders.Config;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.multyfora.easyponders.ponder.InstructionRegistry;
import net.multyfora.easyponders.ponder.ProjectModel;
import net.multyfora.easyponders.ponder.SchematicStore;
import net.multyfora.easyponders.ponder.SelectionDef;
import net.multyfora.easyponders.ponder.Step;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class InspectorView {
    private final EditorSession session;
    private final ViewportView viewport;
    private final Runnable onMutate;
    private final Consumer<EditorSession.Status> status;
    private final ScrollerView root = new ScrollerView();

    public InspectorView(EditorSession session, ViewportView viewport, Runnable onMutate,
                         Consumer<EditorSession.Status> status) {
        this.session = session;
        this.viewport = viewport;
        this.onMutate = onMutate;
        this.status = status;
        Theme.styleScroller(root, Theme.PANEL_BG);
        root.layout(l -> {
            l.widthPercent(100);
            l.minWidth(0);
            l.heightPercent(100);
            l.flexShrink(1);
            l.minHeight(0);
        });
        root.viewContainer.layout(l -> {
            l.flexDirection(FlexDirection.COLUMN);
            l.gapAll(Theme.GAP_MD);
            l.paddingAll(Theme.GAP_MD);
        });
        refresh();
    }

    public UIElement root() {
        return root;
    }

    public void refresh() {
        List<UIElement> copy = new ArrayList<>(root.viewContainer.getChildren());
        for (UIElement child : copy) {
            root.viewContainer.removeChild(child);
        }
        Step step = session.step();
        if (step == null) {
            root.viewContainer.addChild(emptyStepState());
            return;
        }
        buildStepForm(step);
    }

    private UIElement emptyStepState() {
        UIElement box = Theme.column(Theme.GAP_MD);
        box.layout(l -> l.widthPercent(100));
        box.addChild(Theme.emptyState("No step selected",
                "Pick a step in the timeline or add one below. Ctrl+K lists every command, ? every shortcut."));
        UIElement actions = Theme.wrappingRow(
                Theme.button("Add text step", StudioIcons.of("text").copy(), e -> {
                    session.addStep(InstructionRegistry.OVERLAY_TEXT);
                    onMutate.run();
                }, Theme.Kind.PRIMARY),
                Theme.button("Add idle", StudioIcons.of("idleTicks").copy(), e -> {
                    session.addStep(InstructionRegistry.SCENE_IDLE);
                    onMutate.run();
                }, Theme.Kind.NEUTRAL));
        box.addChild(actions);
        return box;
    }

    private static final float HEADER_CONTENT_WIDTH = Theme.SIDE_MIN - Theme.GAP_MD * 4f;
    private static final float HEADER_TITLE_WIDTH = HEADER_CONTENT_WIDTH - Theme.ICON_BUTTON_GLYPH
            - Theme.GAP_SM * 2f - Theme.ICON_BUTTON_SIZE;

    private void buildStepForm(Step step) {
        InstructionRegistry.StepType type = InstructionRegistry.get(step.type);
        String title = type == null ? step.type : type.label();
        int color = StepTimeline.stepColor(step);
        int ticks = EditorSession.stepDuration(step);

        UIElement header = Theme.column(Theme.GAP_XS);
        header.layout(l -> {
            l.widthPercent(100);
            l.paddingBottom(Theme.GAP_SM);
            l.flexShrink(0);
        });
        UIElement titleRow = Theme.row(Theme.GAP_SM, AlignItems.CENTER);
        titleRow.layout(l -> l.widthPercent(100));
        if (type != null) {
            titleRow.addChild(Theme.iconImage(
                    StudioIcons.of(ActionPalette.iconSlot(type)).copy().setColor(color), Theme.ICON_BUTTON_GLYPH));
        }
        titleRow.addChild(Theme.heading(Theme.fitToWidth(title, HEADER_TITLE_WIDTH, Theme.FONT_UI, 10f)));
        titleRow.addChild(Theme.spacer());
        Button delete = Theme.iconButton(Icons.DELETE, e -> {
            Runnable drop = () -> {
                session.deleteStep();
                onMutate.run();
            };
            java.util.List<String> consumers = session.consumersOf(step);
            String question = "Delete action " + (session.stepIndex() + 1) + "?";
            if (!consumers.isEmpty()) {
                question = "Delete action " + (session.stepIndex() + 1)
                        + "? It produces a link used by " + String.join(", ", consumers) + ".";
            }
            if (Config.confirmDestructive() || !consumers.isEmpty()) {
                Dialogs.confirm(question, drop);
            } else {
                drop.run();
            }
        }, Theme.Kind.GHOST);
        Theme.setTooltip(delete, "Delete this step");
        titleRow.addChild(delete);
        header.addChild(titleRow);
        String position = "#" + (session.stepIndex() + 1)
                + (step.enabled && ticks > 0 ? " · " + Theme.seconds(ticks) : "");
        float metaIndent = type == null ? 0f : Theme.ICON_BUTTON_GLYPH + Theme.GAP_SM;
        UIElement metaRow = Theme.row(Theme.GAP_SM, AlignItems.CENTER);
        metaRow.layout(l -> {
            l.widthPercent(100);
            l.paddingLeft(metaIndent);
        });
        metaRow.addChild(Theme.mono(Theme.fitToWidth(step.type,
                HEADER_CONTENT_WIDTH - metaIndent - Theme.textWidth(position) - Theme.GAP_MD, Theme.FONT_MONO),
                Theme.TEXT_MUTED, 0f));
        metaRow.addChild(Theme.spacer());
        metaRow.addChild(Theme.mono(position, Theme.TEXT_MUTED, 0f));
        header.addChild(metaRow);
        root.viewContainer.addChild(header);
        root.viewContainer.addChild(Theme.rule());

        root.viewContainer.addChild(toggleRow("Enabled", step.enabled, on -> {
            session.setStepEnabled(on);
            onMutate.run();
        }));

        if (isTimed(type)) {
            root.viewContainer.addChild(ticksRow(step));
        }

        root.viewContainer.addChild(waitRow(step));
        root.viewContainer.addChild(trackRow(step));
        if (InstructionRegistry.FLOW_REPEAT.equals(step.type)) {
            root.viewContainer.addChild(childrenRow(step));
        }

        if (type == null) {
            root.viewContainer.addChild(Theme.note("Unknown step type '" + step.type
                    + "'. The compiler skips it; delete it and add it again.", Theme.DANGER));
            return;
        }
        if (type.params().isEmpty()) {
            root.viewContainer.addChild(Theme.note("This instruction takes no parameters.", Theme.TEXT_MUTED));
            return;
        }
        root.viewContainer.addChild(Theme.rule());
        List<InstructionRegistry.Param> main = new ArrayList<>();
        List<InstructionRegistry.Param> advanced = new ArrayList<>();
        for (InstructionRegistry.Param param : type.params()) {
            if (!ParamVisibility.shown(step, param)) {
                continue;
            }
            if (ParamVisibility.advanced(step, param)) {
                advanced.add(param);
            } else {
                main.add(param);
            }
        }
        for (InstructionRegistry.Param param : main) {
            root.viewContainer.addChild(paramRow(step, param));
        }
        if (!advanced.isEmpty()) {
            String key = "inspector.advanced." + step.type;
            boolean open = UiPrefs.flag(key, false);
            UIElement toggle = Theme.row(Theme.GAP_SM, AlignItems.CENTER);
            toggle.layout(l -> {
                l.widthPercent(100);
                l.height(Theme.CONTROL_HEIGHT);
                l.flexShrink(0);
            });
            toggle.addChild(Theme.disclosure(open));
            toggle.addChild(Theme.text("Advanced", Theme.TEXT_SECONDARY, 0f));
            toggle.addEventListener(com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents.MOUSE_DOWN, e -> {
                UiPrefs.setFlag(key, !open);
                onMutate.run();
            }, true);
            root.viewContainer.addChild(toggle);
            if (open) {
                for (InstructionRegistry.Param param : advanced) {
                    root.viewContainer.addChild(paramRow(step, param));
                }
            }
        }
    }

    private UIElement waitRow(Step step) {
        Label seconds = Theme.mono(step.wait > 0 ? "(" + Theme.seconds(step.wait) + ")" : "",
                Theme.TEXT_MUTED, 0f);
        seconds.setDisplay(step.wait > 0);
        TextField field = Theme.field(String.valueOf(Math.max(0, step.wait)));
        field.setNumbersOnlyInt(0, 1000000);
        field.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                int value = Math.max(0, Integer.parseInt(text.trim()));
                session.setStepWait(value);
                seconds.setText(net.minecraft.network.chat.Component.literal(
                        step.wait > 0 ? "(" + Theme.seconds(step.wait) + ")" : ""));
                seconds.setDisplay(step.wait > 0);
            } catch (NumberFormatException ignored) {
            }
        });
        UIElement row = Theme.formRow("Wait after", field, seconds);
        Theme.tooltip(row, "Idle ticks emitted after this step", "20 ticks = 1 second");
        int own = net.multyfora.easyponders.ponder.TimelineClock.ownTicks(step);
        if (own <= 0) {
            return row;
        }
        Button waitForFinish = Theme.button("Wait until done", e -> {
            session.setStepWait(own);
            onMutate.run();
        }, Theme.Kind.NEUTRAL);
        Theme.setTooltip(waitForFinish, "Idle for this step's own " + own + " ticks, so the next step starts after it");
        return Theme.column(Theme.GAP_XS, row, Theme.formIndent(waitForFinish));
    }

    private UIElement childrenRow(Step step) {
        TextField field = Theme.field(childrenJson(step));
        field.setTextResponder(text -> {
            try {
                java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<List<Step>>() {
                }.getType();
                List<Step> parsed = new com.google.gson.Gson().fromJson(text, type);
                session.mutateCoalescing(stepKey(step, "children"), "Edit repeat children", () -> {
                    if (parsed != null) {
                        parsed.removeIf(java.util.Objects::isNull);
                    }
                    step.children = parsed;
                });
            } catch (RuntimeException e) {
                status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                        "Children must be a JSON array of steps."));
            }
        });
        UIElement row = Theme.formRow("Children", field);
        Theme.tooltip(row, "A JSON array of steps, run once per repeat",
                "e.g. [{\"type\":\"scene.idle\",\"ticks\":10}]");
        return row;
    }

    private static String childrenJson(Step step) {
        if (step.children == null) {
            return "[]";
        }
        return new com.google.gson.GsonBuilder().create().toJson(step.children);
    }

    private UIElement trackRow(Step step) {
        TextField field = Theme.field(String.valueOf(Math.max(0, step.track)));
        field.setNumbersOnlyInt(0, 64);
        field.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                session.setStepTrack(Integer.parseInt(text.trim()));
            } catch (NumberFormatException ignored) {
            }
        });
        UIElement row = Theme.formRow("Track", field);
        Theme.tooltip(row, "Steps on different tracks run in parallel",
                "A barrier waits for every track that reaches it");
        return row;
    }

    private UIElement ticksRow(Step step) {
        Label seconds = Theme.mono("(" + Theme.seconds(Math.max(0, step.ticks)) + ")",
                Theme.TEXT_MUTED, 0f);
        TextField field = stepNumberField(step, "ticks", step.ticks, true, value -> {
            step.ticks = (int) (double) value;
            seconds.setText(net.minecraft.network.chat.Component.literal(
                    "(" + Theme.seconds(Math.max(0, step.ticks)) + ")"));
        });
        UIElement row = Theme.formRow("Ticks", field, seconds);
        Theme.tooltip(row, "Duration in ticks", "20 ticks = 1 second");
        return row;
    }

    private static boolean isTimed(InstructionRegistry.StepType type) {
        if (type == null) {
            return true;
        }
        return InstructionRegistry.carriesOwnDuration(type.id())
                && !InstructionRegistry.SCENE_IDLE_SECONDS.equals(type.id());
    }

    public static List<UIElement> codeRows(EditorSession session) {
        List<UIElement> rows = new ArrayList<>();
        Step step = session.step();
        ProjectModel.SceneDef scene = session.scene();
        if (step == null || scene == null) {
            rows.add(Theme.emptyState("No step selected", "Pick a step to see its export."));
            return rows;
        }
        rows.add(codeBlock("Java",
                net.multyfora.easyponders.ponder.codegen.JavaEmitter.stepJava(scene, step)));
        rows.add(codeBlock("KubeJS",
                net.multyfora.easyponders.ponder.codegen.KubeJSemitter.stepJs(scene, step)));
        return rows;
    }

    private static final float CODE_WRAP_WIDTH = Theme.SIDE_MIN - Theme.GAP_MD * 2f - Theme.GAP_SM * 2f - 4f;

    private static UIElement codeBlock(String title, String code) {
        UIElement column = Theme.column(Theme.GAP_XS);
        column.layout(l -> l.widthPercent(100));
        UIElement header = Theme.row(Theme.GAP_SM, AlignItems.CENTER);
        header.layout(l -> l.widthPercent(100));
        header.addChild(Theme.text(title, Theme.TEXT_SECONDARY, 0f));
        header.addChild(Theme.spacer());
        header.addChild(Theme.button("Copy", e -> {
            var minecraft = net.minecraft.client.Minecraft.getInstance();
            if (minecraft != null) {
                minecraft.keyboardHandler.setClipboard(code);
            }
        }, Theme.Kind.GHOST));
        column.addChild(header);
        UIElement body = Theme.column(Theme.GAP_XS);
        body.layout(l -> {
            l.widthPercent(100);
            l.paddingAll(Theme.GAP_SM);
        });
        body.style(s -> s.backgroundTexture(
                Theme.plate(Theme.PANEL_BG_ALT, Theme.mix(Theme.BORDER, Theme.ACCENT, 0.3f),
                        Theme.RADIUS_CARD)));
        for (String line : Theme.codeLines(code, CODE_WRAP_WIDTH)) {
            body.addChild(Theme.mono(line.isEmpty() ? " " : line, Theme.TEXT_PRIMARY, 0f));
        }
        column.addChild(body);
        return column;
    }

    static List<String> schematicOptions(String currentRef) {
        List<String> schematics = new ArrayList<>();
        schematics.add("");
        for (var path : SchematicStore.list()) {
            String file = path.getFileName().toString();
            schematics.add(file.endsWith(".nbt") ? file.substring(0, file.length() - 4) : file);
        }
        if (currentRef != null && !currentRef.isEmpty() && !schematics.contains(currentRef)) {
            schematics.add(currentRef);
        }
        return schematics;
    }

    private UIElement toggleRow(String label, boolean initial,
                                it.unimi.dsi.fastutil.booleans.BooleanConsumer onChange) {
        return Theme.formRow(label, Theme.toggle(initial, onChange));
    }

    private UIElement paramRow(Step step, InstructionRegistry.Param param) {
        if (net.multyfora.easyponders.ponder.ElementLinks.isLinkOut(param.kind())) {
            return linkOutField(step, param);
        }
        if (net.multyfora.easyponders.ponder.ElementLinks.isLinkIn(param.kind())) {
            return linkInField(step, param);
        }
        return switch (param.kind()) {
            case "bool" -> toggleRow(ParamVisibility.label(param),
                    step.boolParam(param.name(), Boolean.parseBoolean(param.fallback())),
                    on -> {
                        session.mutate("Set " + param.name() + " = " + on,
                                () -> step.params.addProperty(param.name(), on));
                        if (ParamVisibility.controlsOthers(step, param)) {
                            onMutate.run();
                        }
                    });
            case "int", "float", "angle" -> {
                boolean integral = param.kind().equals("int");
                double initial = numberOf(step, param, integral);
                yield Theme.formRow(ParamVisibility.label(param), stepNumberField(step, param.name(), initial, integral,
                        value -> {
                            if (integral) {
                                step.params.addProperty(param.name(), (int) (double) value);
                            } else {
                                step.params.addProperty(param.name(), value);
                            }
                        }));
            }
            case "direction", "pointing", "color", "click", "modifier", "emitter", "op",
                 "entityOp", "birbPose", "cartType", "armPhase", "signalState", "dyeColor", "side" ->
                    enumField(step, param, optionsFor(param.kind()));
            case "selection" -> selectionField(step, param);
            case "pos3", "vec3", "offset3" -> vectorField(step, param);
            default -> textField(step, param);
        };
    }

    private UIElement linkOutField(Step step, InstructionRegistry.Param param) {
        TextField field = Theme.field(step.stringParam(param.name(), ""));
        field.setTextResponder(text -> {
            String clean = text == null ? "" : text.trim().replaceAll("[^A-Za-z0-9_]", "_");
            if (!clean.isEmpty() && !net.multyfora.easyponders.ponder.ElementLinks.isIdentifier(clean)) {
                status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                        "Link names must start with a letter or _ and use letters, digits or _."));
                return;
            }
            session.renameLink(step, param.name(), clean);
        });
        UIElement note = Theme.note("A name later steps can reference (move, rotate, hide).", Theme.TEXT_MUTED);
        return Theme.column(Theme.GAP_XS, Theme.formRow("Link name", field), note);
    }

    private UIElement linkInField(Step step, InstructionRegistry.Param param) {
        ProjectModel.SceneDef scene = session.scene();
        String kind = net.multyfora.easyponders.ponder.ElementLinks.linkKind(param.kind());
        List<String> names = new ArrayList<>();
        if (scene != null) {
            for (int index : net.multyfora.easyponders.ponder.ElementLinks.producersBefore(
                    scene, session.stepIndex(), kind)) {
                names.add(scene.steps.get(index).stringParam(
                        net.multyfora.easyponders.ponder.ElementLinks.outParamName(
                                InstructionRegistry.get(scene.steps.get(index).type)), ""));
            }
        }
        if (names.isEmpty()) {
            TextField field = Theme.field(step.stringParam(param.name(), ""));
            field.setTextResponder(text -> session.mutateCoalescing(
                    stepKey(step, param.name()), "Set " + param.name(),
                    () -> step.params.addProperty(param.name(), text)));
            return Theme.column(Theme.GAP_XS,
                    Theme.formRow("Target link", field),
                    Theme.note("No " + (kind == null ? "" : kind.toLowerCase(java.util.Locale.ROOT).replace('_', ' '))
                            + " link is made before this step yet.", Theme.WARN));
        }
        String current = step.stringParam(param.name(), "");
        if (!names.contains(current)) {
            names.add(0, current);
        }
        return Theme.formRow("Target link", formDropdown(names, current,
                value -> value.isBlank() ? "(choose a link)" : value, value -> {
                    if (!value.isBlank()) {
                        session.mutate("Set " + param.name() + " = " + value,
                                () -> step.params.addProperty(param.name(), value));
                    }
                }));
    }

    private static List<String> optionsFor(String kind) {
        return switch (kind) {
            case "direction" -> InstructionRegistry.DIRECTIONS;
            case "pointing" -> InstructionRegistry.POINTINGS;
            case "click" -> InstructionRegistry.CLICKS;
            case "modifier" -> InstructionRegistry.MODIFIERS;
            case "emitter" -> InstructionRegistry.EMITTERS;
            case "op" -> InstructionRegistry.OPS;
            case "entityOp" -> InstructionRegistry.ENTITY_OPS;
            case "birbPose" -> InstructionRegistry.BIRB_POSES;
            case "cartType" -> InstructionRegistry.CART_TYPES;
            case "armPhase" -> InstructionRegistry.ARM_PHASES;
            case "signalState" -> InstructionRegistry.SIGNAL_STATES;
            case "dyeColor" -> InstructionRegistry.DYE_COLORS;
            case "side" -> InstructionRegistry.SIDES;
            default -> InstructionRegistry.COLORS;
        };
    }

    private UIElement textField(Step step, InstructionRegistry.Param param) {
        TextField field = Theme.field(stringify(step, param));
        String hint = switch (param.kind()) {
            case "item" -> "e.g. minecraft:iron_ingot, or minecraft:iron_ingot 16";
            case "registryId" -> "e.g. minecraft:sheep";
            default -> "";
        };
        if (!hint.isEmpty()) {
            field.textFieldStyle(fs -> fs.placeholder(net.minecraft.network.chat.Component.literal(hint)));
        }
        field.setTextResponder(text -> session.mutateCoalescing(
                stepKey(step, param.name()), "Set " + param.name(),
                () -> step.params.addProperty(param.name(), text)));
        UIElement row = Theme.formRow(ParamVisibility.label(param), field);
        Theme.tooltip(row, ParamVisibility.label(param), "Free text (" + param.name() + ")");
        return row;
    }

    private TextField stepNumberField(Step step, String paramName, double initial, boolean integral,
                                      Consumer<Double> apply) {
        TextField field = Theme.field(integral ? String.valueOf((long) initial) : String.valueOf(initial));
        if (integral) {
            field.setNumbersOnlyInt(-1000000, 1000000);
        } else {
            field.setNumbersOnlyDouble(-1000000, 1000000);
        }
        field.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                double value = Double.parseDouble(text.trim());
                session.mutateCoalescing(stepKey(step, paramName), "Set " + paramName,
                        () -> apply.accept(value));
            } catch (NumberFormatException ignored) {
            }
        });
        return field;
    }

    private static double numberOf(Step step, InstructionRegistry.Param param, boolean integral) {
        JsonElement element = step.params.get(param.name());
        try {
            if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
                double value = element.getAsDouble();
                return integral ? (int) value : value;
            }
        } catch (RuntimeException ignored) {
        }
        try {
            double fallback = Double.parseDouble(param.fallback().trim());
            return integral ? (int) fallback : fallback;
        } catch (RuntimeException ignored) {
            return integral ? 0 : 0.0;
        }
    }

    private static <T> com.lowdragmc.lowdraglib2.gui.ui.elements.Selector<T> formDropdown(
            List<T> candidates, T selected, java.util.function.Function<T, String> naming, Consumer<T> onChange) {
        return Theme.dropdown(candidates, selected, naming, onChange, Theme.FORM_DROPDOWN_TEXT);
    }

    private static String stepKey(Step step, String paramName) {
        return paramName + "@" + System.identityHashCode(step);
    }

    private UIElement enumField(Step step, InstructionRegistry.Param param, List<String> allowed) {
        String current = step.stringParam(param.name(), param.fallback()).toUpperCase(java.util.Locale.ROOT);
        if (!allowed.contains(current)) {
            current = allowed.get(0);
        }
        return Theme.formRow(ParamVisibility.label(param), formDropdown(allowed, current,
                ParamVisibility::enumLabel, value -> {
            session.mutate("Set " + param.name() + " = " + value,
                    () -> step.params.addProperty(param.name(), value));
            if (ParamVisibility.controlsOthers(step, param)) {
                onMutate.run();
            }
        }));
    }

    private UIElement selectionField(Step step, InstructionRegistry.Param param) {
        ProjectModel.SceneDef scene = session.scene();
        List<String> names = new ArrayList<>();
        if (scene != null) {
            for (SelectionDef def : scene.selections) {
                names.add(def.name);
            }
        }
        if (names.isEmpty()) {
            TextField field = Theme.field(step.stringParam(param.name(), ""));
            field.setTextResponder(text -> session.mutateCoalescing(
                    stepKey(step, param.name()), "Set " + param.name(),
                    () -> step.params.addProperty(param.name(), text)));
            return Theme.column(Theme.GAP_XS,
                    Theme.formRow(ParamVisibility.label(param), field),
                    Theme.note("This scene has no selections yet. Add one on the Selections tab.",
                            Theme.WARN));
        }
        String current = step.stringParam(param.name(), "");
        if (current.isBlank()) {
            current = names.contains(ProjectModel.SceneDef.BASE)
                    ? ProjectModel.SceneDef.BASE : names.get(0);
        } else if (!names.contains(current)) {
            names.add(0, current);
        }
        return Theme.formRow(ParamVisibility.label(param), formDropdown(names, current, value -> value, value ->
                session.mutate("Set " + param.name() + " = " + value,
                        () -> step.params.addProperty(param.name(), value))));
    }

    private UIElement vectorField(Step step, InstructionRegistry.Param param) {
        boolean integral = param.kind().equals("pos3");
        TextField field = Theme.field(stringify(step, param));
        field.setTextResponder(text -> commitVector(step, param, text, integral));
        if (param.kind().equals("offset3")) {
            UIElement row = Theme.formRow(ParamVisibility.label(param), field);
            Theme.tooltip(row, "An offset in blocks, e.g. 0, 1, 0");
            return row;
        }
        Button pick = Theme.button("Pick", e -> viewport.armPick(pos -> {
            Step current = session.step();
            if (current != step) {
                status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                        "That step changed before the pick landed. Try again."));
                return;
            }
            JsonArray value = new JsonArray();
            if (integral) {
                value.add(pos.getX());
                value.add(pos.getY());
                value.add(pos.getZ());
            } else {
                value.add(pos.getX() + 0.5);
                value.add(pos.getY() + 0.5);
                value.add(pos.getZ() + 0.5);
            }
            session.mutate("Picked " + param.name(), () -> current.params.add(param.name(), value));
            onMutate.run();
        }), Theme.Kind.RUN);
        pick.layout(l -> {
            l.flexShrink(0);
            l.paddingHorizontal(Theme.GAP_SM);
        });
        UIElement row = Theme.formRow(ParamVisibility.label(param), field, pick);
        Theme.tooltip(row, integral
                ? "Block coordinates, e.g. 0, 1, 2"
                : "Block centres, e.g. 2.5, 1.5, 2.5");
        return row;
    }

    private void commitVector(Step step, InstructionRegistry.Param param, String text, boolean integral) {
        if (text.isBlank()) {
            return;
        }
        String[] parts = text.trim().split("[,\\s]+");
        if (parts.length != 3) {
            status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                    param.name() + ": expected 3 " + (integral ? "integers" : "numbers")
                            + ", got '" + text.trim() + "'."));
            return;
        }
        double[] values = new double[3];
        for (int i = 0; i < 3; i++) {
            try {
                values[i] = Double.parseDouble(parts[i].trim());
            } catch (NumberFormatException e) {
                status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                        param.name() + ": '" + parts[i].trim() + "' is not a number."));
                return;
            }
        }
        session.mutateCoalescing(stepKey(step, param.name()), "Set " + param.name(), () -> {
            JsonArray array = new JsonArray();
            for (double value : values) {
                if (integral) {
                    array.add((int) value);
                } else {
                    array.add(value);
                }
            }
            step.params.add(param.name(), array);
        });
    }

    static String stringify(Step step, InstructionRegistry.Param param) {
        JsonElement element = step.params.get(param.name());
        if (element == null || element.isJsonNull()) {
            return param.fallback();
        }
        if (element.isJsonArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonElement item : element.getAsJsonArray()) {
                if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isNumber()) {
                    parts.add(trimNumber(item.getAsDouble()));
                } else {
                    parts.add(item.isJsonPrimitive() ? item.getAsString() : item.toString());
                }
            }
            return String.join(", ", parts);
        }
        if (element.isJsonObject()) {
            List<String> parts = new ArrayList<>();
            for (double value : net.multyfora.easyponders.ponder.VecParams.flatten(step, param.name())) {
                parts.add(trimNumber(value));
            }
            return String.join(", ", parts);
        }
        String raw = element.getAsString();
        if (VECTOR_KINDS.contains(param.kind()) && raw.trim().startsWith("[") && raw.trim().endsWith("]")) {
            return raw.trim().substring(1, raw.trim().length() - 1).trim();
        }
        return raw;
    }

    private static final java.util.Set<String> VECTOR_KINDS = java.util.Set.of("pos3", "vec3", "offset3");

    private static String trimNumber(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    public static List<UIElement> sceneRows(EditorSession session, Runnable onMutate) {
        ProjectModel.SceneDef scene = session.scene();
        List<UIElement> rows = new ArrayList<>();
        if (scene == null) {
            rows.add(Theme.emptyState("No scene", "Add one with New scene in the timeline toolbar."));
            return rows;
        }

        TextField id = Theme.field(scene.id);
        id.setTextResponder(text -> session.renameScene(text, scene.titleFallback));
        rows.add(Theme.formRow("Id", id));

        TextField title = Theme.field(scene.titleFallback);
        title.setTextResponder(text -> session.renameScene(scene.id, text));
        rows.add(Theme.formRow("Title", title));

        String currentRef = scene.schematic == null ? "" : scene.schematic;
        List<String> schematics = schematicOptions(currentRef);
        boolean refMissing = !currentRef.isEmpty() && SchematicStore.resolve(currentRef) == null;
        rows.add(Theme.formRow("Schematic", formDropdown(schematics, currentRef,
                value -> value.isEmpty() ? "(none, base plate only)" : value,
                value -> {
                    session.setSceneSchematic(value);
                    onMutate.run();
                })));
        if (refMissing) {
            rows.add(Theme.note("'" + currentRef + "' is not in the structures folder, so preview "
                    + "falls back to the baseplate.", Theme.WARN));
        }

        int baseX = scene.basePlate.length == 3 ? scene.basePlate[0] : 0;
        int baseZ = scene.basePlate.length == 3 ? scene.basePlate[1] : 0;
        int baseSize = scene.basePlate.length == 3 ? scene.basePlate[2] : 5;
        rows.add(Theme.formRow("Plate x / z",
                plateField(session, baseX, 0, baseX, baseZ, baseSize, onMutate),
                plateField(session, baseZ, 1, baseX, baseZ, baseSize, onMutate)));
        rows.add(Theme.formRow("Plate size",
                plateField(session, baseSize, 2, baseX, baseZ, baseSize, onMutate)));
        rows.add(Theme.note("Ponder frames the camera to the base plate. "
                + baseSize + "×" + baseSize + " blocks is the usual diorama size.", Theme.TEXT_MUTED));
        rows.add(Theme.rule());
        rows.addAll(sceneSettingRows(session, onMutate));
        rows.addAll(pointRows(session, onMutate));
        rows.addAll(macroRows(session, onMutate));
        return rows;
    }

    private static List<UIElement> macroRows(EditorSession session, Runnable onMutate) {
        ProjectModel project = session.project();
        List<UIElement> rows = new ArrayList<>();
        if (project == null) {
            return rows;
        }
        rows.add(Theme.sectionTitle("Macros"));
        if (project.macros.isEmpty()) {
            rows.add(Theme.note("No macros. A flow.call step inlines one.", Theme.TEXT_MUTED));
        }
        for (ProjectModel.MacroDef macro : project.macros) {
            TextField name = Theme.field(macro.name);
            name.setTextResponder(text -> session.renameMacro(macro, text));
            rows.add(Theme.formRow("Name", name));
            TextField steps = Theme.field(stepsJson(macro));
            steps.setTextResponder(text -> {
                try {
                    java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<List<Step>>() {
                    }.getType();
                    List<Step> parsed = new com.google.gson.Gson().fromJson(text, type);
                    if (parsed != null) {
                        parsed.removeIf(java.util.Objects::isNull);
                    }
                    session.setMacroSteps(macro, parsed);
                } catch (RuntimeException e) {
                    session.report(EditorSession.Severity.WARN, "Macro steps must be a JSON array.");
                }
            });
            rows.add(Theme.formRow("Steps", steps));
            Button remove = Theme.button("Remove macro", e -> {
                session.removeMacro(macro);
                onMutate.run();
            }, Theme.Kind.GHOST);
            remove.layout(l -> l.flexShrink(0));
            rows.add(remove);
            rows.add(Theme.rule());
        }
        Button add = Theme.button("Add macro", e -> {
            session.addMacro();
            onMutate.run();
        }, Theme.Kind.NEUTRAL);
        add.layout(l -> l.flexShrink(0));
        rows.add(add);
        return rows;
    }

    private static String stepsJson(ProjectModel.MacroDef macro) {
        return new com.google.gson.GsonBuilder().create()
                .toJson(macro.steps == null ? List.of() : macro.steps);
    }

    private static final List<String> POINT_MODES = List.of("BLOCK", "CENTER", "TOP", "SURFACE");

    private static List<UIElement> pointRows(EditorSession session, Runnable onMutate) {
        ProjectModel.SceneDef scene = session.scene();
        List<UIElement> rows = new ArrayList<>();
        if (scene == null) {
            return rows;
        }
        rows.add(Theme.sectionTitle("Points"));
        if (scene.points.isEmpty()) {
            rows.add(Theme.note("No named points. Any position param can reference one as @name.",
                    Theme.TEXT_MUTED));
        }
        for (ProjectModel.SceneDef.NamedPoint point : scene.points) {
            TextField name = Theme.field(point.name);
            name.setTextResponder(text -> session.renamePoint(point, text));
            rows.add(Theme.formRow("Name", name));
            String mode = POINT_MODES.contains(point.mode) ? point.mode : POINT_MODES.get(0);
            rows.add(Theme.formRow("Mode", formDropdown(POINT_MODES, mode, ParamVisibility::enumLabel,
                    value -> session.setPointMode(point, value))));
            int[] pos = point.pos != null && point.pos.length == 3 ? point.pos : new int[]{0, 1, 0};
            rows.add(Theme.formRow("X / Y / Z",
                    coordField(session, point, 0, pos[0]),
                    coordField(session, point, 1, pos[1]),
                    coordField(session, point, 2, pos[2])));
            Button remove = Theme.button("Remove point", e -> {
                session.removePoint(point);
                onMutate.run();
            }, Theme.Kind.GHOST);
            remove.layout(l -> l.flexShrink(0));
            rows.add(remove);
            rows.add(Theme.rule());
        }
        Button add = Theme.button("Add point", e -> {
            session.addPoint();
            onMutate.run();
        }, Theme.Kind.NEUTRAL);
        add.layout(l -> l.flexShrink(0));
        rows.add(add);
        return rows;
    }

    private static TextField coordField(EditorSession session, ProjectModel.SceneDef.NamedPoint point,
                                        int axis, int initial) {
        TextField field = Theme.field(String.valueOf(initial));
        field.setNumbersOnlyInt(-1000, 1000);
        field.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                session.setPointCoord(point, axis, Integer.parseInt(text.trim()));
            } catch (NumberFormatException ignored) {
            }
        });
        return field;
    }

    private static List<UIElement> sceneSettingRows(EditorSession session, Runnable onMutate) {
        ProjectModel.SceneDef scene = session.scene();
        List<UIElement> rows = new ArrayList<>();
        if (scene == null) {
            return rows;
        }
        TextField scale = Theme.field(String.valueOf(scene.scale()));
        scale.setNumbersOnlyDouble(0.01, 100.0);
        scale.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                session.setSceneScale(Float.parseFloat(text.trim()));
            } catch (NumberFormatException ignored) {
            }
        });
        rows.add(Theme.formRow("Scene scale", scale));
        Theme.tooltip(rows.get(rows.size() - 1), "scaleSceneView: >1 larger, <1 smaller");

        TextField offsetY = Theme.field(String.valueOf(scene.offsetY()));
        offsetY.setNumbersOnlyDouble(-100.0, 100.0);
        offsetY.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                session.setSceneOffsetY(Float.parseFloat(text.trim()));
            } catch (NumberFormatException ignored) {
            }
        });
        rows.add(Theme.formRow("Y offset", offsetY));
        Theme.tooltip(rows.get(rows.size() - 1), "setSceneOffsetY: >0 moves the scene up");

        rows.add(Theme.formRow("Remove shadow", Theme.toggle(scene.removeShadow, value -> {
            session.setSceneRemoveShadow(value);
            onMutate.run();
        })));

        if (scene.importedFrom != null && !scene.importedFrom.isBlank()) {
            rows.add(Theme.formRow("Replaces original", Theme.toggle(scene.replacesOriginal, value -> {
                session.setSceneReplacesOriginal(value);
                onMutate.run();
            })));
            Theme.tooltip(rows.get(rows.size() - 1), "Imported from " + scene.importedFrom,
                    "On: the Ponder screen shows this copy instead of the original scene.",
                    "Off: both are shown. Takes effect when the project is saved.");
        }
        return rows;
    }

    static TextField plateField(EditorSession session, int initial, int index,
                                int x, int z, int size, Runnable onMutate) {
        TextField field = Theme.field(String.valueOf(initial));
        field.setNumbersOnlyInt(0, 1000);
        field.setTextResponder(text -> {
            if (text.isBlank()) {
                return;
            }
            try {
                int value = Math.max(0, Integer.parseInt(text.trim()));
                if (index == 2) {
                    session.setPlateSize(value);
                } else {
                    int nx = index == 0 ? value : x;
                    int nz = index == 1 ? value : z;
                    session.setBasePlate(nx, nz, size);
                }
                onMutate.run();
            } catch (NumberFormatException ignored) {
            }
        });
        return field;
    }

    public static List<UIElement> selectionRows(EditorSession session, ViewportView viewport,
                                                Runnable onMutate,
                                                Consumer<EditorSession.Status> status) {
        ProjectModel.SceneDef scene = session.scene();
        List<UIElement> rows = new ArrayList<>();
        if (scene == null) {
            rows.add(Theme.emptyState("No scene", "Add one with New scene in the timeline toolbar."));
            return rows;
        }
        SelectionDef def = session.selection();
        if (def == null) {
            rows.add(Theme.emptyState("No selection selected",
                    "A selection is a named region of the scene. Steps use it to show, hide, "
                            + "outline or replace blocks."));
            return rows;
        }
        TextField name = Theme.field(def.name);
        name.setTextResponder(session::renameSelection);
        rows.add(Theme.formRow("Name", name));
        String kind = InstructionRegistry.SELECTION_KINDS.contains(def.kind)
                ? def.kind
                : InstructionRegistry.SELECTION_KINDS.get(0);
        rows.add(Theme.formRow("Kind", formDropdown(InstructionRegistry.SELECTION_KINDS, kind,
                SelectionForms::describe, chosen -> {
                    session.mutate("Set selection kind to " + chosen, () -> def.kind = chosen);
                    onMutate.run();
                })));
        RegionBox region = RegionBox.of(def);
        if (region != null) {
            rows.add(Theme.muted("Region: " + region.describeAt()));
        }
        rows.addAll(selectionTools(session, viewport, def, onMutate, status));
        rows.add(Theme.rule());
        rows.addAll(SelectionForms.params(session, def, onMutate, status));
        return rows;
    }

    private static List<UIElement> selectionTools(EditorSession session, ViewportView viewport,
                                                  SelectionDef def, Runnable onMutate,
                                                  Consumer<EditorSession.Status> status) {
        List<UIElement> rows = new ArrayList<>();
        List<UIElement> row = new ArrayList<>();
        if (viewport != null) {
            row.add(Theme.button("Pick in view", e -> {
                viewport.armRegionTool();
                status.accept(new EditorSession.Status(EditorSession.Severity.INFO,
                        "Region tool: click one corner of the area, then the other. "
                                + "This makes a new selection."));
            }, Theme.Kind.PRIMARY));
        }
        boolean canGive = session.selectedStepTakesSelection();
        if (canGive) {
            row.add(Theme.button("Use in step", e -> {
                if (!session.giveSelectionToSelectedStep(def.name)) {
                    status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                            "'" + session.step().type + "' has no selection to fill."));
                } else {
                    status.accept(new EditorSession.Status(EditorSession.Severity.INFO,
                            "Selection set to '" + def.name + "'."));
                }
                onMutate.run();
            }, Theme.Kind.NEUTRAL));
        }
        if (!row.isEmpty()) {
            UIElement bar = Theme.row(row.toArray(UIElement[]::new));
            bar.layout(l -> l.flexShrink(0));
            rows.add(bar);
        }
        return rows;
    }

    static final class SelectionForms {
        private SelectionForms() {
        }

        static String describe(String kind) {
            return switch (kind) {
                case "everywhere" -> "Every block in the scene.";
                case "position" -> "A single block.";
                case "fromTo" -> "The inclusive box between two corners.";
                case "column" -> "One vertical column.";
                case "layer" -> "One horizontal layer.";
                case "layers" -> "An inclusive range of layers.";
                case "layersFrom" -> "Every layer from N upwards. Usually the right choice for the machine itself.";
                case "cuboid" -> "A box given by a corner and a size.";
                case "compose" -> "A base selection with ordered add/subtract operations.";
                default -> "Unknown kind.";
            };
        }

        static List<UIElement> params(EditorSession session, SelectionDef def, Runnable onMutate,
                                      Consumer<EditorSession.Status> status) {
            List<UIElement> rows = new ArrayList<>();
            String key = "sel@" + System.identityHashCode(def);
            switch (def.kind) {
                case "position" -> rows.add(vectorRow(session, def, "pos", onMutate, status, key));
                case "fromTo" -> {
                    rows.add(vectorRow(session, def, "from", onMutate, status, key));
                    rows.add(vectorRow(session, def, "to", onMutate, status, key));
                }
                case "column" -> {
                    rows.add(intRow(session, def, "x", 0, onMutate, key));
                    rows.add(intRow(session, def, "z", 0, onMutate, key));
                }
                case "layer" -> rows.add(intRow(session, def, "layer", 1, onMutate, key));
                case "layers" -> {
                    rows.add(intRow(session, def, "from", 1, onMutate, key));
                    rows.add(intRow(session, def, "to", 1, onMutate, key));
                }
                case "layersFrom" -> rows.add(intRow(session, def, "from", 1, onMutate, key));
                case "cuboid" -> {
                    rows.add(vectorRow(session, def, "pos", onMutate, status, key));
                    rows.add(vectorRow(session, def, "size", onMutate, status, key));
                }
                case "compose" -> {
                    List<String> names = new ArrayList<>();
                    for (SelectionDef other : session.scene().selections) {
                        names.add(other.name);
                    }
                    String base = def.params.has("base") ? def.params.get("base").getAsString() : "";
                    if (names.isEmpty()) {
                        rows.add(Theme.note("Compose needs other selections to reference.", Theme.WARN));
                    } else {
                        String currentBase = names.contains(base) ? base : names.get(0);
                        rows.add(Theme.formRow("Base", formDropdown(names, currentBase, value -> value,
                                value -> session.mutate("Set compose base",
                                        () -> def.params.addProperty("base", value)))));
                    }
                    TextField ops = Theme.field(opsString(def));
                    ops.setTextResponder(text -> session.mutateCoalescing(key + ":ops",
                            "Set compose operations",
                            () -> def.params.addProperty("ops", text)));
                    rows.add(Theme.formRow("Ops (JSON)", ops));
                    rows.add(Theme.note("Ops: [{\"op\":\"ADD|SUBTRACT\",\"selection\":\"name\"}, ...]",
                            Theme.TEXT_MUTED));
                }
                default -> {
                }
            }
            return rows;
        }

        private static UIElement intRow(EditorSession session, SelectionDef def, String paramName,
                                        int fallback, Runnable onMutate, String key) {
            TextField field = Theme.field(String.valueOf(intOf(def, paramName, fallback)));
            field.setNumbersOnlyInt(-1000, 1000);
            field.setTextResponder(text -> {
                if (text.isBlank()) {
                    return;
                }
                try {
                    int value = Integer.parseInt(text.trim());
                    session.mutateCoalescing(key + ":" + paramName, "Set " + paramName,
                            () -> def.params.addProperty(paramName, value));
                } catch (NumberFormatException ignored) {
                }
            });
            return Theme.formRow(paramName, field);
        }

        private static UIElement vectorRow(EditorSession session, SelectionDef def, String paramName,
                                           Runnable onMutate, Consumer<EditorSession.Status> status, String key) {
            int[] current = intsOf(def, paramName);
            TextField field = Theme.field(current[0] + ", " + current[1] + ", " + current[2]);
            field.setTextResponder(text -> {
                if (text.isBlank()) {
                    return;
                }
                String[] parts = text.trim().split("[,\\s]+");
                if (parts.length != 3) {
                    status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                            paramName + ": expected 3 integers, e.g. 0, 1, 0."));
                    return;
                }
                int[] values = new int[3];
                for (int i = 0; i < 3; i++) {
                    try {
                        values[i] = Integer.parseInt(parts[i].trim());
                    } catch (NumberFormatException e) {
                        status.accept(new EditorSession.Status(EditorSession.Severity.WARN,
                                paramName + ": '" + parts[i].trim() + "' is not an integer."));
                        return;
                    }
                }
                session.mutateCoalescing(key + ":" + paramName, "Set " + paramName, () -> {
                    JsonArray array = new JsonArray();
                    for (int value : values) {
                        array.add(value);
                    }
                    def.params.add(paramName, array);
                });
            });
            return Theme.formRow(paramName, field);
        }

        private static String opsString(SelectionDef def) {
            if (def.params.has("ops")) {
                JsonElement element = def.params.get("ops");
                return element.isJsonPrimitive() ? element.getAsString() : element.toString();
            }
            return "[]";
        }

        private static int intOf(SelectionDef def, String paramName, int fallback) {
            try {
                if (def.params.has(paramName) && def.params.get(paramName).isJsonPrimitive()) {
                    return def.params.get(paramName).getAsInt();
                }
            } catch (RuntimeException ignored) {
            }
            return fallback;
        }

        private static int[] intsOf(SelectionDef def, String paramName) {
            try {
                if (def.params.has(paramName) && def.params.get(paramName).isJsonArray()) {
                    JsonArray array = def.params.getAsJsonArray(paramName);
                    if (array.size() == 3) {
                        return new int[]{array.get(0).getAsInt(), array.get(1).getAsInt(), array.get(2).getAsInt()};
                    }
                }
            } catch (RuntimeException ignored) {
            }
            return new int[]{0, 0, 0};
        }
    }
}
