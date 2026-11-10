import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.community.CommunityService;
import com.skyborn.forager.paper.ui.ForagerMenu;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import net.minecraft.network.Connection;
import net.minecraft.network.HashedStack;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootContext;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Server integration lab for Paper 26.2 build 133. No remote accounts or production saves. */
public class LabProbe extends JavaPlugin {
    record Result(String status, String test, String detail) {}
    record Step(String name, Runnable action) {}
    record Session(ServerPlayer handle, LocalTransport transport) {
        Player player() { return handle.getBukkitEntity(); }
        void ack() {
            if (transport.position != null) {
                int id = transport.position.id(); transport.position = null;
                handle.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id));
            }
        }
    }
    static final class LocalTransport extends Connection {
        ClientboundPlayerPositionPacket position;
        ClientboundResourcePackPushPacket pack;
        LocalTransport() {
            super(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(); address = new InetSocketAddress("127.0.0.1",0);
        }
        @Override public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> info, T listener) {}
        @Override public void send(Packet<?> packet, ChannelFutureListener cb, boolean flush) {
            capture(packet);
        }
        void capture(Packet<?> packet) {
            if (packet instanceof ClientboundPlayerPositionPacket p) position = p;
            if (packet instanceof ClientboundResourcePackPushPacket p) pack = p;
            if (packet instanceof ClientboundBundlePacket b) b.subPackets().forEach(this::capture);
        }
    }
    static final String HASH="9e1c5807abb1de9d3612104360a952724f55c81a";
    static final String PACK_URL="https://example.invalid/forager-lab-pack.zip";
    final List<Result> results = new ArrayList<>();
    final Queue<Step> steps = new ArrayDeque<>();
    final Session[] sessions = new Session[6];
    ForagerPaperPlugin f;
    World world;
    Location center;
    final Map<String,Location> stations=new HashMap<>();
    final Map<String,Villager> npcs=new HashMap<>();
    final List<Location> beacons=new ArrayList<>();
    int sparkTargetsHit;
    boolean rustedChain;
    org.bukkit.scheduler.BukkitTask runner;

    @Override public void onEnable() {
        f=(ForagerPaperPlugin)Bukkit.getPluginManager().getPlugin("ForagerLostAges");
        String phase=System.getProperty("forager.lab.phase","");
        if (!Set.of("main","restart","play").contains(phase) || !Files.isRegularFile(Path.of("forager-lab-world.marker"))) {
            getLogger().warning("Disabled: this probe only runs in a marked disposable lab directory.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        if (phase.equals("play")) {
            Bukkit.getScheduler().runTaskLater(this,()->{
                if (getDataFolder().toPath().resolve("arena-built").toFile().isFile()) {
                    getLogger().info("FORAGER LAB: saved practice site ready near X=8 Y=160 Z=8.");
                    return;
                }
                try {
                    setup();
                    if ("showcase".equals(System.getProperty("forager.lab.scenario"))) {
                        for (String flag : List.of("mine_opened","ancient_breach","orin_arrives","forge_restored","magic_awakened","frontier_expeditions")) f.campaign().advance(flag);
                    }
                    Files.createDirectories(getDataFolder().toPath());
                    Files.writeString(getDataFolder().toPath().resolve("arena-built"),"built\n");
                    getLogger().info("FORAGER LAB: practice site ready near X=8 Y=160 Z=8.");
                } catch(Exception e){getLogger().log(java.util.logging.Level.SEVERE,"Lab world setup failed",e);}
            },5);
            return;
        }
        if (phase.equals("restart")) restartSteps(); else mainSteps();
        runner=Bukkit.getScheduler().runTaskTimer(this,()->{
            Step step=steps.poll();
            if(step==null){finish(phase);return;}
            try { step.action.run(); }
            catch(Throwable t){ record("FAIL",step.name,t.getClass().getSimpleName()+": "+t.getMessage()); }
        },10,3);
    }

    void setup(){
        world=Bukkit.getWorlds().getFirst(); center=new Location(world,8.5,160,8.5,0,0);
        for(int x=-21;x<=21;x++)for(int z=-21;z<=21;z++)center.clone().add(x,-1,z).getBlock().setType(Material.STONE_BRICKS,false);
        world.setGameRule(GameRules.RESPAWN_RADIUS,0);
        world.setSpawnLocation(center.clone().add(0,0,-18));
        f.campaign().setMine(center.clone().add(0,0,-15));
        String[] names={"mine_foreman","orin","blacksmith","arcanist","spellweaver","stable_keeper"};
        for(int i=0;i<names.length;i++)npcs.put(names[i],f.npcs().spawn(center.clone().add(i*3-8,0,-9),names[i]));
        station("arcane_workbench",-7,-5); station("equipment_forge",-3,-5); station("excavation_ledger",1,-5); station("breach_plinth",5,-5); station("forge_doors",0,15);
        Location door=stations.get("forge_doors");
        for(int x=-2;x<=1;x++)for(int y=0;y<6;y++)door.clone().add(x,y,0).getBlock().setType(Material.BARRIER,false);
        f.finale().setArena(center);
        for(int i=0;i<6;i++){
            double angle=Math.PI*i/3; Location b=center.clone().add(Math.round(11*Math.cos(angle)),0,Math.round(11*Math.sin(angle))).getBlock().getLocation();
            b.getBlock().setType(Material.BEACON); f.objects().put(b,"sigil_beacon"); f.placedVisuals().ensure(b,"sigil_beacon"); beacons.add(b);
        }
    }
    void station(String id,int x,int z){
        Location at=center.clone().add(x,0,z).getBlock().getLocation(); at.getBlock().setType(f.objects().blockMaterial(id)); f.objects().put(at,id);f.placedVisuals().ensure(at,id);stations.put(id,at);
    }
    Session login(int n){
        var srv=((CraftServer)Bukkit.getServer()).getServer();
        var profile=new GameProfile(UUID.nameUUIDFromBytes(("forager-lab-explorer-"+n).getBytes(StandardCharsets.UTF_8)),"LabExplorer"+(n+1));
        var cookie=CommonListenerCookie.createInitial(profile,false);
        var handle=new ServerPlayer(srv,srv.overworld(),profile,cookie.clientInformation());
        var transport=new LocalTransport(); srv.getPlayerList().placeNewPlayer(transport,handle,cookie);
        Session s=new Session(handle,transport);sessions[n]=s;
        move(s,center.clone().add(n-2,0,-15));
        handle.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return s;
    }
    void logout(int n){
        var s=sessions[n]; if(s==null)return;
        s.player().closeInventory(); ((CraftServer)Bukkit.getServer()).getServer().getPlayerList().remove(s.handle);
        s.transport.channel.close();sessions[n]=null;
    }
    Player p(int n){return sessions[n].player();}
    void move(Session s, Location loc){s.player().teleport(loc);s.ack();}
    void actor(int i,String npc){
        Player p=p(i);var entity=npcs.get(npc);move(sessions[i],entity.getLocation().clone().add(0,0,2));
        Bukkit.getPluginManager().callEvent(new PlayerInteractEntityEvent(p,entity,EquipmentSlot.HAND));
    }
    void stationClick(int i,String station){
        var at=stations.get(station);move(sessions[i],at.clone().add(0,0,2));
        var p=p(i);Bukkit.getPluginManager().callEvent(new PlayerInteractEvent(p,Action.RIGHT_CLICK_BLOCK,p.getInventory().getItemInMainHand(),at.getBlock(),BlockFace.NORTH,EquipmentSlot.HAND));
    }
    void click(int i,int slot){
        Session s=sessions[i]; s.ack(); var menu=s.handle.containerMenu;
        s.handle.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId,menu.getStateId(),(short)slot,(byte)0,ContainerInput.PICKUP,Int2ObjectMaps.emptyMap(),HashedStack.EMPTY));
    }
    void selectAction(int i,String action){
        var inv=p(i).getOpenInventory().getTopInventory();
        if(!(inv.getHolder() instanceof ForagerMenu menu))throw new IllegalStateException("Expected Forager menu");
        for(int slot=0;slot<inv.getSize();slot++)if(action.equals(menu.action(slot))){click(i,slot);return;}
        throw new IllegalStateException("Menu action missing: "+action);
    }
    void add(String name,Runnable run){steps.add(new Step(name,run));}
    void record(String status,String name,String detail){results.add(new Result(status,name,detail));getLogger().info("LAB "+status+" | "+name+" | "+detail);}
    void check(String name,boolean pass,String detail){record(pass?"PASS":"FAIL",name,detail);}
    void assertThat(boolean b,String message){if(!b)throw new IllegalStateException(message);}
    void mainSteps(){
        add("Runtime asset registries",()->{
            var ids=f.items().knownIds();var bad=new ArrayList<String>();
            for(String id:ids){
                var item=f.items().create(id);
                if(!f.items().is(item,id) || (f.items().hasModel(id) && !new NamespacedKey("forager",id).equals(item.getItemMeta().getItemModel())))bad.add(id);
            }
            check("Custom items instantiate and retain their IDs",ids.size()>=132 && bad.isEmpty(),ids.size()+" items instantiated; mismatches: "+bad);
            String[] tables={"archaeology/aurelian_ruins","chests/aurelian_burial_vault","chests/aurelian_shrine","chests/aurelian_vault_antechamber","chests/aurelian_watchpost","chests/deepvault_conduit","chests/deepvault_crossroads","chests/deepvault_gallery","chests/deepvault_reliquary","chests/deepvault_ritual_hall","chests/deepvault_study","chests/deepvault_supply"};
            var missing=new ArrayList<String>();
            for(String t:tables)if(Bukkit.getLootTable(new NamespacedKey("forager",t))==null)missing.add(t);
            check("Datapack loot tables loaded",missing.isEmpty(),tables.length+" tables; missing: "+missing);
            String[] blocks={"minecraft:air","minecraft:chest","minecraft:chiseled_sandstone","minecraft:crying_obsidian","minecraft:cut_sandstone","minecraft:dead_bush","minecraft:end_stone_bricks","minecraft:exposed_cut_copper","minecraft:gold_block","minecraft:jigsaw","minecraft:ladder","minecraft:lantern","minecraft:lightning_rod","minecraft:ochre_froglight","minecraft:oxidized_cut_copper","minecraft:pearlescent_froglight","minecraft:polished_deepslate","minecraft:reinforced_deepslate","minecraft:sandstone","minecraft:smooth_sandstone","minecraft:smooth_sandstone_stairs","minecraft:spawner","minecraft:tuff_bricks","minecraft:weathered_copper_grate","minecraft:weathered_cut_copper","minecraft:yellow_concrete"};
            var unknown=new ArrayList<String>();
            for(String b:blocks){var material=Material.matchMaterial(b);if(material==null || !material.isBlock())unknown.add(b);}
            check("Structure block palettes resolve on Paper",unknown.isEmpty(),blocks.length+" block IDs; unknown: "+unknown);
        });
        add("Create practice area",()->{setup();record("PASS","Practice area","Six NPCs, five stations, mine marker and six Beacons");});
        add("Six synthetic players join",()->{
            f.getConfig().set("resource-pack.url",PACK_URL);f.getConfig().set("resource-pack.sha1",HASH);
            login(0); login(1); f.campaign().tick();
            check("Mine stays locked for two visitors",!f.campaign().has("mine_opened") && f.campaign().count("mine_visit")==2,"Two distinct visitors did not unlock the mine");
            for(int i=2;i<6;i++) login(i);
            check("Player joins",Bukkit.getOnlinePlayers().size()==6 && Arrays.stream(sessions).noneMatch(s->s.player().isOp()),"Six non-operator server sessions");
            long requests=Arrays.stream(sessions).filter(s->s.transport.pack!=null && HASH.equals(s.transport.pack.hash()) && PACK_URL.equals(s.transport.pack.url())).count();
            check("Resource pack packet",requests==sessions.length,requests+"/6 sessions received the expected URL and SHA-1; no client download or rendering");
        });
        add("Mine and Foreman",()->{
            f.campaign().tick();check("Mine visit gate",f.campaign().has("mine_opened"),"Distinct visitors counted: "+f.campaign().count("mine_visit"));
            for(int i=0;i<3;i++){actor(i,"mine_foreman");move(sessions[i],f.campaign().mine());}
            f.campaign().tick();check("Relic return gate",f.campaign().has("ancient_breach") && f.items().count(p(0).getInventory(),"relic_shard")==12,"Foreman delivery and mine relic return");
        });
        add("Orin shop clicks",()->{for(int i=0;i<2;i++){actor(i,"orin");selectAction(i,"forager:orin/honed_edge");}});
        add("Check trade and craft wand",()->{
            check("Orin trade",f.campaign().has("orin_arrives") && f.items().count(p(0).getInventory(),"honed_runic_edge")==1 && f.items().count(p(0).getInventory(),"relic_shard")==7,"Purchased via inventory click; relic balance 12 to 7");
            ItemStack[] matrix=new ItemStack[9];matrix[1]=f.items().create("flame_shard");matrix[3]=new ItemStack(Material.STICK);
            var recipe=Bukkit.getCraftingRecipe(matrix,world);
            assertThat(recipe!=null && f.items().is(recipe.getResult(),"flame_wand"),"Flame Wand recipe did not match");
            record("PASS","Flame Wand recipe","Paper matched the real two-ingredient recipe");
            for(int i=0;i<2;i++){p(i).closeInventory();p(i).getInventory().setItemInMainHand(recipe.getResult());stationClick(i,"equipment_forge");click(i,12);}
        });
        add("Forge and initiate skill",()->{
            check("Forge upgrade",f.campaign().has("forge_restored") && f.equipment().statRank(p(0).getInventory().getItemInMainHand(),"spell_power")==1,"Two forge menu purchases advanced the chapter");
            for(int i=0;i<2;i++){
                p(i).closeInventory();actor(i,"arcanist");
                if(!visibleAction(i,"forager:arcanum/wand_initiate"))selectAction(i,"next");
            }
        });
        add("Unlock Wand Initiate",()->{for(int i=0;i<2;i++)selectAction(i,"forager:arcanum/wand_initiate");});
        add("Learn Ember Spark",()->{
            check("Arcanist and skill menu",f.profiles().get(p(0).getUniqueId()).skills().contains("forager:arcanum/wand_initiate"),"Purchased Wand Initiate through the skill menu");
            for(int i=0;i<2;i++){
                p(i).closeInventory();actor(i,"spellweaver");
                var held=p(i).getInventory().getItemInMainHand().clone();
                int scroll=-1;for(int j=0;j<36;j++)if(f.items().is(p(i).getInventory().getItem(j),"scroll_ember_spark")){scroll=j;break;}
                assertThat(scroll>=0,"Spellweaver did not deliver scroll");
                p(i).getInventory().setItemInMainHand(p(i).getInventory().getItem(scroll));
                p(i).getInventory().setItem(scroll,held);
                stationClick(i,"arcane_workbench");
                p(i).getInventory().setItemInMainHand(p(i).getInventory().getItem(scroll));p(i).getInventory().setItem(scroll,null);
                stationClick(i,"arcane_workbench");selectAction(i,"ember_spark");
            }
        });
        add("Cast at real mobs",()->{
            for(int i=0;i<sessions.length;i++)move(sessions[i],center.clone().add(i-3,0,-16));
            for(int i=0;i<2;i++){
                p(i).closeInventory();
                Location loc=center.clone().add(i*30-15,0,8);
                var target=world.spawn(loc.clone().add(0,0,4),Zombie.class,z->{z.setAI(false);z.setAdult();z.setSilent(true);});
                loc.setDirection(target.getLocation().add(0,1,0).toVector().subtract(loc.toVector().add(new org.bukkit.util.Vector(0,1.62,0))));
                move(sessions[i],loc);
                double before=target.getHealth();
                sessions[i].handle.connection.handleUseItem(new ServerboundUseItemPacket(InteractionHand.MAIN_HAND,i+1,loc.getYaw(),loc.getPitch()));
                if(target.getHealth()<before)sparkTargetsHit++;
                target.remove();
            }
            check("Scroll to spell damage",sparkTargetsHit==2 && f.campaign().has("magic_awakened"),"Targets damaged: "+sparkTargetsHit+"/2; actual server use-item handler");
        });
        add("Discover generated ruin",()->{
            assertThat(f.campaign().has("magic_awakened"),"Magic gate not reached");
            var shrine=Registry.STRUCTURE.get(NamespacedKey.fromString("forager:aurelian_sunroad_shrine"));
            var found=world.locateNearestStructure(center,shrine,192,false);assertThat(found!=null,"No shrine found");
            var start=found.getLocation();int x=start.getBlockX()>>4,z=start.getBlockZ()>>4;world.getChunkAt(x,z);
            var gen=world.getStructures(x,z,shrine).iterator().next();var box=gen.getBoundingBox();
            Location to=new Location(world,box.getCenterX(),box.getMinY()+1,box.getCenterZ());
            world.getChunkAt(to);for(int i=0;i<3;i++){move(sessions[i],to);Bukkit.getPluginManager().callEvent(new PlayerMoveEvent(p(i),to.clone().add(-1,0,0),to));}
            check("Ruin progression",f.campaign().has("frontier_expeditions"),"Three discoverers at generated shrine "+start.getBlockX()+","+start.getBlockZ());
        });
        add("Ledger four stages",this::ledger);
        add("Wagon shared cargo",this::wagon);
        add("Check six NPC display heights",this::checkNpcs);
        add("Harness and board wagon",this::harnessWagon);
        add("Drive and dismount wagon",this::driveWagon);
        add("Finale deposits and default health",this::finaleStart);
        add("Finale shield, victory and rewards",this::finaleWin);
        add("Queue restart fixtures",()->{
            f.deliveries().enqueue("lab-restart-delivery",p(0).getUniqueId(),f.items().create("relic_shard",5));
            f.wagons().save();
        });
    }
    boolean visibleAction(int i,String id){
        var inv=p(i).getOpenInventory().getTopInventory();
        if(!(inv.getHolder() instanceof ForagerMenu holder))return false;
        for(int j=0;j<inv.getSize();j++)if(id.equals(holder.action(j)))return true;return false;
    }
    void supply(Player player,String id,int amount){
        int rem=amount;
        while(rem>0){int n=Math.min(64,rem);ItemStack stack=id.startsWith("forager:")?f.items().create(id.substring(8),n):new ItemStack(Objects.requireNonNull(Material.matchMaterial(id)),n);
            assertThat(player.getInventory().addItem(stack).isEmpty(),"Fixture inventory overflow: "+id);rem-=n;}
    }
    @SuppressWarnings("unchecked") void ledger(){
        assertThat(f.campaign().has("frontier_expeditions"),"Frontier was not opened by the tested gameplay");
        for(int i=0;i<3;i++)p(i).getInventory().clear();
        for(int stage=0;stage<4;stage++){
            CommunityService.Stage now=f.community().current();assertThat(now!=null,"Ledger prematurely complete");
            assertThat(!now.requirements().containsKey("minecraft:chain"),"Stale chain item in Supports");
            boolean okay=true;boolean first=true;
            for(var req:now.requirements().entrySet()){
                int amount=req.getValue();
                if(first){for(int i=1;i<=2;i++){supply(p(i),req.getKey(),1);okay &= f.community().contribute(p(i),req.getKey(),1);amount--;}first=false;}
                supply(p(0),req.getKey(),amount);okay &= f.community().contribute(p(0),req.getKey(),amount);
            }
            check("Ledger "+now.id(),okay && f.community().current()!=now,"All materials submitted by three distinct players");
        }
        check("Open Sealed Depths",f.campaign().has("sealed_depths"),"All four live project definitions completed");
    }
    void wagon(){
        Location place=center.clone().add(12,0,-11);
        for(int i=0;i<2;i++){p(i).closeInventory();move(sessions[i],place.clone().add(0,0,2));}
        f.wagons().spawn(place,p(0));f.wagons().openPage(p(0),1);f.wagons().openPage(p(1),1);
        var a=p(0).getOpenInventory().getTopInventory();var b=p(1).getOpenInventory().getTopInventory();
        a.setItem(0,new ItemStack(Material.DIAMOND,7));a.setItem(1,new ItemStack(Material.EMERALD,9));
        check("Wagon shared view",b.getItem(0)!=null && b.getItem(0).getAmount()==7,"Two concurrent views reflect the same cargo");
        click(0,0);click(1,0);
        check("Wagon double withdrawal",p(0).getItemOnCursor().getAmount()==7 && p(1).getItemOnCursor().isEmpty() && (b.getItem(0)==null || b.getItem(0).isEmpty()),"Same-slot click yielded only one stack");
        p(0).closeInventory();p(1).closeInventory();f.wagons().openPage(p(0),2);p(0).getOpenInventory().getTopInventory().setItem(4,new ItemStack(Material.GOLD_INGOT,11));p(0).closeInventory();f.wagons().save();
    }
    void checkNpcs(){
        var displays=world.getEntitiesByClass(ItemDisplay.class).stream().filter(e->{
            String mark=e.getPersistentDataContainer().get(f.keys().npcType,PersistentDataType.STRING);
            return mark!=null && mark.startsWith("visual:");
        }).toList();
        boolean aligned=displays.size()==6;
        for(var d:displays){
            if(!(d.getVehicle() instanceof Villager v)){aligned=false;continue;}
            double foot=d.getLocation().getY()-v.getLocation().getY()+d.getTransformation().getTranslation().y-.5;
            if(Math.abs(foot)>.10)aligned=false;
        }
        check("NPC foot alignment",aligned,"Six NPC displays at foot level");
    }
    void harnessWagon(){
        var cart=world.getEntitiesByClass(Minecart.class).stream().filter(e->e.getPersistentDataContainer().has(f.keys().wagon)).findFirst().orElseThrow();
        var hit=world.getEntitiesByClass(Interaction.class).stream().filter(e->e.getPersistentDataContainer().has(f.keys().wagon)).findFirst().orElseThrow();
        var horse=world.spawn(cart.getLocation().clone().add(0,0,2.4),Horse.class);horse.setAI(false);
        p(0).getInventory().setItemInMainHand(f.items().create("horse_harness"));
        Bukkit.getPluginManager().callEvent(new PlayerInteractEntityEvent(p(0),horse,EquipmentSlot.HAND));
        check("Wagon hitbox and harness",Math.abs(hit.getInteractionHeight()-1.8)<0.001 && horse.getUniqueId().toString().equals(cart.getPersistentDataContainer().get(f.keys().wagonHorse,PersistentDataType.STRING)),"Raised click area and a horse linked by the owner");
        Bukkit.getPluginManager().callEvent(new PlayerInteractEntityEvent(p(0),hit,EquipmentSlot.HAND));
        click(0,10);
        Bukkit.getPluginManager().callEvent(new PlayerInteractEntityEvent(p(1),hit,EquipmentSlot.HAND));
        click(1,12);
    }
    void driveWagon(){
        var cart=world.getEntitiesByClass(Minecart.class).stream().filter(e->e.getPersistentDataContainer().has(f.keys().wagon)).findFirst().orElseThrow();
        check("Driver and rear passenger mount",p(0).getVehicle()==cart && p(1).getVehicle() instanceof ArmorStand,"Both controls mounted their respective player");
        Bukkit.getPluginManager().callEvent(new PlayerInputEvent(p(0),new Input(){
            public boolean isForward(){return true;}
            public boolean isBackward(){return false;}
            public boolean isLeft(){return false;}
            public boolean isRight(){return false;}
            public boolean isJump(){return false;}
            public boolean isSneak(){return false;}
            public boolean isSprint(){return false;}
        }));
        f.wagons().tick();
        check("Forward input drives the wagon",cart.getVelocity().lengthSquared()>.01,"Wagon responds with hitched horse");
        p(0).leaveVehicle();p(1).leaveVehicle();
    }
    void finaleStart(){
        assertThat(f.campaign().has("sealed_depths"),"Finale gate still locked");
        for(int i=0;i<6;i++){p(i).closeInventory();move(sessions[i],center.clone().add(i-3,0,1));}
        var table=Bukkit.getLootTable(NamespacedKey.fromString("forager:chests/deepvault_reliquary"));
        List<ItemStack> sigils=new ArrayList<>();
        for(int i=0;i<6;i++)for(var item:table.populateLoot(new Random(i+88),new LootContext.Builder(beacons.get(i)).build()))if(f.items().is(item,"deepvault_sigil"))sigils.add(f.items().normalizeLoot(item));
        assertThat(sigils.size()==6,"Six loot-table Sigils were not recognized");
        f.finale().deposit(p(0),beacons.get(0),sigils.get(0));var duplicate=f.items().create("deepvault_sigil");f.finale().deposit(p(0),beacons.get(1),duplicate);
        check("Duplicate Sigil donor",f.finale().deposits()==1 && duplicate.getAmount()==1,"Second deposit from one player refused without charge");
        for(int i=1;i<5;i++)f.finale().deposit(p(i),beacons.get(i),sigils.get(i));
        f.finale().deposit(p(5),beacons.get(5),sigils.get(5));
        check("Six-player finale starts",f.finale().deposits()==6 && f.finale().active() && f.finale().conduitsRemaining()==6,"Six real server player entities and six distinct deposits");
    }
    void finaleWin(){
        assertThat(f.finale().active(),"No Sentinel to fight");
        var sentinel=world.getEntitiesByClass(Ravager.class).stream().filter(e->"sentinel".equals(marker(e))).findFirst().orElseThrow();
        double health=sentinel.getHealth();sentinel.damage(9.0,p(0));check("Sentinel shield",sentinel.getHealth()==health,"Damage denied while conduits live");
        logout(5);
        for(var c:world.getEntitiesByClass(Shulker.class))if("conduit".equals(marker(c)))c.setHealth(0);
        check("Conduits defeated",f.finale().conduitsRemaining()==0,"Actual death events removed all six shield actors");
        sentinel.damage(2048,p(0));
        check("Sentinel victory and door",f.finale().victory() && f.campaign().has("complete") && stations.get("forge_doors").getBlock().getType()==Material.AIR,"Unshielded damage killed the boss and opened the registered gate");
        check("Online reward idempotence",f.items().count(p(0).getInventory(),"sentinel_shard")==1 && !f.finale().claimReward(p(0)),"One shard; a second claim was refused");
        record("PASS","Offline contributor disconnected before victory","Reward eligibility will be checked on restart");
    }
    String marker(Entity e){return e.getPersistentDataContainer().get(f.keys().finaleActor,PersistentDataType.STRING);}
    void restartSteps(){
        add("Restart campaign",()->{
            world=Bukkit.getWorlds().getFirst(); center=new Location(world,8.5,160,8.5);
            check("Campaign persistence",f.campaign().has("complete") && f.finale().victory() && f.finale().deposits()==6,"Victory, milestone and six deposits loaded from disk");
            login(5);check("Offline winner on join",f.items().count(p(5).getInventory(),"sentinel_shard")==1 && p(5).getInventory().containsAtLeast(new ItemStack(Material.DIAMOND),25) && !f.finale().claimReward(p(5)),"One shard and 25 diamonds; duplicate claim denied");
            login(0);check("Queued delivery on restart",f.items().count(p(0).getInventory(),"relic_shard")==5 && !f.deliveries().has("lab-restart-delivery"),"Five queued shards were claimed and removed from the ledger");
            var profile=f.profiles().get(p(0).getUniqueId());
            check("Skill and spell persistence",profile.magicAwakened() && profile.skills().contains("forager:arcanum/wand_initiate") && profile.spells().contains("ember_spark"),"Mana awakening, Wand Initiate and Ember Spark loaded from the player profile");
        });
        add("Restart wagon cargo",()->{
            move(sessions[0],center.clone().add(12,0,-9));f.wagons().openPage(p(0),1);
            var a=p(0).getOpenInventory().getTopInventory().getItem(1);
            f.wagons().openPage(p(0),2);var b=p(0).getOpenInventory().getTopInventory().getItem(4);
            check("Both wagon pages persisted",a!=null && a.getType()==Material.EMERALD && a.getAmount()==9 && b!=null && b.getType()==Material.GOLD_INGOT && b.getAmount()==11,"Page 1 emeralds and page 2 gold loaded from disk");
        });
    }
    void finish(String phase){
        runner.cancel();
        try {
            Files.createDirectories(getDataFolder().toPath());
            Files.writeString(getDataFolder().toPath().resolve(phase+"-results.json"),new GsonBuilder().setPrettyPrinting().create().toJson(results)+"\n");
        }catch(Exception e){getLogger().log(java.util.logging.Level.SEVERE,"Could not save results",e);}
        for(int i=0;i<6;i++)try{logout(i);}catch(Exception e){getLogger().warning("Session cleanup failed: "+e);}
        Bukkit.shutdown();
    }
}
