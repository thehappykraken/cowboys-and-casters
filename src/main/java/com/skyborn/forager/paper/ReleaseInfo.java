package com.skyborn.forager.paper;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;

/** Release identity read from {@code release.json}, the single source for the semantic release and schema revisions. */
public record ReleaseInfo(String release, int stateSchema, int clothingRevision) {
    public static ReleaseInfo parse(Reader reader) {
        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
        if (!json.has("release") || json.get("release").getAsString().isBlank()) {
            throw new IllegalArgumentException("release.json is missing release");
        }
        return new ReleaseInfo(
            json.get("release").getAsString(),
            requireInt(json, "state_schema"),
            requireInt(json, "clothing_revision"));
    }

    private static int requireInt(JsonObject json, String field) {
        if (!json.has(field)) {
            throw new IllegalArgumentException("release.json is missing " + field);
        }
        return json.get(field).getAsInt();
    }
}
