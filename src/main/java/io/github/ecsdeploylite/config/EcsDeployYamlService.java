package io.github.ecsdeploylite.config;

import io.github.ecsdeploylite.model.EcsDeployProfile;
import io.github.ecsdeploylite.settings.EcsDeploySettings;

import java.util.Locale;

public final class EcsDeployYamlService {
    private EcsDeployYamlService() {
    }

    public static String toYaml(EcsDeploySettings settings) {
        EcsDeploySettings copy = settings.copy();
        StringBuilder out = new StringBuilder();
        out.append("# ECS Deploy Lite project config. Safe to commit: passwords are never exported.\n");
        out.append("selectedProfile: ").append(q(copy.selectedProfileName)).append('\n');
        out.append("profiles:\n");
        for (EcsDeployProfile p : copy.profiles) {
            out.append("  ").append(qKey(p.name)).append(":\n");
            out.append("    connection:\n");
            kv(out, 6, "host", p.host);
            kv(out, 6, "port", p.port);
            kv(out, 6, "user", p.user);
            kv(out, 6, "authMode", p.normalizedAuthMode());
            kv(out, 6, "privateKey", p.privateKeyPath);
            kv(out, 6, "batchMode", p.batchMode);
            kv(out, 6, "savePassword", p.savePassword);
            out.append("    build:\n");
            kv(out, 6, "workingDir", p.localWorkingDir);
            kv(out, 6, "command", p.buildCommand);
            kv(out, 6, "artifact", p.artifactPath);
            out.append("    deploy:\n");
            kv(out, 6, "remoteBaseDir", p.remoteBaseDir);
            kv(out, 6, "remoteFileName", p.remoteFileName);
            kv(out, 6, "useReleaseSymlink", p.useReleaseSymlink);
            kv(out, 6, "keepReleases", p.keepReleases);
            out.append("    commands:\n");
            kv(out, 6, "beforeDeploy", p.beforeDeployCommand);
            kv(out, 6, "afterUpload", p.afterUploadCommand);
            kv(out, 6, "restart", p.restartCommand);
            kv(out, 6, "stop", p.stopCommand);
            out.append("    health:\n");
            kv(out, 6, "command", p.healthCheckCommand);
            kv(out, 6, "retries", p.healthCheckRetries);
            kv(out, 6, "intervalSeconds", p.healthCheckIntervalSeconds);
            out.append("    logs:\n");
            kv(out, 6, "command", p.logCommand);
            out.append("    systemd:\n");
            kv(out, 6, "serviceName", p.systemdServiceName);
            kv(out, 6, "description", p.systemdDescription);
            kv(out, 6, "user", p.systemdUser);
            kv(out, 6, "javaPath", p.systemdJavaPath);
            kv(out, 6, "javaOptions", p.systemdJavaOptions);
            kv(out, 6, "environment", p.systemdEnvironment);
            kv(out, 6, "restartSec", p.systemdRestartSec);
            out.append("    safety:\n");
            kv(out, 6, "confirmBeforeDeploy", p.confirmBeforeDeploy);
        }
        return out.toString();
    }

    public static EcsDeploySettings fromYaml(String yaml) {
        EcsDeploySettings settings = new EcsDeploySettings();
        settings.profiles.clear();
        String section = "";
        EcsDeployProfile current = null;
        String subsection = "";
        String[] lines = yaml == null ? new String[0] : yaml.split("\\r?\\n");
        for (String original : lines) {
            String withoutComment = stripComment(original);
            if (withoutComment.trim().isEmpty()) continue;
            int indent = leadingSpaces(withoutComment);
            String line = withoutComment.trim();
            if (indent == 0) {
                if (line.equals("profiles:")) {
                    section = "profiles";
                    current = null;
                    subsection = "";
                    continue;
                }
                KeyValue kv = split(line);
                if (kv != null && kv.key.equals("selectedProfile")) {
                    settings.selectedProfileName = value(kv.value);
                }
                continue;
            }
            if (!"profiles".equals(section)) continue;
            if (indent == 2 && line.endsWith(":")) {
                current = EcsDeployProfile.sample();
                current.name = value(line.substring(0, line.length() - 1));
                current.systemdServiceName = current.name;
                current.systemdDescription = current.name + " service";
                settings.profiles.add(current);
                subsection = "";
                continue;
            }
            if (current == null) continue;
            if (indent == 4 && line.endsWith(":")) {
                subsection = line.substring(0, line.length() - 1).trim();
                continue;
            }
            KeyValue kv = split(line);
            if (kv != null) {
                if (indent == 4) {
                    apply(current, "", kv.key, value(kv.value));
                } else if (indent >= 6) {
                    apply(current, subsection, kv.key, value(kv.value));
                }
            }
        }
        settings.ensureDefaults();
        if (settings.selectedProfileName == null || settings.findProfileOrNull(settings.selectedProfileName) == null) {
            settings.selectedProfileName = settings.profiles.get(0).name;
        }
        return settings;
    }

