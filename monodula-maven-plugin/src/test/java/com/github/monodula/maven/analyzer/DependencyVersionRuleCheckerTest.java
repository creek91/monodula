package com.github.monodula.maven.analyzer;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.monodula.maven.model.Violation;
import com.github.monodula.maven.model.ViolationReport;
import java.util.List;
import org.junit.jupiter.api.Test;

class DependencyVersionRuleCheckerTest {

    @Test
    void checkModel_addsR008ViolationWithExpectedFields() {
        ViolationReport report = new ViolationReport();
        ModulePomModel model =
                new ModulePomModel(
                        "payment-core",
                        List.of(new ModulePomDependency("org.projectlombok", "lombok", true)));

        DependencyVersionRuleChecker.checkModel(model, "/tmp/payment-core/pom.xml", report);

        assertThat(report.getViolations()).hasSize(1);
        Violation v = report.getViolations().get(0);
        assertThat(v.getRuleId()).isEqualTo("R008");
        assertThat(v.getSourceModule()).isEqualTo("payment-core");
        assertThat(v.getTargetModule()).isEqualTo("org.projectlombok:lombok");
        assertThat(v.getDescription())
                .isEqualTo("declares explicit <version> — manage it in dependencyManagement");
        assertThat(v.getLocation()).isEqualTo("/tmp/payment-core/pom.xml");
        assertThat(v.getSeverity()).isEqualTo("ERROR");
    }

    @Test
    void checkModel_skipsDependenciesWithoutExplicitVersion() {
        ViolationReport report = new ViolationReport();
        ModulePomModel model =
                new ModulePomModel(
                        "payment-core",
                        List.of(new ModulePomDependency("com.example", "common-api", false)));

        DependencyVersionRuleChecker.checkModel(model, "/tmp/pom.xml", report);

        assertThat(report.isClean()).isTrue();
    }

    @Test
    void checkModel_reportsMultipleViolations() {
        ViolationReport report = new ViolationReport();
        ModulePomModel model =
                new ModulePomModel(
                        "payment-core",
                        List.of(
                                new ModulePomDependency("g:a1", "a1", true),
                                new ModulePomDependency("g:a2", "a2", true)));

        DependencyVersionRuleChecker.checkModel(model, "/tmp/pom.xml", report);

        assertThat(report.getViolations()).hasSize(2);
    }

    @Test
    void checkPomReadable_addsR008ParseWhenFileMissing() {
        ViolationReport report = new ViolationReport();

        DependencyVersionRuleChecker.checkPomReadable(
                "payment-core", null, "/tmp/payment-core/pom.xml", report);

        Violation v = report.getViolations().get(0);
        assertThat(v.getRuleId()).isEqualTo("R008-PARSE");
        assertThat(v.getSourceModule()).isEqualTo("payment-core");
        assertThat(v.getTargetModule()).isEqualTo("payment-core");
        assertThat(v.getDescription()).contains("failed to read pom.xml");
        assertThat(v.getLocation()).isEqualTo("/tmp/payment-core/pom.xml");
    }

    @Test
    void addParseViolation_fromPomReadException() {
        ViolationReport report = new ViolationReport();

        DependencyVersionRuleChecker.addParseViolation(
                "my-project",
                "/tmp/my-project/pom.xml",
                report,
                new PomReadException("parse error"));

        assertThat(report.getViolations())
                .singleElement()
                .satisfies(
                        v -> {
                            assertThat(v.getRuleId()).isEqualTo("R008-PARSE");
                            assertThat(v.getLocation()).isEqualTo("/tmp/my-project/pom.xml");
                        });
    }
}
