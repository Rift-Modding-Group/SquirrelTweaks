package anightdazingzoroark.squirreltweaks.client.clearview;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Custom chunk render layers for diverted world liquids and Clearview Glass
 * stencil/underwater-vision masks.
 */
@SideOnly(Side.CLIENT)
public enum ClearviewRenderLayer {
    OPAQUE_LIQUID,
    TRANSLUCENT_LIQUID,
    CLEARVIEW_MASK,
    CLEARVIEW_WATER_MASK
}
