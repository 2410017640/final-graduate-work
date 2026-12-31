# 脚本说明

`scripts/` 下的脚本用于**本地（非 Docker）**开发与运行。Docker 一键部署请直接用根目录 `docker compose`。

| 用途 | Windows | Linux / macOS | 说明 |
| --- | --- | --- | --- |
| 初始化数据库 | `init-db.bat` | `init-db.sh` | 创建 `smart_rent` 库并依次执行带数字前缀的 6 个建表脚本 |
| 构建 | `build.bat` | `build.sh` | 后端 `mvn package` + 前端 `npm run build` |
| 启动后端 | `run-server.bat` | `run-server.sh` | `java -jar` 启动，默认端口 8081 |
| 启动前端 | `run-frontend.bat` | `run-frontend.sh` | Vite 开发服务器，默认 5173 |

## 环境变量

脚本读取以下环境变量（均有默认值，与根目录 `.env.example` 一致）：

- `DB_USER`（默认 `root`）
- `DB_PASSWORD`（默认 `123456`）
- `DB_NAME`（默认 `smart_rent`）
- `SERVER_PORT`（默认 `8081`）

Windows 下设置示例（CMD）：

```bat
set DB_PASSWORD=你的密码
scripts\init-db.bat
```

## 依赖前提

- JDK 17、Maven 3.6.3+（Spring Boot 3.5.7 要求）、Node 18+、本机 MySQL 8 且服务已启动。
- `mysql` 客户端命令在 `PATH` 中（`init-db` 脚本用到）。

## 推荐顺序

```bash
# 1. 初始化数据库
scripts/init-db.bat

# 2. 构建前后端
scripts/build.bat

# 3. 终端 A：启动后端
scripts/run-server.bat

# 4. 终端 B：启动前端
scripts/run-frontend.bat
```

前端启动后访问 http://localhost:5173 。
