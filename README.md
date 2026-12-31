# 智能租房系统（基于 Spring Boot + AI）

本科毕业设计项目：一个带有限 AI 能力的智能租房系统，支持房源发布/审核、预设标签筛选、房源知识问答、预约看房等。

## 技术栈
- 后端：Spring Boot 3.5.7 + MyBatis-Plus 3.5.12 + MySQL 8.4 + Hutool（JWT）+ spring-security-crypto（BCrypt）
- 前端：Vue 3 + Element Plus + Vite + Vue Router + axios
- AI：DeepSeek（OpenAI 兼容接口，可切换；只用于自然语言筛选解析和房源知识问答）

## 项目结构
```
fin/
├── smart-rent-server/          # 后端（Spring Boot）
│   ├── sql/                    # 建表脚本与已有数据库升级脚本
│   └── src/main/java/com/smartrent/
├── smart-rent-frontend/        # 前端（Vue3 + Element Plus）
│   └── src/views/              # 各页面
├── 测试问题记录.md              # 测试过程中发现的问题与解决方案
└── README.md
```

## 环境要求
- JDK 17+
- Maven 3.6+（项目已固定编译插件版本）
- MySQL 8.x
- Node.js 18+（前端）

## 一、准备数据库
1. 启动 MySQL，创建数据库：
   ```sql
   CREATE DATABASE IF NOT EXISTS smart_rent DEFAULT CHARSET utf8mb4;
   ```
2. 依次执行 `smart-rent-server/sql/` 下的建表脚本：
   ```bash
   mysql -uroot -p smart_rent < smart-rent-server/sql/01_init.sql
   mysql -uroot -p smart_rent < smart-rent-server/sql/02_house.sql
   mysql -uroot -p smart_rent < smart-rent-server/sql/03_tag.sql
   mysql -uroot -p smart_rent < smart-rent-server/sql/04_knowledge.sql
   mysql -uroot -p smart_rent < smart-rent-server/sql/05_question.sql
   mysql -uroot -p smart_rent < smart-rent-server/sql/06_appointment.sql
   ```
   > 现有旧数据库需要额外执行 `smart-rent-server/sql/migration_v2.sql`。带数字前缀的顺序同时适用于 Docker 自动初始化。

## 二、启动后端（端口 8081）
方式一（IDEA）：打开 `smart-rent-server`，直接运行 `SmartRentApplication` 主类。

方式二（命令行）：
```bash
cd smart-rent-server
mvn test
mvn package -DskipTests
java -jar target/smart-rent-server-1.0.0.jar
```
首次启动前设置必要配置：

```powershell
$env:DB_PASSWORD="你的数据库密码"
$env:JWT_SECRET="至少 32 个字符的随机密钥"
$env:ADMIN_PASSWORD="管理员初始密码"
$env:FRONTEND_ORIGIN="http://localhost:5173"
```

首次启动会自动播种管理员、房东、租客三个演示账号，以及预置标签和公共租房知识；管理员账号使用 `ADMIN_USERNAME` 与 `ADMIN_PASSWORD` 创建。
> 若 8081 被占用或运行时篡改，可加 `-Dserver.port=8081` 强制指定端口。

## 三、启动前端（端口 5173）
```bash
cd smart-rent-frontend
npm install          # 首次
npm run dev          # 启动后访问 http://localhost:5173
```
> 前端通过 Vite 代理把 `/api` 转发到 `http://localhost:8081`，避免跨域。

## 环境变量

复制 `.env.example` 为 `.env` 后按部署环境修改。Docker 和本地配置均支持：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `DB_PASSWORD` | `123456` | MySQL 密码，生产环境必须修改 |
| `DB_TIMEZONE` | `Asia/Shanghai` | 数据库时区 |
| `SERVER_PORT` | `8081` | 后端宿主机端口 |
| `FRONTEND_PORT` | `80` | Docker 前端宿主机端口 |
| `JWT_SECRET` | 演示密钥 | JWT 密钥，生产环境必须修改 |
| `ADMIN_USERNAME` | `admin` | 初始管理员用户名 |
| `ADMIN_PASSWORD` | `123456` | 初始管理员密码，生产环境必须修改 |
| `FRONTEND_ORIGIN` | `http://localhost:5173` | 开发环境跨域来源 |
| `DEEPSEEK_API_KEY` | 空 | 大模型 Key；留空时使用本地规则解析/知识拼接 |

## 四、访问与登录
浏览器打开：**http://localhost:5173**

演示账号由后端首次启动自动创建，生产环境应通过环境变量覆盖管理员配置并修改默认演示密码。

| 角色 | 用户名 | 说明 |
|---|---|---|
| 管理员 | `ADMIN_USERNAME` | 房源审核、公共知识库管理 |
| 房东 | `landlord` / `123456` | 发布/管理房源、补充房源知识、回答问题、处理预约 |
| 租客 | `tenant` / `123456` | 找房、AI 问答、预约看房 |

## 五、可选：启用真实 AI（DeepSeek）
系统按“真实大模型优先、规则实现兜底”运行。要启用真实大模型，设置环境变量：
```bash
export DEEPSEEK_API_KEY=sk-xxxx        # Linux/macOS
set DEEPSEEK_API_KEY=sk-xxxx           # Windows CMD
$env:DEEPSEEK_API_KEY="sk-xxxx"        # PowerShell
```
模型/地址在 `application.yml` 的 `ai.deepseek` 配置块，可切换为其它 OpenAI 兼容服务。

系统中的 AI 只有两个作用：

1. 将租客的自然语言租房需求解析为系统预设标签和筛选条件，再由数据库筛选房源。
2. 以公共知识和指定房源知识为唯一上下文辅助回答；知识库没有相关内容时提示“房东尚未补充这方面的信息，请耐心等待房东补充”。

未配置 Key 时仍可使用规则解析和直接知识拼接，便于离线演示。系统当前按“一套房源对应一组房源知识”实现，不处理多级知识库嵌套。

## 六、知识库范围

- `house_id` 为空：公共租房知识，由管理员维护。
- `house_id` 有值：具体房源知识，由该房源房东或管理员维护。
- 房东可在“房源管理 → 房源知识”中主动补充、修改和删除本房源知识；人工回答不会自动写入知识库。
