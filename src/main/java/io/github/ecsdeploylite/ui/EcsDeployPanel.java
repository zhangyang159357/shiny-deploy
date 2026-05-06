package io.github.ecsdeploylite.ui;

import com.intellij.openapi.options.ShowSettingsUtil;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBScrollPane;
import io.github.ecsdeploylite.deploy.DeployLogger;
import io.github.ecsdeploylite.deploy.DeployOperation;
import io.github.ecsdeploylite.deploy.EcsDeployService;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import io.github.ecsdeploylite.settings.EcsDeploySettings;
import io.github.ecsdeploylite.settings.EcsDeploySettingsState;
import org.jetbrains.annotations.NotNull;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Objects;

public class EcsDeployPanel extends JPanel {
    private final Project project;
    private final JComboBox<EcsDeployProfile> profileCombo = new JComboBox<>();
    private final JTextArea console = new JTextArea();
    private final JBLabel summary = new JBLabel();
    private Process logProcess;

    public EcsDeployPanel(Project project) {
        super(new BorderLayout(8, 8));
        this.project = project;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        buildUi();
        reloadProfiles();
    }

    private void buildUi() {
        JPanel header = new JPanel(new BorderLayout(6, 6));
        JPanel profileLine = new JPanel(new BorderLayout(6, 6));
        profileLine.add(new JBLabel("Profile:"), BorderLayout.WEST);
        profileLine.add(profileCombo, BorderLayout.CENTER);
        JButton settingsButton = new JButton("Settings");
        settingsButton.addActionListener(e -> ShowSettingsUtil.getInstance().showSettingsDialog(project, "ECS Deploy Lite"));
        profileLine.add(settingsButton, BorderLayout.EAST);
        header.add(profileLine, BorderLayout.NORTH);
        header.add(summary, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(3, 3, 6, 6));
        JButton deploy = new JButton("Deploy");
        JButton restart = new JButton("Restart");
        JButton logs = new JButton("View Logs");
        JButton stopLogs = new JButton("Stop Logs");
        JButton rollback = new JButton("Rollback");
        JButton test = new JButton("Test SSH");
        JButton previewSystemd = new JButton("Preview systemd");
        JButton installSystemd = new JButton("Install systemd");
        JButton refresh = new JButton("Refresh");
        actions.add(deploy);
        actions.add(restart);
        actions.add(logs);
        actions.add(stopLogs);
        actions.add(rollback);
        actions.add(test);
        actions.add(previewSystemd);
        actions.add(installSystemd);
        actions.add(refresh);
        header.add(actions, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        console.setEditable(false);
        console.setLineWrap(false);
        console.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        add(new JBScrollPane(console), BorderLayout.CENTER);

        profileCombo.addActionListener(e -> {
            EcsDeployProfile p = selectedProfile();
            if (p != null) {
                EcsDeploySettingsState.getInstance(project).settings().selectedProfileName = p.name;
                updateSummary(p);
            }
        });
        deploy.addActionListener(e -> runOperation(DeployOperation.DEPLOY));
        restart.addActionListener(e -> runOperation(DeployOperation.RESTART));
        rollback.addActionListener(e -> runOperation(DeployOperation.ROLLBACK));
        test.addActionListener(e -> runOperation(DeployOperation.TEST_CONNECTION));
        logs.addActionListener(e -> startLogs());
        stopLogs.addActionListener(e -> stopLogs());
        previewSystemd.addActionListener(e -> previewSystemd());
        installSystemd.addActionListener(e -> runOperation(DeployOperation.INSTALL_SYSTEMD));
        refresh.addActionListener(e -> reloadProfiles());
    }

    public void reloadProfiles() {
        profileCombo.removeAllItems();
        EcsDeploySettings settings = EcsDeploySettingsState.getInstance(project).settings();
        settings.ensureDefaults();
        for (EcsDeployProfile profile : settings.profiles) {
            profileCombo.addItem(profile.copy());
        }
        EcsDeployProfile selected = settings.findProfile(settings.selectedProfileName);
        for (int i = 0; i < profileCombo.getItemCount(); i++) {
            if (Objects.equals(profileCombo.getItemAt(i).name, selected.name)) {
                profileCombo.setSelectedIndex(i);
                break;
            }
        }
        updateSummary(selectedProfile());
    }

    private EcsDeployProfile selectedProfile() {
        EcsDeployProfile item = (EcsDeployProfile) profileCombo.getSelectedItem();
        return item == null ? null : item.copy();
    }

    private void updateSummary(EcsDeployProfile p) {
        if (p == null) {
            summary.setText("No profile configured");
            return;
        }
        summary.setText("<html>" + p.user + "@" + (p.host == null || p.host.isBlank() ? "<b>host missing</b>" : p.host)
                + ":" + p.port + " → " + p.remoteBaseDir
                + "<br/>Artifact: " + p.artifactPath
                + "<br/>Auth: " + p.normalizedAuthMode() + " / systemd: " + p.systemdServiceName + "</html>");
    }

    private void runOperation(DeployOperation operation) {
        EcsDeployProfile profile = selectedProfile();
        if (profile == null) return;
        if (operation == DeployOperation.DEPLOY && profile.confirmBeforeDeploy) {
            int result = JOptionPane.showConfirmDialog(this,
                    "Deploy profile '" + profile.name + "' to " + profile.host + "?",
                    "Confirm ECS Deploy", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (result != JOptionPane.OK_OPTION) return;
        }
        if (operation == DeployOperation.INSTALL_SYSTEMD) {
            int result = JOptionPane.showConfirmDialog(this,
                    "Install/overwrite systemd service '" + profile.systemdServiceName + "' on " + profile.host + "?\nThis requires sudo permission on the ECS host.",
                    "Install systemd", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (result != JOptionPane.OK_OPTION) return;
        }
        clearConsole();
        DeployLogger logger = uiLogger();
        new Task.Backgroundable(project, "ECS Deploy Lite: " + operation.name().toLowerCase(), true) {
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                try {
                    switch (operation) {
                        case DEPLOY -> EcsDeployService.deploy(project, profile, logger, indicator);
                        case RESTART -> EcsDeployService.restart(project, profile, logger, indicator);
                        case ROLLBACK -> EcsDeployService.rollback(project, profile, logger, indicator);
                        case TEST_CONNECTION -> EcsDeployService.testConnection(project, profile, logger, indicator);
                        case INSTALL_SYSTEMD -> EcsDeployService.installSystemd(project, profile, logger, indicator);
                    }
                } catch (Exception ignored) {
                    // Details are already written to the console and notification balloon.
                }
            }
        }.queue();
    }

    private void previewSystemd() {
        EcsDeployProfile profile = selectedProfile();
        if (profile == null) return;
        try {
            JTextArea area = new JTextArea(EcsDeployService.generateSystemdUnit(profile), 24, 90);
            area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            area.setCaretPosition(0);
            JOptionPane.showMessageDialog(this, new JBScrollPane(area), "Generated systemd service", JOptionPane.PLAIN_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "ECS Deploy Lite", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void startLogs() {
        EcsDeployProfile profile = selectedProfile();
        if (profile == null) return;
        stopLogs();
        DeployLogger logger = uiLogger();
        try {
            logProcess = EcsDeployService.startLogs(project, profile, logger);
        } catch (IOException | RuntimeException | io.github.ecsdeploylite.deploy.EcsDeployException e) {
            logger.error(e.getMessage());
        }
    }

    private void stopLogs() {
        if (logProcess != null && logProcess.isAlive()) {
            logProcess.destroy();
            append("\n[logs stopped]\n");
        }
        logProcess = null;
    }

    private void clearConsole() {
        console.setText("ECS Deploy Lite " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) + "\n");
    }

    private DeployLogger uiLogger() {
        return message -> SwingUtilities.invokeLater(() -> append(message + "\n"));
    }

    private void append(String text) {
        console.append(text);
        console.setCaretPosition(console.getDocument().getLength());
    }
}
