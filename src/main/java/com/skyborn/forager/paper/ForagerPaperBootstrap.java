package com.skyborn.forager.paper;

import io.papermc.paper.datapack.DatapackRegistrar;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;

/**
 * Registers the datapack bundled in this JAR (resources/datapack) with Paper's datapack discovery.
 * The pack is registered as {@code ForagerLostAges/provided} and is force-enabled on every start.
 */
public final class ForagerPaperBootstrap implements PluginBootstrap {
    private static final String DATAPACK_RESOURCE = "/datapack";
    private static final String DATAPACK_ID = "provided";

    @Override
    public void bootstrap(BootstrapContext context) {
        context.getLifecycleManager().registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY, event -> {
            DatapackRegistrar registrar = event.registrar();
            try {
                URI uri = Objects.requireNonNull(ForagerPaperBootstrap.class.getResource(DATAPACK_RESOURCE),
                    "Bundled FORAGER datapack is missing from the plugin JAR").toURI();
                var pack = registrar.discoverPack(uri, DATAPACK_ID, configurer -> configurer
                    .title(Component.text("FORAGER: The Lost Ages"))
                    .autoEnableOnServerStart(true));
                if (pack == null) throw new IllegalStateException("Paper rejected the bundled FORAGER datapack");
            } catch (URISyntaxException | IOException exception) {
                throw new IllegalStateException("Unable to register the bundled FORAGER datapack", exception);
            }
        });
    }
}
