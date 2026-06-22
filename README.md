# AI 停车诱导与泊位共享平台 - 使用教程

> 基于多目标强化学习的城市停车诱导与泊位共享平台 V1.0
> Spring Boot 3.3.5 + MyBatis-Plus + MySQL 8.0 + OR-Tools + ECharts 5.5

---

## 第一次开（完整 4 步 / 30 秒）

双击 `install.bat` —— 会自动：

1. **检查 JDK 17**（必须）
2. **检查 MySQL**（必须）
3. **创建 traffic 库 + 灌 V2 表 + 种子数据**（首次需要）
4. **杀掉占用 8082 的进程 + 启动 Spring Boot**

启动完成后窗口会显示 `status:UP` 和链接。

> **V1 和 V2 可同时跑**:V1 用 8081 端口(交通信号),V2 用 8082 端口(停车诱导),互不冲突,共用 traffic 库。

---

## 打开平台

浏览器访问：

```
http://127.0.0.1:8082/login.html
```

**测试账号**（3 个角色，V1 和 V2 共用同一套账号）：

| 用户名 | 角色 | 权限 |
|--------|------|------|
| `admin` | 系统管理员 | 全部功能（含用户管理）|
| `operator` | 值班操作员 | 可手动控制停车场（无用户管理）|
| `viewer` | 访客 | 只读 |

> MVP 阶段密码不校验，输 `admin` 就能进 admin 角色。

---

## 8 个页面

| 页面 | URL | 主要功能 |
|------|-----|----------|
| 登录 | `/login.html` | 输入账号密码 |
| 实时监控 | `/index.html` | 4 块 KPI + ECharts 24h 趋势 + WebSocket 3s 实时推送 + 右侧停车场列表 |
| 停车场管理 | `/parking.html` | CRUD + 高德地图点选 + 地址搜索 + 自动获取经纬度 |
| 诱导策略 | `/strategy.html` | 4 种策略(贪心/距离/OR-Tools/DQN) + 应用下发 |
| 算法市场 | `/algorithm.html` | 3 个新算法 + 动态参数表单 + 运行 + 输出展示 |
| 用户管理 | `/user.html` | 增删改查 + 启停 + 角色(admin/operator/viewer) |
| 操作日志 | `/log.html` | 5 维筛选 + KPI 概览 + 审计 |
| 系统设置 | `/setting.html` | 10 项配置 + 服务连接 + 备份恢复 |

---

## 8 大功能模块

| # | 模块 | 关键 API |
|---|------|---------|
| 1 | 实时监控(顶部 + 趋势) | `GET /api/parking-lots/{id}/live`, `GET /api/parking-lots/{id}/kpi?hours=N` |
| 2 | 停车场管理(高德选点) | CRUD + `/api/parking-lots` |
| 3 | 诱导策略 | CRUD + `POST /api/strategies/{id}/apply` |
| 4 | 手动控制(锁定/调价) | `POST /api/control/lot`, `POST /api/control/rate` |
| 5 | 算法引擎 | `POST /api/algorithm-tasks` |
| 6 | 算法市场 | `GET /api/algo/market/list`, `POST /api/algo/market/{code}/run` |
| 7 | 操作日志 | `GET /api/logs` (level/action/q/from/to 筛选) |
| 8 | 系统设置 + 备份恢复 | `GET/PUT /api/settings`, `POST /api/backups` |
| 9 | 健康监控 | `GET /api/health` |
| 10 | 登录 | `POST /api/users/login` |
| 11 | 用户管理 | CRUD `GET/POST/PUT/DELETE /api/users` |

---

## 算法市场(V2 独有亮点)

V2 内置 3 个可运行算法,均通过 Python 3.12 进程 + OR-Tools/numpy 实现:

| 算法 | 算法市场 code | 核心 |
|------|---------------|------|
| **OR-Tools 泊位分配** | `or_tools_assignment` | Google CP-SAT,多司机-多停车场多目标分配,平均 < 100ms |
| **GA 遗传算法诱导** | `ga_induction` | 进化算法,优化多车多停车场路径选择,13ms |
| **DQN 强化学习调度** | `dqn_scheduler` | Q-Learning 表格,持续学习,21ms |

