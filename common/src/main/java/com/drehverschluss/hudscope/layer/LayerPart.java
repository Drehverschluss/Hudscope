package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.layout.Movable;
import net.minecraft.resources.ResourceLocation;

/** A HUD layer of the game or another mod in the layout editor. */
public record LayerPart(ResourceLocation id) implements Movable {}
