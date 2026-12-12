# TeamCity CI/CD 项目操作手册（AI 必读）

> **读我顺序**：AI 接手本仓库前，先读本手册，再去读 `.teamcity/settings.kts` 和 `demo-node/`。
> 本手册是「血泪清单」——记录了从零搭起这套 TeamCity 流水线踩过的每一个坑、每一处改动的原因、
> 以及必须遵守的注意事项。**读完再动手，能少走 80% 弯路。**

---

## 0. 一句话看懂这个项目

一个**最小可运行**的 TeamCity CI/CD 演示项目，用来复刻参考视频《TeamCity 快速上手》的完整流程。
三套构建配置，全部真实跑绿：

| 构建配置 | 步骤 | 作用 | 当前状态 |
|---|---|---|---|
| `CI` | Build → Test → Deploy | Node 静态站构建 + 归档产物 | `#14 SUCCESS` |
| `CI-Docker` | Build → Test → Docker Build → Docker Run | 容器化部署，`-p 8080:8080` | `#5 SUCCESS` |
| `Teamcity Node Demo` / `Build` | npm install → start | express `/user` 接口，`-p 3000` | `#2 SUCCESS` |

- 仓库：`github.com/Baozenghui/teamcity-cicd-demo`（公开）
- 本地 TeamCity：`http://localhost:8111`（`E:\TC`，版本 2026.2.3，Professional 免费档）
- VCS root：`tc_demo_github`（主项目）+ `TeamcityNodeDemo_GitHubTeamcityCicdDemo`（Node Demo 独立 root）

---

## 1. 环境事实（改代码前先确认这些）

| 项 | 值 | 备注 |
|---|---|---|
| TeamCity 安装目录 | `E:\TC` | 数据目录 `E:\TCC` |
| 访问地址 | `http://localhost:8111` | HTTP Basic，**用户名留空** + token 当密码 |
| super user token | 从 `E:\TC\logs\teamcity-server.log` 正则 `Super user authentication token:\s*(\d{10,})` 取**最后一条** | **服务重启会轮换**，脚本必须每次动态读，禁止硬编码 |
| 授权 | TeamCity Professional 免费档 | 100 配置 / 10 pipelines / 3 agent |
| Agent | 1 个：`LAPTOP-MSCS4CO4` | connected / authorized / enabled 全 true |
| Docker | Docker Desktop 4.102.0，**用户级安装** | 见坑 #1，路径不是 `C:\Program Files\Docker` |
| Node | `C:\Users\16067\.workbuddy\binaries\node\versions\22.22.2-3\node.exe` | 用户级安装，**不在 PATH** |
| Python | `C:\Users\16067\.workbuddy\binaries\python\versions\3.13.12\python.exe` | 同上 |
| git 推送 | `ssh://git@ssh.github.com:443` | 22 端口被封，走 443 |

---

## 2. 踩过的坑（全部，按主题分类）

> 每条 = 现象 → 根因 → 正确做法。编号 D 系列与 `cicd-lego` skill 的 `diagnose.md` 一一对应。

### 2.1 Docker 相关

**坑 #1：`'docker' 不是内部或外部命令`（最坑，误导了前一个 AI）**
- 现象：CI-Docker 第 3 步失败。
- 根因：Docker Desktop 是**用户级安装**，装在 `C:\Users\16067\AppData\Local\Programs\DockerDesktop\resources\bin\docker.exe`，不在 `C:\Program Files\Docker`（那是空目录）、没有 `com.docker.service` 系统服务、不在 PATH。
- **教训**：前一个 AI 检查 `C:\Program Files\Docker` + `com.docker.service`，得出"没装 Docker"的错误结论，差点去装 Docker Desktop（要 WSL2+重启）。**判断 Docker 是否安装，用 `tasklist | grep -i docker`（进程在 = 装了），再读 `C:\Users\<u>\AppData\Local\Docker\install-cli-log.txt` 拿真实路径。**
- 正确做法：构建步骤里 docker 命令写完整路径，别用裸 `docker`。

**坑 #2：Docker 首拉镜像 1m30s**
- 现象：CI-Docker 首次构建慢。
- 根因：第一次拉 `node:20-alpine` 基础镜像。
- 现状：镜像缓存后 20s。单 agent 场景够用，暂未配层缓存 Build Feature。

### 2.2 Node / npm 相关

**坑 #3：npm start 内部 spawn `node` 找不到（`'node' 不是内部或外部命令`）**
- 根因：npm-cli 用完整路径能跑 install，但 `npm start` 脚本里的 `node server.js` 拿不到 PATH（agent 环境没有 node 目录）。
- 正确做法：start 步骤**不要用 npm start**，直接 `node.exe server.js`；且服务长驻必须**后台启动**（`start /b`）+ 内置 `curl` 探活后立即返回，否则构建永远挂起。

