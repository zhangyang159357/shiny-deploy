package io.github.ecsdeploylite.run;

import com.intellij.execution.configurations.ConfigurationFactory;
import com.intellij.execution.configurations.ConfigurationType;
import com.intellij.execution.configurations.RunConfiguration;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

public class EcsDeployConfigurationFactory extends ConfigurationFactory {
    protected EcsDeployConfigurationFactory(ConfigurationType type) {
        super(type);
    }

    @Override
    public @NotNull String getId() {
        return "ECS_DEPLOY_LITE";
    }

    @Override
    public @NotNull RunConfiguration createTemplateConfiguration(@NotNull Project project) {
        return new EcsDeployRunConfiguration(project, this, "ECS Deploy");
    }

    @Override
    public boolean isEditableInDumbMode() {
        return true;
    }
}
