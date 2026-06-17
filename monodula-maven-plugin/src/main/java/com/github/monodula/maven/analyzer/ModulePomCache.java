package com.github.monodula.maven.analyzer;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class ModulePomCache {

    private final Map<File, ModulePomModel> cache = new HashMap<>();

    public ModulePomModel get(File pomFile) throws PomReadException {
        File key = pomFile.getAbsoluteFile();
        ModulePomModel cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        ModulePomModel model = ModulePomReader.read(key);
        cache.put(key, model);
        return model;
    }
}
