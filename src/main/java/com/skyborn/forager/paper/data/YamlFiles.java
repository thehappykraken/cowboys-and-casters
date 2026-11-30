package com.skyborn.forager.paper.data;

import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;

/** Persist the new complete snapshot before replacing the last valid state. */
public final class YamlFiles {
    private YamlFiles() { }
    public static void save(YamlConfiguration yaml, File file) {
        try {
            Files.createDirectories(file.toPath().getParent());
            File temp = new File(file + ".tmp");
            yaml.save(temp);
            try { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) { throw new IllegalStateException("Cannot persist " + file.getName(), e); }
    }
}
