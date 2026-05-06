package io.github.ecsdeploylite.settings;

import io.github.ecsdeploylite.model.EcsDeployProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class EcsDeploySettings {
    public String selectedProfileName = "dev";
    public List<EcsDeployProfile> profiles = new ArrayList<>();

    public EcsDeploySettings() {
    }

    public void ensureDefaults() {
        if (profiles == null) {
            profiles = new ArrayList<>();
        }
        if (profiles.isEmpty()) {
            profiles.add(EcsDeployProfile.sample());
        }
        if (selectedProfileName == null || selectedProfileName.isBlank()) {
            selectedProfileName = profiles.get(0).name;
        }
    }

    public EcsDeployProfile findProfileOrNull(String name) {
        ensureDefaults();
        if (name != null) {
            for (EcsDeployProfile profile : profiles) {
                if (Objects.equals(profile.name, name)) {
                    return profile;
                }
            }
        }
        return null;
    }

    public EcsDeployProfile findProfile(String name) {
        EcsDeployProfile found = findProfileOrNull(name);
        return found != null ? found : profiles.get(0);
    }

    public EcsDeployProfile selectedProfile() {
        return findProfile(selectedProfileName);
    }

    public EcsDeploySettings copy() {
        EcsDeploySettings copy = new EcsDeploySettings();
        copy.selectedProfileName = selectedProfileName;
        copy.profiles = new ArrayList<>();
        ensureDefaults();
        for (EcsDeployProfile profile : profiles) {
            copy.profiles.add(profile.copy());
        }
        copy.ensureDefaults();
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EcsDeploySettings that)) return false;
        return Objects.equals(selectedProfileName, that.selectedProfileName) && Objects.equals(profiles, that.profiles);
    }

    @Override
    public int hashCode() {
        return Objects.hash(selectedProfileName, profiles);
    }
}
