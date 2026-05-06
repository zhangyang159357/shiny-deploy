package io.github.ecsdeploylite.deploy;

import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.Project;
import io.github.ecsdeploylite.model.EcsDeployProfile;
import io.github.ecsdeploylite.secure.EcsDeployPasswordStore;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EcsDeployService {
    private EcsDeployService() {
    }

    public static void deploy(Project project, EcsDeployProfile profile, DeployLogger logger, ProgressIndicator indicator)
            throws EcsDeployException {
        EcsDeployProfile p = profile.copy();
        validate(p);
        String version = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
        Path workingDir = PathUtil.resolveAgainstProject(project, p.localWorkingDir);

        try {
            step(indicator, logger, 0.05, "检查 SSH 连接");
            testConnection(project, p, logger, indicator);

            if (!p.beforeDeployCommand.isBlank()) {
                step(indicator, logger, 0.12, "执行部署前远程命令");
                requireOk(ssh(project, p, p.beforeDeployCommand, workingDir, logger), "beforeDeployCommand failed");
            }

            if (!p.buildCommand.isBlank()) {
                step(indicator, logger, 0.20, "执行本地构建");
                requireOk(CommandExecutor.runShell(p.buildCommand, workingDir, logger), "Build command failed");
            }

            step(indicator, logger, 0.38, "查找构建产物");
            Path artifact = GlobResolver.resolveLatest(project, p.artifactPath);
            logger.success("Artifact: " + artifact + " (" + Files.size(artifact) / 1024 / 1024 + " MB)");

            String base = PathUtil.trimTrailingSlash(p.remoteBaseDir);
            String releaseDir = p.useReleaseSymlink ? base + "/releases/" + version : base;
            String remoteFileName = p.remoteFileName == null || p.remoteFileName.isBlank()
                    ? artifact.getFileName().toString()
                    : p.remoteFileName.trim();
            String remoteTmp = releaseDir + "/" + remoteFileName + ".uploading";
            String remoteFinal = releaseDir + "/" + remoteFileName;

            step(indicator, logger, 0.48, "创建远程目录");
            requireOk(ssh(project, p, "mkdir -p " + PathUtil.shellQuote(releaseDir), workingDir, logger), "Failed to create remote directory");

            step(indicator, logger, 0.58, "上传产物到 ECS");
            requireOk(scpUpload(project, p, artifact, remoteTmp, workingDir, logger), "Upload failed");

            step(indicator, logger, 0.70, "发布当前版本");
            String publishCommand = "mv " + PathUtil.shellQuote(remoteTmp) + " " + PathUtil.shellQuote(remoteFinal);
            if (p.useReleaseSymlink) {
                publishCommand += " && ln -sfn " + PathUtil.shellQuote(releaseDir) + " " + PathUtil.shellQuote(base + "/current");
            }
            requireOk(ssh(project, p, publishCommand, workingDir, logger), "Failed to switch release");

            if (!p.afterUploadCommand.isBlank()) {
                step(indicator, logger, 0.80, "执行部署后命令");
                requireOk(ssh(project, p, p.afterUploadCommand, workingDir, logger), "afterUploadCommand failed");
            }

            if (!p.healthCheckCommand.isBlank()) {
                step(indicator, logger, 0.88, "执行健康检查");
                healthCheck(project, p, workingDir, logger, indicator);
            }

            if (p.useReleaseSymlink && p.keepReleases > 0) {
                step(indicator, logger, 0.96, "清理旧版本");
                cleanupReleases(project, p, workingDir, logger);
            }

            indicator.setFraction(1.0);
            logger.success("部署完成：" + p.name + " → " + version);
            notify(project, "ECS Deploy Lite", "部署完成：" + p.name, NotificationType.INFORMATION);
        } catch (Exception e) {
            logger.error(e.getMessage());
            notify(project, "ECS Deploy Lite 部署失败", e.getMessage(), NotificationType.ERROR);
            if (e instanceof EcsDeployException) throw (EcsDeployException) e;
            throw new EcsDeployException(e.getMessage(), e);
        }
    }

    public static void restart(Project project, EcsDeployProfile profile, DeployLogger logger, ProgressIndicator indicator) throws EcsDeployException {
        try {
            validate(profile);
            step(indicator, logger, 0.2, "检查 SSH 连接");
            testConnection(project, profile, logger, indicator);
            step(indicator, logger, 0.5, "执行重启命令");
            Path workingDir = PathUtil.resolveAgainstProject(project, profile.localWorkingDir);
            requireOk(ssh(project, profile, profile.restartCommand, workingDir, logger), "Restart failed");
            if (!profile.healthCheckCommand.isBlank()) {
                healthCheck(project, profile, workingDir, logger, indicator);
            }
            logger.success("重启完成：" + profile.name);
            notify(project, "ECS Deploy Lite", "重启完成：" + profile.name, NotificationType.INFORMATION);
        } catch (Exception e) {
            logger.error(e.getMessage());
            notify(project, "ECS Deploy Lite 重启失败", e.getMessage(), NotificationType.ERROR);
            if (e instanceof EcsDeployException) throw (EcsDeployException) e;
            throw new EcsDeployException(e.getMessage(), e);
        }
    }

    public static void rollback(Project project, EcsDeployProfile profile, DeployLogger logger, ProgressIndicator indicator) throws EcsDeployException {
        try {
            validate(profile);
            Path workingDir = PathUtil.resolveAgainstProject(project, profile.localWorkingDir);
            String base = PathUtil.trimTrailingSlash(profile.remoteBaseDir);
            step(indicator, logger, 0.2, "检查 SSH 连接");
            testConnection(project, profile, logger, indicator);
            step(indicator, logger, 0.5, "切换到上一个 release");
            String command = String.join(" && ",
                    "cd " + PathUtil.shellQuote(base),
                    "prev=$(ls -1dt releases/* 2>/dev/null | sed -n '2p')",
                    "test -n \"$prev\"",
                    "ln -sfn \"$PWD/$prev\" current",
                    "echo Rolled back to \"$prev\"");
            requireOk(ssh(project, profile, command, workingDir, logger), "Rollback failed. Make sure at least two releases exist.");
            if (!profile.restartCommand.isBlank()) {
                step(indicator, logger, 0.7, "重启服务");
                requireOk(ssh(project, profile, profile.restartCommand, workingDir, logger), "Restart after rollback failed");
            }
            if (!profile.healthCheckCommand.isBlank()) {
                healthCheck(project, profile, workingDir, logger, indicator);
            }
            logger.success("回滚完成：" + profile.name);
            notify(project, "ECS Deploy Lite", "回滚完成：" + profile.name, NotificationType.INFORMATION);
        } catch (Exception e) {
            logger.error(e.getMessage());
            notify(project, "ECS Deploy Lite 回滚失败", e.getMessage(), NotificationType.ERROR);
            if (e instanceof EcsDeployException) throw (EcsDeployException) e;
            throw new EcsDeployException(e.getMessage(), e);
        }
    }

    public static void installSystemd(Project project, EcsDeployProfile profile, DeployLogger logger, ProgressIndicator indicator) throws EcsDeployException {
        try {
            validate(profile);
            validateServiceName(profile.systemdServiceName);
            Path workingDir = PathUtil.resolveAgainstProject(project, profile.localWorkingDir);
            step(indicator, logger, 0.15, "生成 systemd service 文件");
            String unit = generateSystemdUnit(profile);
            Path temp = Files.createTempFile("ecs-deploy-lite-", ".service");
            Files.writeString(temp, unit, StandardCharsets.UTF_8);
            String serviceName = profile.systemdServiceName.endsWith(".service") ? profile.systemdServiceName : profile.systemdServiceName + ".service";
            String remoteTmp = "/tmp/" + serviceName;

            step(indicator, logger, 0.35, "检查 SSH 连接");
            testConnection(project, profile, logger, indicator);
            step(indicator, logger, 0.55, "上传 systemd service 到 /tmp");
            requireOk(scpUpload(project, profile, temp, remoteTmp, workingDir, logger), "Upload systemd service failed");
            step(indicator, logger, 0.75, "安装并启用 systemd service");
            String install = String.join(" && ",
                    "sudo mv " + PathUtil.shellQuote(remoteTmp) + " " + PathUtil.shellQuote("/etc/systemd/system/" + serviceName),
                    "sudo chown root:root " + PathUtil.shellQuote("/etc/systemd/system/" + serviceName),
                    "sudo chmod 0644 " + PathUtil.shellQuote("/etc/systemd/system/" + serviceName),
                    "sudo systemctl daemon-reload",
                    "sudo systemctl enable " + PathUtil.shellQuote(serviceName),
                    "sudo systemctl status " + PathUtil.shellQuote(serviceName) + " --no-pager || true");
            requireOk(ssh(project, profile, install, workingDir, logger), "Install systemd service failed");
            logger.success("systemd 已安装：" + serviceName);
            notify(project, "ECS Deploy Lite", "systemd 已安装：" + serviceName, NotificationType.INFORMATION);
        } catch (Exception e) {
            logger.error(e.getMessage());
            notify(project, "ECS Deploy Lite systemd 安装失败", e.getMessage(), NotificationType.ERROR);
            if (e instanceof EcsDeployException) throw (EcsDeployException) e;
            throw new EcsDeployException(e.getMessage(), e);
        }
    }

    public static String generateSystemdUnit(EcsDeployProfile profile) throws EcsDeployException {
        validateServiceName(profile.systemdServiceName);
        String serviceName = profile.systemdServiceName;
        String base = PathUtil.trimTrailingSlash(profile.remoteBaseDir);
        String current = profile.useReleaseSymlink ? base + "/current" : base;
        String jarPath = current + "/" + (profile.remoteFileName == null || profile.remoteFileName.isBlank() ? "app.jar" : profile.remoteFileName.trim());
        String user = blank(profile.systemdUser) ? profile.user : profile.systemdUser.trim();
        String description = blank(profile.systemdDescription) ? serviceName : profile.systemdDescription.trim();
        String javaPath = blank(profile.systemdJavaPath) ? "/usr/bin/java" : profile.systemdJavaPath.trim();
        String javaOptions = blank(profile.systemdJavaOptions) ? "" : " " + profile.systemdJavaOptions.trim();
        int restartSec = Math.max(1, profile.systemdRestartSec);

        StringBuilder unit = new StringBuilder();
        unit.append("[Unit]\n");
        unit.append("Description=").append(description).append('\n');
        unit.append("After=network.target\n\n");
        unit.append("[Service]\n");
        unit.append("User=").append(user).append('\n');
        unit.append("WorkingDirectory=").append(current).append('\n');
        if (!blank(profile.systemdEnvironment)) {
            unit.append("Environment=\"").append(profile.systemdEnvironment.replace("\"", "\\\"")).append("\"\n");
        }
        unit.append("ExecStart=").append(javaPath).append(javaOptions).append(" -jar ").append(jarPath).append('\n');
        unit.append("Restart=always\n");
        unit.append("RestartSec=").append(restartSec).append("\n\n");
        unit.append("[Install]\n");
        unit.append("WantedBy=multi-user.target\n");
        return unit.toString();
    }

    public static void testConnection(Project project, EcsDeployProfile profile, DeployLogger logger, ProgressIndicator indicator) throws EcsDeployException {
        try {
            validate(profile);
            Path workingDir = PathUtil.resolveAgainstProject(project, profile.localWorkingDir);
            indicator.setText("Testing SSH connection");
            requireOk(ssh(project, profile, "echo connected && uname -a", workingDir, logger), "SSH connection failed");
            logger.success("SSH connected: " + profile.user + "@" + profile.host + ":" + profile.port);
        } catch (Exception e) {
            if (e instanceof EcsDeployException) throw (EcsDeployException) e;
            throw new EcsDeployException(e.getMessage(), e);
        }
    }

    public static Process startLogs(Project project, EcsDeployProfile profile, DeployLogger logger) throws IOException, EcsDeployException {
        validate(profile);
        Path workingDir = PathUtil.resolveAgainstProject(project, profile.localWorkingDir);
        List<String> command = sshCommand(project, profile, profile.logCommand);
        logger.step("开始拉取远程日志");
        logger.info("$ " + CommandExecutor.printable(command));
        Process process = CommandExecutor.start(command, workingDir, sshEnv(project, profile));
        Thread t = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    logger.info(line);
                }
            } catch (IOException e) {
                logger.error(e.getMessage());
            }
        }, "ecs-deploy-lite-logs");
        t.setDaemon(true);
        t.start();
        return process;
    }

    private static void healthCheck(Project project, EcsDeployProfile profile, Path workingDir, DeployLogger logger, ProgressIndicator indicator)
            throws IOException, InterruptedException, EcsDeployException {
        int retries = Math.max(1, profile.healthCheckRetries);
        int interval = Math.max(1, profile.healthCheckIntervalSeconds);
        EcsDeployException last = null;
        for (int i = 1; i <= retries; i++) {
            ProgressManager.checkCanceled();
            indicator.setText("Health check " + i + "/" + retries);
            logger.info("Health check " + i + "/" + retries);
            CommandResult result = ssh(project, profile, profile.healthCheckCommand, workingDir, logger);
            if (result.ok()) {
                logger.success("健康检查通过");
                return;
            }
            last = new EcsDeployException("Health check failed, exit code " + result.exitCode);
            Thread.sleep(interval * 1000L);
        }
        throw last == null ? new EcsDeployException("Health check failed") : last;
    }

    private static void cleanupReleases(Project project, EcsDeployProfile profile, Path workingDir, DeployLogger logger)
            throws IOException, InterruptedException, EcsDeployException {
        String base = PathUtil.trimTrailingSlash(profile.remoteBaseDir);
        String command = "cd " + PathUtil.shellQuote(base)
                + " && ls -1dt releases/* 2>/dev/null | tail -n +" + (profile.keepReleases + 1)
                + " | xargs -r rm -rf";
        CommandResult result = ssh(project, profile, command, workingDir, logger);
        if (!result.ok()) {
            logger.warn("旧版本清理失败，但不影响本次部署");
        }
    }

    private static void step(ProgressIndicator indicator, DeployLogger logger, double fraction, String text) {
        ProgressManager.checkCanceled();
        indicator.setIndeterminate(false);
        indicator.setFraction(fraction);
        indicator.setText(text);
        logger.step(text);
    }

    private static CommandResult ssh(Project project, EcsDeployProfile profile, String remoteCommand, Path workingDir, DeployLogger logger)
            throws IOException, InterruptedException, EcsDeployException {
        return CommandExecutor.run(sshCommand(project, profile, remoteCommand), workingDir, logger, sshEnv(project, profile));
    }

    private static CommandResult scpUpload(Project project, EcsDeployProfile profile, Path localFile, String remotePath, Path workingDir, DeployLogger logger)
            throws IOException, InterruptedException, EcsDeployException {
        List<String> command = new ArrayList<>();
        if (profile.usesPasswordAuth()) {
            command.add("sshpass");
            command.add("-e");
        }
        command.add("scp");
        command.add("-P");
        command.add(String.valueOf(profile.port));
        if (profile.batchMode && !profile.usesPasswordAuth()) {
            command.add("-o");
            command.add("BatchMode=yes");
        }
        if (profile.usesPrivateKeyAuth() && profile.privateKeyPath != null && !profile.privateKeyPath.isBlank()) {
            command.add("-i");
            command.add(expandHome(profile.privateKeyPath));
        }
        command.add(localFile.toString());
        command.add(profile.user + "@" + profile.host + ":" + remotePath);
        return CommandExecutor.run(command, workingDir, logger, sshEnv(project, profile));
    }

    private static List<String> sshCommand(Project project, EcsDeployProfile profile, String remoteCommand) throws EcsDeployException {
        List<String> command = new ArrayList<>();
        if (profile.usesPasswordAuth()) {
            command.add("sshpass");
            command.add("-e");
        }
        command.add("ssh");
        command.add("-p");
        command.add(String.valueOf(profile.port));
        if (profile.batchMode && !profile.usesPasswordAuth()) {
            command.add("-o");
            command.add("BatchMode=yes");
        }
        if (profile.usesPasswordAuth()) {
            command.add("-o");
            command.add("PreferredAuthentications=password,keyboard-interactive");
        }
        if (profile.usesPrivateKeyAuth() && profile.privateKeyPath != null && !profile.privateKeyPath.isBlank()) {
            command.add("-i");
            command.add(expandHome(profile.privateKeyPath));
        }
        command.add(profile.user + "@" + profile.host);
        command.add(remoteCommand);
        return command;
    }

    private static Map<String, String> sshEnv(Project project, EcsDeployProfile profile) throws EcsDeployException {
        if (!profile.usesPasswordAuth()) {
            return Map.of();
        }
        if (!profile.savePassword) {
            throw new EcsDeployException("Password auth is selected but Save password is disabled. Enable Save password and enter the SSH password in Settings.");
        }
        String password = EcsDeployPasswordStore.getPassword(project, profile);
        if (password == null || password.isBlank()) {
            throw new EcsDeployException("SSH password is not saved for profile '" + profile.name + "'. Open Settings → ECS Deploy Lite, enter the password, and apply.");
        }
        Map<String, String> env = new HashMap<>();
        env.put("SSHPASS", password);
        return env;
    }

    private static String expandHome(String path) {
        if (path == null) return "";
        if (path.equals("~")) return System.getProperty("user.home");
        if (path.startsWith("~/") || path.startsWith("~\\")) return System.getProperty("user.home") + path.substring(1);
        return path;
    }

    private static void validate(EcsDeployProfile p) throws EcsDeployException {
        if (p == null) throw new EcsDeployException("Profile is empty");
        if (p.host == null || p.host.isBlank()) throw new EcsDeployException("Host is required");
        if (p.user == null || p.user.isBlank()) throw new EcsDeployException("SSH user is required");
        if (p.port <= 0) throw new EcsDeployException("SSH port must be positive");
        if (p.remoteBaseDir == null || p.remoteBaseDir.isBlank()) throw new EcsDeployException("Remote base dir is required");
        if (p.localWorkingDir == null || p.localWorkingDir.isBlank()) p.localWorkingDir = "$PROJECT_DIR$";
        p.authMode = p.normalizedAuthMode();
        p.useSshAgent = p.usesSshAgentAuth();
    }

    private static void validateServiceName(String serviceName) throws EcsDeployException {
        String name = serviceName == null ? "" : serviceName;
        if (name.endsWith(".service")) name = name.substring(0, name.length() - ".service".length());
        if (!name.matches("[A-Za-z0-9_.@-]+")) {
            throw new EcsDeployException("Invalid systemd service name. Allowed characters: A-Z a-z 0-9 _ . @ -");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static void requireOk(CommandResult result, String message) throws EcsDeployException {
        if (!result.ok()) {
            throw new EcsDeployException(message + ", exit code " + result.exitCode);
        }
    }

    private static void notify(Project project, String title, String content, NotificationType type) {
        NotificationGroupManager.getInstance()
                .getNotificationGroup("ECS Deploy Lite")
                .createNotification(title, content == null ? "" : content, type)
                .notify(project);
    }
}
