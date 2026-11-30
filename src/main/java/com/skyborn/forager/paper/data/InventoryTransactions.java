package com.skyborn.forager.paper.data;
import com.skyborn.forager.paper.ForagerPaperPlugin;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;
/** Write-ahead inventory payments. Inventory and receipt are saved together in player data.
* Effects must durably deduplicate the transaction ID in the same file as their state. */
public final class InventoryTransactions {
    private final ForagerPaperPlugin plugin;
    private final File file;
    private final NamespacedKey receipt;
    private final Map<String,BiConsumer<String,String>> handlers=new HashMap<>();
    private final YamlConfiguration journal;
    public InventoryTransactions(ForagerPaperPlugin plugin) {
        this.plugin=plugin;
        file=new File(plugin.getDataFolder(),"inventory-transactions.yml");
        receipt=new NamespacedKey(plugin,"paid_transaction");
        journal=YamlConfiguration.loadConfiguration(file);
    }
    public void register(String kind,BiConsumer<String,String> handler) {
        handlers.put(kind,handler);
    }
    private boolean matches(ItemStack s,String id) {
        if(s==null)return false;
        if(id.startsWith("minecraft:"))return plugin.items().id(s).isEmpty()&&s.getType()==Material.matchMaterial(id);
        return plugin.items().is(s,id);
    }
    public boolean execute(Player player,Map<String,Integer> costs,List<ItemStack> outputs,String kind,String payload) {
        if(!handlers.containsKey(kind))throw new IllegalArgumentException("Unregistered transaction effect");
        if(pending(player.getUniqueId())) {
            recover(player);
            if(pending(player.getUniqueId())) {
                player.sendMessage("A pending payment requires recovery before another transaction.");
                return false;
            }
        }
        ItemStack[] before=player.getInventory().getStorageContents(),after=Arrays.stream(before).map(s->s==null?null:s.clone()).toArray(ItemStack[]::new);
        for(var cost:costs.entrySet()) {
            if(cost.getValue()<1)throw new IllegalArgumentException("Invalid payment amount");
            int remaining=cost.getValue();
            for(ItemStack s:after) {
                if(!matches(s,cost.getKey()))continue;
                int take=Math.min(remaining,s.getAmount());
                s.setAmount(s.getAmount()-take);
                remaining-=take;
                if(remaining==0)break;
            }
            if(remaining>0) {
                player.sendMessage("Requires "+costs);
                return false;
            }
        }
        String id=UUID.randomUUID().toString(),path="pending."+id;
        journal.set(path+".owner",player.getUniqueId().toString());
        journal.set(path+".kind",kind);
        journal.set(path+".payload",payload);
        journal.set(path+".before",Arrays.asList(before));
        journal.set(path+".after",Arrays.asList(after));
        journal.set(path+".outputs",outputs);
        save();
        finish(player,id);
        return true;
    }
    private boolean pending(UUID owner) {
        var section=journal.getConfigurationSection("pending");
        return section!=null&&section.getKeys(false).stream().anyMatch(id->owner.toString().equals(section.getString(id+".owner")));
    }
    public void recover(Player p) {
        var section=journal.getConfigurationSection("pending");
        if(section==null)return;
        for(String id:new ArrayList<>(section.getKeys(false)))if(p.getUniqueId().toString().equals(section.getString(id+".owner")))finish(p,id);
    }
    private ItemStack[] stacks(String path) {
        List<?> list=journal.getList(path,List.of());
        ItemStack[] result=new ItemStack[list.size()];
        for(int i=0;i<result.length;i++)if(list.get(i) instanceof ItemStack s&&!s.isEmpty())result[i]=s.clone();
        return result;
    }
    private boolean same(ItemStack[] a,ItemStack[] b) {
        if(a.length!=b.length)return false;
        for(int i=0;i<a.length;i++) {
            ItemStack x=a[i],y=b[i];
            if(x!=null&&x.isEmpty())x=null;
            if(y!=null&&y.isEmpty())y=null;
            if(!Objects.equals(x,y))return false;
        }
        return true;
    }
    private void finish(Player p,String id) {
        String path="pending."+id;
        String kind=journal.getString(path+".kind");
        if(!handlers.containsKey(kind))return;
        if(!id.equals(p.getPersistentDataContainer().get(receipt,PersistentDataType.STRING))) {
            ItemStack[] before=stacks(path+".before");
            if(!same(before,p.getInventory().getStorageContents())) {
                plugin.getLogger().severe("Payment recovery paused for "+p.getUniqueId()+" transaction "+id+": inventory differs from its unpaid snapshot. Materials were not overwritten.");
                return;
            }
            p.getInventory().setStorageContents(stacks(path+".after"));
            p.getPersistentDataContainer().set(receipt,PersistentDataType.STRING,id);
            p.saveData();
        }
        handlers.get(kind).accept(id,journal.getString(path+".payload",""));
        int index=0;
        for(ItemStack output:stacks(path+".outputs"))if(output!=null)plugin.deliveries().enqueue("payment-"+id+"-"+index++,p.getUniqueId(),output);
        journal.set(path,null);
        save();
        plugin.deliveries().claim(p);
    }
    private void save() {
        try {
            File temp=new File(file+".tmp");
            journal.save(temp);
            try {
                Files.move(temp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }
            catch(AtomicMoveNotSupportedException e) {
                Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch(IOException e) {
            throw new IllegalStateException("Cannot persist inventory transaction",e);
        }
    }
}
