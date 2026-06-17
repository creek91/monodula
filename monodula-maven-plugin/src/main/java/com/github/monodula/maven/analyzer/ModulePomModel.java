package com.github.monodula.maven.analyzer;

import java.util.List;

public record ModulePomModel(String artifactId, List<ModulePomDependency> dependencies) {}