**坑 #4：给 buildType 设 `env.PATH` 会触发隐式 agent 要求**
- 现象：构建永远卡 `no idle compatible agents`。
- 根因：设 `env.PATH` 参数会让 TeamCity 生成"隐式要求"——agent 的 PATH 必须包含该值，匹配不上就永远排队。
- 正确做法：**永远不要设 env.PATH**，一律用 `command.executable` 写完整路径。

### 2.3 VCS / git 相关

**坑 #5：VCS root scope 不共享**
- 现象：Node Demo 项目引用 `tc_demo_github` 报 `VCS root ... is not accessible from the build configuration`。
- 根因：VCS root 挂在 `cicd_demo` 项目下（scope 私有）。
- 正确做法：在新项目下**自建独立 VCS root**（属性照抄 + PAT 重填）；不要试图把 root 移到 `_Root`（`PUT` 改 project 返回 405）。

**坑 #6：checkout-rules 写错导致工作目录没源码**
- 现象：工作目录只有 `.git`，没有 `build.js`。
- 根因：`checkout-rules` 写成了过滤规则（`+:refs/heads/main`、`+:*`）。
- 正确做法：全量检出用空字符串 `""`；只要子目录用 `+:<子目录> => .`（Node Demo 就是 `+:demo-node => .`）。

**坑 #7：git push `Permission denied (publickey)`**
- 根因：默认密钥名不匹配；22 端口被封。
- 正确做法：`GIT_SSH_COMMAND="ssh -i ~/.ssh/id_ed25519_tc_demo -o IdentitiesOnly=yes -p 443" git push`，并在仓库固化 `git config core.sshCommand`。

**坑 #8：push 成功但 TeamCity 不出构建**
- 根因：`github.com:443` 瞬断；push 走 `ssh.github.com:443`，拉取走 https，两条通道独立。
- 正确做法：先看 `teamcity-vcs.log` 的 `Could not connect to server`，再手动催一次 `POST /app/rest/vcs-root-instances/checkingForChangesQueue?locator=vcsRoot:(id:tc_demo_github)`。**不要急着改触发器配置。**

### 2.4 TeamCity REST 相关

**坑 #9：REST 建 buildType 不会自动带触发器**
- 现象：`docker-setup.py` 建了配置但 push 不触发。
- 正确做法：显式 `POST /app/rest/buildTypes/id:<BT>/triggers`，body 带 `vcsTrigger` + `branchFilter` + `quietPeriodMode`。

**坑 #10：创建 VCS root 报 `secure:password should be specified`**
- 正确做法：properties 里显式给 `{"name":"secure:password","value":<PAT>}`；GET 读回来不返回明文属正常。

**坑 #11：VCS root 属性全丢**
- 根因：properties 用了扁平 dict。
- 正确做法：必须 `{"property":[{"name":..,"value":..}]}`。

**坑 #12：改 step 用 PUT 报 404**
- 根因：step id 定位符写成了 `steps/id:RUNNER_18`。
- 正确做法：`PUT /app/rest/buildTypes/id:<BT>/steps/<STEP_ID>`，id **不带** `id:` 前缀。

**坑 #13：所有 REST 请求 401**
- 根因：super user token 服务重启后轮换。
- 正确做法：每次动态读日志（`scripts/token.py`），禁止硬编码。

**坑 #14：产物规则加了没生效 / `dist => dist : dist` 失败**
- 正确做法：artifactRules 是 buildType 的 **setting**（不是 build feature），规则语法 `dist => dist`，`PUT /app/rest/buildTypes/id:<BT>/settings/artifactRules`。

**坑 #15：手工建假 Checkout 步骤 → `Incompatible runner: CheckoutStepFactory`**
- 正确做法：checkout 由 VCS root 绑定自动完成，**绝不手建 Checkout step**。

### 2.5 无头浏览器 / 截图相关

**坑 #16：浏览器内 fetch REST 返回 `<?xml`**
- 根因：cookie 会话对 REST 返回 XML 错误体；POST 还缺 CSRF。
- 正确做法：REST 一律走 Node/Python 侧 HTTP Basic；浏览器只做 UI 截图（走 `proxy.py` 注入 Basic + `X-TC-CSRF-Token`）。

**坑 #17：`el.click()` 点 Run 没反应 / 截图跳回 Projects**
- 根因：React 按钮不吃合成 click；新版 UI 路由变了。
- 正确做法：用 `Input.dispatchMouseEvent` 真实鼠标事件；设置页 tab 懒加载 `wait >= 16000ms`；构建页参数是 `buildTab` 不是 `tab`；产物内容走 REST content 端点，别在浏览器里点。

### 2.6 其它

**坑 #18：Edge 路径反斜杠被吃掉（ENOENT）**
- 正确做法：JS 里路径写正斜杠 `C:/Program Files (x86)/...`。

**坑 #19：中文文件名 ffprobe 报 Illegal byte sequence**
- 正确做法：先复制成英文路径再处理。

