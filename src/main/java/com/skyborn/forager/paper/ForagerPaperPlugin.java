package com.skyborn.forager.paper;

import com.skyborn.forager.paper.campaign.CampaignService;
import com.skyborn.forager.paper.command.ForagerCommand;
import com.skyborn.forager.paper.community.CommunityService;
import com.skyborn.forager.paper.community.WeeklyEventService;
import com.skyborn.forager.paper.compat.ProtectionService;
import com.skyborn.forager.paper.data.DeliveryService;
import com.skyborn.forager.paper.data.InventoryTransactions;
import com.skyborn.forager.paper.data.ProfileRepository;
import com.skyborn.forager.paper.equipment.EquipmentService;
import com.skyborn.forager.paper.equipment.SoulboundService;
import com.skyborn.forager.paper.equipment.MessengerService;
import com.skyborn.forager.paper.finale.FinaleService;
import com.skyborn.forager.paper.item.ForagerItems;
import com.skyborn.forager.paper.item.RecipeService;
import com.skyborn.forager.paper.listener.GameplayListener;
import com.skyborn.forager.paper.magic.MagicService;
import com.skyborn.forager.paper.magic.ManaService;
import com.skyborn.forager.paper.npc.NpcService;
import com.skyborn.forager.paper.progression.PassiveSkillService;
import com.skyborn.forager.paper.progression.ProgressionService;
import com.skyborn.forager.paper.story.OpenProgressionService;
import com.skyborn.forager.paper.ui.ForagerMenu;
import com.skyborn.forager.paper.ui.MenuService;
import com.skyborn.forager.paper.wagon.WagonService;
import com.skyborn.forager.paper.world.ChunkBlockMarker;
import com.skyborn.forager.paper.world.PlacedObjectService;
import com.skyborn.forager.paper.world.DynamicLightService;
import com.skyborn.forager.paper.world.ShardOreService;
import com.skyborn.forager.paper.world.OreTracker;
import com.skyborn.forager.paper.world.PlacedVisualService;
import com.skyborn.forager.paper.world.WorldProtectionListener;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.plugin.java.JavaPlugin;

public final class ForagerPaperPlugin extends JavaPlugin {
    private PassiveSkillService passiveSkills;
    private ReleaseInfo release;
    private DeliveryService deliveries;
    private WeeklyEventService weeklyEvents;
    private OpenProgressionService openProgression;
    public OpenProgressionService openProgression(){return openProgression;}
    private InventoryTransactions transactions;
    public InventoryTransactions transactions(){return transactions;}
    private Keys keys;
    private ProfileRepository profiles;
    private ForagerItems items;
    private ManaService mana;
    private MagicService magic;
    private ProgressionService progression;
    private EquipmentService equipment;
    private CampaignService campaign;
    private CommunityService community;
    private PlacedObjectService objects;
    private MenuService menus;
    private WagonService wagons;
    private FinaleService finale;
    private NpcService npcs;
    private MessengerService messenger;
    private SoulboundService soulbound;
    private DynamicLightService dynamicLights;
    private OreTracker oreTracker;
    private PlacedVisualService placedVisuals;
    private ProtectionService protection;
    private ChunkBlockMarker evertorchTorches;

    private ReleaseInfo loadRelease() {
        try (InputStream stream = getResource("release.json")) {
            if (stream == null) throw new IllegalStateException("release.json missing from plugin JAR");
            return ReleaseInfo.parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read release.json", e);
        }
    }

