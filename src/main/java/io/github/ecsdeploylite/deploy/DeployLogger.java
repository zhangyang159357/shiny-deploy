package io.github.ecsdeploylite.deploy;

public interface DeployLogger {
    void info(String message);

    default void step(String message) {
        info("\n▶ " + message);
    }

    default void success(String message) {
        info("✅ " + message);
    }

    default void warn(String message) {
        info("⚠ " + message);
    }

    default void error(String message) {
        info("❌ " + message);
    }
}
