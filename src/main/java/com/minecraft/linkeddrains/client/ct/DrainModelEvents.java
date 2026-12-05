package com.minecraft.linkeddrains.client.ct;

import com.minecraft.linkeddrains.LinkedDrains;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Registers {@code linked_drains:block/item_drain} as a standalone model and
 * swaps it in for the baked {@code create:item_drain} block model.
 * <p>
 * Going through {@link ModelEvent.ModifyBakingResult} instead of overriding
 * Create's blockstate keeps us independent of resource pack load order.
 */
@EventBusSubscriber(modid = LinkedDrains.MODID, value = Dist.CLIENT)
public class DrainModelEvents {

	private static final ResourceLocation OUR_MODEL = ResourceLocation.fromNamespaceAndPath("linked_drains", "block/item_drain");
	private static final ModelResourceLocation OUR_STANDALONE = new ModelResourceLocation(OUR_MODEL,
		ModelResourceLocation.STANDALONE_VARIANT);

	@SubscribeEvent
	public static void onRegisterAdditional(ModelEvent.RegisterAdditional event) {
		event.register(OUR_STANDALONE);
	}

	@SubscribeEvent
	public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
		BakedModel custom = event.getModels()
			.get(OUR_STANDALONE);
		if (custom == null) {
			return;
		}
		event.getModels()
			.replaceAll((key, model) -> {
				if (!key.id()
					.getNamespace()
					.equals("create")
					|| !key.id()
						.getPath()
						.equals("item_drain")
					|| !key.getVariant()
						.isEmpty()) {
					return model;
				}
				if (model instanceof DrainConnectedModel) {
					return model;
				}
				return new DrainConnectedModel(custom);
			});
	}

	private DrainModelEvents() {
	}
}
