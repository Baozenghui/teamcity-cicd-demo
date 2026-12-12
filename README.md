# TeamCity CI/CD 演示项目

由 TeamCity 驱动的最小可运行 CI/CD 流水线：从 GitHub 拉代码 → 构建 → 测试 → 归档产物。

> **⚠️ AI / 新接手者必读**：动手前先读 [`docs/OPERATIONS.md`](docs/OPERATIONS.md) —— 里面记录了从零搭起这套流水线踩过的**所有坑**（Docker 用户级安装、env.PATH 隐式要求、VCS scope、token 轮换等 19 条）和**每处改动的原因**，读完再动手能少走 80% 弯路。

## 目录结构

```
.
├── package.json          # 项目元信息
├── build.js              # 构建脚本：src/ -> dist/
├── test.js               # 冒烟测试：校验 dist/ 完整性
├── server.js             # 静态服务器：本地预览 dist/
├── src/                  # 源文件（构建输入）
│   ├── index.html
│   ├── style.css
│   └── main.js
├── dist/                 # 构建产物（构建生成，不入库）
└── .teamcity/
    └── settings.kts      # TeamCity Kotlin DSL：流水线定义
```

## 本地运行

```bash
node build.js     # 构建，产出 dist/
node test.js      # 测试，失败则退出码非 0
node server.js 8080 dist   # 本地预览 http://127.0.0.1:8080
```

零第三方依赖，Node.js 直接跑。

## 流水线阶段

| 阶段 | 命令 | 作用 |
|---|---|---|
| Checkout | — | 拉取代码到 agent 工作目录 |
| Build | `node build.js` | `src/` → `dist/`，生成 `build-info.json` |
| Test | `node test.js` | 校验产物存在且内容正确 |
| Deploy | — | 列出并归档 `dist/` |

另有第二套配置 **CI-Docker（构建镜像并部署）**，与参考视频 4 步对齐：

| 步骤 | 命令 | 作用 |
|---|---|---|
| Build | `node build.js` | 同上 |
| Test | `node test.js` | 同上 |
| Docker Build | `docker build -t tc-demo:latest .` | 多阶段 Dockerfile，镜像内先跑 build+test |
| Docker Run | `docker run -d -p 8080:8080 --name tc-demo tc-demo:latest` | 起容器，`http://localhost:8080` 即站点 |

> 注意：Docker Desktop 为用户级安装时 docker.exe 不在 PATH，构建步骤里需写完整路径
> （服务器生效配置已处理；DSL 里通过 `%env.DOCKER_EXE%` 参数引用）。
> 实测：`CI-Docker #2 SUCCESS`，容器运行中，`GET http://localhost:8080/` 200。

## 触发方式

- **自动**：`main` 分支任意 push 触发（VCS trigger）
- **手动**：TeamCity UI 上点 Run

## TeamCity 侧配置要点

1. Administration | VCS Roots → 新建 GitHub root
2. Project | Settings | Version Control Settings → 绑定该 root
3. 若用本仓库的 Kotlin DSL：Administration | Configs Repository → 指向本仓库

详细步骤见 TeamCity 操作手册。

<!-- trigger test 1796992469 -->
<!-- trigger test cidocker 1797013000 -->
