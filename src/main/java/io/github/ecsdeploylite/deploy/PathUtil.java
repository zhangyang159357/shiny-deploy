package io.github.ecsdeploylite.deploy;

import com.intellij.openapi.project.Project;

import java.nio.file.Path;

public final class PathUtil {
    private PathUtil() {
    }

    public static String expandProjectPath(Project project, String input) {
        if (input == null) return "";
        String result = input;
        String base = project.getBasePath() == null ? "" : project.getBasePath();
        result = result.replace("$PROJECT_DIR$", base);
        result = result.replace("$ProjectFileDir$", base);
        if (result.equals("~")) {
            return System.getProperty("user.home");
        }
        if (result.startsWith("~/") || result.startsWith("~\\")) {
            return System.getProperty("user.home") + result.substring(1);
        }
        return result;
    }

    public static Path resolveAgainstProject(Project project, String input) {
        String expanded = expandProjectPath(project, input);
        Path path = Path.of(expanded);
        if (path.isAbsolute()) {
            return path.normalize();
        }
        String base = project.getBasePath() == null ? "." : project.getBasePath();
        return Path.of(base).resolve(path).normalize();
    }

    public static String shellQuote(String value) {
        if (value == null || value.isEmpty()) return "''";
        return "'" + value.replace("'", "'\\''") + "'";
    }

    public static String trimTrailingSlash(String value) {
        if (value == null) return "";
        String v = value.trim();
        while (v.endsWith("/") && v.length() > 1) {
            v = v.substring(0, v.length() - 1);
        }
        return v;
    }
}
