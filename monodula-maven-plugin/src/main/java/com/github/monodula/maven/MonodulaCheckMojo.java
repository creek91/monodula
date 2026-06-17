package com.github.monodula.maven;

import com.github.monodula.maven.analyzer.DependencyVersionRuleChecker;
import com.github.monodula.maven.analyzer.MavenDependencyAnalyzer;
import com.github.monodula.maven.analyzer.ModuleClassifier;
import com.github.monodula.maven.analyzer.ModulePomCache;
import com.github.monodula.maven.analyzer.ModulePomModel;
import com.github.monodula.maven.analyzer.PomFileResolver;
import com.github.monodula.maven.analyzer.PomReadException;
import com.github.monodula.maven.model.MavenModule;
import com.github.monodula.maven.model.ModuleType;
import com.github.monodula.maven.model.Violation;
import com.github.monodula.maven.model.ViolationReport;
import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

@Mojo(name = "check")
public class MonodulaCheckMojo extends AbstractMojo {

    @Parameter(defaultValue = "${project}", readonly = true)
    private MavenProject project;

    @Parameter(property = "monodula.check.skip", defaultValue = "false")
    private boolean skip;

    @Override
    public void execute() throws MojoFailureException {
        if (skip) {
            getLog().info("monodula:check skipped.");
            return;
        }
        getLog().info("monodula:check - Scanning modules...");

        List<MavenProject> collectedProjects = project.getCollectedProjects();
        if (collectedProjects == null || collectedProjects.isEmpty()) {
            getLog().info("No modules found.");
            return;
        }

        MavenDependencyAnalyzer analyzer = new MavenDependencyAnalyzer();
        List<MavenModule> scannedModules = analyzer.scanModules(project.getFile());
        if (!scannedModules.isEmpty()) {
            getLog().info("Found " + scannedModules.size() + " modules.");
        }

        ViolationReport report = new ViolationReport();

        Set<String> reactorArtifactIds =
                collectedProjects.stream()
                        .map(MavenProject::getArtifactId)
                        .collect(Collectors.toSet());

        runPass1BoundaryRules(analyzer, collectedProjects, reactorArtifactIds, report);
        runPass2DependencyVersions(collectedProjects, report);

        if (report.isClean()) {
            getLog().info("All modules passed.");
        } else {
            for (Violation v : report.getViolations()) {
                logViolation(v);
            }
            if (report.getErrorCount() > 0) {
                throw new MojoFailureException(
                        "Monodula check violations found: " + report.getErrorCount());
            }
        }
    }

    private void runPass1BoundaryRules(
            MavenDependencyAnalyzer analyzer,
            List<MavenProject> collectedProjects,
            Set<String> reactorArtifactIds,
            ViolationReport report) {
        for (MavenProject reactorProject : collectedProjects) {
            String sourceArtifactId = reactorProject.getArtifactId();
            ModuleType sourceType = ModuleClassifier.classify(sourceArtifactId);
            if (sourceType == ModuleType.UNKNOWN) {
                continue;
            }
            MavenModule source = new MavenModule(sourceArtifactId, sourceType);
            String location = PomFileResolver.resolvePomLocation(reactorProject);

            for (var dep : reactorProject.getDependencies()) {
                String targetArtifactId = dep.getArtifactId();
                if (!reactorArtifactIds.contains(targetArtifactId)) {
                    continue;
                }
                ModuleType targetType = ModuleClassifier.classify(targetArtifactId);
                if (targetType == ModuleType.UNKNOWN) {
                    continue;
                }
                MavenModule target = new MavenModule(targetArtifactId, targetType);

                ViolationReport pairReport = analyzer.analyze(source, target, location);
                for (Violation v : pairReport.getViolations()) {
                    report.add(v);
                }
            }
        }
    }

    private void runPass2DependencyVersions(
            List<MavenProject> collectedProjects, ViolationReport report) {
        ModulePomCache cache = new ModulePomCache();
        for (MavenProject reactorProject : collectedProjects) {
            String sourceArtifactId = reactorProject.getArtifactId();
            String pomPath = PomFileResolver.resolvePomLocation(reactorProject);
            File pomFile = PomFileResolver.resolvePomFile(reactorProject);
            DependencyVersionRuleChecker.checkPomReadable(
                    sourceArtifactId, pomFile, pomPath, report);
            if (pomFile == null || !pomFile.isFile()) {
                continue;
            }
            try {
                ModulePomModel model = cache.get(pomFile);
                DependencyVersionRuleChecker.checkModel(model, pomPath, report);
            } catch (PomReadException e) {
                DependencyVersionRuleChecker.addParseViolation(
                        sourceArtifactId, pomPath, report, e);
            }
        }
    }

    private void logViolation(Violation v) {
        String message =
                String.format(
                        "[%s] %s: %s → %s",
                        v.getSeverity(), v.getRuleId(), v.getSourceModule(), v.getTargetModule());
        String description = v.getDescription();
        if (description != null && !description.isBlank()) {
            message = message + " (" + description + ")";
        }
        getLog().error(message);
    }
}
