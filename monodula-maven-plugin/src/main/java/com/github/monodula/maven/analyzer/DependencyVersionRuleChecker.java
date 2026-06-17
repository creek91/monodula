package com.github.monodula.maven.analyzer;

import com.github.monodula.maven.model.Violation;
import com.github.monodula.maven.model.ViolationReport;
import java.io.File;

public final class DependencyVersionRuleChecker {

    private static final String R008 = "R008";
    private static final String R008_PARSE = "R008-PARSE";
    private static final String VERSION_MSG =
            "declares explicit <version> — manage it in dependencyManagement";

    private DependencyVersionRuleChecker() {}

    public static void checkPomReadable(
            String sourceArtifactId, File pomFile, String pomLocation, ViolationReport report) {
        if (pomFile == null || !pomFile.isFile()) {
            addParseViolation(sourceArtifactId, pomLocation, report);
        }
    }

    public static void checkModel(ModulePomModel model, String pomPath, ViolationReport report) {
        String source = model.artifactId();
        for (ModulePomDependency dep : model.dependencies()) {
            if (dep.explicitVersion()) {
                report.add(
                        new Violation(
                                R008,
                                VERSION_MSG,
                                "ERROR",
                                source,
                                dep.groupId() + ":" + dep.artifactId(),
                                pomPath));
            }
        }
    }

    public static void addParseViolation(
            String sourceArtifactId, String pomPath, ViolationReport report) {
        report.add(
                new Violation(
                        R008_PARSE,
                        "failed to read pom.xml: " + pomPath,
                        "ERROR",
                        sourceArtifactId,
                        sourceArtifactId,
                        pomPath));
    }

    public static void addParseViolation(
            String sourceArtifactId,
            String pomPath,
            ViolationReport report,
            PomReadException ignored) {
        report.add(
                new Violation(
                        R008_PARSE,
                        "failed to read pom.xml: " + pomPath,
                        "ERROR",
                        sourceArtifactId,
                        sourceArtifactId,
                        pomPath));
    }
}
