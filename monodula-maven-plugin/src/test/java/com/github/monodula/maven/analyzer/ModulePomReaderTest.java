package com.github.monodula.maven.analyzer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModulePomReaderTest {

    @TempDir Path tempDir;

    @Test
    void read_noVersionOnDependency() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <groupId>com.example</groupId>
                          <artifactId>payment-core</artifactId>
                          <dependencies>
                            <dependency>
                              <artifactId>lombok</artifactId>
                            </dependency>
                          </dependencies>
                        </project>
                        """);

        ModulePomModel model = ModulePomReader.read(pom.toFile());

        assertThat(model.dependencies()).hasSize(1);
        assertThat(model.dependencies().get(0).explicitVersion()).isFalse();
        assertThat(model.dependencies().get(0).groupId()).isEqualTo("com.example");
        assertThat(model.dependencies().get(0).artifactId()).isEqualTo("lombok");
    }

    @Test
    void read_literalVersionIsExplicit() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <groupId>com.example</groupId>
                          <artifactId>payment-core</artifactId>
                          <dependencies>
                            <dependency>
                              <groupId>org.projectlombok</groupId>
                              <artifactId>lombok</artifactId>
                              <version>1.18.38</version>
                            </dependency>
                          </dependencies>
                        </project>
                        """);

        ModulePomModel model = ModulePomReader.read(pom.toFile());

        assertThat(model.dependencies().get(0).explicitVersion()).isTrue();
    }

    @Test
    void read_propertyVersionIsExplicit() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <artifactId>payment-core</artifactId>
                          <dependencies>
                            <dependency>
                              <artifactId>lombok</artifactId>
                              <version>${lombok.version}</version>
                            </dependency>
                          </dependencies>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies().get(0).explicitVersion())
                .isTrue();
    }

    @Test
    void read_emptyVersionElementIsExplicit() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <artifactId>payment-core</artifactId>
                          <dependencies>
                            <dependency>
                              <artifactId>lombok</artifactId>
                              <version></version>
                            </dependency>
                          </dependencies>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies().get(0).explicitVersion())
                .isTrue();
    }

    @Test
    void read_whitespaceOnlyVersionIsExplicit() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <artifactId>payment-core</artifactId>
                          <dependencies>
                            <dependency>
                              <artifactId>lombok</artifactId>
                              <version>   </version>
                            </dependency>
                          </dependencies>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies().get(0).explicitVersion())
                .isTrue();
    }

    @Test
    void read_ignoresDependencyManagementVersions() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <artifactId>my-project</artifactId>
                          <dependencyManagement>
                            <dependencies>
                              <dependency>
                                <artifactId>lombok</artifactId>
                                <version>1.18.38</version>
                              </dependency>
                            </dependencies>
                          </dependencyManagement>
                          <dependencies>
                            <dependency>
                              <artifactId>lombok</artifactId>
                            </dependency>
                          </dependencies>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies().get(0).explicitVersion())
                .isFalse();
    }

    @Test
    void read_ignoresProfileDependencies() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <artifactId>payment-core</artifactId>
                          <dependencies/>
                          <profiles>
                            <profile>
                              <id>dev</id>
                              <dependencies>
                                <dependency>
                                  <artifactId>lombok</artifactId>
                                  <version>1.0.0</version>
                                </dependency>
                              </dependencies>
                            </profile>
                          </profiles>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies()).isEmpty();
    }

    @Test
    void read_bomImportWithVersionIsExplicit() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <artifactId>my-project</artifactId>
                          <dependencies>
                            <dependency>
                              <groupId>org.springframework.boot</groupId>
                              <artifactId>spring-boot-dependencies</artifactId>
                              <version>3.5.14</version>
                              <type>pom</type>
                              <scope>import</scope>
                            </dependency>
                          </dependencies>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies().get(0).explicitVersion())
                .isTrue();
    }

    @Test
    void read_ignoresParentBlock() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <parent>
                            <groupId>com.example</groupId>
                            <artifactId>my-parent</artifactId>
                            <version>1.0.0</version>
                          </parent>
                          <artifactId>payment-core</artifactId>
                          <dependencies/>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies()).isEmpty();
    }

    @Test
    void read_ignoresPluginClasspathDependencies() throws Exception {
        Path pom =
                writePom(
                        """
                        <project>
                          <artifactId>payment-core</artifactId>
                          <dependencies/>
                          <build>
                            <plugins>
                              <plugin>
                                <groupId>org.apache.maven.plugins</groupId>
                                <artifactId>maven-compiler-plugin</artifactId>
                                <version>3.12.1</version>
                                <dependencies>
                                  <dependency>
                                    <groupId>com.example</groupId>
                                    <artifactId>plugin-only-lib</artifactId>
                                    <version>1.0.0</version>
                                  </dependency>
                                </dependencies>
                              </plugin>
                            </plugins>
                          </build>
                        </project>
                        """);

        assertThat(ModulePomReader.read(pom.toFile()).dependencies()).isEmpty();
    }

    @Test
    void read_missingFileThrows() {
        assertThatThrownBy(() -> ModulePomReader.read(tempDir.resolve("missing.xml").toFile()))
                .isInstanceOf(PomReadException.class);
    }

    @Test
    void read_invalidXmlThrows() throws Exception {
        Path pom = tempDir.resolve("pom.xml");
        Files.writeString(pom, "not xml");

        assertThatThrownBy(() -> ModulePomReader.read(pom.toFile()))
                .isInstanceOf(PomReadException.class);
    }

    @Test
    void resolveGroupId_fallsBackToParent() {
        assertThat(ModulePomReader.resolveGroupId(null, null, "com.parent"))
                .isEqualTo("com.parent");
    }

    private Path writePom(String body) throws Exception {
        Path pom = tempDir.resolve("pom.xml");
        Files.writeString(pom, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + body);
        return pom;
    }
}
