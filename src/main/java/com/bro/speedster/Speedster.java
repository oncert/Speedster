package com.bro.speedster;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Speedster.ID)
public class Speedster {
    public static final String ID = "speedster";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Attribute> ATTRS = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, ID);

    public static final RegistryObject<Item> SUIT =
            ITEMS.register("suit", () -> new SuitItem(new Item.Properties().stacksTo(1)));
    // "выключатели" эффектов: способности Palladium прибавляют 1, клиент это видит
    public static final RegistryObject<Attribute> LIGHTNING = flag("lightning");
    public static final RegistryObject<Attribute> AFTERIMAGE = flag("afterimage");

    public static final RegistryObject<Attribute> SPEED = flag("speed");
    public static final RegistryObject<Attribute> FLASHTIME = flag("flashtime");

    private static RegistryObject<Attribute> flag(String name) {
        return ATTRS.register(name, () -> new RangedAttribute("attribute.speedster." + name, 0, 0, 1).setSyncable(true));
    }

    public Speedster() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ATTRS.register(bus);
        bus.addListener((EntityAttributeModificationEvent e) -> {
            e.add(EntityType.PLAYER, SPEED.get());
            e.add(EntityType.PLAYER, FLASHTIME.get());
            e.add(EntityType.PLAYER, LIGHTNING.get());
            e.add(EntityType.PLAYER, AFTERIMAGE.get());
        });
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(SUIT.get());
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.NameFormat e) -> {
            if (SuitItem.isWearing(e.getEntity())) e.setDisplayname(Component.literal("???"));
        });
        MinecraftForge.EVENT_BUS.addListener((LivingEquipmentChangeEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.world.entity.player.Player p) p.refreshDisplayName();
        });
        Powers.init();
        if (FMLEnvironment.dist == Dist.CLIENT) SpeedsterClient.init(bus);
    }
}
