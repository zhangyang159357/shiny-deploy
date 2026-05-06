package io.github.ecsdeploylite.settings;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@State(name = "EcsDeploySettings", storages = @Storage("ecsDeploy.xml"))
@Service(Service.Level.PROJECT)
public final class EcsDeploySettingsState implements PersistentStateComponent<EcsDeploySettings> {
    private EcsDeploySettings state = new EcsDeploySettings();

    public static EcsDeploySettingsState getInstance(Project project) {
        return project.getService(EcsDeploySettingsState.class);
    }

    @Override
    public @Nullable EcsDeploySettings getState() {
        state.ensureDefaults();
        return state;
    }

    @Override
    public void loadState(@NotNull EcsDeploySettings state) {
        this.state = state;
        this.state.ensureDefaults();
    }

    public EcsDeploySettings settings() {
        state.ensureDefaults();
        return state;
    }

    public void replaceWith(EcsDeploySettings next) {
        this.state = next == null ? new EcsDeploySettings() : next;
        this.state.ensureDefaults();
    }
}
