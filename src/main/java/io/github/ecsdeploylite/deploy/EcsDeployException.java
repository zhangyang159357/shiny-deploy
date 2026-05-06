package io.github.ecsdeploylite.deploy;

public class EcsDeployException extends Exception {
    public EcsDeployException(String message) {
        super(message);
    }

    public EcsDeployException(String message, Throwable cause) {
        super(message, cause);
    }
}
