package com.github.monodula.maven.analyzer;

import java.io.File;
import org.apache.maven.project.MavenProject;

public final class PomFileResolver {

    private PomFileResolver() {}

    public static File resolvePomFile(MavenProject project) {
        File file = project.getFile();
        if (file != null) {
            return file;
        }
        File basedir = project.getBasedir();
        if (basedir != null) {
            return new File(basedir, "pom.xml");
        }
        return null;
    }

    /**
     * Absolute path for violation {@code location}; uses basedir/pom.xml when {@code getFile()} is
     * null.
     */
    public static String resolvePomLocation(MavenProject project) {
        File file = project.getFile();
        if (file != null) {
            return file.getAbsolutePath();
        }
        File basedir = project.getBasedir();
        if (basedir != null) {
            return new File(basedir, "pom.xml").getAbsolutePath();
        }
        return "unknown";
    }
}
