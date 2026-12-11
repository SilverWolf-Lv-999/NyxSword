param([switch]$UserLaunch)

$ErrorActionPreference = 'Stop'
$nyxJava = '__NYX_JAVA__'
$nyxPreviousPid = __NYX_PID__
$nyxAgent = '__NYX_AGENT__'
$nyxEnvironment = @{
__NYX_ENVIRONMENT__
}
$nyxArguments = Join-Path $PSScriptRoot 'restart.args'
$nyxSignal = Join-Path $PSScriptRoot 'ready'
$nyxOutput = Join-Path $PSScriptRoot 'restart.log'
$nyxError = Join-Path $PSScriptRoot 'restart-error.log'
$nyxWorkingDirectory = [Environment]::CurrentDirectory

trap {
    [IO.File]::AppendAllText($nyxError, $_.ToString() + [Environment]::NewLine)
    exit 1
}

$nyxIdentity = [Security.Principal.WindowsIdentity]::GetCurrent()
$nyxPrincipal = New-Object Security.Principal.WindowsPrincipal($nyxIdentity)
if ($nyxPrincipal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    if ($UserLaunch) {
        throw 'The desktop shell did not provide a non-administrator process'
    }
    $nyxPowerShell = Join-Path $PSHOME 'powershell.exe'
    $nyxShell = New-Object -ComObject Shell.Application
    $nyxShell.ShellExecute($nyxPowerShell, ('-NoProfile -NonInteractive -ExecutionPolicy Bypass -WindowStyle Hidden -File "' + $PSCommandPath + '" -UserLaunch'), $nyxWorkingDirectory, 'open', 0)
    $nyxDeadline = [DateTime]::UtcNow.AddSeconds(60)
    while (-not [IO.File]::Exists($nyxSignal)) {
        if ([DateTime]::UtcNow -ge $nyxDeadline) {
            throw 'The non-administrator JVM did not signal startup within 60 seconds'
        }
        Start-Sleep -Milliseconds 100
    }
    $nyxPrevious = Get-Process -Id $nyxPreviousPid -ErrorAction SilentlyContinue
    if ($null -ne $nyxPrevious) {
        Stop-Process -Id $nyxPreviousPid -Force
    }
    exit 0
}

[IO.File]::WriteAllText($nyxOutput, ('[Nyx] PowerShell PID ' + $PID + '; administrator=false' + [Environment]::NewLine))
$nyxStartInfo = New-Object Diagnostics.ProcessStartInfo
$nyxStartInfo.FileName = $nyxJava
$nyxStartInfo.Arguments = '"@' + $nyxArguments + '"'
if ($UserLaunch) {
    $nyxStartInfo.Arguments = '"-Dnyx.restart.signal=' + $nyxSignal + '" ' + $nyxStartInfo.Arguments
}
$nyxStartInfo.WorkingDirectory = $nyxWorkingDirectory
$nyxStartInfo.UseShellExecute = $false
$nyxStartInfo.CreateNoWindow = $true
$nyxStartInfo.RedirectStandardOutput = $true
$nyxStartInfo.RedirectStandardError = $true
$nyxStartInfo.EnvironmentVariables.Clear()
foreach ($nyxEntry in $nyxEnvironment.GetEnumerator()) {
    $nyxStartInfo.EnvironmentVariables[$nyxEntry.Key] = $nyxEntry.Value
}
$nyxOutputStream = [IO.FileStream]::new($nyxOutput, [IO.FileMode]::Append, [IO.FileAccess]::Write, [IO.FileShare]::ReadWrite, 1, [IO.FileOptions]::WriteThrough)
$nyxErrorStream = [IO.FileStream]::new($nyxError, [IO.FileMode]::Create, [IO.FileAccess]::Write, [IO.FileShare]::ReadWrite, 1, [IO.FileOptions]::WriteThrough)
try {
    $nyxProcess = [Diagnostics.Process]::Start($nyxStartInfo)
    $nyxCopyOutput = $nyxProcess.StandardOutput.BaseStream.CopyToAsync($nyxOutputStream)
    $nyxCopyError = $nyxProcess.StandardError.BaseStream.CopyToAsync($nyxErrorStream)
    $nyxProcess.WaitForExit()
    $null = $nyxCopyOutput.GetAwaiter().GetResult()
    $null = $nyxCopyError.GetAwaiter().GetResult()
    $nyxExitCode = $nyxProcess.ExitCode
} finally {
    $nyxOutputStream.Dispose()
    $nyxErrorStream.Dispose()
}
Remove-Item -LiteralPath $nyxArguments -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath $nyxSignal -Force -ErrorAction SilentlyContinue
if ($nyxAgent) {
    Remove-Item -LiteralPath (Join-Path $PSScriptRoot $nyxAgent) -Force -ErrorAction SilentlyContinue
}
Remove-Item -LiteralPath $PSCommandPath -Force
exit $nyxExitCode