---

## 3. 改过的关键处（来龙去脉）

### 3.1 项目演进时间线

| 提交 | 改动 | 原因 |
|---|---|---|
| `ad84996` | 初始项目（build.js/test.js/server.js/src） | 搭最小可运行 Node 静态站 |
| `118797b` | 触发一次构建 | 验证 push 自动触发 |
| `41d53d7` | 加 `Dockerfile`（多阶段）+ `.dockerignore` | 补上视频第 3、4 步（docker build/run） |
| `ff19ab1` | settings.kts 加 CI_Docker 定义 + README | 把 Docker 流水线固化进 DSL |
| `5938b50` | 加 `demo-node/`（express `/user`） | 复刻视频第二个项目 Node Demo |
| `c682a2b` | settings.kts 加 Node Demo subProject | 固化 Node Demo 到 DSL |
| `a76b083` | **本轮审查修复**：node 路径参数化、删冗余 Checkout 步骤、删无效 failureConditions、修 subProject 括号错误、补 pom.xml | 见 REVIEW.md |

### 3.2 关键设计决策

1. **Docker 步骤用完整路径**：`env.DOCKER_EXE` 参数（settings.kts 里 `params { param("env.DOCKER_EXE", ...) }`），因为 docker.exe 不在 PATH（坑 #1）。
2. **Node Demo 拆成 2 步**（npm install + start）：视频里是单 step `npm install & start`，但博主自评"不推荐"；且 agent PATH 问题（坑 #3/#4）逼着必须用完整路径 + 后台启动。
3. **Node Demo 独立 VCS root**：因为 scope 不共享（坑 #5），复用同一仓库但 checkout-rules `+:demo-node => .` 只检出子目录。
4. **CI 和 CI-Docker 是两条独立配置**，不是 build chain：为了各自独立验证、对齐视频结构。缺点是有 build/test 重复（见 REVIEW.md 2.3）。

### 3.3 已知的"两套真相"问题

- 服务器上的配置是**手工/REST 建的**，`.teamcity/settings.kts` 只是"意图镜像"，**改动不会触发构建**（项目未启用 Configs Repository）。
- 当前两者已对齐（三配置步骤一致），但未来任何一侧改动都要记得**手动同步另一侧**。
- 若要"单真相"，需切换到 Configs Repository 模式（TeamCity 从仓库读 settings.kts 驱动），是更大的变更，暂未做。

---

## 4. 注意事项（硬规则，违反必踩坑）

1. **token 永远动态读**：`token.py` 从日志取，重启会轮换，硬编码 401。
2. **凭据不明文**：PAT/token 不进仓库、不进脚本、不进截图；PAT 明文只存本机 `~/.workbuddy/MEMORY.md`。
3. **完整路径，不裸命令**：node/docker/npm 都是用户级安装不在 PATH，一律 `command.executable` + 完整路径。
4. **不设 env.PATH**：触发隐式 agent 要求，构建永远卡队列。
5. **不手建 Checkout 步骤**：VCS root 绑定自动完成。
6. **REST 建 buildType 后要显式加触发器**。
7. **properties 用 `{"property":[{name,value}...]}`**，扁平 dict 全丢。
8. **改 step 用 PUT，id 不带 `id:` 前缀**。
9. **破坏性操作（删项目/删配置/删文件）先列清单确认**——本项目环境里任何真实删除都要谨慎。
10. **push 后 2 分钟没构建先查 vcs 日志**，别急着改触发器。
11. **settings.kts 改完要手动同步服务器**（两套真相），或装 Maven 跑 `mvn teamcity-configs:generate` 本地校验语法。
12. **服务长驻的 start 步骤必须后台启动**，否则构建挂起。

---

## 5. 怎么验证当前状态（一条命令）

```bash
cd E:\TC\output\2026-12-11-teamcity-handbook\scripts
python status.py        # 服务版本 / agent / 构建 / 队列 一次体检
python token.py         # 确认能取到 token（401 就说明重启过，重跑）
```

或走 skill：
```bash
cd ~/.workbuddy/skills/cicd-lego
python scripts/lego.py check     # 契约/配方/环境体检
python scripts/lego.py list      # 看积木和配方
```

---

## 6. 相关文档索引

| 文档 | 位置 | 内容 |
|---|---|---|
| 交接文档 | `E:\TC\output\2026-12-11-teamcity-handbook\00-STATUS-HANDOFF.md` | 逐项状态 + 证据 |
| Docker 部署 | 同目录 `06-Docker构建与部署.md` | Dockerfile + CI-Docker 四步 + 失败实证 |
| 视频核对表 | 同目录 `07-视频全片核对表.md` | 全片 72 帧核对 + 第二轮 9 项新发现 |
| 积木式 skill | `~/.workbuddy/skills/cicd-lego/` | 可拆卸模块化 CI/CD 组装器（REVIEW.md 是审查记录） |
