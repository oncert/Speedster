package com.bro.speedster;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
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
    public static final int DEFAULT_COLOR = 0xFFA31A;
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Attribute> ATTRS = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<Item> SUIT =
            ITEMS.register("suit", () -> new SuitItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> RING =
            ITEMS.register("ring", () -> new RingItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> SYRINGE =
            ITEMS.register("syringe", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> INJECTION =
            ITEMS.register("injection", () -> new InjectionItem(false, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> INJECTION_TEMP =
            ITEMS.register("injection_temp", () -> new InjectionItem(true, new Item.Properties().stacksTo(1)));

    // синхронизируемые "флажки": так клиент узнаёт, что включено
    public static final RegistryObject<Attribute> SPEED = attr("speed", 0, 1);
    public static final RegistryObject<Attribute> FLASHTIME = attr("flashtime", 0, 1);
    public static final RegistryObject<Attribute> LIGHTNING = attr("lightning", 0, 1);
    public static final RegistryObject<Attribute> AFTERIMAGE = attr("afterimage", 0, 1);
    public static final RegistryObject<Attribute> PHASING = attr("phasing", 0, 1);
    public static final RegistryObject<Attribute> LEVEL = attr("level", 3, 10);
    public static final RegistryObject<Attribute> COLOR = attr("color", DEFAULT_COLOR, 0xFFFFFF);

    private static RegistryObject<Attribute> attr(String name, double def, double max) {
        return ATTRS.register(name, () -> new RangedAttribute("attribute.speedster." + name, def, 0, max).setSyncable(true));
    }

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.speedster"))
                .icon(() -> new ItemStack(RING.get()))
                .displayItems((params, out) -> {
                    out.accept(SUIT.get());
                    out.accept(RING.get());
                    out.accept(INJECTION.get());
                    out.accept(INJECTION_TEMP.get());
                    out.accept(SYRINGE.get());
                }).build());
    }

    public Speedster() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ATTRS.register(bus);
        TABS.register(bus);
        bus.addListener((EntityAttributeModificationEvent e) -> {
            for (var a : java.util.List.of(SPEED, FLASHTIME, LIGHTNING, AFTERIMAGE, PHASING, LEVEL, COLOR))
                e.add(EntityType.PLAYER, a.get());
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.NameFormat e) -> {
            if (SuitItem.isWearing(e.getEntity())) e.setDisplayname(Component.literal("???"));
        });
        MinecraftForge.EVENT_BUS.addListener((LivingEquipmentChangeEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.world.entity.player.Player p) p.refreshDisplayName();
        });
        Powers.init();
        Movement.init();
        Commands.init();
        if (FMLEnvironment.dist == Dist.CLIENT) SpeedsterClient.init(bus);
    }
}
