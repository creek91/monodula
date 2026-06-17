package com.github.monodula.maven.analyzer;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModulePomCacheTest {

    @TempDir Path tempDir;

    @Test
    void get_returnsSameInstanceOnSecondCall() throws Exception {
        Path pom = tempDir.resolve("pom.xml");
        Files.writeString(
                pom,
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <project>
                  <artifactId>payment-core</artifactId>
                  <dependencies/>
                </project>
                """);

        ModulePomCache cache = new ModulePomCache();
        ModulePomModel first = cache.get(pom.toFile());
        ModulePomModel second = cache.get(pom.toFile());

        assertThat(first).isSameAs(second);
    }

    @Test
    void get_normalizesAbsolutePathAsCacheKey() throws Exception {
        Path pom = tempDir.resolve("pom.xml");
        Files.writeString(
                pom,
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <project>
                  <artifactId>payment-core</artifactId>
                  <dependencies/>
                </project>
                """);

        ModulePomCache cache = new ModulePomCache();
        ModulePomModel fromRelative = cache.get(pom.toFile());
        ModulePomModel fromAbsolute = cache.get(pom.toAbsolutePath().toFile());

        assertThat(fromRelative).isSameAs(fromAbsolute);
    }
}
