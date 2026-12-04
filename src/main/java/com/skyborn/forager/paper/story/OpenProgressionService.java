package com.skyborn.forager.paper.story;
import com.google.gson.*;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import com.skyborn.forager.paper.ui.ForagerMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.configuration.file.YamlConfiguration;
import java.util.*;
import java.io.*;
import java.nio.file.*;
/** Independent shared discoveries, personal advancement receipts and village services. */
public final class OpenProgressionService implements Listener {
    private final ForagerPaperPlugin plugin;
    private final File file;
    private final Map<String,JsonObject> rewards=new LinkedHashMap<>();
    private final Set<String> shared=new LinkedHashSet<>();
    private final Map<UUID,Set<String>> earned=new LinkedHashMap<>();
    private final Map<String,String> choices=new LinkedHashMap<>();
    private final Map<UUID,Integer> ores=new LinkedHashMap<>();
    private final Set<String> applied=new LinkedHashSet<>();
    private final Map<String,Integer> daily=new LinkedHashMap<>();
    private final Map<String,Trade> trades=new LinkedHashMap<>();
    private record Trade(String id,String role,int tier,String result,int amount,Map<String,Integer> cost,int cap) {
    }
    // Dedicated identity; no trust in renamed items or inventory titles.
    private final class Holder implements InventoryHolder {
        final String kind,context;
        final Inventory inventory;
        final Map<Integer,String> actions=new LinkedHashMap<>();
        Holder(String kind,String context) {
            this.kind=kind;
            this.context=context;
            inventory=Bukkit.createInventory(this,54,Component.text(context));
        }
        public Inventory getInventory() {
            return inventory;
        }
        void button(int slot,String action,Material icon,String title,String... lore) {
            inventory.setItem(slot,plugin.menus().icon(icon,title,List.of(lore)));
            actions.put(slot,action);
        }
    }
    public OpenProgressionService(ForagerPaperPlugin plugin) {
        this.plugin=plugin;
        file=new File(plugin.getDataFolder(),"open-progression.yml");
        try(var in=plugin.getResource("advancement-rewards.json")) {
            for(var v:JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray()) {
                var r=v.getAsJsonObject();
                rewards.put(r.get("id").getAsString(),r);
            }
        }
        catch(IOException e) {
            throw new IllegalStateException(e);
        }
        var y=YamlConfiguration.loadConfiguration(file);
        shared.addAll(y.getStringList("shared"));
        var records=y.getConfigurationSection("earned");
        if(records!=null)for(String id:records.getKeys(false))earned.put(UUID.fromString(id),new LinkedHashSet<>(records.getStringList(id)));
        var selected=y.getConfigurationSection("choices");
        if(selected!=null)for(String id:selected.getKeys(false))choices.put(id,selected.getString(id));
        var counts=y.getConfigurationSection("ores");
        if(counts!=null)for(String id:counts.getKeys(false))ores.put(UUID.fromString(id),counts.getInt(id));
        var limits=y.getConfigurationSection("daily");
        if(limits!=null)for(String id:limits.getKeys(false))daily.put(id,limits.getInt(id));
        applied.addAll(y.getStringList("applied"));
        plugin.transactions().register("shop",(tx,key)-> {
            if(applied.add(tx)) {
                daily.merge(key,1,Integer::sum);
                save();
            }
        }
        );
        plugin.transactions().register("forge",(tx,payload)-> {
            if(applied.add(tx)) {
                save();
            }
            earn(UUID.fromString(payload),"forge/first_relic");
        }
        );
        migrateHistoricalDiscoveries();
        catalog();
        // Startup validates every configured reward, choice and trade against actual item definitions.
        for(var r:rewards.values())for(String list:List.of("items","choices"))for(var v:r.getAsJsonArray(list))bundle(v.getAsString());
        for(var t:trades.values()) {
            material(t.result(),t.amount());
            for(String id:t.cost().keySet())material(id,1);
        }
    }
    public void save() {
        var y=new YamlConfiguration();
        y.set("schema",1);
        y.set("applied",new ArrayList<>(applied));
        y.set("shared",new ArrayList<>(shared));
        earned.forEach((id,v)->y.set("earned."+id,new ArrayList<>(v)));
        choices.forEach((id,v)->y.set("choices."+id,v));
        ores.forEach((id,v)->y.set("ores."+id,v));
        daily.forEach((id,v)->y.set("daily."+id,v));
        try {
            File temp=new File(file+".tmp");
            y.save(temp);
            try {
                Files.move(temp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }
            catch(AtomicMoveNotSupportedException e) {
                Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch(IOException e) {
            throw new IllegalStateException("Cannot save progression",e);
        }
    }
    private void migrateHistoricalDiscoveries() {
        File marker=new File(plugin.getDataFolder(),"open-progression-migration-complete");
        if(marker.exists())return;
        File[] files=new File(plugin.getDataFolder(),"playerdata").listFiles((dir,name)->name.endsWith(".yml"));
        if(files!=null)for(File saved:files) {
            UUID owner;
            try {
                owner=UUID.fromString(saved.getName().replace(".yml",""));
            }
            catch(IllegalArgumentException e) {
                continue;
            }
            var profile=plugin.profiles().get(owner);
            for(String structure:List.of("aurelian_sunroad_shrine","aurelian_fallen_watchpost","aurelian_burial_vault","grand_arcanum_deepvault")) {
                if(profile.discoveries().stream().noneMatch(d->d.startsWith("chapter1:structure_")&&d.contains("_"+structure+"_")))continue;
                shared.add(structure);
                String id=switch(structure) {
                    case "aurelian_sunroad_shrine"->"exploration/sunroad_shrine";
                    case "aurelian_fallen_watchpost"->"exploration/fallen_watchpost";
                    case "aurelian_burial_vault"->"exploration/burial_vault";
                    default->"exploration/grand_arcanum";
                }
                ;
                // Historical discoveries keep their achievement but do not mint a second loot bundle.
                earned.computeIfAbsent(owner,u->new LinkedHashSet<>()).add(id);
                profile.rewards().add("open:"+id);
                profile.rewards().add("open-migrated:"+id);
                earned.get(owner).add("arcane/awakening");
                profile.rewards().add("open:arcane/awakening");
                profile.rewards().add("open-migrated:arcane/awakening");
            }
            for(String antiquity:antiques())if(profile.discoveries().contains("chapter1:found_"+antiquity))shared.add("antiquity_"+antiquity);
            plugin.profiles().save(profile);
        }
        save();
        try {
            Files.writeString(marker.toPath(),"schema 2: preserved historical discoveries; no retroactive contributor attribution\n");
        }
        catch(IOException e) {
            throw new IllegalStateException(e);
        }
    }
    public Set<String> shared() {
        return Set.copyOf(shared);
    }
    public List<String> blockers() {
        var b=new ArrayList<String>();
        if(!plugin.campaign().has("mine_opened"))b.add("Marked mine");
        if(!plugin.campaign().has("sealed_depths"))b.add("Four excavation projects");
        for(String s:List.of("aurelian_sunroad_shrine","aurelian_fallen_watchpost","aurelian_burial_vault","grand_arcanum_deepvault"))if(!shared.contains(s))b.add(s);
        for(String s:antiques())if(!shared.contains("antiquity_"+s))b.add(s);
        return b;
    }
    private List<String> antiques() {
        return List.of("aurelian_tablet","legion_insignia","cracked_solar_medallion","centurion_seal");
    }
    public void structure(Player p,String id) {
        structure(p,id,"");
    }
    public void structure(Player p,String id,String site) {
        if(!List.of("aurelian_sunroad_shrine","aurelian_fallen_watchpost","aurelian_burial_vault","grand_arcanum_deepvault").contains(id))return;
        if(shared.add(id))save();
        plugin.campaign().advance("magic_awakened");
        String advancement=switch(id) {
            case "aurelian_sunroad_shrine"->"exploration/sunroad_shrine";
            case "aurelian_fallen_watchpost"->"exploration/fallen_watchpost";
            case "aurelian_burial_vault"->"exploration/burial_vault";
            default->"exploration/grand_arcanum";
        }
        ;
        earn(p,advancement);
        earn(p,"arcane/awakening");
        if(id.equals("grand_arcanum_deepvault")&&!site.isBlank()) {
            String key="vault:"+site;
            if(shared.add(key)) {
                choices.put("vault-owner-"+UUID.nameUUIDFromBytes(site.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString(),p.getUniqueId().toString());
                save();
            }
            String owner=choices.get("vault-owner-"+UUID.nameUUIDFromBytes(site.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
            if(owner!=null)plugin.deliveries().enqueue("vault-sigils-"+UUID.nameUUIDFromBytes(site.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString(),UUID.fromString(owner),plugin.items().create("deepvault_sigil",6));
        }
    }
    public void recovered(Player p,String id) {
        if(!antiques().contains(id))return;
        if(shared.add("antiquity_"+id))save();
        var profile=plugin.profiles().get(p.getUniqueId());
        if(antiques().stream().allMatch(a->profile.discoveries().contains("chapter1:found_"+a)))earn(p,"exploration/antiquities");
    }
    public void mined(Player p,String shard) {
        if(p.getGameMode()!=GameMode.SURVIVAL)return;
        earn(p,"mining/first_shard");
        var profile=plugin.profiles().get(p.getUniqueId());
        profile.discoveries().add("mined:"+shard);
        plugin.profiles().save(profile);
        if(List.of("flame","frost","wind","light","defense","blast","strike","darkness").stream().allMatch(a->profile.discoveries().contains("mined:"+a+"_shard")))earn(p,"mining/eight_affinities");
    }
    public void ore(Player p) {
        if(p.getGameMode()!=GameMode.SURVIVAL)return;
        int n=ores.merge(p.getUniqueId(),1,Integer::sum);
        save();
        if(n>=256)earn(p,"mining/ore_prospector");
        if(n>=1024)earn(p,"mining/master_delver");
    }
    public void project(UUID owner,String stage) {
        earn(owner,"project/"+stage);
        earn(owner,"community/first_project");
        if(List.of("survey","supports","stabilize","depths").stream().allMatch(s->earned.getOrDefault(owner,Set.of()).contains("project/"+s)))earn(owner,"community/four_projects");
    }
    public void earn(Player p,String id) {
        earn(p.getUniqueId(),id);
    }
    public void earn(UUID owner,String id) {
        if(!rewards.containsKey(id))throw new IllegalArgumentException("Unknown advancement "+id);
        if(earned.computeIfAbsent(owner,u->new LinkedHashSet<>()).add(id)) {
            save();
            settle(owner,id);
        }
    }
    private String receipt(UUID owner,String id) {
        return owner+"-"+id.replace('/','_');
    }
    private void settle(UUID owner,String id) {
        var reward=rewards.get(id);
        var profile=plugin.profiles().get(owner);
        String receipt="open:"+id;
        if(profile.rewards().add(receipt)) {
            profile.grantKnowledge(reward.get("knowledge").getAsInt());
            profile.grantArtisanPoints(reward.get("artisan").getAsInt());
            for(var m:reward.getAsJsonObject("mastery").entrySet())profile.grantMastery(m.getKey(),m.getValue().getAsInt());
            plugin.profiles().save(profile);
        }
        int slot=0;
        if(!profile.rewards().contains("open-migrated:"+id))for(var value:reward.getAsJsonArray("items"))for(ItemStack stack:bundle(value.getAsString()))plugin.deliveries().enqueue("open-"+receipt(owner,id)+"-fixed-"+slot++,owner,stack);
        String selection=choices.get(receipt(owner,id));
        if(selection!=null) {
            slot=0;
            for(ItemStack stack:bundle(selection))plugin.deliveries().enqueue("open-"+receipt(owner,id)+"-choice-"+slot++,owner,stack);
        }
        Player player=Bukkit.getPlayer(owner);
        if(player!=null) {
            var adv=Bukkit.getAdvancement(new NamespacedKey("forager","progress/"+id));
            if(adv!=null) {
                var progress=player.getAdvancementProgress(adv);
                for(String criterion:progress.getRemainingCriteria())progress.awardCriteria(criterion);
            }
            plugin.deliveries().claim(player);
        }
    }
    public boolean choose(Player p,String id,String selection) {
        if(!earned.getOrDefault(p.getUniqueId(),Set.of()).contains(id))return false;
        var r=rewards.get(id);
        if(r==null || r.getAsJsonArray("choices").asList().stream().noneMatch(v->v.getAsString().equals(selection)))return false;
        String key=receipt(p.getUniqueId(),id);
        if(choices.putIfAbsent(key,selection)!=null)return false;
        save();
        settle(p.getUniqueId(),id);
        return true;
    }
    private List<ItemStack> bundle(String raw) {
        if(raw.equals("arcane_set"))return List.of(material("arcane_hood",1),material("arcane_robe",1),material("arcane_leggings",1));
        if(raw.endsWith("_kit")) {
            String affinity=raw.substring(0,raw.length()-4);
            String scroll=switch(affinity) {
                case "flame"->"flame_wave";
                case "frost"->"ice_wall";
                case "wind"->"wind_wall";
                case "light","defense"->"healing_circle";
                case "blast"->"flame_wave";
                case "strike"->"force_lance";
                default->"umbral_snare";
            }
            ;
            return List.of(material(affinity+"_staff",1),material("scroll_"+scroll,1));
        }
        String[] bits=raw.split("\\*");
        return List.of(material(bits[0],bits.length>1?Integer.parseInt(bits[1]):1));
    }
    public ItemStack material(String id,int amount) {
        if(id.equals("minecraft:efficiency_book")||id.equals("minecraft:unbreaking_book")) {
            ItemStack s=new ItemStack(Material.ENCHANTED_BOOK);
            var m=(EnchantmentStorageMeta)s.getItemMeta();
            m.addStoredEnchant(id.contains("efficiency")?Enchantment.EFFICIENCY:Enchantment.UNBREAKING,3,true);
            s.setItemMeta(m);
            return s;
        }
        if(id.startsWith("minecraft:")) {
            Material m=Material.matchMaterial(id);
            if(m==null)throw new IllegalArgumentException(id);
            ItemStack stack=new ItemStack(m,amount);
            if(id.equals("minecraft:iron_sword"))stack.addEnchantment(Enchantment.UNBREAKING,1);
            return stack;
        }
        return plugin.items().create(id,amount);
    }
    @EventHandler public void joined(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin,()-> {
            UUID id=e.getPlayer().getUniqueId();
            for(String r:new ArrayList<>(earned.getOrDefault(id,Set.of())))settle(id,r);
        }
        ,20);
    }
    public void tick() {
        for(Player p:Bukkit.getOnlinePlayers()) {
            var profile=plugin.profiles().get(p.getUniqueId());
            if(plugin.campaign().has("magic_awakened")&&!profile.magicAwakened()) {
                profile.magicAwakened(true);
                plugin.profiles().save(profile);
            }
            if(profile.spells().size()>=5)earn(p,"arcane/scroll_scholar");
            if(plugin.campaign().mine()!=null&&p.getWorld().equals(plugin.campaign().mine().getWorld())&&p.getLocation().distanceSquared(plugin.campaign().mine())<=324&&p.getGameMode()!=GameMode.SPECTATOR)earn(p,"frontier/mine_found");
        }
    }
    public void openStory(Player p) {
        earn(p,"frontier/arrival");
        Holder h=new Holder("story","FORAGER Shared Story");
        h.button(4,"none",Material.BOOK,"Shared objective",plugin.campaign().objective(),"Magic: "+plugin.campaign().has("magic_awakened"),"Ancient Forge: "+plugin.campaign().has("complete"));
        int slot=10;
        for(String line:blockers())h.button(slot++,"none",Material.MAP,"Needed: "+line);
        h.button(28,"excavation",Material.WRITABLE_BOOK,"Excavation Ledger",plugin.community().status(),String.format(Locale.ROOT,"Your accepted share: %.2f%%",plugin.community().creditPercent(p.getUniqueId())));
        h.button(30,"rewards",Material.CHEST,"My rewards");
        h.button(31,"skills",Material.NETHER_STAR,"Optional skills","Specialize freely; skills do not gate initial magic.");
        h.button(32,"advancements",Material.EXPERIENCE_BOTTLE,"My advancements");
        h.button(34,"readiness",Material.ENDER_EYE,"Finale readiness",plugin.finale().status());
        int n=46;
        for(String role:List.of("mine_foreman","blacksmith","orin","arcanist"))h.button(n++,"role:"+role,Material.EMERALD,role.replace('_',' '),"Visit the village NPC to trade.");
        p.openInventory(h.inventory);
    }
    public void openRewards(Player p) {
        Holder h=new Holder("rewards","FORAGER Rewards");
        int slot=0;
        for(String id:earned.getOrDefault(p.getUniqueId(),Set.of())) {
            var r=rewards.get(id);
            if(plugin.profiles().get(p.getUniqueId()).rewards().contains("open-migrated:"+id)||r.getAsJsonArray("choices").isEmpty()||choices.containsKey(receipt(p.getUniqueId(),id)))continue;
            if(slot>=45)break;
            h.button(slot++,"reward:"+id,Material.CHEST,id.replace('/',' '),"Select a reward, then confirm it.");
        }
        h.button(49,"story",Material.ARROW,"Back");
        plugin.deliveries().claim(p);
        p.openInventory(h.inventory);
    }
    private void rewardMenu(Player p,String id) {
        Holder h=new Holder("choice",id);
        int slot=0;
        for(var c:rewards.get(id).getAsJsonArray("choices"))h.button(slot++,"confirm:"+id+":"+c.getAsString(),Material.CHEST,c.getAsString().replace('_',' '),"Next: confirmation");
        h.button(49,"rewards",Material.ARROW,"Back");
        p.openInventory(h.inventory);
    }
    private boolean nearNpc(Player p,String role) {
        return p.getWorld().getNearbyEntities(p.getLocation(),6,4,6).stream().anyMatch(e->role.equals(e.getPersistentDataContainer().get(plugin.keys().npcType,org.bukkit.persistence.PersistentDataType.STRING)));
    }
    private String priceText(Map<String,Integer> cost) {
        return cost.entrySet().stream().map(e->e.getValue()+" "+e.getKey().replace("minecraft:","").replace("forager:","").replace('_',' ')).collect(java.util.stream.Collectors.joining(", "));
    }
    private String stockRole(String role) { return role.equals("spellweaver")?"arcanist":role; }
    public void openRole(Player p,String role) {
        dialogue(p,role,"greeting");
    }
    public void dialogue(Player p,String role,String topic) {
        if(!com.skyborn.forager.paper.npc.NpcService.TYPES.contains(role) || !nearNpc(p,role)) {p.sendMessage("Move within six blocks of this NPC to speak or trade.");return;}
        p.closeInventory();
        String name=switch(role){case "orin"->"Orin";case "mine_foreman"->"Foreman";case "blacksmith"->"Quartermaster";case "arcanist"->"Arcane Scholar";case "spellweaver"->"Spellweaver";default->"Stable Keeper";};
        String text=switch(topic) {
            case "ruins"->"The Sunroad Shrine, Fallen Watchpost, Burial Vault and Grand Arcanum each preserve a different piece of our past. Find them in any order. The first discovery awakens magic for everyone; later discoveries bring us closer to the breach.";
            case "excavation"->"The mine is shared work, not a race. Each project needs substantial contributions from several explorers. Your own discoveries earn personal rewards. "+plugin.community().status();
            case "magic"->"A scroll teaches you a spell permanently. Study it at the Arcane Workbench, then hold a wand or staff and open the bench again. Raise the listed affinity ranks with shards, equip a spell, and right-click to cast. Learning and equipping are separate steps; equipping does not consume another scroll.";
            case "specialty"->switch(role) {
                case "mine_foreman"->"I buy ore and sell expedition supplies. Marking the mine opens excavation; you need not wait for anyone else's personal quests. Bring several active contributors for the larger projects.";
                case "blacksmith"->"Weapons and equipment upgrades are available now. The Ancient Forge is different: only defeating the Sentinel in the real encounter opens it. A test encounter never grants that victory.";
                case "arcanist","spellweaver"->"Wands and staffs learn different spells. Read the scroll for its focus type, mana cost and affinity ranks. Missing ranks are shown at the Workbench. Trade stock grows as our shared excavation advances.";
                case "stable_keeper"->"Use a harness on a horse near your wagon. Choose Drive and steer with WASD; sneak to leave. The owner can Load villagers into rear seats and Unload passengers onto safe ground. Avoid cliffs, water and passages narrower than the wagon.";
                default->"Bring your finds to the village. Ruins and antiquities tell different parts of the story, and excavation expands our trading stock. Check the shared story whenever you need to see what remains.";
            };
            default->switch(role) {
                case "orin"->"Welcome, explorer. These ruins were a civilization before they became treasure. What would you like to know?";
                case "mine_foreman"->"Mind your footing. The seam runs deeper than our maps. Need supplies, or a report on the dig?";
                case "blacksmith"->"Good steel keeps an explorer alive. Let us see what you need before your next expedition.";
                case "arcanist"->"Shards are more than precious stones. Once the old places awaken, they can give a focus its voice.";
                case "spellweaver"->"A scroll is a lesson, not ammunition. Learn its pattern, prepare your focus, and the spell is yours to wield.";
                default->"A good horse deserves a clear trail. I can help you harness a wagon and carry passengers safely.";
            };
        };
        p.sendMessage(Component.text(name+": ",net.kyori.adventure.text.format.NamedTextColor.GOLD).append(Component.text(text,net.kyori.adventure.text.format.NamedTextColor.WHITE)));
        Component links=Component.empty();
        for(var e:Map.of("Ruins","ruins","Excavation","excavation","My craft","specialty","Magic","magic").entrySet())links=links.append(Component.text("["+e.getKey()+"] ",net.kyori.adventure.text.format.NamedTextColor.AQUA).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/forager talk "+role+" "+e.getValue())));
        links=links.append(Component.text("[Trade] ",net.kyori.adventure.text.format.NamedTextColor.GREEN).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/forager trade "+role)))
            .append(Component.text("[Services] ",net.kyori.adventure.text.format.NamedTextColor.YELLOW).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/forager service "+role)))
            .append(Component.text("[Shared story] ",net.kyori.adventure.text.format.NamedTextColor.GRAY).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/forager story")))
            .append(Component.text("[Rewards]",net.kyori.adventure.text.format.NamedTextColor.GRAY).clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/forager rewards")));
        p.sendMessage(links);
    }
    public void service(Player p,String role) {
        if(!nearNpc(p,role)) {p.sendMessage("Move closer to the NPC.");return;}
        switch(role) {
            case "arcanist","spellweaver"->plugin.menus().openArcane(p);
            case "blacksmith"->plugin.menus().openForge(p);
            case "mine_foreman"->excavation(p);
            case "stable_keeper"->p.sendMessage("Right-click the wagon for Drive, Rear Seat, Load villagers, Unload passengers and cargo.");
            default->openStory(p);
        }
    }
    private void talk(Player p,String role) {dialogue(p,role,"greeting");}
    private int tier() {
        if(plugin.campaign().has("complete"))return 5;
        return plugin.community().completedStages();
    }
    private record MerchantSession(Merchant merchant,String role,List<String> offers) {}
    private final Map<UUID,MerchantSession> merchantSessions=new HashMap<>();
    private final Set<UUID> purchasing=new HashSet<>();
    private String limitKey(Player p,Trade t) {return p.getUniqueId()+"-"+t.id()+"-"+(t.cap()<0?"lifetime":java.time.LocalDate.now(java.time.ZoneOffset.UTC));}
    private int remaining(Player p,Trade t) {return t.cap()==0?Integer.MAX_VALUE:Math.max(0,(t.cap()<0?1:t.cap())-daily.getOrDefault(limitKey(p,t),0));}
    public void shop(Player p,String role) {
        if(!nearNpc(p,role)) {p.sendMessage("Visit the NPC to trade.");return;}
        var available=trades.values().stream().filter(t->t.role().equals(stockRole(role))&&t.tier()<=tier()&&(!t.id().equals("field_contract")||plugin.campaign().has("mine_opened"))).toList();
        if(available.isEmpty()){dialogue(p,role,"specialty");p.sendMessage("No merchandise is available here yet.");return;}
        Merchant merchant=Bukkit.createMerchant(Component.text(role.replace('_',' ')));
        List<MerchantRecipe> recipes=new ArrayList<>();
        for(Trade t:available) {
            ItemStack result=material(t.result(),t.amount());
            // Villager UI has only two inputs. Additional reagents are explicitly shown and
            // paid by the same journaled transaction from the player's storage inventory.
            if(t.cost().size()>2) {
                var meta=result.getItemMeta();var lore=new ArrayList<>(meta.lore()==null?List.<Component>of():meta.lore());
                lore.add(Component.text("Full price: "+priceText(t.cost()),net.kyori.adventure.text.format.NamedTextColor.YELLOW));meta.lore(lore);result.setItemMeta(meta);
            }
            var recipe=new MerchantRecipe(result,0,Math.max(1,remaining(p,t)),false);
            recipe.setIgnoreDiscounts(true);
            recipe.setUses(remaining(p,t)==0?1:0);
            int count=0;for(var cost:t.cost().entrySet()){if(count++==2)break;recipe.addIngredient(material(cost.getKey(),cost.getValue()));}
            recipes.add(recipe);
        }
        merchant.setRecipes(recipes);
        // Close previous screen before installing the new session so its close event cannot remove it.
        p.closeInventory();
        merchantSessions.put(p.getUniqueId(),new MerchantSession(merchant,role,available.stream().map(Trade::id).toList()));
        p.openMerchant(merchant,true);
        p.sendMessage("Select an offer and click its result to purchase one bundle. Limits apply per explorer. Extra reagents, if any, are listed on the result.");
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void purchase(io.papermc.paper.event.player.PlayerPurchaseEvent e) {
        Player p=e.getPlayer();var session=merchantSessions.get(p.getUniqueId());
        if(session==null || session.merchant()!=e.getMerchant())return;
        e.setCancelled(true);
        if(!(p.getOpenInventory().getTopInventory() instanceof MerchantInventory inventory))return;
        int index=inventory.getSelectedRecipeIndex();
        if(index<0||index>=session.offers().size()||!purchasing.add(p.getUniqueId()))return;
        String offer=session.offers().get(index);
        Bukkit.getScheduler().runTask(plugin,()-> {
            try {
                if(!p.isOnline() || p.getOpenInventory().getTopInventory()!=inventory || merchantSessions.get(p.getUniqueId())!=session)return;
                // Return escrow inputs before charging storage through the existing write-ahead journal.
                ItemStack[] snapshot=Arrays.stream(p.getInventory().getStorageContents()).map(v->v==null?null:v.clone()).toArray(ItemStack[]::new);
                List<ItemStack> inputs=new ArrayList<>();for(int i=0;i<2;i++){var item=inventory.getItem(i);if(item!=null&&!item.isEmpty())inputs.add(item.clone());}
                for(var item:inputs)if(!p.getInventory().addItem(item).isEmpty()) {
                    p.getInventory().setStorageContents(snapshot);p.sendMessage("Free two inventory slots before trading. Your payment is still in the merchant slots.");return;
                }
                inventory.setItem(0,null);inventory.setItem(1,null);
                boolean bought=trade(p,offer);
                if(bought)p.sendMessage("Purchased "+trades.get(offer).result().replace('_',' ')+". Delivered to your inventory or pending rewards.");
                // Reopening returns any remaining native escrow and updates per-player stock.
                shop(p,session.role());
            } finally {purchasing.remove(p.getUniqueId());}
        });
    }
    @EventHandler public void merchantClosed(InventoryCloseEvent e) {
        var session=merchantSessions.get(e.getPlayer().getUniqueId());
        if(session!=null && e.getInventory() instanceof MerchantInventory inv && inv.getMerchant()==session.merchant())merchantSessions.remove(e.getPlayer().getUniqueId());
    }
    public void excavation(Player p) {
        Holder h=new Holder("excavation","Excavation Ledger");
        var stage=plugin.community().current();
        if(stage!=null) {
            int slot=10;
            for(var e:stage.requirements().entrySet())h.button(slot++,"donate:"+e.getKey(),Material.CHEST,e.getKey(),plugin.community().totals().getOrDefault(e.getKey(),0)+"/"+e.getValue(),"Accepted now: "+plugin.community().preview(p.getUniqueId(),e.getKey(),64),"Click donates up to 64, shift-click remaining inventory.");
        }
        h.button(49,"story",Material.ARROW,"Back");
        p.openInventory(h.inventory);
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if(!(e.getView().getTopInventory().getHolder() instanceof Holder h))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p)||e.getRawSlot()<0||e.getRawSlot()>=54||!(e.isLeftClick()||e.isRightClick()))return;
        String action=h.actions.get(e.getRawSlot());
        if(action==null)return;
        boolean shift=e.isShiftClick();
        Bukkit.getScheduler().runTask(plugin,()-> {
            if(!p.isOnline()||p.getOpenInventory().getTopInventory()!=h.inventory)return;
            dispatch(p,h,action,shift);
        }
        );
    }
    @EventHandler public void drag(InventoryDragEvent e) {
        if(e.getView().getTopInventory().getHolder() instanceof Holder)e.setCancelled(true);
    }
    private void dispatch(Player p,Holder h,String a,boolean shift) {
        if(a.equals("story")) {
            openStory(p);
            return;
        }
        if(a.equals("rewards")) {
            openRewards(p);
            return;
        }
        if(a.equals("excavation")) {
            excavation(p);
            return;
        }
        if(a.startsWith("donate:")) {
            plugin.community().contribute(p,a.substring(7),shift?Integer.MAX_VALUE:64);
            excavation(p);
            return;
        }
        if(a.equals("skills")) {
            plugin.menus().openSkills(p);
            return;
        }
        if(a.equals("advancements")) {
            for(String id:rewards.keySet())if(!id.startsWith("project/"))p.sendMessage((earned.getOrDefault(p.getUniqueId(),Set.of()).contains(id)?"Complete: ":"Pending: ")+id);
            return;
        }
        if(a.startsWith("role:")) {
            openRole(p,a.substring(5));
            return;
        }
        if(a.startsWith("shop:")) {
            shop(p,a.substring(5));
            return;
        }
        if(a.startsWith("talk:")) {
            talk(p,a.substring(5));
            return;
        }
        if(a.startsWith("lore:")) {
            String message=switch(a.substring(5)) {
                case "identity"->"I am the "+h.context.replace('_',' ')+". My services are open to every explorer.";
                case "ruins"->"Find the Sunroad Shrine, Fallen Watchpost, Burial Vault and Grand Arcanum. The first real discovery awakens magic for everyone.";
                case "excavation"->plugin.community().status();
                default->h.context.equals("stable_keeper")?"Harness one nearby horse, select Drive, and use WASD. Sneak to leave. Cargo has two pages.":"Trading tiers follow excavation. Magic needs scrolls, focus materials and mana. Equipment upgrades are open; only the Ancient Forge requires victory.";
            }
            ;
            p.sendMessage(message);
            return;
        }
        if(a.equals("sample")) {
            if(nearNpc(p,"mine_foreman")&&plugin.campaign().has("mine_opened")) {
                var profile=plugin.profiles().get(p.getUniqueId());
                if(!profile.discoveries().contains("chapter1:foreman_relic_sample")) {
                    plugin.deliveries().enqueue("foreman-"+p.getUniqueId(),p.getUniqueId(),plugin.items().create("relic_shard",12));
                    profile.discoveries().add("chapter1:foreman_relic_sample");
                    plugin.profiles().save(profile);
                }
                plugin.deliveries().claim(p);
            }
            return;
        }
        if(a.equals("equipment")) {
            if(nearNpc(p,"blacksmith"))plugin.menus().openForge(p);
            return;
        }
        if(a.equals("arcane")) {
            if(plugin.campaign().has("magic_awakened")&&(nearNpc(p,"arcanist")||nearNpc(p,"spellweaver")))plugin.menus().openArcane(p);
            else p.sendMessage("Discover a generated FORAGER structure first, then visit the Arcane Scholar.");
            return;
        }
        if(a.equals("readiness")) {
            readiness(p);
            return;
        }
        if(a.equals("activate")) {
            if(!nearPlinth(p)) {
                p.sendMessage("Visit the Breach Plinth to activate the encounter.");
                return;
            }
            p.sendMessage(plugin.finale().requestStart()?"Breach countdown started. Remain in the arena.":"Not ready: "+plugin.finale().readiness());
            return;
        }
        if(a.startsWith("trade:")) {
            trade(p,a.substring(6));
            shop(p,h.context);
            return;
        }
        if(a.startsWith("reward:")) {
            rewardMenu(p,a.substring(7));
            return;
        }
        if(a.startsWith("confirm:")) {
            String[] bits=a.substring(8).split(":",2);
            Holder confirmation=new Holder("confirm","Confirm reward");
            confirmation.button(22,"choose:"+bits[0]+":"+bits[1],Material.LIME_DYE,"Confirm: "+bits[1],"This selection is permanent.");
            confirmation.button(49,"rewards",Material.ARROW,"Cancel");
            p.openInventory(confirmation.inventory);
            return;
        }
        if(a.startsWith("choose:")) {
            String[] bits=a.substring(7).split(":",2);
            choose(p,bits[0],bits[1]);
            openRewards(p);
            return;
        }
        if(a.startsWith("forge:")) {
            forge(p,a.substring(6));
        }
    }
    private boolean nearPlinth(Player p) {
        return plugin.objects().all().entrySet().stream().filter(e->e.getValue().equals("breach_plinth")).anyMatch(e-> {
            String[] b=e.getKey().split(":");
            return b.length==4&&b[0].equals(p.getWorld().getName())&&p.getLocation().distanceSquared(new Location(p.getWorld(),Double.parseDouble(b[1]),Double.parseDouble(b[2]),Double.parseDouble(b[3])))<=64;
        }
        );
    }
    public void readiness(Player p) {
        Holder h=new Holder("readiness","Breach readiness");
        h.button(4,"none",Material.BOOK,"Requirements",plugin.finale().readiness());
        h.button(22,"activate",Material.ENDER_EYE,"Activate encounter","Ten-second countdown; requirements rechecked.");
        h.button(49,"story",Material.ARROW,"Back");
        p.openInventory(h.inventory);
    }
    private int count(Player p,String id) {
        if(!id.startsWith("minecraft:"))return plugin.items().count(p.getInventory(),id);
        Material type=Material.matchMaterial(id);
        return Arrays.stream(p.getInventory().getStorageContents()).filter(s->s!=null&&s.getType()==type&&plugin.items().id(s).isEmpty()).mapToInt(ItemStack::getAmount).sum();
    }
    private void consume(Player p,String id,int n) {
        if(!id.startsWith("minecraft:")) {
            plugin.items().consume(p.getInventory(),id,n);
            return;
        }
        for(ItemStack s:p.getInventory().getStorageContents()) {
            if(s==null||s.getType()!=Material.matchMaterial(id)||plugin.items().id(s).isPresent())continue;
            int take=Math.min(n,s.getAmount());
            s.setAmount(s.getAmount()-take);
            n-=take;
            if(n==0)break;
        }
    }
    public boolean trade(Player p,String id) {
        Trade t=trades.get(id);
        if(t==null||!(nearNpc(p,t.role()) || t.role().equals("arcanist")&&nearNpc(p,"spellweaver"))||t.tier()>tier()||t.id().equals("field_contract")&&!plugin.campaign().has("mine_opened"))return false;
        String day=java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString();
        String key=p.getUniqueId()+"-"+id+"-"+(t.cap()<0?"lifetime":day);
        if(t.cap()!=0&&daily.getOrDefault(key,0)>=(t.cap()<0?1:t.cap())) {
            p.sendMessage(t.cap()<0?"This offer can be purchased only once per explorer.":"Daily limit reached. Resets at 00:00 UTC.");
            return false;
        }
        for(var c:t.cost().entrySet())if(count(p,c.getKey())<c.getValue()) {
            p.sendMessage("Requires "+priceText(t.cost()));
            return false;
        }
        return plugin.transactions().execute(p,t.cost(),List.of(material(t.result(),t.amount())),"shop",key);
    }
    public void ancientForge(Player p) {
        Holder h=new Holder("forge","Ancient Forge");
        int n=10;
        for(String id:List.of("sentinel_blade","aurelian_sunrise","staff_of_the_pact_keeper","obsidian_messenger","ancient_forge_pick"))h.button(n++,"forge:"+id,Material.NETHERITE_INGOT,id.replace('_',' '),"Cost: "+forgeCosts(id),"Requires production victory and registered Forge doors nearby.");
        p.openInventory(h.inventory);
    }
    private Map<String,Integer> forgeCosts(String id) {
        Map<String,Integer> cost=new LinkedHashMap<>();
        cost.put("sentinel_shard",1);
        switch(id) {
            case "sentinel_blade"-> {
                cost.put("minecraft:diamond",1);
                cost.put("minecraft:stick",1);
            }
            case "aurelian_sunrise"-> {
                cost.put("minecraft:diamond",2);
                cost.put("minecraft:gold_ingot",4);
                cost.put("minecraft:stick",1);
            }
            case "staff_of_the_pact_keeper"-> {
                cost.put("minecraft:amethyst_shard",2);
                cost.put("minecraft:stick",2);
            }
            case "obsidian_messenger"-> {
                cost.put("minecraft:obsidian",5);
                cost.put("minecraft:stick",1);
            }
            case "ancient_forge_pick"-> {
                cost.put("minecraft:netherite_pickaxe",1);
                cost.put("relic_shard",32);
            }
            default-> {
                return Map.of();
            }
        }
        return cost;
    }
    private boolean atForge(Player p) {
        return plugin.objects().all().entrySet().stream().filter(e->e.getValue().equals("forge_doors")).anyMatch(e-> {
            String[] b=e.getKey().split(":");
            return b.length==4&&b[0].equals(p.getWorld().getName())&&p.getLocation().distanceSquared(new Location(p.getWorld(),Double.parseDouble(b[1]),Double.parseDouble(b[2]),Double.parseDouble(b[3])))<=100;
        }
        );
    }
    private void forge(Player p,String id) {
        if(!plugin.campaign().has("complete")||!atForge(p)) {
            p.sendMessage("Requires production victory and proximity to the registered Ancient Forge doors.");
            return;
        }
        Map<String,Integer> cost=forgeCosts(id);
        if(cost.isEmpty())return;
        for(var c:cost.entrySet())if(count(p,c.getKey())<c.getValue()) {
            p.sendMessage("Requires "+cost);
            return;
        }
        plugin.transactions().execute(p,cost,List.of(material(id,1)),"forge",p.getUniqueId().toString());
    }
    private void catalog() {
        try (var stream=plugin.getResource("traders.json")) {
            if(stream==null)throw new IllegalStateException("Missing trader definitions");
            var catalog=JsonParser.parseReader(new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonArray();
            for(var value:catalog) {
                var row=value.getAsJsonObject();
                Map<String,Integer> costs=new LinkedHashMap<>();
                row.getAsJsonObject("cost").entrySet().forEach(e->costs.put(e.getKey(),e.getValue().getAsInt()));
                Trade trade=new Trade(row.get("id").getAsString(),row.get("role").getAsString(),row.get("tier").getAsInt(),row.get("result").getAsString(),row.get("amount").getAsInt(),costs,row.get("cap").getAsInt());
                if(trades.putIfAbsent(trade.id(),trade)!=null || trade.tier()<0 || trade.tier()>5 || trade.amount()<1 || trade.amount()>64 || costs.isEmpty() || costs.values().stream().anyMatch(n->n<1))throw new IllegalStateException("Invalid trade: "+trade.id());
            }
        }
        catch(IOException e) {
            throw new IllegalStateException("Cannot load trader catalog",e);
        }
    }
}
