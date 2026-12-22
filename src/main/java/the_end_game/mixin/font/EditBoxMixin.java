package the_end_game.mixin.font;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import the_end_game.handler.util.RuneFont;

@Mixin(EditBox.class)
public abstract class EditBoxMixin {
    @Shadow private String value;
    @Shadow private int cursorPos;
    @Shadow private int highlightPos;

    @ModifyVariable(method = "insertText(Ljava/lang/String;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String theEndGame$insertRunes(String input) {
        var change = RuneFont.insertion(value, Math.min(cursorPos, highlightPos), input);
        if (change == null) return input;
        highlightPos = Math.max(cursorPos, highlightPos);
        cursorPos = change.start();
        return change.value();
    }
}
