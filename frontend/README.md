# frontend

校园羽毛球场预约管理系统前端工程。

当前为最小联调版前端，已接通后端核心流程：

- 登录页
- 学生工作台：场地预约、我的预约、通知中心
- 管理员工作台：预约审核、场地管理、历史记录、基础统计

## 技术栈

- Vue 3
- Vite
- TypeScript
- Element Plus
- Axios
- Vue Router
- Pinia

## 安装与启动

在 `codes/frontend` 目录下执行：

```bash
npm install
npm run dev
```

默认开发地址：

- `http://localhost:5173`

生产构建：

```bash
npm run build
```

## 后端联调配置

前端默认请求：

- `http://localhost:8080`

如需修改，可设置环境变量：

- `VITE_API_BASE_URL`

例如：

```bash
set VITE_API_BASE_URL=http://localhost:8080
npm run dev
```

## 联调前置条件

请先确保以下服务已准备好：

1. Docker MySQL 容器已启动，端口 `3306`，密码 `root`
2. 后端已执行 `schema.sql`
3. 后端服务已运行在 `8080`

## 默认账号

- 管理员：`admin / admin123`
- 学生：`student01 / 123456`

也可以在登录页直接注册新的学生账号。

## 页面说明

- `LoginView`：登录与学生注册
- `StudentDashboardView`：学生预约与通知工作台
- `AdminDashboardView`：管理员审核与统计工作台

## 已完成校验

- `npm run build` 已通过
