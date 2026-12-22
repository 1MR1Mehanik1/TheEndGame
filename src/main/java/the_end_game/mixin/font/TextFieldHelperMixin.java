package the_end_game.mixin.font;

import net.minecraft.client.gui.font.TextFieldHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import the_end_game.handler.util.RuneFont;

import java.util.function.Supplier;

@Mixin(TextFieldHelper.class)
public abstract class TextFieldHelperMixin {
    @Shadow @Final private Supplier<String> getMessageFn;
    @Shadow private int cursorPos;
    @Shadow private int selectionPos;

    @ModifyVariable(method = "insertText(Ljava/lang/String;Ljava/lang/String;)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private String theEndGame$insertRunes(String input) {
        String text = getMessageFn.get();
        var change = RuneFont.insertion(text, Math.min(text.length(), Math.min(cursorPos, selectionPos)), input);
        if (change == null) return input;
        selectionPos = Math.min(text.length(), Math.max(cursorPos, selectionPos));
        cursorPos = change.start();
        return change.value();
    }
}
