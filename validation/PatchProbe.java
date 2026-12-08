import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.world.StationCarrierPolicy;
import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;

public class PatchProbe extends JavaPlugin {
 ForagerPaperPlugin f;World w;Player player;ServerPlayer handle;Transport transport;
 final List<Map<String,Object>> results=new ArrayList<>();
 static class Transport extends Connection {
  ClientboundPlayerPositionPacket position;
  Transport(){super(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel();address=new InetSocketAddress("127.0.0.1",0);}
  public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> info,T listener){}
  public void send(Packet<?> packet,ChannelFutureListener cb,boolean flush){capture(packet);}
  void capture(Packet<?> packet){if(packet instanceof ClientboundPlayerPositionPacket p)position=p;if(packet instanceof ClientboundBundlePacket b)b.subPackets().forEach(this::capture);}
 }
 void check(String name,boolean ok){results.add(Map.of("test",name,"pass",ok));if(!ok)throw new AssertionError(name);}
 Location at(int x,int z){return new Location(w,x,160,z);}
 long visuals(Location l,String id){return w.getNearbyEntitiesByType(ItemDisplay.class,l.clone().add(.5,.5,.5),.7).stream().filter(d->("visual:"+id).equals(d.getPersistentDataContainer().get(f.keys().placedObject,PersistentDataType.STRING))).count();}
 PlayerInteractEvent click(Location l,Action action){
  var ev=new PlayerInteractEvent(player,action,player.getInventory().getItemInMainHand(),l.getBlock(),BlockFace.UP,EquipmentSlot.HAND);
  ev.setUseInteractedBlock(Event.Result.DEFAULT);ev.setUseItemInHand(Event.Result.DEFAULT);Bukkit.getPluginManager().callEvent(ev);return ev;
 }
 void login(){
  var srv=((CraftServer)Bukkit.getServer()).getServer();var profile=new GameProfile(UUID.fromString("71a0ecdb-8033-4a70-89d2-311f394d2240"),"StationTester");
  var cookie=CommonListenerCookie.createInitial(profile,false);handle=new ServerPlayer(srv,srv.overworld(),profile,cookie.clientInformation());
  transport=new Transport();srv.getPlayerList().placeNewPlayer(transport,handle,cookie);player=handle.getBukkitEntity();player.setOp(true);player.setGameMode(GameMode.SURVIVAL);
  player.teleport(at(8,8));if(transport.position!=null)handle.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(transport.position.id(),player.getX(),player.getY(),player.getZ(),player.getYaw(),player.getPitch()));
  handle.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
 }


 Minecart rootCart;Location start;int ticks;boolean failed;
 @Override public void onEnable(){Bukkit.getScheduler().runTaskLater(this,()->{try{setup();}catch(Throwable t){failed=true;t.printStackTrace();finish();}},35);}
 Villager npc,passenger;ArmorStand driver;
 void setup() throws Exception {
  f=(ForagerPaperPlugin)Bukkit.getPluginManager().getPlugin("ForagerLostAges");check("plugin enabled",f!=null&&f.isEnabled());w=Bukkit.getWorlds().getFirst();login();
  if(System.getProperty("patch.phase","main").equals("restart")) {
   rootCart=w.getEntitiesByClass(Minecart.class).stream().filter(e->e.getPersistentDataContainer().has(f.keys().wagon,PersistentDataType.STRING)).findFirst().orElseThrow();
   check("wagon position persisted",rootCart.getZ()>16);
   check("villager passenger restored",w.getEntitiesByClass(Villager.class).stream().anyMatch(v->v.isInsideVehicle()&&v.getVehicle().getPersistentDataContainer().has(f.keys().wagonSeat,PersistentDataType.STRING)));
   player.teleport(rootCart.getLocation());f.npcs().spawn(player.getLocation(),"mine_foreman");
   player.getInventory().clear();player.getInventory().addItem(new ItemStack(Material.COAL,32));
   check("merchant daily cap persists through restart",!f.openProgression().trade(player,"buy_coal"));
   var saved=com.google.gson.JsonParser.parseString(Files.readString(Path.of("alpha9-passenger.json"))).getAsJsonObject();
   Entity survivor=Bukkit.getEntity(UUID.fromString(saved.get("villager").getAsString()));
   check("unloaded villager survives server restart",survivor instanceof Villager&&survivor.isInsideVehicle());
   player.teleport(survivor.getLocation());f.wagons().openPage(player,1);check("unloaded cargo survives restart",player.getOpenInventory().getTopInventory().getItem(0).getAmount()==7);player.closeInventory();
   finish();return;
  }
  for(Entity entity:new ArrayList<>(w.getEntities()))if(!(entity instanceof Player))entity.remove();
  check("alpha9 semantic release",new String(f.getResource("release.json").readAllBytes()).contains("alpha.9"));
  for(int x=-25;x<=25;x++)for(int z=-25;z<=40;z++){w.getBlockAt(x,159,z).setType(Material.STONE,false);for(int y=160;y<165;y++)w.getBlockAt(x,y,z).setType(Material.AIR,false);}
  for(int x=-10;x<=10;x++)for(int z=6;z<=12;z++)w.getBlockAt(x,160,z).setType(Material.STONE,false);
  npc=f.npcs().spawn(at(8,8),"mine_foreman");f.npcs().tick();check("NPC no elevated passenger display",npc.getPassengers().isEmpty());
  var visual=w.getNearbyEntitiesByType(ItemDisplay.class,npc.getLocation(),2).stream().filter(e->"visual:mine_foreman".equals(e.getPersistentDataContainer().get(f.keys().npcType,PersistentDataType.STRING))).findFirst().orElseThrow();
  check("NPC visual anchored at actor feet",visual.getLocation().distance(npc.getLocation())<.05);
  var scroll=f.items().create("scroll_fire_bolt");check("scroll mana and requirements visible",scroll.getItemMeta().lore().size()>=6);
  f.campaign().advance("magic_awakened");player.getInventory().setItemInMainHand(scroll);f.menus().openArcane(player);
  check("study menu opens with scroll instead of focus",player.getOpenInventory().getTopInventory().getItem(27)!=null);player.closeInventory();
  player.getInventory().clear();
  for(int i=0;i<18;i++)player.getInventory().setItem(i,f.items().create("scroll_ember_spark"));
  player.getInventory().setItem(18,f.items().create("scroll_frostbite"));f.menus().openArcane(player);
  check("duplicate scroll stacks do not hide another spell",actions().containsAll(Set.of("study:ember_spark","study:frostbite"))&&actions().size()==2);player.closeInventory();
  player.getInventory().clear();var ids=new ArrayList<>(com.skyborn.forager.paper.magic.SpellCatalog.all().keySet()).subList(0,36);
  for(int i=0;i<ids.size();i++)player.getInventory().setItem(i,f.items().create("scroll_"+ids.get(i)));
  f.menus().openArcane(player);Set<String> first=actions();check("study first page contains 18 unique spells",first.size()==18);
  f.menus().changeArcanePage(player,1);Set<String> second=actions();check("study second page contains other 18 spells",second.size()==18&&Collections.disjoint(first,second));
  first.addAll(second);check("all 36 owned spells reachable",first.size()==36);player.closeInventory();
  player.getInventory().clear();player.getInventory().addItem(new ItemStack(Material.EMERALD,3));
  f.openProgression().shop(player,"mine_foreman");check("native villager merchant interface",player.getOpenInventory().getTopInventory() instanceof MerchantInventory);
  var inventory=(MerchantInventory)player.getOpenInventory().getTopInventory();int idx=3;
  var view=(org.bukkit.inventory.view.MerchantView)player.getOpenInventory();((net.minecraft.world.inventory.MerchantMenu)handle.containerMenu).setSelectionHint(idx);
  // One emerald is escrowed in the native input, and must be returned then charged exactly once.
  player.getInventory().removeItem(new ItemStack(Material.EMERALD,1));inventory.setItem(0,new ItemStack(Material.EMERALD,1));
  check("native merchant resolves vanilla recipe output",inventory.getItem(2)!=null&&inventory.getItem(2).getType()==Material.TORCH);
  var event=new io.papermc.paper.event.player.PlayerPurchaseEvent(player,inventory.getMerchant(),inventory.getMerchant().getRecipe(idx),false,false);
  Bukkit.getPluginManager().callEvent(event);check("native payment intercepted for journaled purchase",event.isCancelled());
  Bukkit.getScheduler().runTaskLater(this,()->{try{afterTrade();}catch(Throwable t){failed=true;t.printStackTrace();finish();}},3);
 }
 void afterTrade() {
  check("merchant purchases one bundle",count(player,Material.TORCH)==16);
  check("escrow payment charged exactly once",count(player,Material.EMERALD)==2);
  player.closeInventory();
  for(int i=0;i<8;i++){player.getInventory().clear();player.getInventory().addItem(new ItemStack(Material.COAL,32));check("daily trade bundle "+i,f.openProgression().trade(player,"buy_coal"));}
  player.getInventory().clear();player.getInventory().addItem(new ItemStack(Material.COAL,32));
  check("ninth purchase hits daily limit",!f.openProgression().trade(player,"buy_coal"));
  check("locked tier cannot be purchased",!f.openProgression().trade(player,"flame_tier2"));
  player.teleport(at(0,0));UUID wagon=f.wagons().spawn(at(0,0),player);
  rootCart=w.getEntitiesByClass(Minecart.class).stream().filter(e->wagon.toString().equals(e.getPersistentDataContainer().get(f.keys().wagon,PersistentDataType.STRING))).findFirst().orElseThrow();
  Horse horse=w.spawn(at(0,3),Horse.class);rootCart.getPersistentDataContainer().set(f.keys().wagonHorse,PersistentDataType.STRING,horse.getUniqueId().toString());
  passenger=w.spawn(at(1,1),Villager.class);passenger.setAdult();
  int loaded=f.wagons().loadNearby(player);getLogger().info("BOARD_DEBUG loaded="+loaded+" vehicle="+passenger.getVehicle()+" player="+player.getLocation()+" root="+rootCart.getLocation()+" adult="+passenger.isAdult());check("villager boards rear seat",loaded>=1&&passenger.isInsideVehicle());
  check("already seated villager is not boarded again",f.wagons().loadNearby(player)==0);
  driver=w.getEntitiesByClass(ArmorStand.class).stream().filter(e->(wagon+":0").equals(e.getPersistentDataContainer().get(f.keys().wagonSeat,PersistentDataType.STRING))).findFirst().orElseThrow();
  check("driver uses dedicated seat",driver.addPassenger(player)&&rootCart.getPassengers().isEmpty());
  start=rootCart.getLocation().clone();f.wagons().onInput(new PlayerInputEvent(player,input(true,false,false,false)));
  Bukkit.getScheduler().runTaskTimer(this,()->{try{sample();}catch(Throwable t){failed=true;t.printStackTrace();finish();}},1,1);
 }
 List<ServerPlayer> extras=new ArrayList<>();
 Player other(UUID id,String name){var srv=((CraftServer)Bukkit.getServer()).getServer();var gp=new GameProfile(id,name);var cookie=CommonListenerCookie.createInitial(gp,false);var h=new ServerPlayer(srv,srv.overworld(),gp,cookie.clientInformation());var c=new Transport();srv.getPlayerList().placeNewPlayer(c,h,cookie);var p=h.getBukkitEntity();p.setGameMode(GameMode.SURVIVAL);p.teleport(at(8,8));if(c.position!=null)h.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(c.position.id(),p.getX(),p.getY(),p.getZ(),p.getYaw(),p.getPitch()));h.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());extras.add(h);return p;}
 int count(Player p,Material m){return Arrays.stream(p.getInventory().getStorageContents()).filter(s->s!=null&&s.getType()==m).mapToInt(ItemStack::getAmount).sum();}
 void supply(Player p,String id,int amount){p.getInventory().clear();while(amount>0){int n=Math.min(64,amount);p.getInventory().addItem(id.startsWith("forager:")?f.items().create(id,n):!id.contains(":")?f.items().create(id,n):new ItemStack(Material.matchMaterial(id),n));amount-=n;}}
 org.bukkit.Input input(boolean forward,boolean back,boolean left,boolean right){return new org.bukkit.Input(){public boolean isForward(){return forward;}public boolean isBackward(){return back;}public boolean isLeft(){return left;}public boolean isRight(){return right;}public boolean isJump(){return false;}public boolean isSneak(){return false;}public boolean isSprint(){return false;}};}
 boolean climbed;
 void sample()throws Exception {
  ticks++;if(ticks%10==0)getLogger().info("WAGON_SAMPLE "+ticks+" root="+rootCart.getLocation()+" driver="+driver.getPassengers().size());if(rootCart.getY()>160.8)climbed=true;
  if(ticks==90){
   check("wagon travels over step",rootCart.getZ()>16);
   check("wagon climbed single block",climbed);
   check("wagon descended single block",rootCart.getY()<160.1);
   check("driver remains on raised seat",driver.getPassengers().contains(player)&&driver.getY()>rootCart.getY()+.4);
   check("villager remains aboard while moving",passenger.isInsideVehicle());
   f.wagons().onInput(new PlayerInputEvent(player,input(false,false,false,false)));
   check("passengers unload safely",f.wagons().unloadNearby(player)>=1&&!passenger.isInsideVehicle());
   check("isolated boss can start",f.finale().startTest(player));f.finale().tickVisuals();
   var actor=w.getEntitiesByClass(Ravager.class).stream().filter(e->"sentinel".equals(e.getPersistentDataContainer().get(f.keys().finaleActor,PersistentDataType.STRING))).findFirst().orElseThrow();
   var boss=w.getEntitiesByClass(ItemDisplay.class).stream().filter(e->("visual:"+actor.getUniqueId()).equals(e.getPersistentDataContainer().get(f.keys().finaleActor,PersistentDataType.STRING))).findFirst().orElseThrow();
   check("boss visual follows actor feet",boss.getLocation().distance(actor.getLocation())<.05&&actor.getPassengers().isEmpty());
   check("boss collision body scaled",actor.getAttribute(org.bukkit.attribute.Attribute.SCALE).getValue()>1.4);
   f.finale().stopTest();
   check("villager can reboard for restart test",f.wagons().loadNearby(player)>0);f.wagons().save();regression();
  }
 }

 Set<String> actions(){var inv=player.getOpenInventory().getTopInventory();var h=(com.skyborn.forager.paper.ui.ForagerMenu)inv.getHolder();Set<String> out=new HashSet<>();for(int i=0;i<inv.getSize();i++)if(h.action(i)!=null&&h.action(i).startsWith("study:"))out.add(h.action(i));return out;}
 void regression() throws Exception {
  driver.remove();f.wagons().tick();
  String wid=rootCart.getPersistentDataContainer().get(f.keys().wagon,PersistentDataType.STRING);
  check("missing driver seat recreated",w.getEntitiesByClass(ArmorStand.class).stream().anyMatch(e->(wid+":0").equals(e.getPersistentDataContainer().get(f.keys().wagonSeat,PersistentDataType.STRING))));
  check("all wagon seats persistent",w.getEntitiesByClass(ArmorStand.class).stream().filter(e->e.getPersistentDataContainer().has(f.keys().wagonSeat,PersistentDataType.STRING)).allMatch(Entity::isPersistent));
  var display=w.getEntitiesByClass(ItemDisplay.class).stream().filter(e->wid.equals(e.getPersistentDataContainer().get(f.keys().wagon,PersistentDataType.STRING))).findFirst().orElseThrow();
  display.remove();f.wagons().tick();check("missing wagon display recreated",w.getEntitiesByClass(ItemDisplay.class).stream().anyMatch(e->wid.equals(e.getPersistentDataContainer().get(f.keys().wagon,PersistentDataType.STRING))));
  Horse attached=(Horse)Bukkit.getEntity(UUID.fromString(rootCart.getPersistentDataContainer().get(f.keys().wagonHorse,PersistentDataType.STRING)));
  check("hitched horse refuses direct riding",!attached.addPassenger(player));
  Player guest=other(UUID.fromString("11824bbd-0c13-4e90-8d9b-67afe141f895"),"WagonGuest");guest.teleport(rootCart.getLocation());
  f.wagons().onInteract(new PlayerInteractEntityEvent(guest,rootCart,EquipmentSlot.HAND));controlClick(guest,25);
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   check("nonowner cannot unhitch horse",rootCart.getPersistentDataContainer().has(f.keys().wagonHorse,PersistentDataType.STRING));guest.closeInventory();
   player.teleport(rootCart.getLocation());f.wagons().onInteract(new PlayerInteractEntityEvent(player,rootCart,EquipmentSlot.HAND));
   check("unhitch button visible",player.getOpenInventory().getTopInventory().getItem(25)!=null);controlClick(player,25);
   Bukkit.getScheduler().runTaskLater(this,()->{try{
    check("owner unhitch button removes link",!rootCart.getPersistentDataContainer().has(f.keys().wagonHorse,PersistentDataType.STRING));player.closeInventory();
    check("unhitched horse can be ridden",attached.addPassenger(player));player.leaveVehicle();chunkRegression();
   }catch(Throwable t){failed=true;t.printStackTrace();finish();}},3);
  }catch(Throwable t){failed=true;t.printStackTrace();finish();}},3);
 }
 void controlClick(Player p,int slot){Bukkit.getPluginManager().callEvent(new org.bukkit.event.inventory.InventoryClickEvent(p.getOpenInventory(),org.bukkit.event.inventory.InventoryType.SlotType.CONTAINER,slot,org.bukkit.event.inventory.ClickType.LEFT,org.bukkit.event.inventory.InventoryAction.PICKUP_ALL));}
 void chunkRegression() throws Exception {
  Location far=at(1028,1028);player.teleport(far);
  for(int x=1024;x<1040;x++)for(int z=1024;z<1040;z++){w.getBlockAt(x,159,z).setType(Material.STONE,false);for(int y=160;y<165;y++)w.getBlockAt(x,y,z).setType(Material.AIR,false);}
  UUID wagon=f.wagons().spawn(far,player);Villager v=w.spawn(far.clone().add(0,0,1),Villager.class);v.setAdult();v.setAI(false);v.setInvulnerable(true);UUID vid=v.getUniqueId();
  check("unload fixture villager boards",f.wagons().loadNearby(player)==1);
  f.wagons().openPage(player,1);player.getOpenInventory().getTopInventory().setItem(0,new ItemStack(Material.DIAMOND,7));player.closeInventory();
  player.teleport(at(8,8));
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   check("wagon area actually unloads",!w.isChunkLoaded(64,64));f.wagons().save();
   var yaml=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File(f.getDataFolder(),"wagons.yml"));
   check("saving unloaded wagon retains passenger record",yaml.getStringList("wagons."+wagon+".passengers").stream().anyMatch(e->e.endsWith(vid.toString())));
   player.teleport(far);
   Bukkit.getScheduler().runTaskLater(this,()->{try{
    f.wagons().tick();Entity loaded=Bukkit.getEntity(vid);
    check("villager survives chunk reload",loaded instanceof Villager&&loaded.isValid());
    check("villager stays seated after chunk reload",loaded.isInsideVehicle());
    check("eight seats survive chunk reload",w.getEntitiesByClass(ArmorStand.class).stream().filter(e->e.getPersistentDataContainer().getOrDefault(f.keys().wagonSeat,PersistentDataType.STRING,"").startsWith(wagon+":" )).count()==8);
    f.wagons().openPage(player,1);check("cargo survives chunk reload",player.getOpenInventory().getTopInventory().getItem(0).getAmount()==7);player.closeInventory();
    f.wagons().save();java.nio.file.Files.writeString(java.nio.file.Path.of("alpha9-passenger.json"),new com.google.gson.Gson().toJson(Map.of("wagon",wagon.toString(),"villager",vid.toString())));
    player.teleport(at(8,8));
    waitForUnload(0);
   }catch(Throwable t){failed=true;t.printStackTrace();finish();}},35);
  }catch(Throwable t){failed=true;t.printStackTrace();finish();}},40);
 }
 void waitForUnload(int attempts) {
  Bukkit.getScheduler().runTaskLater(this,()->{try{
   if(w.isChunkLoaded(64,64)&&attempts<20){waitForUnload(attempts+1);return;}
   check("wagon unloads before server shutdown",!w.isChunkLoaded(64,64));f.wagons().save();finish();
  }catch(Throwable t){failed=true;t.printStackTrace();finish();}},20);
 }
 void finish(){try{Files.writeString(Path.of("patch-"+System.getProperty("patch.phase","main")+"-results.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("pass",!failed,"checks",results)));}catch(Exception e){e.printStackTrace();}getLogger().info("PATCH_TEST_COMPLETE failures="+failed+" checks="+results.size());Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"forager selftest");if(handle!=null)((CraftServer)Bukkit.getServer()).getServer().getPlayerList().remove(handle);for(var h:extras)((CraftServer)Bukkit.getServer()).getServer().getPlayerList().remove(h);Bukkit.shutdown();}
}
