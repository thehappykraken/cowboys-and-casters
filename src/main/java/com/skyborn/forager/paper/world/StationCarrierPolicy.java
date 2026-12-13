package com.skyborn.forager.paper.world;

import com.skyborn.forager.paper.ForagerPaperPlugin;
import java.time.Instant;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import java.io.*;
import java.util.*;

/** Invisible station carriers. Existing station IDs, progression and menus are unchanged. */
public final class StationCarrierPolicy implements Listener {
    private static final Map<String,Material> LEGACY = Map.of(
        "arcane_workbench",Material.ENCHANTING_TABLE,"equipment_forge",Material.SMITHING_TABLE,
        "excavation_ledger",Material.LECTERN,"breach_plinth",Material.CRYING_OBSIDIAN);
    private static final Map<ForagerPaperPlugin,StationCarrierPolicy> INSTANCES = new WeakHashMap<>();
    private final ForagerPaperPlugin plugin;
    private final File journal;
    private final YamlConfiguration backups;
    private StationCarrierPolicy(ForagerPaperPlugin plugin) {
        this.plugin=plugin;
        journal=new File(plugin.getDataFolder(),"station-carrier-migrations.yml");
        backups=YamlConfiguration.loadConfiguration(journal);
    }
    public static void install(ForagerPaperPlugin plugin) {
        if(INSTANCES.containsKey(plugin))return;
        var policy=new StationCarrierPolicy(plugin); INSTANCES.put(plugin,policy);
        Bukkit.getPluginManager().registerEvents(policy,plugin);
    }
    public static Material carrier(Material original,String id) { return id!=null && LEGACY.containsKey(id)?Material.BARRIER:original; }
    public static void migrateChunk(Chunk chunk,ForagerPaperPlugin plugin) {
        for(var entry:plugin.objects().inChunk(chunk).entrySet()) {
            if(!LEGACY.containsKey(entry.getValue()))continue;
            String[] p=entry.getKey().split(":",4);
            if(p.length!=4 || !p[0].equals(chunk.getWorld().getName()))continue;
            try {
                int x=Integer.parseInt(p[1]),y=Integer.parseInt(p[2]),z=Integer.parseInt(p[3]);
                if((x>>4)==chunk.getX() && (z>>4)==chunk.getZ() && y>=chunk.getWorld().getMinHeight() && y<chunk.getWorld().getMaxHeight())
                    migrateAt(chunk.getWorld().getBlockAt(x,y,z).getLocation(),entry.getValue(),plugin);
            }catch(NumberFormatException ignored){}
        }
    }
    public static void migrateAt(Location location,String id,ForagerPaperPlugin plugin) {
        if(id==null || !LEGACY.containsKey(id) || !id.equals(plugin.objects().get(location)))return;
        Block block=location.getBlock();
        if(block.getType()!=LEGACY.get(id))return; // Never recreate removed blocks or overwrite unrelated replacements.
        if(block.getState() instanceof Lectern lectern && lectern.getInventory().getItem(0)!=null) {
            plugin.getLogger().warning("Station migration skipped at "+location+": remove the lectern book first, then reload its chunk.");return;
        }
        var policy=INSTANCES.get(plugin);if(policy==null)return;
        String key=block.getWorld().getUID()+"_"+block.getX()+"_"+block.getY()+"_"+block.getZ();
        if(!policy.backups.contains("stations."+key)) {
            String p="stations."+key;
            policy.backups.set(p+".world",block.getWorld().getName());
            policy.backups.set(p+".x",block.getX());policy.backups.set(p+".y",block.getY());policy.backups.set(p+".z",block.getZ());
            policy.backups.set(p+".id",id);policy.backups.set(p+".block-data",block.getBlockData().getAsString());
            policy.backups.set(p+".time",Instant.now().toString());
            try { policy.backups.save(policy.journal); }
            catch(IOException e){policy.backups.set(p,null);plugin.getLogger().severe("Station migration backup failed; carrier retained: "+e.getMessage());return;}
        }
        block.setType(Material.BARRIER,false);
    }
    public static void refreshAt(Location location,String id,ForagerPaperPlugin plugin) {
        if(id==null || !LEGACY.containsKey(id))return;
        Location center=location.clone().add(.5,.5,.5);
        for(ItemDisplay display:location.getWorld().getNearbyEntitiesByType(ItemDisplay.class,center,.7)) {
            if(!("visual:"+id).equals(display.getPersistentDataContainer().get(plugin.keys().placedObject,PersistentDataType.STRING)))continue;
            var t=display.getTransformation();
            display.setTransformation(new Transformation(t.getTranslation(),t.getLeftRotation(),new Vector3f(1f),t.getRightRotation()));
        }
    }
    /** Survival pickup delegates to the existing break/drop/protection handlers. */
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void pickup(PlayerInteractEvent event) {
        if(event.getAction()!=Action.LEFT_CLICK_BLOCK || event.getHand()!=EquipmentSlot.HAND || !event.getPlayer().isSneaking())return;
        if(event.getPlayer().getGameMode()!=GameMode.SURVIVAL && event.getPlayer().getGameMode()!=GameMode.CREATIVE)return;
        Block block=event.getClickedBlock();if(block==null || block.getType()!=Material.BARRIER)return;
        String id=plugin.objects().get(block.getLocation());if(id==null || !LEGACY.containsKey(id))return;
        event.setCancelled(true);
        BlockBreakEvent broken=new BlockBreakEvent(block,event.getPlayer());
        Bukkit.getPluginManager().callEvent(broken);
        if(!broken.isCancelled() && plugin.objects().get(block.getLocation())==null && block.getType()==Material.BARRIER)
            block.setType(Material.AIR,false);
    }
}
