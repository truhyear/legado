# 上游同步工具（refgd/legado 与其源仓库无共同祖先，只能按提交打补丁）
# 用法：
#   powershell -File scripts\sync-upstream.ps1                      # 列出 upstream/own 上我们没有的提交
#   powershell -File scripts\sync-upstream.ps1 -Pick 1a2b3c4         # cherry-pick（同一历史线）
#   powershell -File scripts\sync-upstream.ps1 -Remote legadoE -Patch 1a2b3c4   # 跨历史线打补丁
param(
    [string]$Remote = 'upstream',
    [string]$Branch = 'own',
    [string]$Pick,
    [string]$Patch,
    [switch]$Fetch
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$env:Path = "C:\Program Files\Git\cmd;$env:Path"

if ($Fetch -or -not $Pick -and -not $Patch) {
    git fetch $Remote --tags --prune
}

if ($Pick) {
    git cherry-pick -x $Pick
    if ($LASTEXITCODE -ne 0) { throw "cherry-pick 冲突，处理完执行 git cherry-pick --continue" }
    exit 0
}

if ($Patch) {
    # 跨历史线：把目标提交导出成补丁再应用（-3 允许三方合并，冲突留在工作区）
    $tmp = Join-Path $env:TEMP "sync-$Patch.patch"
    git -C (git rev-parse --show-toplevel) show $Patch --format=email > $tmp
    git apply -3 --verbose $tmp
    if ($LASTEXITCODE -ne 0) {
        Write-Host "部分冲突未应用，冲突文件见 git status；补丁保留在 $tmp"
    }
    exit 0
}

Write-Host "== 当前分支：$((git rev-parse --abbrev-ref HEAD))"
Write-Host "== $Remote/$Branch 上我们没有的提交（最近 30 条）=="
git log --oneline --no-merges "HEAD..$Remote/$Branch" | Select-Object -First 30
Write-Host ''
Write-Host '== 上游相对我们的文件差异概览 =='
git diff --stat HEAD "$Remote/$Branch" | Select-Object -Last 5
Write-Host ''
Write-Host '同步方式：-Pick <sha>（同历史线）或 -Patch <sha>（跨历史线）'
