package io.github.ecsdeploylite.run;

import com.intellij.execution.process.ProcessHandler;
import com.intellij.execution.process.ProcessOutputTypes;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.progress.EmptyProgressIndicator;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.project.Project;
import io.github.ecsdeploylite.deploy.DeployLogger;
import io.github.ecsdeploylite.deploy.DeployOperation;
import io.github.ecsdeploylite.deploy.EcsDeployService;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import org.jetbrains.annotations.Nullable;

import java.io.OutputStream;
import java.util.concurrent.atomic.AtomicBoolean;

public class EcsDeployProcessHandler extends ProcessHandler {
    private final Project project;
    private final EcsDeployProfile profile;
    private final DeployOperation operation;
    private final AtomicBoolean destroyed = new AtomicBoolean(false);

    public EcsDeployProcessHandler(Project project, EcsDeployProfile profile, DeployOperation operation) {
        this.project = project;
        this.profile = profile;
        this.operation = operation;
    }

    public void start() {
        startNotify();
        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            int exit = 0;
            DeployLogger logger = message -> notifyTextAvailable(message + "\n", ProcessOutputTypes.STDOUT);
            ProgressIndicator indicator = new EmptyProgressIndicator();
            try {
                switch (operation) {
                    case DEPLOY -> EcsDeployService.deploy(project, profile, logger, indicator);
                    case RESTART -> EcsDeployService.restart(project, profile, logger, indicator);
                    case ROLLBACK -> EcsDeployService.rollback(project, profile, logger, indicator);
                    case TEST_CONNECTION -> EcsDeployService.testConnection(project, profile, logger, indicator);
                    case INSTALL_SYSTEMD -> EcsDeployService.installSystemd(project, profile, logger, indicator);
                }
            } catch (Exception e) {
                exit = 1;
                notifyTextAvailable("ERROR: " + e.getMessage() + "\n", ProcessOutputTypes.STDERR);
            } finally {
                if (!destroyed.get()) {
                    notifyProcessTerminated(exit);
                }
            }
        });
    }

    @Override
    protected void destroyProcessImpl() {
        destroyed.set(true);
        notifyProcessTerminated(143);
    }

    @Override
    protected void detachProcessImpl() {
        destroyProcessImpl();
    }

    @Override
    public boolean detachIsDefault() {
        return false;
    }

    @Override
    public @Nullable OutputStream getProcessInput() {
        return null;
    }
}
