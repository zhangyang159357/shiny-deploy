package io.github.ecsdeploylite.model;

import java.util.Objects;

public class EcsDeployProfile implements Cloneable {
    public static final String AUTH_SSH_AGENT = "SSH_AGENT";
    public static final String AUTH_PRIVATE_KEY = "PRIVATE_KEY";
    public static final String AUTH_PASSWORD = "PASSWORD";

    public String name = "dev";

    // SSH connection
    public String host = "";
    public int port = 22;
    public String user = "deploy";
    public String privateKeyPath = "~/.ssh/id_rsa";
    public boolean useSshAgent = true; // Backward-compatible flag. authMode is preferred.
    public boolean batchMode = true;
    public String authMode = AUTH_SSH_AGENT;
    public boolean savePassword = false;

    // Build
    public String localWorkingDir = "$PROJECT_DIR$";
    public String buildCommand = "./gradlew clean bootJar -x test";
    public String artifactPath = "build/libs/*.jar";

    // Deploy
    public String remoteBaseDir = "/opt/apps/my-app";
    public String remoteFileName = "app.jar";
    public boolean useReleaseSymlink = true;
    public int keepReleases = 5;

    // Commands
    public String beforeDeployCommand = "";
    public String afterUploadCommand = "sudo systemctl restart my-app";
    public String restartCommand = "sudo systemctl restart my-app";
    public String stopCommand = "sudo systemctl stop my-app";
    public String healthCheckCommand = "curl -fsS http://127.0.0.1:8080/actuator/health";
    public int healthCheckRetries = 20;
    public int healthCheckIntervalSeconds = 3;
    public String logCommand = "journalctl -u my-app -f -n 200";

    // systemd
    public String systemdServiceName = "my-app";
    public String systemdDescription = "my-app service";
    public String systemdUser = "deploy";
    public String systemdJavaPath = "/usr/bin/java";
    public String systemdJavaOptions = "";
    public String systemdEnvironment = "";
    public int systemdRestartSec = 5;

    // Safety
    public boolean confirmBeforeDeploy = false;

    public EcsDeployProfile() {
    }

    public static EcsDeployProfile sample() {
        EcsDeployProfile profile = new EcsDeployProfile();
        profile.name = "dev";
        return profile;
    }

    public EcsDeployProfile copy() {
        EcsDeployProfile p = new EcsDeployProfile();
        p.name = name;
        p.host = host;
        p.port = port;
        p.user = user;
        p.privateKeyPath = privateKeyPath;
        p.useSshAgent = useSshAgent;
        p.batchMode = batchMode;
        p.authMode = normalizedAuthMode();
        p.savePassword = savePassword;
        p.localWorkingDir = localWorkingDir;
        p.buildCommand = buildCommand;
        p.artifactPath = artifactPath;
        p.remoteBaseDir = remoteBaseDir;
        p.remoteFileName = remoteFileName;
        p.useReleaseSymlink = useReleaseSymlink;
        p.keepReleases = keepReleases;
        p.beforeDeployCommand = beforeDeployCommand;
        p.afterUploadCommand = afterUploadCommand;
        p.restartCommand = restartCommand;
        p.stopCommand = stopCommand;
        p.healthCheckCommand = healthCheckCommand;
        p.healthCheckRetries = healthCheckRetries;
        p.healthCheckIntervalSeconds = healthCheckIntervalSeconds;
        p.logCommand = logCommand;
        p.systemdServiceName = systemdServiceName;
        p.systemdDescription = systemdDescription;
        p.systemdUser = systemdUser;
        p.systemdJavaPath = systemdJavaPath;
        p.systemdJavaOptions = systemdJavaOptions;
        p.systemdEnvironment = systemdEnvironment;
        p.systemdRestartSec = systemdRestartSec;
        p.confirmBeforeDeploy = confirmBeforeDeploy;
        return p;
    }

    public String normalizedAuthMode() {
        // Backward compatibility: old versions only persisted useSshAgent.
        // If a migrated profile has useSshAgent=false and the default authMode, treat it as private-key auth.
        if (AUTH_SSH_AGENT.equals(authMode) && !useSshAgent) {
            return AUTH_PRIVATE_KEY;
        }
        if (AUTH_PASSWORD.equals(authMode) || AUTH_PRIVATE_KEY.equals(authMode) || AUTH_SSH_AGENT.equals(authMode)) {
            return authMode;
        }
        return useSshAgent ? AUTH_SSH_AGENT : AUTH_PRIVATE_KEY;
    }

    public boolean usesPasswordAuth() {
        return AUTH_PASSWORD.equals(normalizedAuthMode());
    }

    public boolean usesPrivateKeyAuth() {
        return AUTH_PRIVATE_KEY.equals(normalizedAuthMode());
    }

    public boolean usesSshAgentAuth() {
        return AUTH_SSH_AGENT.equals(normalizedAuthMode());
    }

    public String title() {
        if (host == null || host.isBlank()) {
            return name;
        }
        return name + " (" + user + "@" + host + ":" + port + ")";
    }

    @Override
    public String toString() {
        return title();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EcsDeployProfile that)) return false;
        return port == that.port
                && useSshAgent == that.useSshAgent
                && batchMode == that.batchMode
                && savePassword == that.savePassword
                && useReleaseSymlink == that.useReleaseSymlink
                && keepReleases == that.keepReleases
                && healthCheckRetries == that.healthCheckRetries
                && healthCheckIntervalSeconds == that.healthCheckIntervalSeconds
                && systemdRestartSec == that.systemdRestartSec
                && confirmBeforeDeploy == that.confirmBeforeDeploy
                && Objects.equals(name, that.name)
                && Objects.equals(host, that.host)
                && Objects.equals(user, that.user)
                && Objects.equals(privateKeyPath, that.privateKeyPath)
                && Objects.equals(normalizedAuthMode(), that.normalizedAuthMode())
                && Objects.equals(localWorkingDir, that.localWorkingDir)
                && Objects.equals(buildCommand, that.buildCommand)
                && Objects.equals(artifactPath, that.artifactPath)
                && Objects.equals(remoteBaseDir, that.remoteBaseDir)
                && Objects.equals(remoteFileName, that.remoteFileName)
                && Objects.equals(beforeDeployCommand, that.beforeDeployCommand)
                && Objects.equals(afterUploadCommand, that.afterUploadCommand)
                && Objects.equals(restartCommand, that.restartCommand)
                && Objects.equals(stopCommand, that.stopCommand)
                && Objects.equals(healthCheckCommand, that.healthCheckCommand)
                && Objects.equals(logCommand, that.logCommand)
                && Objects.equals(systemdServiceName, that.systemdServiceName)
                && Objects.equals(systemdDescription, that.systemdDescription)
                && Objects.equals(systemdUser, that.systemdUser)
                && Objects.equals(systemdJavaPath, that.systemdJavaPath)
                && Objects.equals(systemdJavaOptions, that.systemdJavaOptions)
                && Objects.equals(systemdEnvironment, that.systemdEnvironment);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, host, port, user, privateKeyPath, useSshAgent, batchMode, normalizedAuthMode(), savePassword, localWorkingDir,
                buildCommand, artifactPath, remoteBaseDir, remoteFileName, useReleaseSymlink, keepReleases,
                beforeDeployCommand, afterUploadCommand, restartCommand, stopCommand, healthCheckCommand,
                healthCheckRetries, healthCheckIntervalSeconds, logCommand, systemdServiceName, systemdDescription,
                systemdUser, systemdJavaPath, systemdJavaOptions, systemdEnvironment, systemdRestartSec, confirmBeforeDeploy);
    }
}
