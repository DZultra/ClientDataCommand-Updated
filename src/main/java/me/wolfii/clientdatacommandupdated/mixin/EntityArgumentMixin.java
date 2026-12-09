package me.wolfii.clientdatacommandupdated.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.wolfii.clientdatacommandupdated.ClientEntityArgument;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityArgument.class)
public class EntityArgumentMixin implements ClientEntityArgument {
    @Unique
    public boolean alwaysAllowAtSelectors;

    @Override
    public EntityArgument clientDataCommandUpdated$withAlwaysAllowAtSelectors() {
        alwaysAllowAtSelectors = true;
        return (EntityArgument) (Object) this;
    }

    @WrapOperation(
        method = "parse(Lcom/mojang/brigadier/StringReader;Lnet/minecraft/commands/ParseContext;)Lnet/minecraft/commands/arguments/selector/EntitySelector;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/commands/ParseContext;allowsSelectors()Z"
        )
    )
    private boolean parseOverrideShouldAllowAtSelectors(ParseContext context, Operation<Boolean> original) {
        if (alwaysAllowAtSelectors) return true;
        return original.call(context);
    }

    @WrapOperation(
        method = "listSuggestions",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/commands/suggestions/SuggestionContext;allowsSelectors()Z"
        )
    )
    private boolean listSuggestionsOverrideShouldAllowAtSelectors(SuggestionContext context, Operation<Boolean> original) {
        if (alwaysAllowAtSelectors) return true;
        return original.call(context);
    }
}
