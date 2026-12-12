/*
 * TeamCity Kotlin DSL —— CI/CD 流水线定义
 *
 * 首次使用：Administration | Configs Repository 里添加这个仓库的 VCS root，
 *          然后 Project | Settings | Version Control Settings 绑定它。
 *          之后本文件即可作为 "Configs Repository" 自动生效。
 */

project {
    description = "TeamCity CI/CD 流水线演示 - 由 GitHub 仓库驱动"

    buildType(BuildType {
        id("CI")
        name = "CI"
        description = "拉取代码 → 构建 → 测试 → 归档产物"

        // ---- 触发器：代码一有提交就自动跑 ----
        triggers {
            trigger {
                id("githubPush")
                name = "GitHub push 触发"
                enabled = true
                useVcsTrigger {
                    branchFilter = "+:refs/heads/*"
                    triggerBuild = ALWAYS
                    triggerBranch = ANY_BRANCH
                }
            }
        }

        // ---- 构建设置 ----
        settings {
            buildStep {
                id("checkout")
                name = "Checkout"
                type = "simpleRunner"
                scriptContent = """
                    echo "== Checkout =="
                    echo "工作目录: %teamcity.build.checkoutDir%"
                    echo "VCS 版本: %build.vcs.number% (%build.vcs.revision%)"
                """.trimIndent()
                executionMode = BuildStep.ExecutionMode.ALWAYS
                runnerType = "stepRunner"
                runAlways = true
            }

            buildStep {
                id("build")
                name = "Build"
                type = "simpleRunner"
                scriptContent = """
                    echo "== Build =="
                    node build.js
                """.trimIndent()
                executionMode = BuildStep.ExecutionMode.ALWAYS
                runnerType = "stepRunner"
                runAlways = false
                workingDir = "%teamcity.build.checkoutDir%"
            }

            buildStep {
                id("test")
                name = "Test"
                type = "simpleRunner"
                scriptContent = """
                    echo "== Test =="
                    node test.js
                """.trimIndent()
                executionMode = BuildStep.ExecutionMode.ALWAYS
                runnerType = "stepRunner"
                runAlways = false
                workingDir = "%teamcity.build.checkoutDir%"
            }

            buildStep {
                id("deploy")
                name = "Deploy"
                type = "simpleRunner"
                scriptContent = """
                    echo "== Deploy =="
                    echo "产物目录: %teamcity.build.checkoutDir%/dist"
                    dir dist
                    for f in *; do echo "  - $f"; done
                """.trimIndent()
                executionMode = BuildStep.ExecutionMode.ALWAYS
                runnerType = "stepRunner"
                runAlways = false
                workingDir = "%teamcity.build.checkoutDir%"
            }
        }

        // ---- 构建产物归档 ----
        artifacts {
            buildArtifactRule {
                id("dist")
                name = "dist"
                type = "dir"
                path = "%teamcity.build.checkoutDir%/dist"
            }
        }

        // ---- 失败处理 ----
        failureConditions {
            executionMode = BuildStep.ExecutionMode.ALWAYS
            failBuildOnFailure = true
            onFailure {
                stepName = "CI"
                condition = BuildStep.BuildCondition.FAILURE
                buildType = "CI"
                text = "CI 流水线失败，请检查构建日志"
            }
        }
    })

    buildType(BuildType {
        id("CI_Docker")
        name = "CI-Docker（构建镜像并部署）"
        description = "对齐参考视频 4 步：build -> test -> docker build -> docker run -p 8080:8080"

        // 与服务器生效配置一致：Docker Desktop 为用户级安装，docker.exe 不在 PATH，
        // 构建步骤必须用完整路径（裸 docker 会报「不是内部或外部命令」）。
        params {
            param("env.DOCKER_EXE", """C:\Users\16067\AppData\Local\Programs\DockerDesktop\resources\bin\docker.exe""")
        }

        // ---- 触发器：与 CI 相同，push 即跑 ----
        triggers {
            trigger {
                id("githubPushDocker")
                name = "GitHub push 触发"
                enabled = true
                useVcsTrigger {
                    branchFilter = "+:refs/heads/*"
                    triggerBuild = ALWAYS
                    triggerBranch = ANY_BRANCH
                }
            }
        }

        // ---- 构建步骤：与视频一一对应的 4 步 ----
        settings {
            buildStep {
                id("build")
                name = "Build"
                type = "simpleRunner"
                scriptContent = "node build.js"
                workingDir = "%teamcity.build.checkoutDir%"
            }

            buildStep {
                id("test")
                name = "Test"
                type = "simpleRunner"
                scriptContent = "node test.js"
                workingDir = "%teamcity.build.checkoutDir%"
            }

            buildStep {
                id("docker-build")
                name = "Docker Build"
                type = "simpleRunner"
                scriptContent = """"%env.DOCKER_EXE%" build -t tc-demo:latest ."""
                workingDir = "%teamcity.build.checkoutDir%"
            }

            buildStep {
                id("docker-run")
                name = "Docker Run"
                type = "simpleRunner"
                scriptContent = """"%env.DOCKER_EXE%" rm -f tc-demo 2>nul & "%env.DOCKER_EXE%" run -d -p 8080:8080 --name tc-demo tc-demo:latest"""
                workingDir = "%teamcity.build.checkoutDir%"
            }
        }
    })

    subProject {
        id("TeamcityNodeDemo")
        name = "Teamcity Node Demo"
        description = "对齐参考视频 18:00-21:36：express /user 接口，npm install + start"

        buildType(BuildType {
            id("TeamcityNodeDemo_Build")
            name = "Build"
            description = "npm install & node server.js（对齐参考视频的 Node Demo）"

            // VCS root：服务器上为独立 root（TeamcityNodeDemo_GitHubTeamcityCicdDemo），
            // checkout rules `+:demo-node => .`（只检出 demo-node 子目录映射为根）
            vcs {
                root(AbsoluteId("TeamcityNodeDemo_GitHubTeamcityCicdDemo"))
                checkoutRules = "+:demo-node => ."
            }

            triggers {
                trigger {
                    id("githubPushNodeDemo")
                    name = "GitHub push 触发"
                    enabled = true
                    useVcsTrigger {
                        branchFilter = "+:refs/heads/*"
                        triggerBuild = ALWAYS
                        triggerBranch = ANY_BRANCH
                    }
                }
            }

            settings {
                buildStep {
                    id("npm-install")
                    name = "npm install"
                    type = "simpleRunner"
                    // node.exe 完整路径（agent PATH 无 node 目录）
                    scriptContent = """
                        "C:\Users\16067\.workbuddy\binaries\node\versions\22.22.2-3\node.exe" "C:\Users\16067\.workbuddy\binaries\node\versions\22.22.2-3\node_modules\npm\bin\npm-cli.js" install --no-audit --no-fund
                    """.trimIndent()
                    workingDir = "%teamcity.build.checkoutDir%"
                }

                buildStep {
                    id("start")
                    name = "start"
                    type = "simpleRunner"
                    // 后台起服务后 curl 验证 /user（服务长驻，不能阻塞构建）
                    scriptContent = """
                        start /b "" "C:\Users\16067\.workbuddy\binaries\node\versions\22.22.2-3\node.exe" server.js
                        ping -n 3 127.0.0.1 >nul
                        curl -s -X GET http://localhost:3000/user
                    """.trimIndent()
                    workingDir = "%teamcity.build.checkoutDir%"
                }
            }
        })
    })
}
