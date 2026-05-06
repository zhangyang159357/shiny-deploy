package io.github.ecsdeploylite.ui;

import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import org.jetbrains.annotations.NotNull;

public class EcsDeployToolWindowFactory implements ToolWindowFactory, DumbAware {
    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        EcsDeployPanel panel = new EcsDeployPanel(project);
        Content content = ContentFactory.getInstance().createContent(panel, "Deploy", false);
        toolWindow.getContentManager().addContent(content);
    }
}