**使用方法**:
1. 算法市场页 → 选算法 → 点「运行」 → 弹窗动态参数表单 → 填参数 → 点「运行」
2. 输出在弹窗下方的深色终端区域,JSON 格式
3. 算法任务自动写入 `p_algorithm_task` 表

**支持上传自定义算法**:点「上传算法」按钮,选 .py 文件,文件必须含 `META` dict 和 `run(params, ctx)` 函数。

---

## 推荐测试路径（5 分钟）

1. `login.html` 用 `admin` 登录
2. `index.html` → 看 4 块 KPI + 24h 趋势图,WebSocket 已连接
3. `parking.html` → 点「+ 新建停车场」→ 填表保存 → 列表多一行
4. `parking.html` → 地图上**直接点任意位置** → 自动填经纬度 + 弹模态框
5. `strategy.html` → 点任意策略的「应用」按钮 → 状态切换
6. `algorithm.html` → 点「运行」→ 弹参数表单 → 填 `n_drivers=8, n_lots=5` → 看 JSON 输出
7. `user.html` → 看 5 个用户列表,点「+ 新增用户」试试
8. `log.html` → 等 5s 看刚才所有操作的日志

---

## 关键差异 vs V1 交通信号

| 维度 | V1 交通信号 | V2 停车诱导 |
|------|------------|------------|
| 端口 | 8081 | 8082 |
| 业务对象 | 路口(Intersection) | 停车场(ParkingLot) |
| 数据表前缀 | 无 | `p_` (V2 用 p_parking_lot / p_induction_strategy / ...) |
| 核心算法 | PPO / SAC / Webster | OR-Tools / GA / DQN |
| 实时推送 | 无 | WebSocket /ws/live 3 秒推送 |
| 高德 Key | V1 那个 key 现在 USERKEY_PLAT_NOMATCH 失效,V2 的也失效,但**点地图选点**作为兜底 |
| UI 风格 | 深蓝指挥中心 | 天空蓝玻璃态(更新版) |
| 共用 | traffic 库 + user 表 | 同上 |

**两个可以同时跑**(不同端口,共用库)。

---

## 关闭服务

```powershell
Get-NetTCPConnection -LocalPort 8082 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

或用任务管理器搜 `java` 杀掉。

---

## 重启电脑后

**MySQL 自动起**（Windows 服务自启）。

**后端不会自启** —— 需要再跑 `install.bat`，或者用下面的"开机自启"方法。

---

## 开机自启（可选，推荐）

把 `install.bat` 的快捷方式扔进：

```
shell:startup
```

Win+R 输 `shell:startup` 回车，把 `install.bat` 拖进去。
下次开机就会自动跑脚本（等 30 秒后 V1 + V2 两个 java 都在）。

---

## 故障排查

| 现象 | 原因 | 解决 |
|------|------|------|
| `install.bat` 闪退 | 端口被占 / JDK 版本不对 | 跑 `stop-all.bat` 清理，或装 JDK 17 |
| `install.bat` 提示 `mysql not in PATH` | MySQL 没装或没加 PATH | 装 MySQL 8.0 并加 `D:\dev\mysql\bin\` 到 PATH |
| `install.bat` 第 [3/5] 步卡住 | MySQL 灌库失败 | 看错误信息（很可能是密码不对或 traffic 库已存在冲突） |
| 8082 启动失败 "Port already in use" | 之前的 java 没杀干净 | 任务管理器搜 `java` 杀掉，再跑 install.bat |
| 浏览器打开是空白 | 8082 没起 | 跑 install.bat，看 [5/5] 状态 |
| login 报 "Invalid credentials" | DB 没种子数据 | 跑 `db\seed.sql` 重灌（用 .NET Process 避免 GBK 污染） |
| 算法市场点击运行报错 | Python 算法依赖没装 | 跑 `D:\Users\76507\.uv\uv.exe pip install --python D:\Users\76507\.local\pyenv\Scripts\python.exe ortools numpy --index-url https://mirrors.aliyun.com/pypi/simple/` |
| chart 车位占用率趋势不显示 | p_parking_lot.id 与 p_parking_lot_kpi.parking_lot_id 错位 | TRUNCATE + 重 seed（用 `reseed-kpi-v3.ps1` 模式） |
| 浏览器看到中文乱码 | PowerShell 控制台 GBK 渲染问题 | **数据是好的**（数据库 UTF-8 字节正确），浏览器看正常 |
| 同学能 ping IP 但访问 8082 失败 | 防火墙没开 | 跑 `New-NetFirewallRule -DisplayName "AI Parking Induction" -Direction Inbound -LocalPort 8082 -Protocol TCP -Action Allow` |

