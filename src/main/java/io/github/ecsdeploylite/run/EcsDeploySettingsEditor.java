package io.github.ecsdeploylite.run;

import com.intellij.openapi.options.SettingsEditor;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import io.github.ecsdeploylite.settings.EcsDeploySettingsState;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;
import java.util.Objects;

public class EcsDeploySettingsEditor extends SettingsEditor<EcsDeployRunConfiguration> {
    private final Project project;
    private JPanel panel;
    private JComboBox<String> profileCombo;
    private JBCheckBox restartOnly;

    public EcsDeploySettingsEditor(Project project) {
        this.project = project;
    }

    @Override
    protected void resetEditorFrom(@NotNull EcsDeployRunConfiguration configuration) {
        refreshProfiles();
        profileCombo.setSelectedItem(configuration.getProfileName());
        restartOnly.setSelected(configuration.isRestartOnly());
    }

    @Override
    protected void applyEditorTo(@NotNull EcsDeployRunConfiguration configuration) {
        configuration.setProfileName(Objects.toString(profileCombo.getSelectedItem(), "dev"));
        configuration.setRestartOnly(restartOnly.isSelected());
        configuration.setDeploy(!restartOnly.isSelected());
    }

    @Override
    protected @NotNull JComponent createEditor() {
        panel = new JPanel(new GridBagLayout());
        profileCombo = new JComboBox<>();
        restartOnly = new JBCheckBox("Only restart service; skip build/upload/release switch");
        int row = 0;
        GridBagConstraints l = new GridBagConstraints();
        l.gridx = 0;
        l.gridy = row;
        l.insets = new Insets(6, 0, 6, 8);
        l.anchor = GridBagConstraints.WEST;
        panel.add(new JBLabel("Profile"), l);
        GridBagConstraints f = new GridBagConstraints();
        f.gridx = 1;
        f.gridy = row++;
        f.weightx = 1;
        f.fill = GridBagConstraints.HORIZONTAL;
        f.insets = new Insets(6, 0, 6, 0);
        panel.add(profileCombo, f);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 1;
        c.gridy = row++;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        panel.add(restartOnly, c);
        GridBagConstraints filler = new GridBagConstraints();
        filler.gridx = 0;
        filler.gridy = row;
        filler.weighty = 1;
        filler.fill = GridBagConstraints.VERTICAL;
        panel.add(Box.createVerticalGlue(), filler);
        refreshProfiles();
        return panel;
    }

    private void refreshProfiles() {
        if (profileCombo == null) return;
        profileCombo.removeAllItems();
        for (EcsDeployProfile profile : EcsDeploySettingsState.getInstance(project).settings().profiles) {
            profileCombo.addItem(profile.name);
        }
    }
}
