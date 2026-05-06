package io.github.ecsdeploylite.deploy;

import com.intellij.openapi.progress.ProgressManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class CommandExecutor {
    private CommandExecutor() {
    }

    public static CommandResult run(List<String> command, Path workingDir, DeployLogger logger) throws IOException, InterruptedException, EcsDeployException {
        return run(command, workingDir, logger, Map.of());
    }

    public static CommandResult run(List<String> command, Path workingDir, DeployLogger logger, Map<String, String> environment)
            throws IOException, InterruptedException, EcsDeployException {
        logger.info("$ " + printable(command));
        ProcessBuilder pb = new ProcessBuilder(command);
        if (workingDir != null) {
            pb.directory(workingDir.toFile());
        }
        if (environment != null && !environment.isEmpty()) {
            pb.environment().putAll(environment);
        }
        pb.redirectErrorStream(true);
        Process process = pb.start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                ProgressManager.checkCanceled();
                output.append(line).append('\n');
                logger.info(line);
            }
        }
        int exit = process.waitFor();
        return new CommandResult(exit, output.toString());
    }

    public static CommandResult runShell(String command, Path workingDir, DeployLogger logger) throws IOException, InterruptedException, EcsDeployException {
        if (command == null || command.isBlank()) {
            return new CommandResult(0, "");
        }
        return run(shellCommand(command), workingDir, logger);
    }

    public static List<String> shellCommand(String command) {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        List<String> cmd = new ArrayList<>();
        if (windows) {
            cmd.add("cmd.exe");
            cmd.add("/c");
            cmd.add(command);
        } else {
            cmd.add("/bin/bash");
            cmd.add("-lc");
            cmd.add(command);
        }
        return cmd;
    }

    public static Process start(List<String> command, Path workingDir) throws IOException {
        return start(command, workingDir, Map.of());
    }

    public static Process start(List<String> command, Path workingDir, Map<String, String> environment) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(command);
        if (workingDir != null) {
            pb.directory(workingDir.toFile());
        }
        if (environment != null && !environment.isEmpty()) {
            pb.environment().putAll(environment);
        }
        pb.redirectErrorStream(true);
        return pb.start();
    }

    public static String printable(List<String> command) {
        return String.join(" ", command);
    }

    public static boolean waitFor(Process process, long timeoutSeconds) throws InterruptedException {
        return process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
    }
}
