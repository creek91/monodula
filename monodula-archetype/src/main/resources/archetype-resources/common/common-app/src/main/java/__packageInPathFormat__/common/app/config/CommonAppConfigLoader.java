package ${package}.common.app.config;

import ${package}.common.core.config.ModuleConfigLoader;

public class CommonAppConfigLoader extends ModuleConfigLoader {
    @Override
    protected String getBaseName() {
        return "common-app-config";
    }
}
