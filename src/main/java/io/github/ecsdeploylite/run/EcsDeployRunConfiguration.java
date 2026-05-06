package io.github.ecsdeploylite.run;

import com.intellij.execution.ExecutionException;
import com.intellij.execution.Executor;
import com.intellij.execution.configurations.ConfigurationFactory;
import com.intellij.execution.configurations.RunConfigurationBase;
import com.intellij.execution.configurations.RunProfileState;
import com.intellij.execution.configurations.RuntimeConfigurationError;
import com.intellij.execution.configurations.RuntimeConfigurationException;
import com.intellij.execution.runners.ExecutionEnvironment;
import com.intellij.openapi.options.SettingsEditor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.JDOMExternalizerUtil;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import io.github.ecsdeploylite.settings.EcsDeploySettingsState;
import org.jdom.Element;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

@SuppressWarnings("rawtypes")
public class EcsDeployRunConfiguration extends RunConfigurationBase {
    private String profileName = "dev";
    private boolean deploy = true;
    private boolean restartOnly = false;

    protected EcsDeployRunConfiguration(Project project, ConfigurationFactory factory, String name) {
        super(project, factory, name);
    }

    @Override
    public @NotNull SettingsEditor<? extends com.intellij.execution.configurations.RunConfiguration> getConfigurationEditor() {
        return new EcsDeploySettingsEditor(getProject());
    }

    @Override
    public void checkConfiguration() throws RuntimeConfigurationException {
        EcsDeployProfile profile = resolveProfile();
        if (profile == null) throw new RuntimeConfigurationError("Choose an ECS Deploy Lite profile");
        if (profile.host == null || profile.host.isBlank()) throw new RuntimeConfigurationError("Host is required in profile: " + profile.name);
        if (profile.user == null || profile.user.isBlank()) throw new RuntimeConfigurationError("SSH user is required in profile: " + profile.name);
    }

    @Override
    public @Nullable RunProfileState getState(@NotNull Executor executor, @NotNull ExecutionEnvironment environment) throws ExecutionException {
        return new EcsDeployRunProfileState(environment, this);
    }

    @Override
    public void readExternal(@NotNull Element element) {
        super.readExternal(element);
        profileName = Objects.requireNonNullElse(JDOMExternalizerUtil.readField(element, "profileName"), "dev");
        deploy = Boolean.parseBoolean(Objects.requireNonNullElse(JDOMExternalizerUtil.readField(element, "deploy"), "true"));
        restartOnly = Boolean.parseBoolean(Objects.requireNonNullElse(JDOMExternalizerUtil.readField(element, "restartOnly"), "false"));
    }

    @Override
    public void writeExternal(@NotNull Element element) {
        super.writeExternal(element);
        JDOMExternalizerUtil.writeField(element, "profileName", profileName);
        JDOMExternalizerUtil.writeField(element, "deploy", Boolean.toString(deploy));
        JDOMExternalizerUtil.writeField(element, "restartOnly", Boolean.toString(restartOnly));
    }

    public EcsDeployProfile resolveProfile() {
        return EcsDeploySettingsState.getInstance(getProject()).settings().findProfile(profileName).copy();
    }

    public String getProfileName() {
        return profileName;
    }

    public void setProfileName(String profileName) {
        this.profileName = profileName;
    }

    public boolean isDeploy() {
        return deploy;
    }

    public void setDeploy(boolean deploy) {
        this.deploy = deploy;
    }

    public boolean isRestartOnly() {
        return restartOnly;
    }

    public void setRestartOnly(boolean restartOnly) {
        this.restartOnly = restartOnly;
    }
}
