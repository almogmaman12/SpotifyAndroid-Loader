package app.spicetify.patches.spotify.home

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.util.smali.ExternalLabel
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.spicetify.patches.spotify.extensions.playerBridgePatch
import app.spicetify.patches.spotify.settings.NativeSettingsAbi
import app.spicetify.patches.spotify.settings.enableSetting
import app.spicetify.patches.spotify.settings.settingsPatch
import app.spicetify.patches.spotify.spotifyCompatibility
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import java.util.Properties

private const val SECTION_MODEL = "Lp/ypb1;"
private const val HOME_TILE_BRIDGE = "Lapp/spicetify/extension/spotify/home/nativebridge/HomeTileBridge;"

@Suppress("unused")
val homePinsPatch = bytecodePatch(
    name = "Pin shortcuts on Home",
    description = "Pick playlists, albums or Liked Songs to pin first on Home, or turn on Show only " +
        "my pins to hide Spotify's other shortcuts. Pins are saved on this device; restart Spotify " +
        "after changing them.",
    default = true,
) {
    compatibleWith(spotifyCompatibility)
    dependsOn(settingsPatch, playerBridgePatch) // the picker reads Your Library through the player bridge

    execute {
        val snapshot = Properties().apply {
            NativeSettingsAbi::class.java.getResourceAsStream("/home/9.2.4.2644.properties")!!.use(::load)
        }
        for (type in snapshot.stringPropertyNames()) {
            val definition = classDefByOrNull(type)
                ?: throw PatchException("Spotify Home ABI changed: missing $type")
            if (NativeSettingsAbi.digest(definition) != snapshot.getProperty(type)) {
                throw PatchException("Spotify Home ABI changed: $type. Use the verified Spotify 9.2.4.2644 APK.")
            }
        }

        // The section model's constructor, which Lp/f3u1;->t calls once Spotify has cut its rows to 8 (or not
        // cut them), gets them from the bridge before storing them from p2 at index 1. The grid renderer reads
        // this model. Spotify's rows stay the same objects, with their click handlers, and the bridge adds a
        // tile only for a pin Spotify left out.
        val constructor = mutableClassDefBy(SECTION_MODEL).methods.single {
            it.name == "<init>" && it.parameterTypes ==
                listOf("Ljava/lang/String;", "Ljava/util/ArrayList;", "Lp/zz70;")
        }
        if (!isRowsStore(constructor.implementation!!.instructions.getOrNull(1))) {
            throw PatchException("Spotify Home ABI changed: $SECTION_MODEL. Use the verified Spotify 9.2.4.2644 APK.")
        }
        constructor.addInstructions(1, """
            invoke-static {p1, p2}, $HOME_TILE_BRIDGE->apply(Ljava/lang/String;Ljava/util/ArrayList;)Ljava/util/ArrayList;
            move-result-object p2
        """.trimIndent())
        // The existing ABI snapshot pins this native shortcut navigation method.
        // Consume only the loader's fixed local dashboard tile URI, never another link.
        val navigate = mutableClassDefBy("Lp/xk80;").methods.single {
            it.name == "a" && it.parameterTypes == listOf("Ljava/lang/String;", "Lp/vta0;", "Landroid/os/Bundle;") && it.returnType == "V"
        }
        val first = navigate.implementation!!.instructions.first()
        if (first.opcode != Opcode.SGET_OBJECT ||
            (first as ReferenceInstruction).reference.toString() != "Lp/exe1;->f:Ljava/util/Set;" ||
            (first as com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction).registerA != 0) {
            throw PatchException("Spotify Home navigation ABI changed")
        }
        navigate.addInstructionsWithLabels(0, """
            invoke-static/range {p1 .. p1}, Lapp/spicetify/extension/spotify/extensions/NativeShortcutControls;->homeTap(Ljava/lang/String;)Z
            move-result v0
            if-eqz v0, :keep
            return-void
        """.trimIndent(), ExternalLabel("keep", navigate.getInstruction(0)))
        enableSetting("homePins")
    }
}

/**
 * Whether [instruction] is `iput-object v2, v0, Lp/ypb1;->a`, the section model's constructor storing its rows
 * from p2, which the hook replaces first.
 */
internal fun isRowsStore(instruction: Instruction?): Boolean =
    instruction?.opcode == Opcode.IPUT_OBJECT &&
        (instruction as ReferenceInstruction).reference.toString() == "$SECTION_MODEL->a:Ljava/util/ArrayList;" &&
        (instruction as TwoRegisterInstruction).registerA == 2 && instruction.registerB == 0
