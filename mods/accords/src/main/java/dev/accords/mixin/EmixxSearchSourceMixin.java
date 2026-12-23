package dev.accords.mixin;

import dev.accords.compat.SetBackedList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Makes EMI++'s per-search {@code contains} checks hash lookups; see {@link SetBackedList}. */
@Pseudo
@Mixin(targets = "concerrox.minecraft.emiplusplus.group.StackGroups", remap = false)
public abstract class EmixxSearchSourceMixin {

    @Inject(method = "activeSearchSource", at = @At("RETURN"), cancellable = true, require = 0)
    private void accords$hashedContains(CallbackInfoReturnable<List<Object>> cir) {
        cir.setReturnValue(SetBackedList.of(cir.getReturnValue()));
    }
}
