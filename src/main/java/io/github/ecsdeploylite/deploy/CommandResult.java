package io.github.ecsdeploylite.deploy;

public class CommandResult {
    public final int exitCode;
    public final String output;

    public CommandResult(int exitCode, String output) {
        this.exitCode = exitCode;
        this.output = output;
    }

    public boolean ok() {
        return exitCode == 0;
    }
}
