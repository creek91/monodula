package com.github.monodula.maven.analyzer;

public record ModulePomDependency(String groupId, String artifactId, boolean explicitVersion) {}
