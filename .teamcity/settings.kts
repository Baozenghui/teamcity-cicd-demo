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
}
