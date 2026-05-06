package io.github.ecsdeploylite.secure;

import com.intellij.credentialStore.CredentialAttributes;
import com.intellij.credentialStore.Credentials;
import com.intellij.credentialStore.CredentialAttributesKt;
import com.intellij.ide.passwordSafe.PasswordSafe;
import com.intellij.openapi.project.Project;
import io.github.ecsdeploylite.model.EcsDeployProfile;

public final class EcsDeployPasswordStore {
    private static final String SERVICE_PREFIX = "ECS Deploy Lite";

    private EcsDeployPasswordStore() {
    }

    public static void savePassword(Project project, EcsDeployProfile profile, String password) {
        if (password == null || password.isBlank()) {
            return;
        }
        PasswordSafe.getInstance().set(attributes(project, profile), new Credentials(profile.user, password));
    }

    public static String getPassword(Project project, EcsDeployProfile profile) {
        Credentials credentials = PasswordSafe.getInstance().get(attributes(project, profile));
        return credentials == null ? null : credentials.getPasswordAsString();
    }

    public static void clearPassword(Project project, EcsDeployProfile profile) {
        PasswordSafe.getInstance().set(attributes(project, profile), null);
    }

    public static boolean hasPassword(Project project, EcsDeployProfile profile) {
        String value = getPassword(project, profile);
        return value != null && !value.isBlank();
    }

    private static CredentialAttributes attributes(Project project, EcsDeployProfile profile) {
        String projectKey = project.getBasePath() == null ? project.getName() : project.getBasePath();
        String account = safe(profile.name) + ":" + safe(profile.user) + "@" + safe(profile.host) + ":" + profile.port;
        return new CredentialAttributes(CredentialAttributesKt.generateServiceName(SERVICE_PREFIX, projectKey + ":" + account), profile.user);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
