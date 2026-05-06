package io.github.ecsdeploylite.run;

import com.intellij.execution.ExecutionException;
import com.intellij.execution.ExecutionResult;
import com.intellij.execution.Executor;
import com.intellij.execution.DefaultExecutionResult;
import com.intellij.execution.configurations.RunProfileState;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.execution.runners.ProgramRunner;
import com.intellij.execution.ui.ConsoleView;
import com.intellij.execution.ui.TextConsoleBuilderFactory;
import io.github.ecsdeploylite.deploy.DeployOperation;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class EcsDeployRunProfileState implements RunProfileState {
    private final ExecutionEnvironment environment;
    private final EcsDeployRunConfiguration configuration;

    protected EcsDeployRunProfileState(@NotNull ExecutionEnvironment environment, EcsDeployRunConfiguration configuration) {
        this.environment = environment;
        this.configuration = configuration;
    }

    @Override
    public @Nullable ExecutionResult execute(Executor executor, @NotNull ProgramRunner<?> runner) throws ExecutionException {
        EcsDeployProfile profile = configuration.resolveProfile();
        DeployOperation operation = configuration.isRestartOnly() ? DeployOperation.RESTART : DeployOperation.DEPLOY;
        ConsoleView console = TextConsoleBuilderFactory.getInstance().createBuilder(environment.getProject()).getConsole();
        EcsDeployProcessHandler handler = new EcsDeployProcessHandler(environment.getProject(), profile, operation);
        console.attachToProcess(handler);
        handler.start();
        return new DefaultExecutionResult(console, handler);
    }
}
