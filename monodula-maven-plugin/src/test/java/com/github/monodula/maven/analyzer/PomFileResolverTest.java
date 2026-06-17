package com.github.monodula.maven.analyzer;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Path;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PomFileResolverTest {

    @TempDir Path tempDir;

    @Test
    void resolvePomFile_prefersProjectFile() throws Exception {
        Path pom = tempDir.resolve("pom.xml");
        pom.toFile().createNewFile();

        MavenProject project = new MavenProject();
        project.setFile(pom.toFile());
        setBasedir(project, tempDir.resolve("other").toFile());

        assertThat(PomFileResolver.resolvePomFile(project)).isEqualTo(pom.toFile());
    }

    @Test
    void resolvePomFile_fallsBackToBasedir() throws Exception {
        File basedir = tempDir.toFile();

        MavenProject project = new MavenProject();
        setBasedir(project, basedir);

        assertThat(PomFileResolver.resolvePomFile(project)).isEqualTo(new File(basedir, "pom.xml"));
    }

    @Test
    void resolvePomFile_returnsNullWhenNeitherSet() {
        MavenProject project = new MavenProject();

        assertThat(PomFileResolver.resolvePomFile(project)).isNull();
    }

    @Test
    void resolvePomLocation_prefersProjectFileAbsolutePath() throws Exception {
        Path pom = tempDir.resolve("pom.xml");
        pom.toFile().createNewFile();

        MavenProject project = new MavenProject();
        project.setFile(pom.toFile());
        setBasedir(project, tempDir.resolve("other").toFile());

        assertThat(PomFileResolver.resolvePomLocation(project))
                .isEqualTo(pom.toAbsolutePath().toString());
    }

    @Test
    void resolvePomLocation_fallsBackToBasedirPomXml() throws Exception {
        File basedir = tempDir.toFile();

        MavenProject project = new MavenProject();
        setBasedir(project, basedir);

        assertThat(PomFileResolver.resolvePomLocation(project))
                .isEqualTo(new File(basedir, "pom.xml").getAbsolutePath());
    }

    @Test
    void resolvePomLocation_returnsUnknownWhenNeitherSet() {
        MavenProject project = new MavenProject();

        assertThat(PomFileResolver.resolvePomLocation(project)).isEqualTo("unknown");
    }

    private static void setBasedir(MavenProject project, File basedir) throws Exception {
        Field field = MavenProject.class.getDeclaredField("basedir");
        field.setAccessible(true);
        field.set(project, basedir);
    }
}
