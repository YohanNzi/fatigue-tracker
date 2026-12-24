package dev.ynzi.fatiguetracker.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class SpaResourceResolverTest {

    @TempDir
    Path root;

    private Resource location;
    private Resource index;
    private SpaResourceResolver resolver;

    @BeforeEach
    void setUp() throws IOException {
        Path staticDir = Files.createDirectory(root.resolve("static"));
        Files.writeString(staticDir.resolve("index.html"), "index");
        Files.writeString(staticDir.resolve("main.js"), "js");
        location = new FileSystemResource(staticDir + "/");
        index = new FileSystemResource(staticDir.resolve("index.html"));
        resolver = new SpaResourceResolver(index);
    }

    @Test
    void existingAsset_isServed() throws IOException {
        assertThat(resolver.getResource("main.js", location).getContentAsByteArray()).isEqualTo("js".getBytes());
    }

    @Test
    void clientSideRoute_fallsBackToIndex() throws IOException {
        assertThat(resolver.getResource("aircraft/1", location)).isEqualTo(index);
    }

    @Test
    void missingAssetAndBackendPaths_areNotRewritten() throws IOException {
        assertThat(resolver.getResource("absent.js", location)).isNull();
        assertThat(resolver.getResource("api/inconnu", location)).isNull();
        assertThat(resolver.getResource("actuator/env", location)).isNull();
    }

    @Test
    void classpathFileOutsideTheServedDirectory_isNotServed() throws IOException {
        // Même support qu'en production (classpath) : features/ est servi, config/ est son voisin.
        Resource served = new ClassPathResource("features/");
        assertThat(served.createRelative("../config/application.yml").exists()).isTrue();

        assertThat(resolver.getResource("../config/application.yml", served)).isNull();
    }

    @Test
    void withoutPackagedFront_returnsNothing() throws IOException {
        SpaResourceResolver backendOnly = new SpaResourceResolver(new FileSystemResource(root.resolve("absent.html")));

        assertThat(backendOnly.getResource("aircraft/1", location)).isNull();
    }
}
