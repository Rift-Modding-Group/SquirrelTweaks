package anightdazingzoroark.squirreltweaks.mixin.spartantwohandedexception;

import anightdazingzoroark.squirreltweaks.SquirrelTweaksConfig;
import anightdazingzoroark.squirreltweaks.SquirrelTweaksUtils;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.oblivioussp.spartanweaponry.api.weaponproperty.WeaponPropertyTwoHanded", remap = false)
public class MixinWeaponPropertyTwoHanded {
    @ModifyExpressionValue(
        method = {"onItemUpdate", "modifyDamageDealt"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;getHeldItemOffhand()Lnet/minecraft/item/ItemStack;",
            remap = true
        ),
        require = 1
    )
    @NotNull
    private ItemStack squirrelTweaks$ignoreWhitelistedOffhand(@NotNull ItemStack offhand) {
        if (offhand.isEmpty()) return offhand;
        //
        for (String entry : SquirrelTweaksConfig.spartanTwoHandedException.whitelist) {
            if (SquirrelTweaksUtils.itemStackMatchesString(offhand, entry)) return ItemStack.EMPTY;
        }
        return offhand;
    }
}
