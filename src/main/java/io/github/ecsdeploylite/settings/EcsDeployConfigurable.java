package io.github.ecsdeploylite.settings;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBTextField;
import io.github.ecsdeploylite.config.EcsDeployYamlService;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import io.github.ecsdeploylite.secure.EcsDeployPasswordStore;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class EcsDeployConfigurable implements Configurable {
    private static final String AUTH_LABEL_AGENT = "SSH Agent / OpenSSH config";
    private static final String AUTH_LABEL_KEY = "Private key";
    private static final String AUTH_LABEL_PASSWORD = "Password (sshpass)";

    private final Project project;
    private EcsDeploySettings workingCopy;
    private final Map<String, String> pendingPasswords = new HashMap<>();
    private JPanel root;
    private JComboBox<String> profileCombo;
    private JBTextField nameField;
    private JBTextField hostField;
    private JSpinner portSpinner;
    private JBTextField userField;
    private JComboBox<String> authModeCombo;
    private JBTextField privateKeyField;
    private JPasswordField passwordField;
    private JBCheckBox savePasswordCheck;
    private JBCheckBox batchModeCheck;
    private JBTextField workingDirField;
    private JBTextField buildCommandField;
    private JBTextField artifactField;
    private JBTextField remoteBaseDirField;
    private JBTextField remoteFileNameField;
    private JBCheckBox releaseSymlinkCheck;
    private JSpinner keepReleasesSpinner;
    private JBTextField beforeDeployField;
    private JBTextField afterUploadField;
    private JBTextField restartField;
    private JBTextField stopField;
    private JBTextField healthCheckField;
    private JSpinner healthRetriesSpinner;
    private JSpinner healthIntervalSpinner;
    private JBTextField logCommandField;
    private JBTextField systemdServiceNameField;
    private JBTextField systemdDescriptionField;
    private JBTextField systemdUserField;
    private JBTextField systemdJavaPathField;
    private JBTextField systemdJavaOptionsField;
    private JBTextField systemdEnvironmentField;
    private JSpinner systemdRestartSecSpinner;
    private JBCheckBox confirmBeforeDeployCheck;
    private boolean updating;

    public EcsDeployConfigurable(Project project) {
        this.project = project;
    }

    @Override
    public @Nls String getDisplayName() {
        return "ECS Deploy Lite";
    }

    @Override
    public @Nullable JComponent createComponent() {
        workingCopy = EcsDeploySettingsState.getInstance(project).settings().copy();
        root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        profileCombo = new JComboBox<>();
        JButton addButton = new JButton("Add");
        JButton duplicateButton = new JButton("Duplicate");
        JButton removeButton = new JButton("Remove");
        JButton importButton = new JButton("Import .ecs-deploy.yml");
        JButton exportButton = new JButton("Export .ecs-deploy.yml");
        top.add(new JBLabel("Profile:"));
        top.add(profileCombo);
        top.add(addButton);
        top.add(duplicateButton);
        top.add(removeButton);
        top.add(importButton);
        top.add(exportButton);
        root.add(top, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        JScrollPane scroll = new JScrollPane(form);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        root.add(scroll, BorderLayout.CENTER);

        nameField = new JBTextField();
        hostField = new JBTextField();
        portSpinner = new JSpinner(new SpinnerNumberModel(22, 1, 65535, 1));
        userField = new JBTextField();
        authModeCombo = new JComboBox<>(new String[]{AUTH_LABEL_AGENT, AUTH_LABEL_KEY, AUTH_LABEL_PASSWORD});
        privateKeyField = new JBTextField();
        passwordField = new JPasswordField();
        savePasswordCheck = new JBCheckBox("Save SSH password in IntelliJ PasswordSafe. Passwords are not exported to YAML.");
        batchModeCheck = new JBCheckBox("BatchMode=yes for key/agent auth: fail fast instead of prompting");
        workingDirField = new JBTextField();
        buildCommandField = new JBTextField();
        artifactField = new JBTextField();
        remoteBaseDirField = new JBTextField();
        remoteFileNameField = new JBTextField();
        releaseSymlinkCheck = new JBCheckBox("Use releases/<timestamp> + current symlink");
        keepReleasesSpinner = new JSpinner(new SpinnerNumberModel(5, 0, 100, 1));
        beforeDeployField = new JBTextField();
        afterUploadField = new JBTextField();
        restartField = new JBTextField();
        stopField = new JBTextField();
        healthCheckField = new JBTextField();
        healthRetriesSpinner = new JSpinner(new SpinnerNumberModel(20, 1, 200, 1));
        healthIntervalSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 120, 1));
        logCommandField = new JBTextField();
        systemdServiceNameField = new JBTextField();
        systemdDescriptionField = new JBTextField();
        systemdUserField = new JBTextField();
        systemdJavaPathField = new JBTextField();
        systemdJavaOptionsField = new JBTextField();
        systemdEnvironmentField = new JBTextField();
        systemdRestartSecSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 600, 1));
        confirmBeforeDeployCheck = new JBCheckBox("Ask for confirmation before deploying this profile");

        int row = 0;
        row = section(form, row, "Connection");
        row = field(form, row, "Name", nameField);
        row = field(form, row, "Host", hostField);
        row = field(form, row, "Port", portSpinner);
        row = field(form, row, "User", userField);
        row = field(form, row, "Auth mode", authModeCombo);
        row = field(form, row, "Private key", privateKeyField);
        row = field(form, row, "SSH password", passwordField);
        row = wide(form, row, savePasswordCheck);
        row = wide(form, row, batchModeCheck);
        row = help(form, row, "Password mode uses local sshpass -e. For production, SSH Agent or private key is still recommended.");

        row = section(form, row, "Build");
        row = field(form, row, "Working dir", workingDirField);
        row = field(form, row, "Build command", buildCommandField);
        row = field(form, row, "Artifact path", artifactField);

        row = section(form, row, "Deploy");
        row = field(form, row, "Remote base dir", remoteBaseDirField);
        row = field(form, row, "Remote file name", remoteFileNameField);
        row = wide(form, row, releaseSymlinkCheck);
        row = field(form, row, "Keep releases", keepReleasesSpinner);

        row = section(form, row, "Commands");
        row = field(form, row, "Before deploy", beforeDeployField);
        row = field(form, row, "After upload", afterUploadField);
        row = field(form, row, "Restart", restartField);
        row = field(form, row, "Stop", stopField);
        row = field(form, row, "Health check", healthCheckField);
        row = field(form, row, "Health retries", healthRetriesSpinner);
        row = field(form, row, "Health interval seconds", healthIntervalSpinner);
        row = field(form, row, "Logs", logCommandField);

        row = section(form, row, "systemd");
        row = field(form, row, "Service name", systemdServiceNameField);
        row = field(form, row, "Description", systemdDescriptionField);
        row = field(form, row, "Service user", systemdUserField);
        row = field(form, row, "Java path", systemdJavaPathField);
        row = field(form, row, "Java options", systemdJavaOptionsField);
        row = field(form, row, "Environment", systemdEnvironmentField);
        row = field(form, row, "RestartSec", systemdRestartSecSpinner);
        row = help(form, row, "Generated ExecStart uses: <javaPath> <javaOptions> -jar <remoteBaseDir>/current/<remoteFileName>.");

        row = section(form, row, "Safety");
        row = wide(form, row, confirmBeforeDeployCheck);

        GridBagConstraints filler = new GridBagConstraints();
        filler.gridx = 0;
        filler.gridy = row;
        filler.weighty = 1;
        filler.fill = GridBagConstraints.VERTICAL;
        form.add(Box.createVerticalGlue(), filler);

        profileCombo.addActionListener(e -> {
            if (updating) return;
            saveUiToCurrentProfile();
            workingCopy.selectedProfileName = (String) profileCombo.getSelectedItem();
            loadCurrentProfileToUi();
        });
        addButton.addActionListener(e -> addProfile());
        duplicateButton.addActionListener(e -> duplicateProfile());
        removeButton.addActionListener(e -> removeProfile());
        importButton.addActionListener(e -> importYaml());
        exportButton.addActionListener(e -> exportYaml());
        authModeCombo.addActionListener(e -> updateAuthFields());

        refreshProfileCombo();
        loadCurrentProfileToUi();
        return root;
    }

    @Override
    public boolean isModified() {
        if (root == null) return false;
        saveUiToCurrentProfile();
        EcsDeploySettings actual = EcsDeploySettingsState.getInstance(project).settings();
        return !Objects.equals(workingCopy, actual) || pendingPasswords.values().stream().anyMatch(v -> v != null && !v.isBlank());
    }

    @Override
    public void apply() {
        saveUiToCurrentProfile();
        EcsDeploySettings next = workingCopy.copy();
        EcsDeploySettingsState.getInstance(project).replaceWith(next);
        Map<String, String> passwordsToSave = new HashMap<>(pendingPasswords);
        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            for (EcsDeployProfile profile : next.profiles) {
                if (!profile.savePassword) {
                    EcsDeployPasswordStore.clearPassword(project, profile);
                    continue;
                }
                String password = passwordsToSave.get(profile.name);
                if (password != null && !password.isBlank()) {
                    EcsDeployPasswordStore.savePassword(project, profile, password);
                }
            }
        });
        pendingPasswords.clear();
        passwordField.setText("");
    }

    @Override
    public void reset() {
        workingCopy = EcsDeploySettingsState.getInstance(project).settings().copy();
        pendingPasswords.clear();
        if (root != null) {
            refreshProfileCombo();
            loadCurrentProfileToUi();
        }
    }

    @Override
    public void disposeUIResources() {
        root = null;
    }

    private int section(JPanel panel, int row, String text) {
        JBLabel label = new JBLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = row;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(row == 0 ? 0 : 14, 0, 6, 0);
        panel.add(label, c);
        return row + 1;
    }

    private int field(JPanel panel, int row, String label, JComponent component) {
        GridBagConstraints l = new GridBagConstraints();
        l.gridx = 0;
        l.gridy = row;
        l.anchor = GridBagConstraints.WEST;
        l.insets = new Insets(3, 0, 3, 8);
        panel.add(new JBLabel(label), l);

        GridBagConstraints f = new GridBagConstraints();
        f.gridx = 1;
        f.gridy = row;
        f.weightx = 1;
        f.fill = GridBagConstraints.HORIZONTAL;
        f.insets = new Insets(3, 0, 3, 0);
        panel.add(component, f);
        return row + 1;
    }

    private int wide(JPanel panel, int row, JComponent component) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 1;
        c.gridy = row;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(3, 0, 3, 0);
        panel.add(component, c);
        return row + 1;
    }

    private int help(JPanel panel, int row, String text) {
        JBLabel label = new JBLabel(text);
        label.setFont(label.getFont().deriveFont(Font.ITALIC));
        return wide(panel, row, label);
    }

    private void refreshProfileCombo() {
        updating = true;
        profileCombo.removeAllItems();
        workingCopy.ensureDefaults();
        for (EcsDeployProfile profile : workingCopy.profiles) {
            profileCombo.addItem(profile.name);
        }
        profileCombo.setSelectedItem(workingCopy.selectedProfileName);
        updating = false;
    }

    private void loadCurrentProfileToUi() {
        updating = true;
        EcsDeployProfile p = workingCopy.selectedProfile();
        nameField.setText(n(p.name));
        hostField.setText(n(p.host));
        portSpinner.setValue(p.port);
        userField.setText(n(p.user));
        authModeCombo.setSelectedItem(labelForAuthMode(p.normalizedAuthMode()));
        privateKeyField.setText(n(p.privateKeyPath));
        passwordField.setText("");
        savePasswordCheck.setSelected(p.savePassword);
        batchModeCheck.setSelected(p.batchMode);
        workingDirField.setText(n(p.localWorkingDir));
        buildCommandField.setText(n(p.buildCommand));
        artifactField.setText(n(p.artifactPath));
        remoteBaseDirField.setText(n(p.remoteBaseDir));
        remoteFileNameField.setText(n(p.remoteFileName));
        releaseSymlinkCheck.setSelected(p.useReleaseSymlink);
        keepReleasesSpinner.setValue(p.keepReleases);
        beforeDeployField.setText(n(p.beforeDeployCommand));
        afterUploadField.setText(n(p.afterUploadCommand));
        restartField.setText(n(p.restartCommand));
        stopField.setText(n(p.stopCommand));
        healthCheckField.setText(n(p.healthCheckCommand));
        healthRetriesSpinner.setValue(p.healthCheckRetries);
        healthIntervalSpinner.setValue(p.healthCheckIntervalSeconds);
        logCommandField.setText(n(p.logCommand));
        systemdServiceNameField.setText(n(p.systemdServiceName));
        systemdDescriptionField.setText(n(p.systemdDescription));
        systemdUserField.setText(n(p.systemdUser));
        systemdJavaPathField.setText(n(p.systemdJavaPath));
        systemdJavaOptionsField.setText(n(p.systemdJavaOptions));
        systemdEnvironmentField.setText(n(p.systemdEnvironment));
        systemdRestartSecSpinner.setValue(p.systemdRestartSec);
        confirmBeforeDeployCheck.setSelected(p.confirmBeforeDeploy);
        updating = false;
        updateAuthFields();
    }

    private void saveUiToCurrentProfile() {
        if (workingCopy == null || updating) return;
        EcsDeployProfile p = workingCopy.selectedProfile();
        String oldName = p.name;
        p.name = text(nameField, "dev");
        p.host = text(hostField, "");
        p.port = (Integer) portSpinner.getValue();
        p.user = text(userField, "deploy");
        p.authMode = authModeForLabel((String) authModeCombo.getSelectedItem());
        p.useSshAgent = EcsDeployProfile.AUTH_SSH_AGENT.equals(p.authMode);
        p.privateKeyPath = text(privateKeyField, "");
        p.savePassword = savePasswordCheck.isSelected();
        p.batchMode = batchModeCheck.isSelected();
        p.localWorkingDir = text(workingDirField, "$PROJECT_DIR$");
        p.buildCommand = text(buildCommandField, "");
        p.artifactPath = text(artifactField, "build/libs/*.jar");
        p.remoteBaseDir = text(remoteBaseDirField, "/opt/apps/my-app");
        p.remoteFileName = text(remoteFileNameField, "app.jar");
        p.useReleaseSymlink = releaseSymlinkCheck.isSelected();
        p.keepReleases = (Integer) keepReleasesSpinner.getValue();
        p.beforeDeployCommand = text(beforeDeployField, "");
        p.afterUploadCommand = text(afterUploadField, "");
        p.restartCommand = text(restartField, "");
        p.stopCommand = text(stopField, "");
        p.healthCheckCommand = text(healthCheckField, "");
        p.healthCheckRetries = (Integer) healthRetriesSpinner.getValue();
        p.healthCheckIntervalSeconds = (Integer) healthIntervalSpinner.getValue();
        p.logCommand = text(logCommandField, "");
        p.systemdServiceName = text(systemdServiceNameField, p.name);
        p.systemdDescription = text(systemdDescriptionField, p.systemdServiceName + " service");
        p.systemdUser = text(systemdUserField, p.user);
        p.systemdJavaPath = text(systemdJavaPathField, "/usr/bin/java");
        p.systemdJavaOptions = text(systemdJavaOptionsField, "");
        p.systemdEnvironment = text(systemdEnvironmentField, "");
        p.systemdRestartSec = (Integer) systemdRestartSecSpinner.getValue();
        p.confirmBeforeDeploy = confirmBeforeDeployCheck.isSelected();
        String password = new String(passwordField.getPassword());
        if (!password.isBlank()) {
            pendingPasswords.put(p.name, password);
        }
        if (Objects.equals(workingCopy.selectedProfileName, oldName)) {
            workingCopy.selectedProfileName = p.name;
        }
        if (!Objects.equals(oldName, p.name)) {
            String pending = pendingPasswords.remove(oldName);
            if (pending != null) pendingPasswords.put(p.name, pending);
            refreshProfileCombo();
            profileCombo.setSelectedItem(p.name);
        }
    }

    private void addProfile() {
        saveUiToCurrentProfile();
        EcsDeployProfile profile = EcsDeployProfile.sample();
        profile.name = uniqueName("new-profile");
        profile.systemdServiceName = profile.name;
        profile.systemdDescription = profile.name + " service";
        workingCopy.profiles.add(profile);
        workingCopy.selectedProfileName = profile.name;
        refreshProfileCombo();
        loadCurrentProfileToUi();
    }

    private void duplicateProfile() {
        saveUiToCurrentProfile();
        EcsDeployProfile copy = workingCopy.selectedProfile().copy();
        copy.name = uniqueName(copy.name + "-copy");
        copy.systemdServiceName = copy.name;
        workingCopy.profiles.add(copy);
        workingCopy.selectedProfileName = copy.name;
        refreshProfileCombo();
        loadCurrentProfileToUi();
    }

    private void removeProfile() {
        saveUiToCurrentProfile();
        if (workingCopy.profiles.size() <= 1) {
            return;
        }
        String selected = workingCopy.selectedProfileName;
        workingCopy.profiles = new ArrayList<>(workingCopy.profiles.stream().filter(p -> !Objects.equals(p.name, selected)).toList());
        pendingPasswords.remove(selected);
        workingCopy.selectedProfileName = workingCopy.profiles.get(0).name;
        refreshProfileCombo();
        loadCurrentProfileToUi();
    }

    private void importYaml() {
        saveUiToCurrentProfile();
        JFileChooser chooser = yamlChooser();
        int result = chooser.showOpenDialog(root);
        if (result != JFileChooser.APPROVE_OPTION) return;
        try {
            String yaml = Files.readString(chooser.getSelectedFile().toPath(), StandardCharsets.UTF_8);
            workingCopy = EcsDeployYamlService.fromYaml(yaml);
            pendingPasswords.clear();
            refreshProfileCombo();
            loadCurrentProfileToUi();
            JOptionPane.showMessageDialog(root, "Imported " + chooser.getSelectedFile().getName() + ". Click Apply to save.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(root, "Import failed: " + ex.getMessage(), "ECS Deploy Lite", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportYaml() {
        saveUiToCurrentProfile();
        JFileChooser chooser = yamlChooser();
        int result = chooser.showSaveDialog(root);
        if (result != JFileChooser.APPROVE_OPTION) return;
        try {
            Files.writeString(chooser.getSelectedFile().toPath(), EcsDeployYamlService.toYaml(workingCopy), StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(root, "Exported to " + chooser.getSelectedFile().getAbsolutePath() + ". Passwords were not exported.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(root, "Export failed: " + ex.getMessage(), "ECS Deploy Lite", JOptionPane.ERROR_MESSAGE);
        }
    }

    private JFileChooser yamlChooser() {
        File base = project.getBasePath() == null ? new File(System.getProperty("user.home")) : new File(project.getBasePath());
        JFileChooser chooser = new JFileChooser(base);
        chooser.setSelectedFile(new File(base, ".ecs-deploy.yml"));
        return chooser;
    }

    private void updateAuthFields() {
        boolean password = Objects.equals(authModeCombo.getSelectedItem(), AUTH_LABEL_PASSWORD);
        boolean key = Objects.equals(authModeCombo.getSelectedItem(), AUTH_LABEL_KEY);
        privateKeyField.setEnabled(key);
        passwordField.setEnabled(password);
        savePasswordCheck.setEnabled(password);
        batchModeCheck.setEnabled(!password);
    }

    private String uniqueName(String base) {
        String candidate = base;
        int i = 2;
        while (workingCopy.findProfileOrNull(candidate) != null) {
            candidate = base + "-" + i++;
        }
        return candidate;
    }

    private static String labelForAuthMode(String mode) {
        if (EcsDeployProfile.AUTH_PASSWORD.equals(mode)) return AUTH_LABEL_PASSWORD;
        if (EcsDeployProfile.AUTH_PRIVATE_KEY.equals(mode)) return AUTH_LABEL_KEY;
        return AUTH_LABEL_AGENT;
    }

    private static String authModeForLabel(String label) {
        if (AUTH_LABEL_PASSWORD.equals(label)) return EcsDeployProfile.AUTH_PASSWORD;
        if (AUTH_LABEL_KEY.equals(label)) return EcsDeployProfile.AUTH_PRIVATE_KEY;
        return EcsDeployProfile.AUTH_SSH_AGENT;
    }

    private static String n(String value) {
        return value == null ? "" : value;
    }

    private static String text(JBTextField field, String fallback) {
        String value = field.getText();
        if (value == null || value.isBlank()) return fallback;
        return value.trim();
    }
}