---

## 关键路径速查

```
项目根     D:\ai_parking_platform\
├─ backend\                  Spring Boot 后端
│  ├─ src\main\java\com\parking\   35 个源文件
│  ├─ target\ai-parking-induction.jar  41 MB 打包好的可执行 jar
│  └─ app.log                后端日志(备用)
├─ prototype\                前端 HTML(看代码用)
│  ├─ login.html
│  ├─ index.html             实时监控
│  ├─ parking.html           停车场管理(高德地图)
│  ├─ strategy.html          诱导策略
│  ├─ algorithm.html         算法市场
│  ├─ user.html              用户管理
│  ├─ log.html               操作日志
│  ├─ setting.html           系统设置
│  └─ api.js                 API 客户端 + UI 工具
├─ db\                       数据库脚本
│  ├─ schema.sql             8 张表(全部 p_ 前缀)
│  └─ seed.sql               种子数据
├─ install.bat               【一键安装启动】
├─ qidong.txt                【开机启动清单 + 故障排查】
└─ README.md                 【本文件】
```

---

## 后端 API 一览(V2 特有)

```
GET    /api/health                              健康检查
GET    /api/parking-lots                        停车场列表
GET    /api/parking-lots/{id}                   单个
POST   /api/parking-lots                        新增
PUT    /api/parking-lots/{id}                   更新
DELETE /api/parking-lots/{id}                   删除
GET    /api/parking-lots/{id}/live              实时状态
GET    /api/parking-lots/{id}/kpi?hours=N       KPI 时序
POST   /api/parking-lots/{id}/tick              状态漂移
POST   /api/parking-lots/{id}/strategy          切诱导策略

GET    /api/strategies                         诱导策略列表
GET    /api/strategies/{id}                    单个
POST   /api/strategies                         新增
PUT    /api/strategies/{id}                    更新
DELETE /api/strategies/{id}                    删除
POST   /api/strategies/{id}/activate           启停
POST   /api/strategies/{id}/apply              下发到停车场

POST   /api/control/lot                        锁定/解锁
POST   /api/control/rate                       调费率

GET    /api/algo/market/list                    算法列表
POST   /api/algo/market/upload                  上传算法
DELETE /api/algo/market/{filename}             删除算法
POST   /api/algo/market/{code}/run              跑算法

GET    /api/users                               用户列表
POST   /api/users/login                         登录
POST   /api/users                               新增
PUT    /api/users/{id}                          更新
DELETE /api/users/{id}                          删除
POST   /api/users/{id}/toggle                   启停切换

GET    /api/logs?level=&action=&q=&from=&to=    日志列表
GET    /api/settings                            系统配置
PUT    /api/settings                            更新配置
GET    /api/backups                             备份列表
POST   /api/backups                             触发备份
```

**WebSocket**:
```
WS /ws/live                                    3 秒推送 snapshot
```

---

## 服务端口

| 端口 | 服务 |
|------|------|
| 3306 | MySQL |
| 6379 | Redis（V2 实际不依赖，可选）|
| 8081 | V1 交通信号平台（可同时跑）|
| 8082 | V2 停车诱导平台（本系统）|

---

## 打包发给同学

整个项目根 `D:\ai_parking_platform\` 打包成 zip（**不含** `target\` 目录，太大）：

```powershell
# 排除 target 目录(jar 太大),保留源码和 sql
Compress-Archive -Path "D:\ai_parking_platform\*" -DestinationPath "D:\ai_parking_platform_v1.0.zip" -Exclude "backend\target\*"
```

**接收方操作**:
1. 解压到 `D:\ai_parking_platform\`
2. 双击 `install.bat`(会自动灌库 + 启 Java)
3. 浏览器打开 `http://localhost:8082/login.html`
4. 默认账号 `admin / admin123`

---

**写于 2026-06-18 · 12:50**
