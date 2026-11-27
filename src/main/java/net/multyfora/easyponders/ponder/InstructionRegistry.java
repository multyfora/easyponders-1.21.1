package net.multyfora.easyponders.ponder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class InstructionRegistry {
    public static final String SCENE_SHOW_BASE_PLATE = "scene.showBasePlate";
    public static final String SCENE_CONFIGURE_BASE_PLATE = "scene.configureBasePlate";
    public static final String SCENE_IDLE = "scene.idle";
    public static final String SCENE_IDLE_SECONDS = "scene.idleSeconds";
    public static final String SCENE_KEYFRAME = "scene.keyframe";
    public static final String SCENE_LAZY_KEYFRAME = "scene.lazyKeyframe";
    public static final String SCENE_ROTATE_CAMERA_Y = "scene.rotateCameraY";
    public static final String SCENE_ROTATE_CAMERA = "scene.rotateCamera";
    public static final String SCENE_NEXT_UP = "scene.nextUp";
    public static final String SCENE_MARK_FINISHED = "scene.markFinished";
    public static final String WORLD_SHOW_SECTION = "world.showSection";
    public static final String WORLD_SHOW_INDEPENDENT_SECTION = "world.showIndependentSection";
    public static final String WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY = "world.showIndependentSectionImmediately";
    public static final String WORLD_MAKE_SECTION_INDEPENDENT = "world.makeSectionIndependent";
    public static final String WORLD_SHOW_SECTION_AND_MERGE = "world.showSectionAndMerge";
    public static final String WORLD_GLUE_BLOCK_ONTO = "world.glueBlockOnto";
    public static final String WORLD_RESTORE_BLOCKS = "world.restoreBlocks";
    public static final String WORLD_CONFIGURE_STABILIZATION = "world.configureStabilization";
    public static final String WORLD_HIDE_SECTION = "world.hideSection";
    public static final String WORLD_HIDE_INDEPENDENT_SECTION = "world.hideIndependentSection";
    public static final String WORLD_MOVE_SECTION = "world.moveSection";
    public static final String WORLD_ROTATE_SECTION = "world.rotateSection";
    public static final String WORLD_CONFIGURE_CENTER_OF_ROTATION = "world.configureCenterOfRotation";
    public static final String WORLD_SET_BLOCK = "world.setBlock";
    public static final String WORLD_SET_BLOCKS = "world.setBlocks";
    public static final String WORLD_REPLACE_BLOCKS = "world.replaceBlocks";
    public static final String WORLD_MODIFY_BLOCK = "world.modifyBlock";
    public static final String WORLD_CYCLE_BLOCK_PROPERTY = "world.cycleBlockProperty";
    public static final String WORLD_MODIFY_BLOCKS = "world.modifyBlocks";
    public static final String WORLD_DESTROY_BLOCK = "world.destroyBlock";
    public static final String WORLD_BREAK_PROGRESS = "world.breakProgress";
    public static final String WORLD_TOGGLE_REDSTONE = "world.toggleRedstone";
    public static final String WORLD_SET_REDSTONE_POWER = "world.setRedstonePower";
    public static final String WORLD_MODIFY_BE_NBT = "world.modifyBlockEntityNBT";
    public static final String WORLD_SET_KINETIC_SPEED = "world.setKineticSpeed";
    public static final String WORLD_MULTIPLY_KINETIC_SPEED = "world.multiplyKineticSpeed";
    public static final String OVERLAY_TEXT = "overlay.text";
    public static final String OVERLAY_OUTLINE = "overlay.outline";
    public static final String OVERLAY_LINE = "overlay.line";
    public static final String OVERLAY_CONTROLS = "overlay.controls";
    public static final String OVERLAY_CHASE_BOX = "overlay.chaseBox";
    public static final String OVERLAY_SCROLL_INPUT = "overlay.scrollInput";
    public static final String OVERLAY_REPEATER_INPUT = "overlay.repeaterInput";
    public static final String OVERLAY_FILTER_SLOT = "overlay.filterSlot";
    public static final String EFFECT_PARTICLES = "effect.particles";
    public static final String EFFECT_INDICATE_REDSTONE = "effect.indicateRedstone";
    public static final String EFFECT_INDICATE_SUCCESS = "effect.indicateSuccess";
    public static final String EFFECT_REDSTONE_PARTICLES = "effect.redstoneParticles";
    public static final String WORLD_CREATE_ITEM_ENTITY = "world.createItemEntity";
    public static final String WORLD_CREATE_ENTITY = "world.createEntity";
    public static final String WORLD_MODIFY_ENTITY = "world.modifyEntity";
    public static final String WORLD_MODIFY_ENTITIES = "world.modifyEntities";
    public static final String WORLD_MODIFY_ENTITIES_INSIDE = "world.modifyEntitiesInside";
    public static final String SPECIAL_CREATE_BIRB = "special.createBirb";
    public static final String SPECIAL_CHANGE_BIRB_POSE = "special.changeBirbPose";
    public static final String SPECIAL_MOVE_PARROT = "special.moveParrot";
    public static final String SPECIAL_ROTATE_PARROT = "special.rotateParrot";
    public static final String SPECIAL_MOVE_POI = "special.movePointOfInterest";
    public static final String SPECIAL_CREATE_CART = "special.createCart";
    public static final String SPECIAL_ROTATE_CART = "special.rotateCart";
    public static final String SPECIAL_MOVE_CART = "special.moveCart";
    public static final String SPECIAL_HIDE_ELEMENT = "special.hideElement";
    public static final String CREATE_ROTATE_BEARING = "create.rotateBearing";
    public static final String CREATE_MOVE_PULLEY = "create.movePulley";
    public static final String CREATE_ANIMATE_BOGEY = "create.animateBogey";
    public static final String CREATE_MOVE_DEPLOYER = "create.moveDeployer";
    public static final String CREATE_CREATE_ITEM_ON_BELT = "create.createItemOnBelt";
    public static final String CREATE_CREATE_ITEM_ON_BELT_LIKE = "create.createItemOnBeltLike";
    public static final String CREATE_REMOVE_ITEMS_FROM_BELT = "create.removeItemsFromBelt";
    public static final String CREATE_STALL_BELT_ITEM = "create.stallBeltItem";
    public static final String CREATE_CHANGE_BELT_ITEM = "create.changeBeltItem";
    public static final String CREATE_PROPAGATE_PIPE_CHANGE = "create.propagatePipeChange";
    public static final String CREATE_SET_FILTER_DATA = "create.setFilterData";
    public static final String CREATE_INSTRUCT_ARM = "create.instructArm";
    public static final String CREATE_FLAP_FUNNEL = "create.flapFunnel";
    public static final String CREATE_SET_CRAFTING_RESULT = "create.setCraftingResult";
    public static final String CREATE_CONNECT_CRAFTER_INVS = "create.connectCrafterInvs";
    public static final String CREATE_TOGGLE_CONTROLS = "create.toggleControls";
    public static final String CREATE_ANIMATE_TRAIN_STATION = "create.animateTrainStation";
    public static final String CREATE_CHANGE_SIGNAL_STATE = "create.changeSignalState";
    public static final String CREATE_CONDUCTOR_BLAZE = "create.conductorBlaze";
    public static final String CREATE_SET_DISPLAY_BOARD_TEXT = "create.setDisplayBoardText";
    public static final String CREATE_DYE_DISPLAY_BOARD = "create.dyeDisplayBoard";
    public static final String CREATE_FLASH_DISPLAY_LINK = "create.flashDisplayLink";
    public static final String CREATE_BIRB_ON_TURNTABLE = "create.birbOnTurntable";
    public static final String CREATE_BIRB_ON_SPINNY_SHAFT = "create.birbOnSpinnyShaft";
    public static final String CREATE_CONDUCTOR_BIRB = "create.conductorBirb";
    public static final String CREATE_SUPER_GLUE = "create.superGlue";
    public static final String CREATE_ROTATION_SPEED_INDICATOR = "create.rotationSpeedIndicator";
    public static final String CREATE_ROTATION_DIRECTION_INDICATOR = "create.rotationDirectionIndicator";
    public static final String CUSTOM_CALLBACK = "custom.callback";
    public static final String CUSTOM_RAW_JAVA = "custom.rawJava";
    public static final String FLOW_BARRIER = "flow.barrier";
    public static final String FLOW_REPEAT = "flow.repeat";
    public static final String CUSTOM_INSTRUCTION = "custom.instruction";
    public static final String FLOW_CALL = "flow.call";
    public static final String CUSTOM_IMPORTED = "custom.imported";
    public static final String DEBUG_SCHEMATIC = "debug.schematic";

    private static final Map<String, StepType> TYPES = new LinkedHashMap<>();

    static {
        register("scene", SCENE_SHOW_BASE_PLATE, "Show base plate",
                "Fades in the base plate. Usually the first visible step.",
                params());
        register("scene", SCENE_CONFIGURE_BASE_PLATE, "Configure base plate",
                "Sets the base plate offset and size. Ponder frames the camera to it, so it "
                        + "should cover the whole diorama.",
                params(intParam("x", 0), intParam("z", 0), intParam("size", 5)));
        register("scene", SCENE_IDLE, "Idle (ticks)",
                "Waits the given number of ticks before the next step.",
                params());
        register("scene", SCENE_IDLE_SECONDS, "Idle (seconds)",
                "Waits the given number of seconds.",
                params(intParam("seconds", 1)));
        register("scene", SCENE_KEYFRAME, "Keyframe",
                "Marks a timeline keyframe the player can jump to.",
                params());
        register("scene", SCENE_LAZY_KEYFRAME, "Lazy keyframe",
                "Keyframe that does not pause autoplay.",
                params());
        register("scene", SCENE_ROTATE_CAMERA_Y, "Rotate camera Y",
                "Rotates the camera around Y by degrees.",
                params(floatParam("degrees", 90.0)));
        register("scene", SCENE_ROTATE_CAMERA, "Rotate camera",
                "Rotates the camera by X and Y degrees, relative or absolute.",
                params(new Param("x", "angle", true, "0"), new Param("y", "angle", true, "0"),
                        boolParam("relative", true)));
        register("scene", SCENE_NEXT_UP, "Next-up popup",
                "Turns the 'next scene' popup on or off when this scene finishes.",
                params(boolParam("enabled", true)));
        register("scene", SCENE_MARK_FINISHED, "Mark finished",
                "Marks the scene as finished (auto-appended if missing).",
                params());

        register("world", WORLD_SHOW_SECTION, "Show section",
                "Fades a named selection into the scene. A blank selection means the scene's base - "
                        + "the build minus every other named selection.",
                params(selectionParam(), directionParam()));
        register("world", WORLD_SHOW_INDEPENDENT_SECTION, "Show independent section",
                "Shows a selection as an independently movable section and names the link so it "
                        + "can be moved, rotated or hidden afterwards. A blank selection means the scene's base.",
                params(selectionParam(), directionParam(), linkOutParam("SECTION")));
        register("world", WORLD_HIDE_SECTION, "Hide section",
                "Fades a named selection out of the scene. A blank selection means the scene's base.",
                params(selectionParam(), directionParam()));
        register("world", WORLD_HIDE_INDEPENDENT_SECTION, "Hide independent section",
                "Hides an independent section by its link.",
                params(linkInParam("SECTION"), directionParam()));
        register("world", WORLD_MOVE_SECTION, "Move section",
                "Moves an independent section by an offset, relative and cumulative.",
                params(linkInParam("SECTION"), offsetParam(), boolParam("instant", false)));
        register("world", WORLD_ROTATE_SECTION, "Rotate section",
                "Rotates an independent section by degrees around its centre of rotation.",
                params(linkInParam("SECTION"), floatParam("rx", 0.0), floatParam("ry", 90.0),
                        floatParam("rz", 0.0), boolParam("instant", false)));
        register("world", WORLD_CONFIGURE_CENTER_OF_ROTATION, "Set section rotation centre",
                "Sets the point an independent section rotates around.",
                params(linkInParam("SECTION"), vec3Param("anchor")));
        register("world", WORLD_SHOW_INDEPENDENT_SECTION_IMMEDIATELY, "Show section immediately",
                "Makes a selection visible as an independent section with no fade.",
                params(selectionParam(), linkOutParam("SECTION")));
        register("world", WORLD_MAKE_SECTION_INDEPENDENT, "Make section independent",
                "Turns an already visible selection into an independent section.",
                params(selectionParam(), linkOutParam("SECTION")));
        register("world", WORLD_SHOW_SECTION_AND_MERGE, "Show section and merge",
                "Fades a selection into an existing independent section, inheriting its offset.",
                params(selectionParam(), directionParam(), linkInParam("SECTION")));
        register("world", WORLD_GLUE_BLOCK_ONTO, "Glue block onto section",
                "Fades a single block into an existing independent section.",
                params(posParam(), directionParam(), linkInParam("SECTION")));
        register("world", WORLD_RESTORE_BLOCKS, "Restore blocks",
                "Resets a selection to the staged schematic state.",
                params(selectionParam()));
        register("world", WORLD_CONFIGURE_STABILIZATION, "Set section stabilization",
                "Sets the point an independent section stabilizes around.",
                params(linkInParam("SECTION"), vec3Param("anchor")));
        register("world", WORLD_SET_BLOCK, "Set block",
                "Sets a single block state in the staged world.",
                params(posParam(), blockParam(), boolParam("particles", true)));
        register("world", WORLD_REPLACE_BLOCKS, "Replace blocks",
                "Replaces all blocks in a selection with a block state. Only replaces non-air blocks.",
                params(selectionParam(), blockParam(), boolParam("particles", true)));
        register("world", WORLD_SET_BLOCKS, "Set blocks",
                "Fills a selection with a block state, including air blocks.",
                params(selectionParam(), blockParam(), boolParam("particles", true)));
        register("world", WORLD_MODIFY_BLOCK, "Modify block",
                "Changes one block's state with a property operation.",
                params(posParam(), opParam(), propertyParam(), stringParam("value", ""),
                        blockParam(), boolParam("particles", false)));
        register("world", WORLD_CYCLE_BLOCK_PROPERTY, "Cycle block property",
                "Cycles one property of a single block (e.g. a lever or repeater).",
                params(posParam(), propertyParam()));
        register("world", WORLD_MODIFY_BLOCKS, "Modify blocks",
                "Changes every block in a selection with a property operation.",
                params(selectionParam(), opParam(), propertyParam(), stringParam("value", ""),
                        blockParam(), boolParam("particles", false)));
        register("world", WORLD_DESTROY_BLOCK, "Destroy block",
                "Breaks a single staged block with particles.",
                params(posParam()));
        register("world", WORLD_BREAK_PROGRESS, "Break progress",
                "Advances the cracking overlay of a block by one stage; the block breaks at stage 9.",
                params(posParam()));
        register("world", WORLD_TOGGLE_REDSTONE, "Toggle redstone",
                "Toggles redstone power in a selection.",
                params(selectionParam()));
        register("world", WORLD_SET_REDSTONE_POWER, "Set redstone power",
                "Sets a selection's power level: POWER becomes the level, POWERED/LIT become "
                        + "power > 0.",
                params(selectionParam(), intParam("power", 15)));
        register("world", WORLD_MODIFY_BE_NBT, "Modify block entity NBT",
                "Edits block-entity NBT in a selection. Values are applied as typed tag writes; "
                        + "redraw asks the client to re-render the blocks afterwards.",
                params(selectionParam(), nbtEditsParam(), stringParam("snbt", ""),
                        boolParam("redraw", false)));
        register("world", WORLD_MULTIPLY_KINETIC_SPEED, "Multiply kinetic speed",
                "Multiplies the speed of the Create contraption in a selection.",
                params(selectionParam(), floatParam("factor", 2.0)));
        register("world", WORLD_SET_KINETIC_SPEED, "Set kinetic speed",
                "Turns the Create contraption in a selection, in rpm. A speed of 0 stops it, "
                        + "so one of these at the top of a scene turns everything on and another "
                        + "later turns it off.",
                params(selectionParam(), rpmParam()));

        register("overlay", OVERLAY_TEXT, "Text",
                "Shows a text window. Anchored text points at a position; floating text "
                        + "(anchored off) is placed independently on the overlay. A shared "
                        + "text reads its translation from the project's shared-text table.",
                params(stringParam("text", "Hello"), vec3Param("pos"),
                        colorParam(), boolParam("placeNearTarget", true), boolParam("keyframe", false),
                        boolParam("shared", false), boolParam("anchored", true),
                        intParam("independentY", 0)));
        register("overlay", OVERLAY_OUTLINE, "Outline",
                "Outlines a selection with an optional caption.",
                params(selectionParam(), colorParam(), stringParam("text", ""), boolParam("keyframe", true),
                        boolParam("placeNearTarget", false)));
        register("overlay", OVERLAY_LINE, "Line",
                "Draws a colored line between two points. The big line is thicker.",
                params(vec3Param("from"), vec3Param("to"), colorParam(), boolParam("big", false)));
        register("overlay", OVERLAY_CONTROLS, "Controls hint",
                "Shows a mouse/keyboard input hint at a position.",
                params(vec3Param("pos"),
                        new Param("pointing", "pointing", true, "DOWN"),
                        new Param("click", "click", true, "RIGHT"),
                        itemParam(),
                        new Param("modifier", "modifier", true, "NONE"),
                        stringParam("icon", "")));
        register("overlay", OVERLAY_CHASE_BOX, "Chase bounding box",
                "Animates a colored box between two corners. Reusing a slot with a new box "
                        + "glides the outline from the old box to the new one.",
                params(vec3Param("from"), vec3Param("to"), colorParam(),
                        stringParam("slot", "box")));
        register("overlay", OVERLAY_SCROLL_INPUT, "Scroll input highlight",
                "Highlights the scroll input of a value box or filter at a position. "
                        + "Centered mode takes the block itself.",
                params(vec3Param("pos"), directionParam(), boolParam("centered", false)));
        register("overlay", OVERLAY_REPEATER_INPUT, "Repeater input highlight",
                "Highlights the delay scroll input on a repeater.",
                params(posParam()));
        register("overlay", OVERLAY_FILTER_SLOT, "Filter slot highlight",
                "Highlights a filter slot. A side of NONE uses the side-less overload.",
                params(vec3Param("pos"), new Param("side", "side", true, "NONE")));

        register("effect", EFFECT_PARTICLES, "Particles",
                "Emits a particle type at a position. Within-block-space scatters the "
                        + "particles inside the block cell, which is what item and dust "
                        + "effects use.",
                params(particleParam(), vec3Param("pos"), vec3Param("motion"),
                        floatParam("count", 1.0f), intParam("cycles", 1),
                        new Param("emitter", "emitter", true, "SIMPLE")));
        register("effect", EFFECT_INDICATE_REDSTONE, "Indicate redstone",
                "Flashes the redstone indicator at a block.",
                params(posParam()));
        register("effect", EFFECT_INDICATE_SUCCESS, "Indicate success",
                "Shows the green success indicator at a block.",
                params(posParam()));
        register("effect", EFFECT_REDSTONE_PARTICLES, "Redstone particles",
                "Emits colored redstone particles at a block.",
                params(posParam(), new Param("color", "rgb", true, "0xFF0000"),
                        intParam("amount", 10)));

        register("entity", WORLD_CREATE_ITEM_ENTITY, "Create item entity",
                "Drops an item stack into the scene with a motion and names the entity link.",
                params(vec3Param("pos"), offsetParam("motion"), itemParam(), linkOutParam("ENTITY")));
        register("entity", WORLD_CREATE_ENTITY, "Create entity",
                "Spawns a vanilla entity at a position with a yaw and optional SNBT, and names it.",
                params(new Param("entityType", "registryId", true, "minecraft:sheep"),
                        vec3Param("pos"), new Param("yaw", "angle", true, "0"),
                        stringParam("nbt", ""), linkOutParam("ENTITY")));
        register("entity", WORLD_MODIFY_ENTITY, "Modify entity",
                "Applies an operation to an entity link: discard, set motion, teleport or set NBT.",
                params(linkInParam("ENTITY"), entityOpParam(), offsetParam("motion"), vec3Param("pos"),
                        stringParam("nbt", "")));
        register("entity", WORLD_MODIFY_ENTITIES, "Modify entities",
                "Applies an operation to every entity of a type (ANY for all).",
                params(stringParam("entityType", "ANY"), entityOpParam(), offsetParam("motion"),
                        vec3Param("pos"), stringParam("nbt", "")));
        register("entity", WORLD_MODIFY_ENTITIES_INSIDE, "Modify entities inside",
                "Applies an operation to every entity of a type inside a selection.",
                params(selectionParam(), stringParam("entityType", "ANY"), entityOpParam(),
                        offsetParam("motion"), vec3Param("pos"), stringParam("nbt", "")));
        register("entity", SPECIAL_CREATE_BIRB, "Create birb",
                "Spawns a parrot with a pose and names the parrot link. SPIN_ON_COMPONENT spins "
                        + "it on the kinetic block at the component position.",
                params(vec3Param("pos"),
                        new Param("pose", "birbPose", true, "FACE_POINT_OF_INTEREST"),
                        new Param("componentPos", "pos3", true, "[0, 1, 0]"), linkOutParam("PARROT")));
        register("entity", SPECIAL_CHANGE_BIRB_POSE, "Change birb pose",
                "Switches a parrot link to another pose.",
                params(linkInParam("PARROT"),
                        new Param("pose", "birbPose", true, "FACE_POINT_OF_INTEREST"),
                        new Param("componentPos", "pos3", true, "[0, 1, 0]")));
        register("entity", SPECIAL_MOVE_PARROT, "Move parrot",
                "Moves a parrot link by an offset.",
                params(linkInParam("PARROT"), offsetParam(), boolParam("instant", false)));
        register("entity", SPECIAL_ROTATE_PARROT, "Rotate parrot",
                "Rotates a parrot link by degrees.",
                params(linkInParam("PARROT"), new Param("rx", "angle", true, "0"),
                        new Param("ry", "angle", true, "90"), new Param("rz", "angle", true, "0"), boolParam("instant", false)));
        register("entity", SPECIAL_MOVE_POI, "Move point of interest",
                "Moves the point of interest birbs with the FACE_POINT_OF_INTEREST pose look at.",
                params(vec3Param("pos")));
        register("entity", SPECIAL_CREATE_CART, "Create cart",
                "Spawns an empty minecart of a type with a starting yaw and names it.",
                params(vec3Param("pos"), new Param("angle", "angle", true, "0"),
                        new Param("cartType", "cartType", true, "CHEST"), linkOutParam("CART")));
        register("entity", SPECIAL_ROTATE_CART, "Rotate cart",
                "Rotates a cart link around Y.",
                params(linkInParam("CART"), new Param("yRotation", "angle", true, "90"), boolParam("instant", false)));
        register("entity", SPECIAL_MOVE_CART, "Move cart",
                "Moves a cart link by an offset.",
                params(linkInParam("CART"), offsetParam(), boolParam("instant", false)));
        register("entity", SPECIAL_HIDE_ELEMENT, "Hide element",
                "Fades a parrot, cart or section link out of the scene.",
                params(linkInParam("ANIMATED"), directionParam()));

        register("create", CREATE_ROTATE_BEARING, "Rotate bearing",
                "Turns a Create bearing by degrees over the duration.",
                params(posParam(), floatParam("angle", 90.0), boolParam("instant", false)));
        register("create", CREATE_MOVE_PULLEY, "Move pulley",
                "Extends a Create pulley by a distance over the duration.",
                params(posParam(), floatParam("distance", 1.0), boolParam("instant", false)));
        register("create", CREATE_ANIMATE_BOGEY, "Animate bogey",
                "Moves a Create train bogey by a distance.",
                params(posParam(), floatParam("distance", 1.0), boolParam("instant", false)));
        register("create", CREATE_MOVE_DEPLOYER, "Move deployer",
                "Extends a Create deployer by a distance.",
                params(posParam(), floatParam("distance", 1.0), boolParam("instant", false)));
        register("create", CREATE_CREATE_ITEM_ON_BELT, "Create item on belt",
                "Inserts an item onto a Create belt and names the belt-item link.",
                params(posParam(), directionParam(), itemParam(), linkOutParam("BELT_ITEM")));
        register("create", CREATE_CREATE_ITEM_ON_BELT_LIKE, "Create item on belt-like",
                "Inserts an item into a belt-like block (funnel, chute) and flaps the funnel above.",
                params(posParam(), directionParam(), itemParam()));
        register("create", CREATE_REMOVE_ITEMS_FROM_BELT, "Remove items from belt",
                "Removes every item passing the centre of a belt segment.",
                params(posParam()));
        register("create", CREATE_STALL_BELT_ITEM, "Stall belt item",
                "Locks or releases a belt-item link in place.",
                params(linkInParam("BELT_ITEM"), boolParam("stalled", true)));
        register("create", CREATE_CHANGE_BELT_ITEM, "Change belt item",
                "Replaces the stack a belt-item link carries.",
                params(linkInParam("BELT_ITEM"), itemParam()));
        register("create", CREATE_PROPAGATE_PIPE_CHANGE, "Propagate pipe change",
                "Re-runs the pump's speed change so fluid starts flowing.",
                params(posParam()));
        register("create", CREATE_SET_FILTER_DATA, "Set filter data",
                "Writes an item filter into the block entity at a position.",
                params(posParam(), itemParam(),
                        stringParam("beType", "com.simibubi.create.content.logistics.filter.FilterBlockEntity")));
        register("create", CREATE_INSTRUCT_ARM, "Instruct arm",
                "Sets a mechanical arm's phase, held item and target point.",
                params(posParam(), new Param("phase", "armPhase", true, "SEARCH_INPUTS"), itemParam(),
                        intParam("targetPoint", 0)));
        register("create", CREATE_FLAP_FUNNEL, "Flap funnel",
                "Flaps a Create funnel inwards or outwards.",
                params(posParam(), boolParam("outward", true)));
        register("create", CREATE_SET_CRAFTING_RESULT, "Set crafting result",
                "Sets a mechanical crafter's scripted result.",
                params(posParam(), itemParam()));
        register("create", CREATE_CONNECT_CRAFTER_INVS, "Connect crafter inventories",
                "Toggles the input connection between two crafters.",
                params(posParam(), posParam("pos2")));
        register("create", CREATE_TOGGLE_CONTROLS, "Toggle train controls",
                "Cycles the virtual Controls block at a position.",
                params(posParam()));
        register("create", CREATE_ANIMATE_TRAIN_STATION, "Animate train station",
                "Shows or hides a train at a station.",
                params(posParam(), boolParam("trainPresent", true)));
        register("create", CREATE_CHANGE_SIGNAL_STATE, "Change signal state",
                "Sets a train signal's state.",
                params(posParam(), new Param("state", "signalState", true, "GREEN")));
        register("create", CREATE_CONDUCTOR_BLAZE, "Conductor blaze",
                "Gives or removes a blaze burner's conductor hat.",
                params(posParam(), boolParam("conductor", true)));
        register("create", CREATE_SET_DISPLAY_BOARD_TEXT, "Set display board text",
                "Writes a line of text onto a flap display board.",
                params(posParam(), intParam("line", 0), stringParam("text", "Hello"),
                        boolParam("translatable", false)));
        register("create", CREATE_DYE_DISPLAY_BOARD, "Dye display board",
                "Colors one line of a flap display board.",
                params(posParam(), intParam("line", 0),
                        new Param("color", "dyeColor", true, "WHITE")));
        register("create", CREATE_FLASH_DISPLAY_LINK, "Flash display link",
                "Pulses the display link bulb at a position.",
                params(posParam()));
        register("create", CREATE_BIRB_ON_TURNTABLE, "Birb on turntable",
                "Spawns a parrot spinning on a turntable and names it.",
                params(posParam(), linkOutParam("PARROT")));
        register("create", CREATE_BIRB_ON_SPINNY_SHAFT, "Birb on spinny shaft",
                "Spawns a parrot spinning on a shaft and names it.",
                params(posParam(), linkOutParam("PARROT")));
        register("create", CREATE_CONDUCTOR_BIRB, "Conductor birb",
                "Gives or removes a parrot link's conductor hat.",
                params(linkInParam("PARROT"), boolParam("conductor", true)));
        register("create", CREATE_SUPER_GLUE, "Super glue particles",
                "Shows super glue spreading on a block face.",
                params(posParam(), directionParam(), boolParam("fullBlock", true)));
        register("create", CREATE_ROTATION_SPEED_INDICATOR, "Rotation speed indicator",
                "Shows the rotation speed particles of a running kinetic block.",
                params(posParam()));
        register("create", CREATE_ROTATION_DIRECTION_INDICATOR, "Rotation direction indicator",
                "Shows the rotation direction particles of a running kinetic block.",
                params(posParam()));

        register("custom", CUSTOM_CALLBACK, "Custom callback",
                "Runs a callback registered by code. Unknown ids are skipped with a warning, never "
                        + "executed. The Java export calls the callback's static method reference.",
                params(stringParam("id", ""), stringParam("args", "")));
        register("custom", CUSTOM_RAW_JAVA, "Raw Java (export only)",
                "A Java snippet pasted verbatim into the exported method. It is NEVER run in game; "
                        + "the preview ignores it and the KubeJS export comments it out.",
                params(stringParam("code", "scene.idle(1);")));
        register("custom", FLOW_BARRIER, "Barrier",
                "Waits until every track that reaches a barrier with the same name does too, "
                        + "then continues. Only meaningful with parallel tracks.",
                params(stringParam("name", "barrier")));
        register("custom", FLOW_REPEAT, "Repeat",
                "Runs its child steps count times. Children are unrolled into the timeline on "
                        + "compile and export; edit them as a JSON array of steps.",
                params(intParam("count", 3)));
        register("custom", CUSTOM_INSTRUCTION, "Custom instruction",
                "Builds a PonderInstruction subclass (usually from another mod) by class name and "
                        + "adds it. Argument types: int, float, double, bool, string, direction, "
                        + "pos, vec3, selection. An optional mod id gates it.",
                params(stringParam("class", ""), stringParam("args", "[]"), stringParam("mod", "")));
        register("custom", CUSTOM_IMPORTED, "Imported instructions",
                "Instructions copied from another mod's Ponder scene that have no step of their own "
                        + "(that mod's instruction classes, or callbacks the importer cannot read back). "
                        + "They replay from the original while its mod is installed, and are not exported.",
                params(stringParam("label", ""), stringParam("source", ""), intParam("from", 0),
                        intParam("to", 0), stringParam("check", ""), linkOutParam(ElementLinks.KIND_ANY)));
        register("custom", FLOW_CALL, "Call macro",
                "Inlines a reusable macro defined on the project.",
                params(stringParam("macro", "")));

        register("debug", DEBUG_SCHEMATIC, "Debug schematic",
                "Renders the raw schematic bounds (debugSchematic).",
                params());
    }

    private InstructionRegistry() {
    }

    public static StepType get(String id) {
        return TYPES.get(id);
    }

    public static boolean importOnly(String id) {
        return CUSTOM_IMPORTED.equals(id);
    }

    public static boolean known(String id) {
        return TYPES.containsKey(id);
    }

    public static int defaultTicks(String id) {
        if (!carriesOwnDuration(id) || SCENE_IDLE_SECONDS.equals(id)) {
            return 0;
        }
        return switch (id) {
            case SCENE_IDLE -> 20;
            case OVERLAY_TEXT, OVERLAY_OUTLINE -> 80;
            case OVERLAY_LINE, OVERLAY_CONTROLS, OVERLAY_CHASE_BOX, OVERLAY_SCROLL_INPUT,
                 OVERLAY_REPEATER_INPUT, OVERLAY_FILTER_SLOT -> 60;
            default -> 20;
        };
    }

    public static com.google.gson.JsonElement defaultValue(Param param) {
        String raw = param.fallback() == null ? "" : param.fallback().trim();
        try {
            switch (param.kind()) {
                case "int" -> {
                    return new com.google.gson.JsonPrimitive(Integer.parseInt(raw));
                }
                case "float", "angle" -> {
                    return new com.google.gson.JsonPrimitive(Double.parseDouble(raw));
                }
                case "bool" -> {
                    return new com.google.gson.JsonPrimitive(Boolean.parseBoolean(raw));
                }
                case "pos3", "vec3", "offset3" -> {
                    String body = raw.replace("[", "").replace("]", "").trim();
                    com.google.gson.JsonArray array = new com.google.gson.JsonArray();
                    for (String part : body.split("[,\\s]+")) {
                        double value = Double.parseDouble(part);
                        if (param.kind().equals("pos3")) {
                            array.add((int) value);
                        } else {
                            array.add(value);
                        }
                    }
                    return array;
                }
                default -> {
                }
            }
        } catch (RuntimeException ignored) {
        }
        return new com.google.gson.JsonPrimitive(param.fallback() == null ? "" : param.fallback());
    }

    public static boolean carriesOwnDuration(String id) {
        return SCENE_IDLE.equals(id) || SCENE_IDLE_SECONDS.equals(id)
                || OVERLAY_TEXT.equals(id) || OVERLAY_OUTLINE.equals(id)
                || OVERLAY_LINE.equals(id) || OVERLAY_CONTROLS.equals(id)
                || OVERLAY_CHASE_BOX.equals(id) || OVERLAY_SCROLL_INPUT.equals(id)
                || OVERLAY_REPEATER_INPUT.equals(id) || OVERLAY_FILTER_SLOT.equals(id)
                || WORLD_MOVE_SECTION.equals(id) || WORLD_ROTATE_SECTION.equals(id)
                || SPECIAL_MOVE_PARROT.equals(id) || SPECIAL_ROTATE_PARROT.equals(id)
                || SPECIAL_MOVE_CART.equals(id) || SPECIAL_ROTATE_CART.equals(id)
                || CREATE_ROTATE_BEARING.equals(id) || CREATE_MOVE_PULLEY.equals(id)
                || CREATE_ANIMATE_BOGEY.equals(id) || CREATE_MOVE_DEPLOYER.equals(id);
    }

    public static List<StepType> all() {
        return Collections.unmodifiableList(new ArrayList<>(TYPES.values()));
    }

    private static void register(String category, String id, String label, String description, List<Param> params) {
        TYPES.put(id, new StepType(category, id, label, description, params));
    }

    private static List<Param> params(Param... params) {
        return List.of(params);
    }

    private static Param stringParam(String name, String def) {
        return new Param(name, "string", true, def);
    }

    private static Param intParam(String name, int def) {
        return new Param(name, "int", true, String.valueOf(def));
    }

    private static Param floatParam(String name, double def) {
        return new Param(name, "float", true, String.valueOf(def));
    }

    private static Param boolParam(String name, boolean def) {
        return new Param(name, "bool", true, String.valueOf(def));
    }

    private static Param selectionParam() {
        return new Param("selection", "selection", true, "");
    }

    private static Param directionParam() {
        return new Param("direction", "direction", true, "UP");
    }

    private static Param posParam() {
        return posParam("pos");
    }

    private static Param posParam(String name) {
        return new Param(name, "pos3", true, "[0, 1, 0]");
    }

    private static Param vec3Param(String name) {
        return new Param(name, "vec3", true, "[2.5, 1.5, 2.5]");
    }

    private static Param blockParam() {
        return new Param("block", "blockstate", true, "minecraft:stone");
    }

    private static Param particleParam() {
        return new Param("particle", "particle", true, "minecraft:smoke");
    }

    private static Param colorParam() {
        return new Param("color", "color", true, "FAST");
    }

    private static Param rpmParam() {
        return new Param("rpm", "float", true, "8");
    }

    private static Param itemParam() {
        return new Param("item", "item", true, "");
    }

    private static Param linkOutParam(String kind) {
        return new Param("link", "linkOut:" + kind, true, "");
    }

    private static Param linkInParam(String kind) {
        return new Param("target", "linkIn:" + kind, true, "");
    }

    private static Param offsetParam() {
        return offsetParam("offset");
    }

    private static Param offsetParam(String name) {
        return new Param(name, "offset3", true, "[0, 1, 0]");
    }

    private static Param entityOpParam() {
        return new Param("op", "entityOp", true, "DISCARD");
    }

    private static Param opParam() {
        return new Param("op", "op", true, "CYCLE_PROPERTY");
    }

    private static Param propertyParam() {
        return new Param("property", "property", true, "");
    }

    private static Param nbtEditsParam() {
        return new Param("edits", "nbtEdits", true, "[]");
    }

    public static final List<String> OPS = List.of(
            "CYCLE_PROPERTY", "SET_PROPERTY", "KEEP_PROPERTIES_CHANGE_BLOCK");

    public static final List<String> ENTITY_OPS = List.of("DISCARD", "SET_MOTION", "TELEPORT", "SET_NBT");

    public static final List<String> BIRB_POSES = List.of(
            "FACE_POINT_OF_INTEREST", "FACE_CURSOR", "FLAPPY", "DANCE", "SPIN_ON_COMPONENT");

    public static final List<String> CART_TYPES = List.of(
            "MINECART", "CHEST", "FURNACE", "HOPPER", "TNT", "COMMAND_BLOCK", "SPAWNER");

    public static final List<String> ARM_PHASES = List.of(
            "SEARCH_INPUTS", "MOVE_TO_INPUT", "SEARCH_OUTPUTS", "MOVE_TO_OUTPUT", "DANCING");

    public static final List<String> SIGNAL_STATES = List.of("RED", "YELLOW", "GREEN", "INVALID");

    public static final List<String> DYE_COLORS = List.of(
            "WHITE", "ORANGE", "MAGENTA", "LIGHT_BLUE", "YELLOW", "LIME", "PINK", "GRAY",
            "LIGHT_GRAY", "CYAN", "PURPLE", "BLUE", "BROWN", "GREEN", "RED", "BLACK");

    public static final List<String> CLICKS = List.of("NONE", "LEFT", "RIGHT", "SCROLL");

    public static final List<String> MODIFIERS = List.of("NONE", "SNEAK", "CTRL");

    public static final List<String> EMITTERS = List.of("SIMPLE", "WITHIN_BLOCK_SPACE");

    public static final List<String> SELECTION_KINDS = List.of(
            "everywhere", "position", "fromTo", "column", "layer", "layers", "layersFrom", "cuboid",
            "compose");

    public static final List<String> COLORS = List.of(
            "WHITE", "BLACK", "RED", "GREEN", "BLUE", "SLOW", "MEDIUM", "FAST", "INPUT", "OUTPUT");

    public static final List<String> DIRECTIONS = List.of(
            "DOWN", "UP", "NORTH", "SOUTH", "WEST", "EAST");

    public static final List<String> POINTINGS = List.of("UP", "DOWN", "LEFT", "RIGHT");

    public static final List<String> SIDES = List.of(
            "NONE", "DOWN", "UP", "NORTH", "SOUTH", "WEST", "EAST");

    public record StepType(String category, String id, String label, String description, List<Param> params) {
    }

    public record Param(String name, String kind, boolean required, String fallback) {
    }
}
