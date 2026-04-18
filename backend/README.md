# backend

校园羽毛球场预约管理系统后端工程。

当前已实现的首版闭环能力：

- 认证与用户：学生注册、统一登录、当前用户信息获取
- 学生端：场地查询、预约申请、我的预约、取消预约、通知中心
- 管理端：预约审核、冲突复核、场地维护、历史查询、基础统计
- 系统能力：JWT 鉴权、统一返回结构、站内通知、预约冲突检测

## 技术栈

- Spring Boot 3.4
- MyBatis Plus
- MySQL 8
- JWT
- Maven Wrapper

## 数据库准备

当前按 Docker 新建 MySQL 容器使用，端口固定映射到 `3306`，`root` 密码为 `root`。

```bash
docker run -d \
  --name badminton-mysql \
  -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=badminton_booking \
  mysql:8.4
```

容器启动后，执行后端根目录下的 `schema.sql`：

```bash
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P 3306 -u root -proot < schema.sql
```

`schema.sql` 已包含：

- 核心表结构
- 常用查询索引
- 管理员与示例学生初始账号
- 场地基础数据
- 示例预约与通知数据
- 批量联调与统计演示数据

## 默认连接配置

后端默认连接以下数据库参数：

- Host：`localhost`
- Port：`3306`
- Database：`badminton_booking`
- Username：`root`
- Password：`root`

支持通过环境变量覆盖：

- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`

## 启动方式

在 `codes/backend` 目录下执行：

```bash
./mvnw.cmd spring-boot:run
```

默认启动端口：`8080`

后端配置文件位置：

- `src/main/resources/application.yml`

## 默认测试账号

- 管理员：`admin / admin123`
- 学生：`student01 / 123456`

说明：

- 当前后端登录逻辑兼容初始化脚本中的明文密码，同时新注册用户会按 BCrypt 方式加密存储。
- 导入 `schema.sql` 时必须带上 `--default-character-set=utf8mb4`，否则中文初始化数据会出现乱码。
- `schema.sql` 为单文件初始化脚本，重复执行会重建示例与批量数据，不再依赖 `demo-data.sql` 或 `bulk-demo-data.sql`。

## 主要接口分组

- `/api/auth/*`
- `/api/student/courts/*`
- `/api/student/bookings/*`
- `/api/student/notices/*`
- `/api/admin/courts/*`
- `/api/admin/bookings/*`
- `/api/admin/stats/*`

## 已完成校验

- `./mvnw.cmd test` 已通过

## 目录说明

- `schema.sql`：建表与初始化脚本
- `src/main/java`：业务代码
- `src/main/resources`：运行配置
- `src/test/java`：基础测试代码