    @Override
    public void onEnable() {
        release = loadRelease();
        saveDefaultConfig();
        ForagerMenu.configure(getConfig().getBoolean("ui.themed-menus",true));
        protection = new ProtectionService(this);
        evertorchTorches = new ChunkBlockMarker(this, "evertorch_torches");
        keys = new Keys(this);
        profiles = new ProfileRepository(this);
        deliveries = new DeliveryService(this);
        items = new ForagerItems(this, keys);
        transactions = new InventoryTransactions(this);
        mana = new ManaService(this, profiles);
        magic = new MagicService(this, keys, items, profiles, mana, protection);
        progression = new ProgressionService(profiles);
        equipment = new EquipmentService(keys, items, profiles, protection);
        campaign = new CampaignService(this);
        community = new CommunityService(this, items, campaign);
        objects = new PlacedObjectService(this);
        oreTracker = new OreTracker(this);
        placedVisuals = new PlacedVisualService(this);
        weeklyEvents = new WeeklyEventService(this);
        menus = new MenuService(this,profiles, items, magic, progression, campaign, community);
        wagons = new WagonService(this, keys, items, protection);
        finale = new FinaleService(this, keys, items, profiles, objects, campaign);
        npcs = new NpcService(this, keys, items, profiles, menus, campaign);
        openProgression = new OpenProgressionService(this);
        messenger = new MessengerService(this, keys, items,deliveries);
        dynamicLights = new DynamicLightService(this, items);

        var manager = getServer().getPluginManager();
        passiveSkills = new PassiveSkillService(this,profiles);
        manager.registerEvents(passiveSkills,this);
        manager.registerEvents(openProgression,this);
        getServer().getScheduler().runTaskTimer(this,openProgression::tick,40L,40L);
        manager.registerEvents(new GameplayListener(this), this);
        soulbound = new SoulboundService(this,keys,deliveries);
        manager.registerEvents(soulbound, this);
        manager.registerEvents(wagons, this);
        manager.registerEvents(equipment, this);
        manager.registerEvents(finale, this);
        manager.registerEvents(npcs, this);
        manager.registerEvents(messenger, this);
        manager.registerEvents(magic, this);
        manager.registerEvents(new ShardOreService(oreTracker), this);
        manager.registerEvents(placedVisuals, this);
        manager.registerEvents(new WorldProtectionListener(this),this);
        manager.registerEvents(dynamicLights, this);

        var command = new ForagerCommand(this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register("forager", "Opens and administers FORAGER.", List.of("fla"),
                new BasicCommand() {
                    @Override public void execute(CommandSourceStack source, String[] args) {
                        command.onCommand(source.getSender(), null, "forager", args);
                    }
                    @Override public Collection<String> suggest(CommandSourceStack source, String[] args) {
                        return command.onTabComplete(source.getSender(), null, "forager", args);
                    }
                }));
        new RecipeService(this, items).register();

        getServer().getScheduler().runTaskLater(this, wagons::restore, 1L);
        getServer().getScheduler().runTaskLater(this, placedVisuals::restoreLoaded, 2L);
        getServer().getScheduler().runTaskTimer(this, mana::tick, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, wagons::tick, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, npcs::tick, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, finale::tick, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, finale::tickVisuals, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, equipment::tick, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, passiveSkills::tick, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, wagons::save, 100L, 100L);
        getServer().getScheduler().runTaskTimer(this, campaign::tick, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, weeklyEvents::tick, 1200L,1200L);
        getServer().getScheduler().runTaskTimer(this, dynamicLights::tick, 5L, 5L);
        // Bukkit objects and the profile cache are owned by the main server thread.
        // Saving synchronously once per minute avoids racing player mutations against YAML serialization.
        getServer().getScheduler().runTaskTimer(this, profiles::saveAll, 1200L, 1200L);
        getServer().getScheduler().runTaskTimer(this, () -> { for (var player : getServer().getOnlinePlayers()) { transactions.recover(player); deliveries.claim(player); } },100L,100L);
        getLogger().info("FORAGER Paper " + getPluginMeta().getVersion() + " enabled. No Fabric server runtime is required.");
        if (!DeploymentDiagnostics.packConfigured(this)) getLogger().severe("FORAGER resource pack URL or SHA-1 is missing or invalid. Automatic delivery is unavailable; manually installed packs can still render. Run /forager doctor.");
        getServer().getScheduler().runTaskLater(this, () -> {
            for (String id : new String[]{"aurelian_sunroad_shrine", "aurelian_fallen_watchpost", "aurelian_burial_vault", "grand_arcanum_deepvault"}) {
                if (Registry.STRUCTURE.get(new NamespacedKey("forager", id)) == null)
                    getLogger().severe("Missing FORAGER structure " + id + ". Check the bundled datapack bootstrap and restart. Run /forager doctor.");
            }
        }, 1L);
    }

    @Override
    public void onDisable() {
        if(npcs!=null)npcs.close();
        if (openProgression != null) openProgression.save();
        if (profiles != null) profiles.saveAll();
        if (wagons != null) { wagons.save(); wagons.removeVisuals(); }
        if (finale != null) finale.save();
        if (campaign != null) campaign.save();
        if (community != null) community.save();
        if (weeklyEvents != null) weeklyEvents.save();
        if (objects != null) objects.save();
        if (mana != null) mana.close();
        if (magic != null) magic.close();
        if (messenger != null) messenger.recoverAll();
        if (soulbound != null) soulbound.recoverAll();
        if (dynamicLights != null) dynamicLights.close();
    }

    public DeliveryService deliveries() { return deliveries; }
    public WeeklyEventService weeklyEvents() { return weeklyEvents; }
    public Keys keys() { return keys; }
    public ReleaseInfo release() { return release; }
    public ProfileRepository profiles() { return profiles; }
    public ForagerItems items() { return items; }
    public ManaService mana() { return mana; }
    public MagicService magic() { return magic; }
    public ProgressionService progression() { return progression; }
    public EquipmentService equipment() { return equipment; }
    public CampaignService campaign() { return campaign; }
    public CommunityService community() { return community; }
    public PlacedObjectService objects() { return objects; }
    public MenuService menus() { return menus; }
    public WagonService wagons() { return wagons; }
    public FinaleService finale() { return finale; }
    public NpcService npcs() { return npcs; }
    public DynamicLightService dynamicLights() { return dynamicLights; }
    public OreTracker oreTracker() { return oreTracker; }
    public PlacedVisualService placedVisuals() { return placedVisuals; }
    public ProtectionService protection() { return protection; }
    public ChunkBlockMarker evertorchTorches() { return evertorchTorches; }
}