    private static void apply(EcsDeployProfile p, String section, String key, String v) {
        String s = section == null ? "" : section;
        switch (s) {
            case "connection" -> applyConnection(p, key, v);
            case "build" -> {
                if (key.equals("workingDir")) p.localWorkingDir = v;
                if (key.equals("command")) p.buildCommand = v;
                if (key.equals("artifact")) p.artifactPath = v;
            }
            case "deploy" -> {
                if (key.equals("remoteBaseDir")) p.remoteBaseDir = v;
                if (key.equals("remoteFileName")) p.remoteFileName = v;
                if (key.equals("useReleaseSymlink")) p.useReleaseSymlink = bool(v);
                if (key.equals("keepReleases")) p.keepReleases = integer(v, p.keepReleases);
            }
            case "commands" -> {
                if (key.equals("beforeDeploy")) p.beforeDeployCommand = v;
                if (key.equals("afterUpload")) p.afterUploadCommand = v;
                if (key.equals("restart")) p.restartCommand = v;
                if (key.equals("stop")) p.stopCommand = v;
            }
            case "health" -> {
                if (key.equals("command")) p.healthCheckCommand = v;
                if (key.equals("retries")) p.healthCheckRetries = integer(v, p.healthCheckRetries);
                if (key.equals("intervalSeconds")) p.healthCheckIntervalSeconds = integer(v, p.healthCheckIntervalSeconds);
            }
            case "logs" -> {
                if (key.equals("command")) p.logCommand = v;
            }
            case "systemd" -> {
                if (key.equals("serviceName")) p.systemdServiceName = v;
                if (key.equals("description")) p.systemdDescription = v;
                if (key.equals("user")) p.systemdUser = v;
                if (key.equals("javaPath")) p.systemdJavaPath = v;
                if (key.equals("javaOptions")) p.systemdJavaOptions = v;
                if (key.equals("environment")) p.systemdEnvironment = v;
                if (key.equals("restartSec")) p.systemdRestartSec = integer(v, p.systemdRestartSec);
            }
            case "safety" -> {
                if (key.equals("confirmBeforeDeploy")) p.confirmBeforeDeploy = bool(v);
            }
            default -> applyFlat(p, key, v);
        }
    }

    private static void applyFlat(EcsDeployProfile p, String key, String v) {
        applyConnection(p, key, v);
        if (key.equals("localWorkingDir") || key.equals("workingDir")) p.localWorkingDir = v;
        if (key.equals("buildCommand")) p.buildCommand = v;
        if (key.equals("artifactPath") || key.equals("artifact")) p.artifactPath = v;
        if (key.equals("remoteBaseDir")) p.remoteBaseDir = v;
        if (key.equals("remoteFileName")) p.remoteFileName = v;
        if (key.equals("useReleaseSymlink")) p.useReleaseSymlink = bool(v);
        if (key.equals("keepReleases")) p.keepReleases = integer(v, p.keepReleases);
        if (key.equals("afterUploadCommand") || key.equals("afterUpload")) p.afterUploadCommand = v;
        if (key.equals("restartCommand") || key.equals("restart")) p.restartCommand = v;
        if (key.equals("healthCheckCommand")) p.healthCheckCommand = v;
        if (key.equals("logCommand")) p.logCommand = v;
    }

    private static void applyConnection(EcsDeployProfile p, String key, String v) {
        if (key.equals("host")) p.host = v;
        if (key.equals("port")) p.port = integer(v, p.port);
        if (key.equals("user")) p.user = v;
        if (key.equals("privateKey") || key.equals("privateKeyPath")) p.privateKeyPath = v;
        if (key.equals("authMode")) {
            String mode = v.toUpperCase(Locale.ROOT).replace('-', '_');
            if (mode.equals("SSH_AGENT") || mode.equals("OPENSSH_CONFIG")) {
                p.authMode = EcsDeployProfile.AUTH_SSH_AGENT;
                p.useSshAgent = true;
            } else if (mode.equals("PRIVATE_KEY") || mode.equals("KEY")) {
                p.authMode = EcsDeployProfile.AUTH_PRIVATE_KEY;
                p.useSshAgent = false;
            } else if (mode.equals("PASSWORD")) {
                p.authMode = EcsDeployProfile.AUTH_PASSWORD;
                p.useSshAgent = false;
            }
        }
        if (key.equals("useSshAgent")) p.useSshAgent = bool(v);
        if (key.equals("batchMode")) p.batchMode = bool(v);
        if (key.equals("savePassword")) p.savePassword = bool(v);
    }

    private static void kv(StringBuilder out, int indent, String key, String value) {
        out.append(" ".repeat(indent)).append(key).append(": ").append(q(value)).append('\n');
    }

    private static void kv(StringBuilder out, int indent, String key, int value) {
        out.append(" ".repeat(indent)).append(key).append(": ").append(value).append('\n');
    }

    private static void kv(StringBuilder out, int indent, String key, boolean value) {
        out.append(" ".repeat(indent)).append(key).append(": ").append(value).append('\n');
    }

    private static String qKey(String value) {
        if (value == null || value.matches("[A-Za-z0-9_.-]+")) {
            return value == null ? "profile" : value;
        }
        return q(value);
    }

    private static String q(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static KeyValue split(String line) {
        int idx = line.indexOf(':');
        if (idx < 0) return null;
        return new KeyValue(line.substring(0, idx).trim(), line.substring(idx + 1).trim());
    }

    private static String value(String raw) {
        if (raw == null) return "";
        String v = raw.trim();
        if ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'"))) {
            v = v.substring(1, v.length() - 1);
            v = v.replace("\\\"", "\"").replace("\\\\", "\\");
        }
        return v;
    }

    private static boolean bool(String value) {
        String v = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        return v.equals("true") || v.equals("yes") || v.equals("1");
    }

    private static int integer(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static int leadingSpaces(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) == ' ') i++;
        return i;
    }

    private static String stripComment(String s) {
        boolean inSingle = false;
        boolean inDouble = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'' && !inDouble) inSingle = !inSingle;
            if (c == '"' && !inSingle && (i == 0 || s.charAt(i - 1) != '\\')) inDouble = !inDouble;
            if (c == '#' && !inSingle && !inDouble) return s.substring(0, i);
        }
        return s;
    }

    private record KeyValue(String key, String value) {
    }
}
