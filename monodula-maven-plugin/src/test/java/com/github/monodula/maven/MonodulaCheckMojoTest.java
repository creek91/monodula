package com.github.monodula.maven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.monodula.maven.analyzer.MavenDependencyAnalyzer;
import com.github.monodula.maven.analyzer.PomFileResolver;
import com.github.monodula.maven.model.MavenModule;
import com.github.monodula.maven.model.ModuleType;
import com.github.monodula.maven.model.ViolationReport;
import com.github.monodula.maven.support.CapturingMavenLog;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.maven.model.Dependency;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MonodulaCheckMojoTest {

    @TempDir Path tempDir;

    private MonodulaCheckMojo mojo() {
        return new MonodulaCheckMojo();
    }

    private void setProject(MonodulaCheckMojo mojo, MavenProject project) throws Exception {
        Field f = MonodulaCheckMojo.class.getDeclaredField("project");
        f.setAccessible(true);
        f.set(mojo, project);
    }

    private void setLog(MonodulaCheckMojo mojo, Log log) throws Exception {
        Field f = AbstractMojo.class.getDeclaredField("log");
        f.setAccessible(true);
        f.set(mojo, log);
    }

    private MavenProject rootProject() throws Exception {
        Path rootPom = tempDir.resolve("pom.xml");
        Files.writeString(
                rootPom,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<project>\n"
                        + "  <groupId>com.example</groupId>\n"
                        + "  <artifactId>my-project</artifactId>\n"
                        + "  <version>1.0.0-SNAPSHOT</version>\n"
                        + "  <packaging>pom</packaging>\n"
                        + "  <dependencies/>\n"
                        + "</project>");

        MavenProject root = new MavenProject();
        root.setGroupId("com.example");
        root.setArtifactId("my-project");
        root.setVersion("1.0.0-SNAPSHOT");
        root.setPackaging("pom");
        root.setFile(rootPom.toFile());
        return root;
    }

    private Path writeSubModuleDir(String artifactId, String dependenciesBody) throws Exception {
        Path moduleDir = tempDir.resolve(artifactId);
        Files.createDirectories(moduleDir);
        String deps =
                dependenciesBody == null
                        ? "  <dependencies/>\n"
                        : "  <dependencies>\n" + dependenciesBody + "  </dependencies>\n";
        Files.writeString(
                moduleDir.resolve("pom.xml"),
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<project>\n"
                        + "  <groupId>com.example</groupId>\n"
                        + "  <artifactId>"
                        + artifactId
                        + "</artifactId>\n"
                        + "  <version>1.0.0-SNAPSHOT</version>\n"
                        + deps
                        + "</project>");
        return moduleDir;
    }

    private MavenProject reactorModule(String artifactId, Path moduleDir) {
        MavenProject project = new MavenProject();
        project.setGroupId("com.example");
        project.setArtifactId(artifactId);
        project.setVersion("1.0.0-SNAPSHOT");
        project.setFile(moduleDir.resolve("pom.xml").toFile());
        return project;
    }

    private static void setBasedir(MavenProject project, java.io.File basedir) throws Exception {
        Field field = MavenProject.class.getDeclaredField("basedir");
        field.setAccessible(true);
        field.set(project, basedir);
    }

    @Test
    void pass1_locationUsesAbsolutePomPath() throws Exception {
        Path paymentDir = writeSubModuleDir("payment-core", null);
        writeSubModuleDir("order-core", null);

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);
        setBasedir(paymentCore, paymentDir.toFile());

        String expectedLocation = PomFileResolver.resolvePomLocation(paymentCore);

        MavenDependencyAnalyzer analyzer = new MavenDependencyAnalyzer();
        ViolationReport report =
                analyzer.analyze(
                        new MavenModule("payment-core", ModuleType.CORE),
                        new MavenModule("order-core", ModuleType.CORE),
                        expectedLocation);

        assertThat(report.getViolations())
                .singleElement()
                .satisfies(v -> assertThat(v.getLocation()).isEqualTo(expectedLocation));
    }

    @Test
    void thirdPartyJarsWithLayerSuffixAreIgnored() throws Exception {
        MavenProject root = rootProject();
        Path paymentDir = writeSubModuleDir("payment-core", null);

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);

        Dependency thirdPartyCore = new Dependency();
        thirdPartyCore.setGroupId("com.aliyun");
        thirdPartyCore.setArtifactId("aliyun-java-sdk-core");
        thirdPartyCore.setVersion("4.6.0");
        paymentCore.getDependencies().add(thirdPartyCore);

        List<MavenProject> collected = new ArrayList<>();
        collected.add(paymentCore);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);

        assertThatCode(mojo::execute).doesNotThrowAnyException();
    }

    @Test
    void reactorModuleViolationIsDetected() throws Exception {
        MavenProject root = rootProject();
        Path paymentDir = writeSubModuleDir("payment-core", null);
        writeSubModuleDir("order-core", null);

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);
        MavenProject orderCore = reactorModule("order-core", tempDir.resolve("order-core"));

        Dependency orderCoreDep = new Dependency();
        orderCoreDep.setGroupId("com.example");
        orderCoreDep.setArtifactId("order-core");
        orderCoreDep.setVersion("1.0.0-SNAPSHOT");
        paymentCore.getDependencies().add(orderCoreDep);

        List<MavenProject> collected = new ArrayList<>();
        collected.add(paymentCore);
        collected.add(orderCore);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);

        assertThatCode(mojo::execute).isInstanceOf(MojoFailureException.class);
    }

    @Test
    void r008_failsWhenPomDeclaresExplicitVersion() throws Exception {
        MavenProject root = rootProject();
        Path paymentDir =
                writeSubModuleDir(
                        "payment-core",
                        """
                            <dependency>
                              <groupId>org.projectlombok</groupId>
                              <artifactId>lombok</artifactId>
                              <version>1.18.38</version>
                            </dependency>
                        """);

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);

        List<MavenProject> collected = new ArrayList<>();
        collected.add(paymentCore);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);

        assertThatThrownBy(mojo::execute).isInstanceOf(MojoFailureException.class);
    }

    @Test
    void r008_checksRootPomWhenNoBusinessModulesOnDisk() throws Exception {
        Path rootPom = tempDir.resolve("pom.xml");
        Files.writeString(
                rootPom,
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<project>\n"
                        + "  <groupId>com.example</groupId>\n"
                        + "  <artifactId>my-project</artifactId>\n"
                        + "  <version>1.0.0-SNAPSHOT</version>\n"
                        + "  <packaging>pom</packaging>\n"
                        + "  <dependencies>\n"
                        + "    <dependency>\n"
                        + "      <artifactId>lombok</artifactId>\n"
                        + "      <version>1.18.38</version>\n"
                        + "    </dependency>\n"
                        + "  </dependencies>\n"
                        + "</project>");

        MavenProject root = new MavenProject();
        root.setGroupId("com.example");
        root.setArtifactId("my-project");
        root.setFile(rootPom.toFile());

        List<MavenProject> collected = new ArrayList<>();
        collected.add(root);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);

        assertThatThrownBy(mojo::execute).isInstanceOf(MojoFailureException.class);
    }

    @Test
    void r008_parseFailureWhenPomFileMissing() throws Exception {
        MavenProject root = rootProject();
        Path moduleDir = tempDir.resolve("payment-core");
        Files.createDirectories(moduleDir);

        MavenProject orphan = new MavenProject();
        orphan.setArtifactId("payment-core");
        orphan.setGroupId("com.example");
        setBasedir(orphan, moduleDir.toFile());

        CapturingMavenLog log = new CapturingMavenLog();
        String expectedPath = moduleDir.resolve("pom.xml").toAbsolutePath().toString();

        List<MavenProject> collected = new ArrayList<>();
        collected.add(orphan);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);
        setLog(mojo, log);

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Monodula check violations found: 1");

        assertThat(log.errors())
                .anyMatch(
                        line ->
                                line.contains("R008-PARSE:")
                                        && line.contains("payment-core")
                                        && line.contains(
                                                "(failed to read pom.xml: " + expectedPath + ")"));
    }

    @Test
    void r008_parseFailureWhenPomCorrupted() throws Exception {
        MavenProject root = rootProject();
        Path paymentDir = tempDir.resolve("payment-core");
        Files.createDirectories(paymentDir);
        Path pomPath = paymentDir.resolve("pom.xml");
        Files.writeString(pomPath, "not xml");

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);
        CapturingMavenLog log = new CapturingMavenLog();

        List<MavenProject> collected = new ArrayList<>();
        collected.add(paymentCore);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);
        setLog(mojo, log);

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Monodula check violations found: 1");

        assertThat(log.errors())
                .anyMatch(
                        line ->
                                line.contains("R008-PARSE:")
                                        && line.contains("payment-core")
                                        && line.contains("(failed to read pom.xml:"));
    }

    @Test
    void r008_reportsMultipleViolationsForSamePom() throws Exception {
        MavenProject root = rootProject();
        Path paymentDir =
                writeSubModuleDir(
                        "payment-core",
                        """
                            <dependency>
                              <artifactId>lib-a</artifactId>
                              <version>1.0</version>
                            </dependency>
                            <dependency>
                              <artifactId>lib-b</artifactId>
                              <version>2.0</version>
                            </dependency>
                        """);

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);
        CapturingMavenLog log = new CapturingMavenLog();

        List<MavenProject> collected = new ArrayList<>();
        collected.add(paymentCore);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);
        setLog(mojo, log);

        assertThatThrownBy(mojo::execute)
                .isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("Monodula check violations found: 2");

        assertThat(log.errors()).filteredOn(line -> line.contains("R008:")).hasSize(2);
    }

    @Test
    void pass1_errorLogIncludesDescription() throws Exception {
        MavenProject root = rootProject();
        Path paymentDir = writeSubModuleDir("payment-core", null);
        writeSubModuleDir("order-core", null);

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);
        MavenProject orderCore = reactorModule("order-core", tempDir.resolve("order-core"));

        Dependency orderCoreDep = new Dependency();
        orderCoreDep.setGroupId("com.example");
        orderCoreDep.setArtifactId("order-core");
        orderCoreDep.setVersion("1.0.0-SNAPSHOT");
        paymentCore.getDependencies().add(orderCoreDep);

        CapturingMavenLog log = new CapturingMavenLog();

        List<MavenProject> collected = new ArrayList<>();
        collected.add(paymentCore);
        collected.add(orderCore);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);
        setLog(mojo, log);

        assertThatThrownBy(mojo::execute).isInstanceOf(MojoFailureException.class);

        assertThat(log.errors())
                .anyMatch(
                        line ->
                                line.contains("R001:")
                                        && line.contains(
                                                "(core cannot depend on other module's core)"));
    }

    @Test
    void pass2_errorLogIncludesR008Description() throws Exception {
        MavenProject root = rootProject();
        Path paymentDir =
                writeSubModuleDir(
                        "payment-core",
                        """
                            <dependency>
                              <artifactId>lombok</artifactId>
                              <version>1.18.38</version>
                            </dependency>
                        """);

        MavenProject paymentCore = reactorModule("payment-core", paymentDir);
        CapturingMavenLog log = new CapturingMavenLog();

        List<MavenProject> collected = new ArrayList<>();
        collected.add(paymentCore);
        root.setCollectedProjects(collected);

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);
        setLog(mojo, log);

        assertThatThrownBy(mojo::execute).isInstanceOf(MojoFailureException.class);

        assertThat(log.errors())
                .anyMatch(
                        line ->
                                line.contains("R008:")
                                        && line.contains("com.example:lombok")
                                        && line.contains(
                                                "(declares explicit <version> — manage it in"
                                                        + " dependencyManagement)"));
    }

    @Test
    void collectedProjectsEmpty_exitsWithoutFailure() throws Exception {
        MavenProject root = rootProject();
        root.setCollectedProjects(List.of());

        MonodulaCheckMojo mojo = mojo();
        setProject(mojo, root);

        assertThatCode(mojo::execute).doesNotThrowAnyException();
    }
}
