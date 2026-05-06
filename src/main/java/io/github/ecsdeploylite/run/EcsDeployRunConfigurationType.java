package io.github.ecsdeploylite.run;

import com.intellij.execution.configurations.ConfigurationFactory;
import com.intellij.execution.configurations.ConfigurationTypeBase;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.util.NotNullLazyValue;

public class EcsDeployRunConfigurationType extends ConfigurationTypeBase {
    public static final String ID = "EcsDeployLiteRunConfiguration";

    public EcsDeployRunConfigurationType() {
        super(ID, "ECS Deploy", "Deploy to ECS via SSH/SCP", NotNullLazyValue.createValue(() -> AllIcons.RunConfigurations.Application));
        addFactory(new EcsDeployConfigurationFactory(this));
    }

    public ConfigurationFactory factory() {
        return getConfigurationFactories()[0];
    }
}
