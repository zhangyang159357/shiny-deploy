# ECS Deploy Lite

一个轻量 JetBrains 插件：配置一次，点一下完成 **构建 → 上传 ECS → 切换版本 → 重启服务 → 健康检查 → 查看日志 / 回滚**。

它不接入阿里云 AccessKey，只使用本机 `ssh` / `scp`。ECS 被当作普通 Linux 服务器处理。

## 已实现功能

- Project Settings 页面：`Settings / Preferences → Tools → ECS Deploy Lite`
- 多 Profile：`dev` / `test` / `prod` 等
- Tool Window：右侧 `ECS Deploy`
- Run Configuration：右上角运行按钮里新增 `ECS Deploy`
- 一键部署流程：
  1. 测试 SSH
  2. 执行本地构建命令
  3. 自动按 glob 找最新产物
  4. 创建远程 release 目录
  5. `scp` 上传到 `.uploading` 临时文件
  6. `mv` 成正式包
  7. `ln -sfn releases/<timestamp> current`
  8. 执行重启命令
  9. 健康检查重试
  10. 清理旧版本
- 一键 Restart
- 一键 Rollback
- 一键 View Logs
- 一键 Preview systemd
- 一键 Install systemd
- 导入 / 导出 `.ecs-deploy.yml`
- SSH Agent / OpenSSH config、私钥、SSH 密码三种认证模式
- SSH 密码保存到 IntelliJ PasswordSafe，不导出到 YAML，不写入项目 XML
- 通知气泡显示成功/失败

## 前置要求

你的本机需要能执行：

```bash
ssh deploy@your-ecs-host
scp local.jar deploy@your-ecs-host:/tmp/
```

推荐使用 `~/.ssh/config` 或 ssh-agent，例如：

```sshconfig
Host aliyun-prod
  HostName 47.xx.xx.xx
  Port 22
  User deploy
  IdentityFile ~/.ssh/aliyun-prod.pem
```

然后插件里：

```text
Host: aliyun-prod
Auth mode: SSH Agent / OpenSSH config
```

如果你选择 `Password (sshpass)`：

```bash
# macOS
brew install hudochenkov/sshpass/sshpass

# Ubuntu / Debian
sudo apt-get install sshpass

# CentOS / RHEL
sudo yum install sshpass
```

密码模式使用 `sshpass -e`，密码通过 `SSHPASS` 环境变量传给本地 `ssh/scp` 子进程。密码只保存在 IntelliJ PasswordSafe。

## 推荐 ECS 目录结构

```text
/opt/apps/my-app/
  releases/
    20260506-153000/
      app.jar
    20260506-154211/
      app.jar
  current -> /opt/apps/my-app/releases/20260506-154211
```

## systemd 自动生成

Tool Window 中点击：

```text
Preview systemd
```

可预览生成的 service 文件。点击：

```text
Install systemd
```

会执行：

```text
上传 service 到 /tmp
sudo mv 到 /etc/systemd/system/<service>.service
sudo chown root:root
sudo chmod 0644
sudo systemctl daemon-reload
sudo systemctl enable <service>.service
```

默认生成内容类似：

```ini
[Unit]
Description=my-app service
After=network.target

[Service]
User=deploy
WorkingDirectory=/opt/apps/my-app/current
ExecStart=/usr/bin/java -jar /opt/apps/my-app/current/app.jar
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
```

注意：`Install systemd` 需要远程用户有 sudo 权限。生产环境建议给部署用户配置必要命令的 NOPASSWD 权限，而不是开放完整 root 权限。

## .ecs-deploy.yml

Settings 页面提供：

```text
Import .ecs-deploy.yml
Export .ecs-deploy.yml
```

导出的 YAML 可以提交到 Git，因为密码不会导出。

示例：

```yaml
# ECS Deploy Lite project config. Safe to commit: passwords are never exported.
selectedProfile: "prod"
profiles:
  prod:
    connection:
      host: "47.xx.xx.xx"
      port: 22
      user: "deploy"
      authMode: "SSH_AGENT"
      privateKey: "~/.ssh/aliyun-prod.pem"
      batchMode: true
      savePassword: false
    build:
      workingDir: "$PROJECT_DIR$"
      command: "./gradlew clean bootJar -x test"
      artifact: "build/libs/*.jar"
    deploy:
      remoteBaseDir: "/opt/apps/my-app"
      remoteFileName: "app.jar"
      useReleaseSymlink: true
      keepReleases: 5
    commands:
      beforeDeploy: ""
      afterUpload: "sudo systemctl restart my-app"
      restart: "sudo systemctl restart my-app"
      stop: "sudo systemctl stop my-app"
    health:
      command: "curl -fsS http://127.0.0.1:8080/actuator/health"
      retries: 20
      intervalSeconds: 3
    logs:
      command: "journalctl -u my-app -f -n 200"
    systemd:
      serviceName: "my-app"
      description: "my-app service"
      user: "deploy"
      javaPath: "/usr/bin/java"
      javaOptions: ""
      environment: ""
      restartSec: 5
    safety:
      confirmBeforeDeploy: true
```

## 构建插件

```bash
gradle buildPlugin
```

构建成功后，插件 zip 在：

```text
build/distributions/
```

安装：

```text
Settings / Preferences → Plugins → 齿轮 → Install Plugin from Disk...
```

## 典型配置

Gradle Spring Boot：

```text
Build command: ./gradlew clean bootJar -x test
Artifact path: build/libs/*.jar
Remote base dir: /opt/apps/my-app
Remote file name: app.jar
After upload: sudo systemctl restart my-app
Health check: curl -fsS http://127.0.0.1:8080/actuator/health
Logs: journalctl -u my-app -f -n 200
```

Maven Spring Boot：

```text
Build command: ./mvnw clean package -DskipTests
Artifact path: target/*.jar
Remote base dir: /opt/apps/my-app
Remote file name: app.jar
After upload: sudo systemctl restart my-app
Health check: curl -fsS http://127.0.0.1:8080/actuator/health
```

前端 dist：

```text
Build command: npm run build && tar -czf dist.tar.gz dist
Artifact path: dist.tar.gz
Remote base dir: /opt/apps/web
Remote file name: app.tar.gz
After upload: cd /opt/apps/web/current && tar -xzf app.tar.gz && sudo systemctl reload nginx
Health check: curl -fsS http://127.0.0.1/
```

## 注意

- 密码模式依赖本机 `sshpass`。
- 密码不会出现在命令日志里，但本机 `sshpass` 是额外依赖；生产环境仍推荐 SSH Agent 或私钥。
- `.ecs-deploy.yml` 不保存密码。
- Rollback 默认切到按修改时间排序的上一个 `releases/*` 目录，并执行 restart。
- 如果健康检查失败，插件会报错；当前版本不会自动回滚，建议手动点 Rollback。
