package io.github.ecsdeploylite.deploy;

import com.intellij.openapi.project.Project;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

public final class GlobResolver {
    private GlobResolver() {
    }

    public static Path resolveLatest(Project project, String artifactPath) throws IOException, EcsDeployException {
        Path raw = PathUtil.resolveAgainstProject(project, artifactPath);
        String expanded = PathUtil.expandProjectPath(project, artifactPath);
        if (!containsGlob(expanded)) {
            if (!Files.exists(raw)) {
                throw new EcsDeployException("Artifact does not exist: " + raw);
            }
            return raw;
        }

        Path base = globSearchBase(project, expanded);
        String glob = raw.toString().replace('\\', '/');
        PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
        try (Stream<Path> stream = Files.walk(base, 8)) {
            Optional<Path> latest = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> matcher.matches(p) || matcher.matches(p.toAbsolutePath()))
                    .max(Comparator.comparingLong(GlobResolver::lastModified));
            if (latest.isPresent()) {
                return latest.get();
            }
        }
        throw new EcsDeployException("No artifact matched: " + artifactPath + " under " + base);
    }

    private static long lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    private static boolean containsGlob(String value) {
        return value.contains("*") || value.contains("?") || value.contains("[") || value.contains("{");
    }

    private static Path globSearchBase(Project project, String expanded) {
        String normalized = expanded.replace('\\', '/');
        int first = Integer.MAX_VALUE;
        for (char c : new char[]{'*', '?', '[', '{'}) {
            int idx = normalized.indexOf(c);
            if (idx >= 0) first = Math.min(first, idx);
        }
        if (first == Integer.MAX_VALUE) {
            return PathUtil.resolveAgainstProject(project, expanded).getParent();
        }
        int slash = normalized.lastIndexOf('/', first);
        String prefix = slash > 0 ? normalized.substring(0, slash) : ".";
        return PathUtil.resolveAgainstProject(project, prefix);
    }
}
