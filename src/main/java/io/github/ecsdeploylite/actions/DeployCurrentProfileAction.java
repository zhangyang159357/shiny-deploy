package io.github.ecsdeploylite.actions;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import io.github.ecsdeploylite.deploy.DeployLogger;
import io.github.ecsdeploylite.deploy.EcsDeployService;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import io.github.ecsdeploylite.settings.EcsDeploySettingsState;
import org.jetbrains.annotations.NotNull;

public class DeployCurrentProfileAction extends AnAction {
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) return;
        EcsDeployProfile profile = EcsDeploySettingsState.getInstance(project).settings().selectedProfile().copy();
        DeployLogger logger = message -> System.out.println("[ECS Deploy Lite] " + message);
        new Task.Backgroundable(project, "ECS Deploy Lite: deploy " + profile.name, true) {
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                try {
                    EcsDeployService.deploy(project, profile, logger, indicator);
                } catch (Exception ignored) {
                    // Notification is emitted by the service.
                }
            }
        }.queue();
    }
}
