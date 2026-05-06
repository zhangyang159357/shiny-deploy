plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.10.4"
}

group = "io.github.ecsdeploylite"
version = "0.3.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2025.1.4")
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

intellijPlatform {
    pluginConfiguration {
        id = "io.github.ecsdeploylite"
        name = "ECS Deploy Lite"
        version = project.version.toString()
        description = """
            A lightweight one-click ECS deployment plugin for JetBrains IDEs.
            It builds the current project, uploads the artifact to an ECS Linux host through SSH/SCP,
            switches the current release, runs restart commands, performs health checks, streams logs, and supports rollback.
        """.trimIndent()
        changeNotes = """
            <ul>
                <li>Add import/export for .ecs-deploy.yml.</li>
                <li>Add systemd service preview and installation.</li>
                <li>Add SSH password auth through IntelliJ PasswordSafe and sshpass -e.</li>
                <li>Keep passwords out of YAML and project XML configuration.</li>
            </ul>
        """.trimIndent()
        ideaVersion {
            sinceBuild = "251"
        }
    }
}
