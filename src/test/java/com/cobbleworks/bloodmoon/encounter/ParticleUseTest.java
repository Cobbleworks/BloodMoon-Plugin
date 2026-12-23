package com.cobbleworks.bloodmoon.encounter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Particle;
import org.junit.jupiter.api.Test;

/** Bukkit throws when a particle that needs extra data is spawned without it, which only shows in the game. */
class ParticleUseTest {

    private static final Pattern USE = Pattern.compile("(?<![\\w.])Particle\\.([A-Z_]+)\\b(.*)");

    @Test
    void particlesThatNeedDataAreOnlySpawnedWithIt() throws IOException {
        List<String> wrong = new ArrayList<>();
        int found = 0;
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                for (String part : source.split(";")) {
                    String statement = part.replaceAll("\\s+", " ").replace(" )", ")");
                    Matcher use = USE.matcher(statement);
                    while (use.find()) {
                        found++;
                        boolean hasData = statement.contains("DustOptions") || statement.contains("createBlockData")
                            || statement.contains("dust)") || statement.contains("green)") || statement.contains("black)")
                            || statement.contains("_MIST)");
                        if (Particle.valueOf(use.group(1)).getDataType() != Void.class && !hasData) {
                            wrong.add(file.getFileName() + ": " + statement.strip());
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), wrong);
        assertEquals(true, found > 50);
    }
}
